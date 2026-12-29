"""SQLite kayıt katmanı. Dosya yolu YARDIMROTA_DB ortam değişkeniyle değişir."""
import json
import os
import sqlite3
from contextlib import contextmanager
from pathlib import Path

from .models import Senaryo

VARSAYILAN_YOL = Path(__file__).resolve().parents[1] / "yardimrota.db"

SEMA = """
CREATE TABLE IF NOT EXISTS senaryolar (id TEXT PRIMARY KEY, veri TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS planlar (
    no INTEGER PRIMARY KEY AUTOINCREMENT,
    senaryo_id TEXT NOT NULL,
    yontem TEXT NOT NULL,               -- basit | optimize
    guncel INTEGER NOT NULL DEFAULT 1,  -- senaryo yeniden yüklenince 0 olur
    veri TEXT NOT NULL
);
-- Planın ilk hâlindeki duraklar; yeniden planlama rotadan durak çıkarsa da burada kalır.
CREATE TABLE IF NOT EXISTS plan_duraklari (
    plan_id TEXT NOT NULL, arac_id TEXT NOT NULL, nokta_id TEXT NOT NULL,
    PRIMARY KEY (plan_id, arac_id, nokta_id)
);
-- Noktaya uygulanan en yeni ihtiyaç bildiriminin zamanı (epoch sn); geç ulaşan eski kayıt bunu ezmez.
-- "yogun:[…]" anahtarlı satırlar sokak parçasının en yeni yoğunluk bildirimidir (depo.yogunluk_guncel_mi).
CREATE TABLE IF NOT EXISTS ihtiyac_zamanlari (
    senaryo_id TEXT NOT NULL, nokta_id TEXT NOT NULL, zaman REAL NOT NULL,
    PRIMARY KEY (senaryo_id, nokta_id)
);
CREATE TABLE IF NOT EXISTS saha_kayitlari (
    cihaz_kayit_id TEXT PRIMARY KEY,
    tur TEXT NOT NULL,                  -- ihtiyac | yol_kapanmasi | teslimat
    istek TEXT NOT NULL,
    yanit TEXT NOT NULL
);
-- Telsiz mesajlarını imzalayan telefon anahtarları (#96); cihaz kimliği anahtardan türer.
CREATE TABLE IF NOT EXISTS cihaz_anahtarlari (
    cihaz TEXT PRIMARY KEY, rol TEXT NOT NULL, acik_anahtar TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS teslimatlar (
    cihaz_kayit_id TEXT PRIMARY KEY, plan_id TEXT NOT NULL, arac_id TEXT NOT NULL, nokta_id TEXT NOT NULL
);
"""


@contextmanager
def baglan():
    """Hata olursa bütün değişiklikler geri alınır."""
    db = sqlite3.connect(os.environ.get("YARDIMROTA_DB", VARSAYILAN_YOL), timeout=30)
    try:
        db.executescript(SEMA)
        with db:
            yield db
    finally:
        db.close()


def senaryo_yaz(db, senaryo: Senaryo) -> None:
    db.execute("INSERT OR REPLACE INTO senaryolar VALUES (?, ?)", (senaryo.id, senaryo.model_dump_json()))


def senaryo_oku(db, senaryo_id: str) -> Senaryo | None:
    satir = db.execute("SELECT veri FROM senaryolar WHERE id = ?", (senaryo_id,)).fetchone()
    return Senaryo.model_validate_json(satir[0]) if satir else None


def ihtiyac_guncel_mi(db, senaryo_id: str, nokta_id: str, zaman: float) -> bool:
    """Noktaya daha yeni bir bildirim uygulanmadıysa zamanı kaydeder ve True döner."""
    return db.execute("""INSERT INTO ihtiyac_zamanlari VALUES (?, ?, ?)
                         ON CONFLICT DO UPDATE SET zaman = excluded.zaman WHERE excluded.zaman >= zaman""",
                      (senaryo_id, nokta_id, zaman)).rowcount == 1


def guvenlik_guncel_mi(db, senaryo_id: str, nokta_id: str, zaman: float) -> bool:
    """`ihtiyac_guncel_mi`nin güvenlik bildirimi için olanı; aynı tabloda "guvenlik:" önekiyle tutulur."""
    return ihtiyac_guncel_mi(db, senaryo_id, f"guvenlik:{nokta_id}", zaman)


