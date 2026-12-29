"""Hesaplar ve giriş (#98)."""
from uuid import uuid4

import pytest
from test_senaryo import ornek_veri

SOFOR = {"kullanici_adi": "sofor.ali", "parola": "gizli-parola-1", "rol": "sofor", "ad": "Ali (temsili)",
         "kurulus": "Kurum A (temsili)", "plaka": "00 TMS 01", "arac_turu": "kamyon", "kapasite_kg": 3000}
SAHA = {"kullanici_adi": "saha.ayse", "parola": "gizli-parola-2", "rol": "saha", "ad": "Ayşe (temsili)",
        "kurulus": "Kurum B (temsili)", "gorev_bolgesi": "Bölge 1"}


def giris(istemci, kullanici, parola):
    y = istemci.post("/oturumlar", json={"kullanici_adi": kullanici, "parola": parola})
    assert y.status_code == 201, y.json()
    return {"Authorization": f"Bearer {y.json()['belirtec']}"}


def ihtiyac(**degisen):
    return {"cihaz_kayit_id": str(uuid4()), "senaryo_id": "ornek", "nokta_id": "N03", "kisi": 10,
            "oncelik": "kritik", "talep": {"su_l": 30}, "zaman": "2027-02-01T10:15:00+03:00", **degisen}


@pytest.fixture
def koordinator(istemci):
    return giris(istemci, "koordinator", "temsili")


def test_hesap_acilir_onaysiz_baslar_koordinator_onaylar(istemci, koordinator):
    y = istemci.post("/hesaplar", json=SAHA)
    assert y.status_code == 201
    h = y.json()
    assert (h["rol"], h["onayli"], h["gorev_bolgesi"]) == ("saha", False, "Bölge 1")
    assert "parola" not in h
    assert [b["kullanici_adi"] for b in istemci.get("/hesaplar", headers=koordinator).json()] == ["saha.ayse"]
    assert istemci.post(f"/hesaplar/{h['hesap_id']}/onay", headers=koordinator).json()["onayli"] is True
    assert istemci.get("/hesaplar", headers=koordinator).json() == []
    oturum = giris(istemci, "saha.ayse", SAHA["parola"])
    assert istemci.get("/hesaplar/ben", headers=oturum).json()["onayli"] is True


def test_onaysiz_hesabin_kaydi_plana_girmez_onaylaninca_girer(istemci, koordinator):
    istemci.post("/senaryolar", json=ornek_veri())
    hesap = istemci.post("/hesaplar", json=SAHA).json()
    oturum = giris(istemci, "saha.ayse", SAHA["parola"])
    y = istemci.post("/ihtiyaclar", json=ihtiyac(kisi=77), headers=oturum)
    assert (y.status_code, y.json()["hata"]) == (403, "hesap_onaysiz")
    assert istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]["kisi"] != 77
    istemci.post(f"/hesaplar/{hesap['hesap_id']}/onay", headers=koordinator)
    assert istemci.post("/ihtiyaclar", json=ihtiyac(kisi=77), headers=oturum).status_code == 201
    assert istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]["kisi"] == 77


def test_rol_uygun_degilse_reddedilir(istemci, koordinator):
    istemci.post("/senaryolar", json=ornek_veri())
    hesap = istemci.post("/hesaplar", json=SOFOR).json()
    istemci.post(f"/hesaplar/{hesap['hesap_id']}/onay", headers=koordinator)
    oturum = giris(istemci, "sofor.ali", SOFOR["parola"])
    y = istemci.post("/ihtiyaclar", json=ihtiyac(), headers=oturum)
    assert (y.status_code, y.json()["hata"]) == (403, "yetki_yok")


def test_belirtecsiz_kayit_gecis_doneminde_kabul_edilir_gecersiz_belirtec_reddedilir(istemci):
    istemci.post("/senaryolar", json=ornek_veri())
    assert istemci.post("/ihtiyaclar", json=ihtiyac()).status_code == 201
    y = istemci.post("/ihtiyaclar", json=ihtiyac(), headers={"Authorization": "Bearer uydurma"})
    assert (y.status_code, y.json()["hata"]) == (401, "oturum_gecersiz")


def test_yanlis_parola_ayni_ad_ve_eksik_alan(istemci, koordinator):
    istemci.post("/hesaplar", json=SOFOR)
    assert istemci.post("/hesaplar", json=SOFOR).status_code == 409
    assert istemci.post("/oturumlar", json={"kullanici_adi": "sofor.ali", "parola": "yanlis-parola"}).status_code == 401
    assert istemci.post("/hesaplar", json={**SOFOR, "kullanici_adi": "sofor.veli", "plaka": None}).status_code == 422
    assert istemci.post("/hesaplar", json={**SAHA, "parola": "kisa"}).status_code == 422


def test_koordinator_olmayan_onaylayamaz(istemci):
    hesap = istemci.post("/hesaplar", json=SOFOR).json()
    oturum = giris(istemci, "sofor.ali", SOFOR["parola"])
    assert istemci.post(f"/hesaplar/{hesap['hesap_id']}/onay", headers=oturum).status_code == 403
    assert istemci.get("/hesaplar").status_code == 401


def test_bos_veritabanina_ayni_anda_gelen_hesap_istekleri_hata_vermez(istemci):
    """Kübra'nın #125 incelemesi: her istek koordinatörü eklemeye çalışıyordu, 6 istekten 5'i 500 veriyordu."""
    from concurrent.futures import ThreadPoolExecutor

    def ac(i):
        return istemci.post("/hesaplar", json={**SAHA, "kullanici_adi": f"saha.{i}"}).status_code

    with ThreadPoolExecutor(max_workers=6) as havuz:
        durumlar = list(havuz.map(ac, range(6)))
    assert durumlar == [201] * 6
    koordinator = giris(istemci, "koordinator", "temsili")
    assert len(istemci.get("/hesaplar", headers=koordinator).json()) == 6


def test_koordinator_parolasi_verilmezse_uyari_var(monkeypatch):
    from app import hesaplar
    monkeypatch.delenv("YARDIMROTA_KOORDINATOR_PAROLA", raising=False)
    assert "YARDIMROTA_KOORDINATOR_PAROLA" in hesaplar.parola_uyarisi()
    monkeypatch.setenv("YARDIMROTA_KOORDINATOR_PAROLA", "baska-parola")
    assert hesaplar.parola_uyarisi() is None
    assert hesaplar.koordinator_parolasi() == "baska-parola"
