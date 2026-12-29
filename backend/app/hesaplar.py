"""Hesaplar ve giriş (#98, docs/08 bölüm 6). Basit hâli: parola + belirteç, koordinatör onayı.

- Şoför ve saha görevlisi hesap açar; hesap onaysız başlar, koordinatör onaylar.
- Giriş bir kez internetle yapılır; telefon belirteci saklar ve kayıtlarla gönderir.
- Belirteçli kayıt onaysız hesaptan gelirse 403 `hesap_onaysiz`: bildirim plana girmez.
- Geçiş dönemi: belirteçsiz kayıtlar eskisi gibi kabul edilir (ZORUNLU_GIRIS ile kapatılır).
- Koordinatör hesabı temsilidir: kullanıcı adı `koordinator`, parola YARDIMROTA_KOORDINATOR_PAROLA (yoksa `temsili`;
  sunucu açılışta uyarır, çünkü bu parola depoda açıkça yazıyor).
"""
import hashlib
import hmac
import json
import logging
import os
import secrets
import sqlite3
from datetime import datetime, timezone
from typing import Annotated, Literal

from fastapi import APIRouter, Header, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field, model_validator

from . import depo

router = APIRouter()
gunluk = logging.getLogger(__name__)

Rol = Literal["sofor", "saha"]
YINELEME = 200_000  # PBKDF2 tur sayısı
ZORUNLU_GIRIS = os.environ.get("YARDIMROTA_ZORUNLU_GIRIS") == "1"

# Kayıt ucu → o kaydı gönderebilecek roller. Koordinatör hepsini gönderebilir.
KAYIT_ROLLERI = {
    "/ihtiyaclar": {"saha"},
    "/yol-kapanmalari": {"saha", "sofor"},
    "/yol-yogunluklari": {"saha", "sofor"},
    "/nokta-guvenligi": {"saha", "sofor"},
    "/teslimatlar": {"sofor"},
}

SEMA = """
CREATE TABLE IF NOT EXISTS hesaplar (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    kullanici_adi TEXT NOT NULL UNIQUE,
    rol TEXT NOT NULL,                  -- sofor | saha | koordinator
    parola TEXT NOT NULL,               -- tuz$özet (PBKDF2-SHA256)
    onayli INTEGER NOT NULL DEFAULT 0,
    bilgi TEXT NOT NULL,                -- ad, kuruluş, plaka… (JSON)
    olusturma TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS oturumlar (belirtec_ozeti TEXT PRIMARY KEY, hesap_id INTEGER NOT NULL);
"""

Metin = Annotated[str, Field(min_length=1, max_length=80)]


class HesapAcma(BaseModel):
    kullanici_adi: Annotated[str, Field(pattern=r"^[a-z0-9._-]{3,32}$")]
    parola: Annotated[str, Field(min_length=8, max_length=128)]
    rol: Rol
    ad: Metin
    kurulus: Metin
    # şoför
    plaka: Annotated[str, Field(max_length=16)] | None = None
    arac_turu: Literal["kamyonet", "kamyon", "tir", "otomobil"] | None = None
    kapasite_kg: Annotated[float, Field(gt=0, le=40_000)] | None = None
    # saha görevlisi
    gorev_bolgesi: Annotated[str, Field(max_length=80)] | None = None

    @model_validator(mode="after")
    def _rol_alanlari(self):
        if self.rol == "sofor" and (not self.plaka or not self.arac_turu or self.kapasite_kg is None):
            raise ValueError("Şoför hesabında plaka, arac_turu ve kapasite_kg gerekli")
        if self.rol == "saha" and not self.gorev_bolgesi:
            raise ValueError("Saha görevlisi hesabında gorev_bolgesi gerekli")
        return self

    def bilgi(self) -> dict:
        return self.model_dump(exclude={"kullanici_adi", "parola", "rol"}, exclude_none=True)


class Giris(BaseModel):
    kullanici_adi: str
    parola: str


def _hata(durum: int, hata: str, mesaj: str) -> JSONResponse:
    return JSONResponse({"hata": hata, "mesaj": mesaj}, status_code=durum)


