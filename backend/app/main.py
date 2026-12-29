"""YardımRota API. Sözleşme: docs/07-api-sozlesmesi.md

Sorumlu: Kübra (API, veritabanı). Planlama fonksiyonları app/planlama/ altında, sorumlu Rümeysa.
Kayıt katmanı: depo.py
"""
import base64
import hashlib
from functools import lru_cache
from pathlib import Path


import json
from threading import Lock

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse, Response
from fastapi.staticfiles import StaticFiles

from . import depo, hesaplar, planlama
from .planlama.aciliyet import aciliyet_hesapla
from .planlama.sokak import AG_DOSYASI
from .models import CihazAnahtarKaydi, IhtiyacKaydi, NoktaGuvenligi, PlanIstegi, SahaKaydi, Senaryo, TeslimatKaydi, YolKapanmasi, YolYogunlugu

app = FastAPI(title="YardımRota", version="0.2.0")
app.include_router(hesaplar.router)


@app.middleware("http")
async def hesap_kontrolu(request: Request, devam):
    """Belirteçli saha kaydı onaylı ve uygun rolden gelmeli (#98, hesaplar.py)."""
    return hesaplar.kayit_yetkisi(request) or await devam(request)

# Herkese açık web sayfası (/herkes/): iPhone dahil her tarayıcıda en yakın hastane, karakol, toplanma alanı ve
# çıkış. Hesap tarayıcıda yapılır; sunucu yalnızca sayfayı, senaryoyu ve sokak ağını verir.
WEB_KLASORU = Path(__file__).resolve().parents[2] / "web" / "herkes"
if WEB_KLASORU.is_dir():
    app.mount("/herkes", StaticFiles(directory=WEB_KLASORU, html=True), name="herkes")

# Yazmalar sırayla işlenir: aynı cihaz_kayit_id eşzamanlı gelse de tek kez işlenir.
YAZMA_KILIDI = Lock()


class ApiHatasi(Exception):
    def __init__(self, durum: int, hata: str, mesaj: str):
        self.durum, self.hata, self.mesaj = durum, hata, mesaj


@app.exception_handler(ApiHatasi)
def api_hatasi(_: Request, h: ApiHatasi) -> JSONResponse:
    return JSONResponse({"hata": h.hata, "mesaj": h.mesaj}, status_code=h.durum)


@app.exception_handler(RequestValidationError)
def dogrulama_hatasi(_: Request, h: RequestValidationError) -> JSONResponse:
    mesaj = "; ".join(f"{'.'.join(str(y) for y in e['loc'][1:])}: {e['msg']}".lstrip(": ") for e in h.errors())
    return JSONResponse({"hata": "gecersiz_istek", "mesaj": mesaj}, status_code=422)


def _senaryo(db, senaryo_id: str) -> Senaryo:
    senaryo = depo.senaryo_oku(db, senaryo_id)
    if senaryo is None:
        raise ApiHatasi(404, "senaryo_bulunamadi", f"{senaryo_id} yok")
    return senaryo


def _plan(db, plan_id: str) -> dict:
    plan = depo.plan_oku(db, plan_id)
    if plan is None:
        raise ApiHatasi(404, "plan_bulunamadi", f"{plan_id} yok")
    return plan


def _rota(plan: dict, arac_id: str) -> dict:
    for rota in plan["araclar"]:
        if rota["arac_id"] == arac_id:
            return rota
    raise ApiHatasi(404, "arac_bulunamadi", f"{arac_id} planda yok")


def _malzeme_kontrol(senaryo: Senaryo, miktarlar: dict) -> None:
    bilinmeyen = sorted(set(miktarlar) - set(senaryo.malzemeler))
    if bilinmeyen:
        raise ApiHatasi(400, "bilinmeyen_malzeme", f"Senaryoda olmayan malzeme: {', '.join(bilinmeyen)}")


def _tek_kez(kayit: SahaKaydi, tur: str, isle) -> JSONResponse:
    """Yeni kayıt 201 `islendi`; aynı cihaz_kayit_id tekrar gelirse işlemeden 200 `zaten_islendi`."""
    kayit_id = str(kayit.cihaz_kayit_id)
    with YAZMA_KILIDI, depo.baglan() as db:
        onceki = depo.saha_kaydi_oku(db, kayit_id)
        if onceki:
            if onceki[0] != tur:
                raise ApiHatasi(400, "kayit_kimligi_cakisti", f"{kayit_id} başka türde bir kayıtta kullanılmış")
            return JSONResponse({**onceki[1], "durum": "zaten_islendi"})
        yanit = {"cihaz_kayit_id": kayit_id, "durum": "islendi", **isle(db)}
        depo.saha_kaydi_yaz(db, kayit_id, tur, kayit.model_dump_json(), yanit)
        return JSONResponse(yanit, status_code=201)


