"""Sokak ağlı senaryoda API: konumla yol kapanması, yol_cizgisi, hata kodları (karar K9).

Gerçek harita yerine küçük ızgara ağı kullanılır (test_planlama_sokak.izgara)."""
from uuid import uuid4

import pytest
from test_planlama_sokak import izgara, orta, senaryo
from test_senaryo import ornek_veri

from app.planlama import rota, sokak

ZAMAN = "2027-02-01T10:15:00+03:00"


@pytest.fixture
def ag(monkeypatch):
    ag = izgara()
    monkeypatch.setattr(sokak, "ag_yukle", lambda: ag)
    monkeypatch.setattr(rota, "COZUCU_SURESI_SN", 0.5)
    return ag


def sokak_senaryosu(ag, **degisen):
    s = senaryo(ag, 0, N01=3, N02=15).model_dump(mode="json")
    return {**s, "id": "k", "yol_agi": "sokak", **degisen}


def kapat(istemci, **govde):
    return istemci.post("/yol-kapanmalari", json={"cihaz_kayit_id": str(uuid4()), "senaryo_id": "k",
                                                  "zaman": ZAMAN, **govde})


def kenarlar(cizgi):
    return {frozenset(k) for k in zip(map(tuple, cizgi), map(tuple, cizgi[1:]))}


@pytest.fixture
def plan(istemci, ag):
    assert istemci.post("/senaryolar", json=sokak_senaryosu(ag)).status_code == 200
    y = istemci.post("/planlar", json={"senaryo_id": "k", "yontem": "optimize"})
    assert y.status_code == 200
    return y.json()


def test_sokak_planinda_her_durakta_yol_cizgisi(istemci, plan):
    duraklar = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()["duraklar"]
    assert duraklar
    for d in duraklar:
        assert d["yol_cizgisi"][-1] == d["konum"] and d["gecilecek_noktalar"] == []


def test_konumla_kapanan_sokak_rotadan_cikar_ve_surum_artar(istemci, ag, plan):
    kapanan = {frozenset((ag.konum[1], ag.konum[2]))}
    rota_once = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert any(kapanan & kenarlar(d["yol_cizgisi"]) for d in rota_once["duraklar"])

    y = kapat(istemci, konum=orta(ag, 1, 2))
    assert y.status_code == 201
    assert y.json()["etkilenen_araclar"] == ["A1"]
    assert kenarlar(y.json()["kapanan_sokak"]) == kapanan

    rota_sonra = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert rota_sonra["surum"] == 2
    assert not any(kapanan & kenarlar(d["yol_cizgisi"]) for d in rota_sonra["duraklar"])
    assert istemci.get("/senaryolar/k").json()["kapali_sokaklar"] == [orta(ag, 1, 2)]


def test_ayni_sokak_yeniden_bildirilince_rota_degismez(istemci, ag, plan):
    assert kapat(istemci, konum=orta(ag, 1, 2)).status_code == 201
    # aynı sokağın başka bir yeri
    biraz_oteye = [(3 * x + y) / 4 for x, y in zip(ag.konum[1], ag.konum[2])]
    y = kapat(istemci, konum=biraz_oteye)
    assert y.status_code == 201 and y.json()["etkilenen_araclar"] == []
    assert istemci.get("/senaryolar/k/aktif-plan").json()["surum"] == 2
    assert len(istemci.get("/senaryolar/k").json()["kapali_sokaklar"]) == 1


def test_sokak_senaryosunda_nokta_cifti_ve_uzak_konum_reddedilir(istemci, ag, plan):
    y = kapat(istemci, a="N01", b="N02")
    assert y.status_code == 400 and y.json()["hata"] == "konum_gerekli"
    y = kapat(istemci, konum=[38.70, 39.22])
    assert y.status_code == 400 and y.json()["hata"] == "sokak_bulunamadi"


def test_kus_ucusu_senaryoda_konum_reddedilir(istemci, monkeypatch):
    monkeypatch.setattr(rota, "COZUCU_SURESI_SN", 0.5)
    assert istemci.post("/senaryolar", json=ornek_veri()).status_code == 200
    y = istemci.post("/yol-kapanmalari", json={"cihaz_kayit_id": str(uuid4()), "senaryo_id": "ornek",
                                               "konum": [38.67, 39.22], "zaman": ZAMAN})
    assert y.status_code == 400 and y.json()["hata"] == "nokta_cifti_gerekli"


def test_konum_ve_nokta_cifti_birlikte_ya_da_hicbiri_gecersiz(istemci, ag, plan):
    assert kapat(istemci, konum=orta(ag, 1, 2), a="N01", b="N02").status_code == 422
    assert kapat(istemci).status_code == 422


def test_sokak_agi_disindaki_senaryo_yuklenmez(istemci, ag):
    s = sokak_senaryosu(ag)
    s["ihtiyac_noktalari"][0]["konum"] = [39.0, 39.22]
    y = istemci.post("/senaryolar", json=s)
    assert y.status_code == 400 and y.json()["hata"] == "sokak_agi_disinda"


def test_senaryo_bicimi_kapali_alanlari_karistirmaz(istemci, ag):
    y = istemci.post("/senaryolar", json=sokak_senaryosu(ag, kapali_yollar=[["N01", "N02"]]))
    assert y.status_code == 422
    y = istemci.post("/senaryolar", json={**ornek_veri(), "kapali_sokaklar": [[38.67, 39.22]]})
    assert y.status_code == 422