def _ozet(parola: str, tuz: bytes) -> str:
    return hashlib.pbkdf2_hmac("sha256", parola.encode(), tuz, YINELEME).hex()


def _parola_sakla(parola: str) -> str:
    tuz = secrets.token_bytes(16)
    return f"{tuz.hex()}${_ozet(parola, tuz)}"


def _parola_dogru(parola: str, saklanan: str) -> bool:
    tuz, ozet = saklanan.split("$")
    return hmac.compare_digest(_ozet(parola, bytes.fromhex(tuz)), ozet)


def _belirtec_ozeti(belirtec: str) -> str:
    return hashlib.sha256(belirtec.encode()).hexdigest()


VARSAYILAN_KOORDINATOR_PAROLASI = "temsili"


def koordinator_parolasi() -> str:
    return os.environ.get("YARDIMROTA_KOORDINATOR_PAROLA") or VARSAYILAN_KOORDINATOR_PAROLASI


def parola_uyarisi() -> str | None:
    """Parola verilmediyse uyarı metni; sunucu açılırken (modül yüklenince) günlüğe bir kez yazılır."""
    if os.environ.get("YARDIMROTA_KOORDINATOR_PAROLA"):
        return None
    return (f"YARDIMROTA_KOORDINATOR_PAROLA verilmedi: koordinatör parolası depoda yazan "
            f"'{VARSAYILAN_KOORDINATOR_PAROLASI}'. Yalnızca gösterim içindir, gerçek kullanımda parola verin.")


if (_uyari := parola_uyarisi()) is not None:
    gunluk.warning(_uyari)


def _hazirla(db) -> None:
    db.executescript(SEMA)
    if db.execute("SELECT 1 FROM hesaplar WHERE rol = 'koordinator'").fetchone() is None:
        # Boş veritabanına aynı anda gelen istekler de buraya girebilir: kullanici_adi UNIQUE olduğu için
        # OR IGNORE ile yalnızca biri ekler, diğerleri hata vermez (Kübra'nın #125 incelemesi).
        db.execute("INSERT OR IGNORE INTO hesaplar (kullanici_adi, rol, parola, onayli, bilgi, olusturma) "
                   "VALUES (?, ?, ?, 1, ?, ?)",
                   ("koordinator", "koordinator", _parola_sakla(koordinator_parolasi()),
                    '{"ad": "Koordinatör (temsili)"}', _simdi()))


def _simdi() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def _hesap_ciktisi(satir) -> dict:
    id_, kullanici_adi, rol, onayli, bilgi = satir
    return {"hesap_id": id_, "kullanici_adi": kullanici_adi, "rol": rol, "onayli": bool(onayli), **json.loads(bilgi)}


def _oturum_hesabi(db, yetki: str | None):
    """Authorization: Bearer <belirteç> → hesap satırı; başlık yoksa None, geçersizse False."""
    if not yetki:
        return None
    tur, _, belirtec = yetki.partition(" ")
    if tur.lower() != "bearer" or not belirtec:
        return False
    satir = db.execute("""SELECT h.id, h.kullanici_adi, h.rol, h.onayli, h.bilgi FROM oturumlar o
                          JOIN hesaplar h ON h.id = o.hesap_id WHERE o.belirtec_ozeti = ?""",
                       (_belirtec_ozeti(belirtec),)).fetchone()
    return satir or False


@router.post("/hesaplar", status_code=201)
def hesap_ac(istek: HesapAcma):
    with depo.baglan() as db:
        _hazirla(db)
        try:
            cur = db.execute("INSERT INTO hesaplar (kullanici_adi, rol, parola, bilgi, olusturma) VALUES (?, ?, ?, ?, ?)",
                             (istek.kullanici_adi, istek.rol, _parola_sakla(istek.parola),
                              json.dumps(istek.bilgi(), ensure_ascii=False), _simdi()))
        except sqlite3.IntegrityError:
            return _hata(409, "kullanici_adi_alinmis", f"{istek.kullanici_adi} kullanılıyor")
        satir = db.execute("SELECT id, kullanici_adi, rol, onayli, bilgi FROM hesaplar WHERE id = ?",
                           (cur.lastrowid,)).fetchone()
    return JSONResponse(_hesap_ciktisi(satir), status_code=201)