@app.get("/saglik")
def saglik() -> dict:
    return {"durum": "ayakta"}


@lru_cache(maxsize=1)
def _sokak_agi_dosyasi() -> tuple[bytes, str]:
    veri = AG_DOSYASI.read_bytes()
    return veri, '"' + hashlib.sha256(veri).hexdigest()[:16] + '"'


@app.get("/sokak-agi")
def sokak_agi(istek: Request) -> Response:
    """Telefonun internetsiz rota hesabı için sokak ağı (gzip'li JSON, yaklaşık 600 KB).

    `ETag` ağın sürümüdür: telefon `If-None-Match` ile sorar, değişmediyse 304 döner ve yeniden indirmez.
    """
    veri, etiket = _sokak_agi_dosyasi()
    basliklar = {"ETag": etiket, "Cache-Control": "no-cache"}
    if istek.headers.get("if-none-match") == etiket:
        return Response(status_code=304, headers=basliklar)
    return Response(veri, media_type="application/json", headers={**basliklar, "Content-Encoding": "gzip"})


# ECDSA P-256 açık anahtarının X.509 (SubjectPublicKeyInfo) başlangıcı; anahtar hep 91 bayttır.
P256_ON_EK = bytes.fromhex("3059301306072a8648ce3d020106082a8648ce3d03010703420004")


def cihaz_kimligi(acik_anahtar: bytes) -> str:
    """Telefondaki `cihazKimligi` ile aynı: SHA-256 özetinin ilk 6 baytı, base64url (8 harf)."""
    return base64.urlsafe_b64encode(hashlib.sha256(acik_anahtar).digest()[:6]).decode()


@app.post("/cihaz-anahtarlari", status_code=201)
def cihaz_anahtari_kaydet(kayit: CihazAnahtarKaydi) -> JSONResponse:
    """Telefon telsiz imza anahtarını internet varken kaydeder. Aynı anahtar yeniden gelirse 200.

    Şimdilik kaydolan her cihaz güvenilir sayılır; hesap onayı gelince (#98) yalnızca onaylılar listelenecek.
    """
    try:
        anahtar = base64.b64decode(kayit.acik_anahtar, validate=True)
    except ValueError:
        anahtar = b""
    if len(anahtar) != 91 or not anahtar.startswith(P256_ON_EK):
        raise ApiHatasi(400, "gecersiz_anahtar", "acik_anahtar X.509 biçiminde ECDSA P-256 açık anahtar olmalı (base64)")
    cihaz = cihaz_kimligi(anahtar)
    with YAZMA_KILIDI, depo.baglan() as db:
        yeni = depo.cihaz_anahtari_yaz(db, cihaz, kayit.rol, base64.b64encode(anahtar).decode())
    return JSONResponse({"cihaz": cihaz, "rol": kayit.rol}, status_code=201 if yeni else 200)


@app.get("/cihaz-anahtarlari")
def cihaz_anahtarlari() -> dict:
    """Telsiz mesajı doğrulamak için güvenilen telefon anahtarları; şoför telefonu internet varken indirir."""
    with depo.baglan() as db:
        return {"anahtarlar": depo.cihaz_anahtarlari(db)}


@app.post("/senaryolar")
def senaryo_yukle(senaryo: Senaryo) -> dict:
    """Aynı kimlikle yeniden yükleme senaryoyu ilk hâline döndürür."""
    if senaryo.yol_agi == "sokak":
        try:  # her yer sokak ağında mı, kapalı sokaklar bulunuyor mu: plan anında değil şimdi söylensin
            planlama.harita_olustur(senaryo)
        except ValueError as h:
            raise ApiHatasi(400, "sokak_agi_disinda", str(h))
    with YAZMA_KILIDI, depo.baglan() as db:
        depo.senaryo_yaz(db, senaryo)
        depo.planlari_eskit(db, senaryo.id)
        depo.ihtiyac_zamanlarini_sil(db, senaryo.id)
    return {"senaryo_id": senaryo.id}