def yogunluk_guncel_mi(db, senaryo_id: str, parca, zaman: float) -> bool:
    """Sokak parçasına daha yeni bir yoğunluk bildirimi uygulanmadıysa zamanı kaydeder ve True döner.

    Aynı tabloyu kullanır; anahtar parçanın iki ucudur, böylece aynı sokak farklı konumlarla bildirilse de
    tek kayıt olur. Senaryo yeniden yüklenince ihtiyaç zamanlarıyla birlikte silinir."""
    anahtar = "yogun:" + json.dumps(sorted([list(k) for k in parca]))
    return ihtiyac_guncel_mi(db, senaryo_id, anahtar, zaman)


def ihtiyac_zamanlarini_sil(db, senaryo_id: str) -> None:
    db.execute("DELETE FROM ihtiyac_zamanlari WHERE senaryo_id = ?", (senaryo_id,))


def planlari_eskit(db, senaryo_id: str) -> None:
    db.execute("UPDATE planlar SET guncel = 0 WHERE senaryo_id = ?", (senaryo_id,))


def plan_ekle(db, plan: dict) -> dict:
    no = db.execute("INSERT INTO planlar (senaryo_id, yontem, veri) VALUES (?, ?, '{}')",
                    (plan["senaryo_id"], plan["yontem"])).lastrowid
    plan = {"plan_id": f"p-{no:03d}", **plan}
    plan_guncelle(db, plan)
    db.executemany("INSERT INTO plan_duraklari VALUES (?, ?, ?)",
                   {(plan["plan_id"], r["arac_id"], d["nokta_id"]) for r in plan["araclar"] for d in r["duraklar"]})
    return plan


def durak_planda_mi(db, plan_id: str, arac_id: str, nokta_id: str) -> bool:
    return db.execute("SELECT 1 FROM plan_duraklari WHERE plan_id = ? AND arac_id = ? AND nokta_id = ?",
                      (plan_id, arac_id, nokta_id)).fetchone() is not None


def _plan_no(plan_id: str) -> int:
    no = plan_id.removeprefix("p-")
    return int(no) if no.isascii() and no.isdigit() and len(no) < 18 else -1


def plan_guncelle(db, plan: dict) -> None:
    db.execute("UPDATE planlar SET veri = ? WHERE no = ?",
               (json.dumps(plan, ensure_ascii=False), _plan_no(plan["plan_id"])))


def plan_oku(db, plan_id: str) -> dict | None:
    satir = db.execute("SELECT veri FROM planlar WHERE no = ?", (_plan_no(plan_id),)).fetchone()
    return json.loads(satir[0]) if satir else None


def aktif_plan(db, senaryo_id: str) -> dict | None:
    """Son optimize plan. Senaryo yeniden yüklenince eski planlar sayılmaz."""
    satir = db.execute("SELECT veri FROM planlar WHERE senaryo_id = ? AND guncel = 1 AND yontem = 'optimize' ORDER BY no DESC LIMIT 1",
                       (senaryo_id,)).fetchone()
    return json.loads(satir[0]) if satir else None


def saha_kaydi_oku(db, kayit_id: str) -> tuple[str, dict] | None:
    satir = db.execute("SELECT tur, yanit FROM saha_kayitlari WHERE cihaz_kayit_id = ?", (kayit_id,)).fetchone()
    return (satir[0], json.loads(satir[1])) if satir else None


def saha_kaydi_yaz(db, kayit_id: str, tur: str, istek: str, yanit: dict) -> None:
    db.execute("INSERT INTO saha_kayitlari VALUES (?, ?, ?, ?)",
               (kayit_id, tur, istek, json.dumps(yanit, ensure_ascii=False)))


def teslimat_yaz(db, kayit_id: str, plan_id: str, arac_id: str, nokta_id: str) -> None:
    db.execute("INSERT INTO teslimatlar VALUES (?, ?, ?, ?)", (kayit_id, plan_id, arac_id, nokta_id))


def teslim_edilenler(db, plan_id: str) -> set[tuple[str, str]]:
    return set(db.execute("SELECT arac_id, nokta_id FROM teslimatlar WHERE plan_id = ?", (plan_id,)))


def cihaz_anahtari_yaz(db, cihaz: str, rol: str, acik_anahtar: str) -> bool:
    """Yeni anahtarsa True. Kayıtlı anahtarın rolü güncellenir."""
    yeni = db.execute("SELECT 1 FROM cihaz_anahtarlari WHERE cihaz = ?", (cihaz,)).fetchone() is None
    db.execute("INSERT OR REPLACE INTO cihaz_anahtarlari VALUES (?, ?, ?)", (cihaz, rol, acik_anahtar))
    return yeni


def cihaz_anahtarlari(db) -> list[dict]:
    satirlar = db.execute("SELECT cihaz, rol, acik_anahtar FROM cihaz_anahtarlari ORDER BY cihaz").fetchall()
    return [{"cihaz": c, "rol": r, "acik_anahtar": a} for c, r, a in satirlar]
