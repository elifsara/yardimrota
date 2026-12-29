import json
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.models import Senaryo

ORNEK = Path(__file__).resolve().parents[2] / "data" / "senaryolar" / "ornek-mini.json"


def ornek_veri() -> dict:
    return json.loads(ORNEK.read_text(encoding="utf-8"))


def test_ornek_senaryo_gecerli():
    s = Senaryo(**ornek_veri())
    assert len(s.ihtiyac_noktalari) == 3


def test_bilinmeyen_depo_reddedilir():
    veri = ornek_veri()
    veri["araclar"][0]["depo"] = "D9"
    with pytest.raises(ValueError):
        Senaryo(**veri)


def test_senaryo_yukle_ve_getir():
    istemci = TestClient(app)
    assert istemci.get("/saglik").status_code == 200
    assert istemci.post("/senaryolar", json=ornek_veri()).json() == {"senaryo_id": "ornek"}
    assert istemci.get("/senaryolar/ornek").json()["id"] == "ornek"


def test_s4_cadir_talebi_ve_plani():
    """S4 (#111): S1 artı çadır; stok yetmese de kritik noktalar karşılanır."""
    from app import planlama
    from app.planlama import rota as rota_modulu

    veri = json.loads((ORNEK.parent / "s4-barinma.json").read_text(encoding="utf-8"))
    s = Senaryo(**veri)
    assert all(n.talep["cadir"] == n.kisi // 5 for n in s.ihtiyac_noktalari)
    toplam_talep = sum(n.talep["cadir"] for n in s.ihtiyac_noktalari)
    assert sum(d.stok["cadir"] for d in s.depolar) == toplam_talep // 2
    eski = rota_modulu.COZUCU_SURESI_SN
    rota_modulu.COZUCU_SURESI_SN = 2.0
    try:
        plan = planlama.plan_uret(s, "optimize")
    finally:
        rota_modulu.COZUCU_SURESI_SN = eski
    assert plan["metrikler"]["kritik_karsilanan_yuzde"] == 100.0
    assert any("cadir" in k["eksik"] for k in plan["karsilanmayan"])


def test_arac_plakasi_senaryoyla_gelir_ve_istege_bagli():
    # #134: şoför hesabındaki plakayla eşleşirse telefon araç seçtirmez
    istemci = TestClient(app)
    istemci.post("/senaryolar", json=ornek_veri())
    assert istemci.get("/senaryolar/ornek").json()["araclar"][0]["plaka"] == "00 TMS 01"
    veri = ornek_veri()
    del veri["araclar"][0]["plaka"]
    assert Senaryo(**veri).araclar[0].plaka is None
    for dosya in sorted(ORNEK.parent.glob("s*.json")):
        plakalar = [a["plaka"] for a in json.loads(dosya.read_text(encoding="utf-8"))["araclar"]]
        assert len(set(plakalar)) == len(plakalar), dosya.name