@app.get("/senaryolar/{senaryo_id}")
def senaryo_getir(senaryo_id: str) -> Senaryo:
    with depo.baglan() as db:
        return _senaryo(db, senaryo_id)


@app.get("/senaryolar/{senaryo_id}/aktif-plan")
def aktif_plan_getir(senaryo_id: str) -> dict:
    """Şoförün kullanacağı plan: senaryonun son optimize planı."""
    with depo.baglan() as db:
        _senaryo(db, senaryo_id)
        plan = depo.aktif_plan(db, senaryo_id)
    if plan is None:
        raise ApiHatasi(404, "plan_yok", f"{senaryo_id} için optimize plan üretilmemiş")
    return {"plan_id": plan["plan_id"], "surum": plan["surum"],
            "arac_idleri": [r["arac_id"] for r in plan["araclar"]]}


@app.post("/planlar")
def plan_uret(istek: PlanIstegi) -> dict:
    with YAZMA_KILIDI, depo.baglan() as db:
        senaryo = _senaryo(db, istek.senaryo_id)
        cikti = planlama.plan_uret(senaryo, istek.yontem)
        return depo.plan_ekle(db, {"senaryo_id": senaryo.id, "yontem": istek.yontem, "surum": 1, **cikti})


@app.get("/planlar/{plan_id}")
def plan_getir(plan_id: str) -> dict:
    with depo.baglan() as db:
        return _plan(db, plan_id)


@app.get("/planlar/{plan_id}/araclar/{arac_id}/rota")
def rota_getir(plan_id: str, arac_id: str) -> dict:
    with depo.baglan() as db:
        plan = _plan(db, plan_id)
        return {"plan_id": plan_id, **_rota(plan, arac_id), "surum": plan["surum"]}


@app.post("/ihtiyaclar", status_code=201)
def ihtiyac_bildir(kayit: IhtiyacKaydi) -> JSONResponse:
    """Noktanın ihtiyacını günceller. Öncelik değiştiyse aktif planda bu noktaya yük taşıyan araçların
    kalan durakları yeniden sıralanır; kişi ve talep değişikliği sonraki plana yansır.

    Noktanın daha yeni bir bildirimi varsa kayıt saklanır ama ihtiyacı değiştirmez.
    """
    def isle(db) -> dict:
        senaryo = _senaryo(db, kayit.senaryo_id)
        nokta = next((n for n in senaryo.ihtiyac_noktalari if n.id == kayit.nokta_id), None)
        if nokta is None:
            raise ApiHatasi(404, "nokta_bulunamadi", f"{kayit.nokta_id} senaryoda yok")
        _malzeme_kontrol(senaryo, kayit.talep)
        oncelik, gerekce = kayit.oncelik, None
        if kayit.aciliyet is not None:
            oncelik, gerekce = aciliyet_hesapla(kayit.kisi, kayit.aciliyet)
        ek = {} if gerekce is None else {"oncelik": oncelik, "gerekce": gerekce}
        if not depo.ihtiyac_guncel_mi(db, senaryo.id, nokta.id, kayit.zaman.timestamp()):
            return {"etkilenen_araclar": [], **ek}
        # Öncelik aciliyet cevaplarından hesaplanmış olabilir (#110); değiştiyse rota yeniden sıralanır (#93).
        oncelik_degisti = nokta.oncelik != oncelik
        nokta.kisi, nokta.oncelik, nokta.talep = kayit.kisi, oncelik, kayit.talep
        nokta.aciliyet = kayit.aciliyet
        nokta.son_bildirim = kayit.zaman
        depo.senaryo_yaz(db, senaryo)
        plan = depo.aktif_plan(db, senaryo.id)
        if plan is None or not oncelik_degisti:
            return {"etkilenen_araclar": [], **ek}
        degisen = planlama.yeniden_sirala(senaryo, plan, nokta.id, depo.teslim_edilenler(db, plan["plan_id"]))
        if degisen:
            plan["surum"] += 1
            depo.plan_guncelle(db, plan)
        return {"etkilenen_araclar": degisen, **ek}
    return _tek_kez(kayit, "ihtiyac", isle)


