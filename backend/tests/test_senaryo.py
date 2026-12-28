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


def test_onemli_yerler_ve_cikislar_sokak_aginda_ve_temsili():
    """#97: S1–S4'teki hastane, karakol ve çıkışlar temsili adlı ve sokak ağının içinde."""
    from app.planlama.sokak import ag_yukle
    ag = ag_yukle()
    for dosya in ["s1-temel.json", "s2-stok-kitligi.json", "s3-yol-kapanmasi.json", "s4-barinma.json"]:
        s = Senaryo(**json.loads((ORNEK.parent / dosya).read_text(encoding="utf-8")))
        assert {y.tur for y in s.onemli_yerler} == {"hastane", "karakol"}, dosya
        assert len(s.sehir_cikislari) >= 2, dosya
        for y in [*s.onemli_yerler, *s.sehir_cikislari]:
            assert "(temsili)" in y.ad, y.id
            assert ag.en_yakin_dugum(y.konum)[1] < 0.1, y.id


def test_onemli_yer_kimligi_cakisirsa_reddedilir():
    veri = ornek_veri()
    veri["onemli_yerler"] = [{"id": "N01", "ad": "Hastane (temsili)", "tur": "hastane", "konum": [38.68, 39.22]}]
    with pytest.raises(ValueError):
        Senaryo(**veri)
    veri["onemli_yerler"] = [{"id": "H1", "ad": "Okul", "tur": "okul", "konum": [38.68, 39.22]}]
    with pytest.raises(ValueError):
        Senaryo(**veri)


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