@router.post("/oturumlar", status_code=201)
def giris_yap(istek: Giris):
    with depo.baglan() as db:
        _hazirla(db)
        satir = db.execute("SELECT id, kullanici_adi, rol, onayli, bilgi, parola FROM hesaplar WHERE kullanici_adi = ?",
                           (istek.kullanici_adi,)).fetchone()
        if satir is None or not _parola_dogru(istek.parola, satir[5]):
            return _hata(401, "giris_hatali", "Kullanıcı adı ya da parola yanlış")
        belirtec = secrets.token_urlsafe(32)
        db.execute("INSERT INTO oturumlar VALUES (?, ?)", (_belirtec_ozeti(belirtec), satir[0]))
    return JSONResponse({"belirtec": belirtec, "hesap": _hesap_ciktisi(satir[:5])}, status_code=201)


@router.get("/hesaplar/ben")
def ben(authorization: Annotated[str | None, Header()] = None):
    with depo.baglan() as db:
        _hazirla(db)
        satir = _oturum_hesabi(db, authorization)
    if not satir:
        return _hata(401, "oturum_gerekli", "Giriş yapın")
    return _hesap_ciktisi(satir)


def _koordinator(db, authorization):
    satir = _oturum_hesabi(db, authorization)
    if not satir:
        return _hata(401, "oturum_gerekli", "Giriş yapın")
    if satir[2] != "koordinator":
        return _hata(403, "yetki_yok", "Yalnızca koordinatör")
    return None


@router.get("/hesaplar")
def hesaplari_listele(durum: Literal["bekleyen", "hepsi"] = "bekleyen",
                      authorization: Annotated[str | None, Header()] = None):
    with depo.baglan() as db:
        _hazirla(db)
        if (h := _koordinator(db, authorization)) is not None:
            return h
        kosul = "WHERE onayli = 0" if durum == "bekleyen" else "WHERE rol != 'koordinator'"
        satirlar = db.execute(f"SELECT id, kullanici_adi, rol, onayli, bilgi FROM hesaplar {kosul} ORDER BY id").fetchall()
    return [_hesap_ciktisi(s) for s in satirlar]


@router.post("/hesaplar/{hesap_id}/onay")
def hesap_onayla(hesap_id: int, authorization: Annotated[str | None, Header()] = None):
    with depo.baglan() as db:
        _hazirla(db)
        if (h := _koordinator(db, authorization)) is not None:
            return h
        if db.execute("UPDATE hesaplar SET onayli = 1 WHERE id = ? AND rol != 'koordinator'", (hesap_id,)).rowcount == 0:
            return _hata(404, "hesap_bulunamadi", f"{hesap_id} yok")
        satir = db.execute("SELECT id, kullanici_adi, rol, onayli, bilgi FROM hesaplar WHERE id = ?", (hesap_id,)).fetchone()
    return _hesap_ciktisi(satir)


def kayit_yetkisi(request: Request) -> JSONResponse | None:
    """Saha kaydı uçları için: belirteç varsa hesap onaylı ve rolü uygun olmalı. None: geçebilir."""
    roller = KAYIT_ROLLERI.get(request.url.path)
    if roller is None or request.method != "POST":
        return None
    yetki = request.headers.get("authorization")
    if not yetki:
        return _hata(401, "oturum_gerekli", "Giriş yapın") if ZORUNLU_GIRIS else None
    with depo.baglan() as db:
        _hazirla(db)
        satir = _oturum_hesabi(db, yetki)
    if not satir:
        return _hata(401, "oturum_gecersiz", "Oturum geçersiz, yeniden giriş yapın")
    if not satir[3]:
        return _hata(403, "hesap_onaysiz", "Hesap koordinatör onayı bekliyor; bildirim plana girmez")
    if satir[2] != "koordinator" and satir[2] not in roller:
        return _hata(403, "yetki_yok", f"Bu kaydı {', '.join(sorted(roller))} rolü gönderebilir")
    return None