@app.post("/yol-kapanmalari", status_code=201)
def yol_kapanmasi_bildir(kayit: YolKapanmasi) -> JSONResponse:
    """Yolu kapatır; aktif planda bu yolu kullanan araçların kalan rotasını yeniler.

    Sokak ağlı senaryoda kapanan yer `konum` ile, kuş uçuşu senaryoda iki nokta (`a`, `b`) ile bildirilir.
    """
    def isle(db) -> dict:
        senaryo = _senaryo(db, kayit.senaryo_id)
        if senaryo.yol_agi == "sokak":
            return _sokak_kapat(db, senaryo)
        if kayit.konum is not None:
            raise ApiHatasi(400, "nokta_cifti_gerekli", f"{senaryo.id} kuş uçuşu senaryo, yol a ve b ile bildirilir")
        kimlikler = {k.id for k in [*senaryo.depolar, *senaryo.ihtiyac_noktalari]}
        for k in (kayit.a, kayit.b):
            if k not in kimlikler:
                raise ApiHatasi(404, "nokta_bulunamadi", f"{k} senaryoda yok")
        if kayit.a == kayit.b:
            raise ApiHatasi(400, "gecersiz_yol", "Yolun iki ucu aynı olamaz")
        if not any({x, y} == {kayit.a, kayit.b} for x, y in senaryo.kapali_yollar):
            senaryo.kapali_yollar.append((kayit.a, kayit.b))
            depo.senaryo_yaz(db, senaryo)
        plan = depo.aktif_plan(db, senaryo.id)
        if plan is None:
            return {"etkilenen_araclar": []}
        degisen = planlama.yeniden_planla(senaryo, plan, kayit.a, kayit.b,
                                       depo.teslim_edilenler(db, plan["plan_id"]))
        if degisen:
            plan["surum"] += 1
            depo.plan_guncelle(db, plan)
        return {"etkilenen_araclar": degisen}

    def _sokak_kapat(db, senaryo: Senaryo) -> dict:
        if kayit.konum is None:
            raise ApiHatasi(400, "konum_gerekli", f"{senaryo.id} sokak ağlı senaryo, kapanan yer konumla bildirilir")
        try:
            parca = planlama.sokak_parcasi(kayit.konum)
        except ValueError as h:
            raise ApiHatasi(400, "sokak_bulunamadi", str(h))
        yanit = {"kapanan_sokak": [list(k) for k in parca]}
        if any(set(planlama.sokak_parcasi(k)) == set(parca) for k in senaryo.kapali_sokaklar):
            return {"etkilenen_araclar": [], **yanit}  # aynı sokak zaten kapalı
        onceki = list(senaryo.kapali_sokaklar)
        senaryo.kapali_sokaklar.append(kayit.konum)
        depo.senaryo_yaz(db, senaryo)
        plan = depo.aktif_plan(db, senaryo.id)
        if plan is None:
            return {"etkilenen_araclar": [], **yanit}
        degisen = planlama.yeniden_planla_sokak(senaryo, plan, onceki, [kayit.konum],
                                                depo.teslim_edilenler(db, plan["plan_id"]))
        if degisen:
            plan["surum"] += 1
            depo.plan_guncelle(db, plan)
        return {"etkilenen_araclar": degisen, **yanit}

    return _tek_kez(kayit, "yol_kapanmasi", isle)


@app.post("/yol-yogunluklari", status_code=201)
def yol_yogunlugu_bildir(kayit: YolYogunlugu) -> JSONResponse:
    """Sokak yoğun ya da yoğunluk bitti (#121). Yoğun sokak kapanmaz, YOGUNLUK_CARPANI kat uzun sayılır;
    rotası etkilenen araçlar yeniden sıralanır."""
    def isle(db) -> dict:
        senaryo = _senaryo(db, kayit.senaryo_id)
        if senaryo.yol_agi != "sokak":
            raise ApiHatasi(400, "sokak_agi_gerekli", f"{senaryo.id} sokak ağlı senaryo değil")
        try:
            parca = set(planlama.sokak_parcasi(kayit.konum))
        except ValueError as h:
            raise ApiHatasi(400, "sokak_bulunamadi", str(h))
        yanit = {"yogun_sokak": [list(k) for k in planlama.sokak_parcasi(kayit.konum)]}
        # Çevrimdışı telefondan geç ulaşan eski bildirim, parçanın daha yeni durumunu ezmez (#122 inceleme).
        if not depo.yogunluk_guncel_mi(db, senaryo.id, parca, kayit.zaman.timestamp()):
            return {"etkilenen_araclar": [], **yanit}
        ayni = [k for k in senaryo.yogun_sokaklar if set(planlama.sokak_parcasi(k)) == parca]
        if bool(ayni) == kayit.yogun:
            return {"etkilenen_araclar": [], **yanit}  # durum zaten böyle
        onceki = list(senaryo.yogun_sokaklar)
        if kayit.yogun:
            senaryo.yogun_sokaklar.append(kayit.konum)
        else:
            senaryo.yogun_sokaklar = [k for k in senaryo.yogun_sokaklar if k not in ayni]
        depo.senaryo_yaz(db, senaryo)
        plan = depo.aktif_plan(db, senaryo.id)
        if plan is None:
            return {"etkilenen_araclar": [], **yanit}
        degisen = planlama.yeniden_planla_yogunluk(senaryo, plan, onceki, depo.teslim_edilenler(db, plan["plan_id"]))
        if degisen:
            plan["surum"] += 1
            depo.plan_guncelle(db, plan)
        return {"etkilenen_araclar": degisen, **yanit}
    return _tek_kez(kayit, "yol_yogunlugu", isle)


@app.post("/nokta-guvenligi", status_code=201)
def nokta_guvenligi_bildir(kayit: NoktaGuvenligi) -> JSONResponse:
    """Noktayı güvensiz ya da yeniden güvenli işaretler (#109). Güvensiz noktaya araç gönderilmez: aktif planda
    oraya yük taşıyan aracın durağı çıkar, yeniden güvenli olunca geri eklenir.

    Noktanın daha yeni bir güvenlik bildirimi varsa kayıt saklanır ama durumu değiştirmez.
    """
    def isle(db) -> dict:
        senaryo = _senaryo(db, kayit.senaryo_id)
        if kayit.nokta_id not in {n.id for n in senaryo.ihtiyac_noktalari}:
            raise ApiHatasi(404, "nokta_bulunamadi", f"{kayit.nokta_id} senaryoda yok")
        if not depo.guvenlik_guncel_mi(db, senaryo.id, kayit.nokta_id, kayit.zaman.timestamp()):
            return {"etkilenen_araclar": []}
        if (kayit.nokta_id in senaryo.guvensiz_noktalar) != kayit.guvenli:
            return {"etkilenen_araclar": []}  # durum zaten bu
        if kayit.guvenli:
            senaryo.guvensiz_noktalar.remove(kayit.nokta_id)
        else:
            senaryo.guvensiz_noktalar.append(kayit.nokta_id)
        depo.senaryo_yaz(db, senaryo)
        plan = depo.aktif_plan(db, senaryo.id)
        if plan is None:
            return {"etkilenen_araclar": []}
        bekleyen_once = json.dumps(plan.get("guvensiz_duraklar", {}), sort_keys=True)
        degisen = planlama.nokta_guvenligi(senaryo, plan, kayit.nokta_id, kayit.guvenli,
                                           depo.teslim_edilenler(db, plan["plan_id"]))
        if degisen:
            plan["surum"] += 1
        if degisen or json.dumps(plan.get("guvensiz_duraklar", {}), sort_keys=True) != bekleyen_once:
            depo.plan_guncelle(db, plan)  # rota değişmese de bekleyen yük listesi değişmiş olabilir
        return {"etkilenen_araclar": degisen}
    return _tek_kez(kayit, "nokta_guvenligi", isle)


@app.post("/teslimatlar", status_code=201)
def teslimat_bildir(kayit: TeslimatKaydi) -> JSONResponse:
    def isle(db) -> dict:
        plan = _plan(db, kayit.plan_id)
        _rota(plan, kayit.arac_id)
        # Güncel rotaya bakılmaz: şoför çevrimdışıyken durak yol kapanmasıyla rotadan çıkmış olabilir.
        if not depo.durak_planda_mi(db, kayit.plan_id, kayit.arac_id, kayit.nokta_id):
            raise ApiHatasi(404, "nokta_bulunamadi", f"{kayit.nokta_id} bu aracın rotasında yok")
        _malzeme_kontrol(_senaryo(db, plan["senaryo_id"]), kayit.teslim_edilen)
        depo.teslimat_yaz(db, str(kayit.cihaz_kayit_id), kayit.plan_id, kayit.arac_id, kayit.nokta_id)
        return {}
    return _tek_kez(kayit, "teslimat", isle)
