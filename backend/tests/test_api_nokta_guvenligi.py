"""Güvensiz nokta bildirimi (#109): durak rotadan çıkar, yeniden güvenli olunca geri gelir."""
from uuid import uuid4

from test_api import ZAMAN, plan_uret, yuklu  # noqa: F401  (yuklu: fixture)


def guvenlik(nokta_id="N02", guvenli=False, zaman=ZAMAN, **degisen):
    return {"cihaz_kayit_id": str(uuid4()), "senaryo_id": "ornek", "nokta_id": nokta_id, "guvenli": guvenli,
            "zaman": zaman, **degisen}


def sira(istemci, plan):
    return [d["nokta_id"] for d in istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()["duraklar"]]


def test_guvensiz_nokta_rotadan_cikar_guvenli_olunca_geri_gelir(istemci):
    plan = plan_uret(istemci)
    assert sira(istemci, plan) == ["N01", "N02", "N03"]
    y = istemci.post("/nokta-guvenligi", json=guvenlik())
    assert (y.status_code, y.json()["etkilenen_araclar"]) == (201, ["A1"])
    assert sira(istemci, plan) == ["N01", "N03"]
    p = istemci.get(f"/planlar/{plan['plan_id']}").json()
    assert p["surum"] == 2
    assert p["guvensiz_duraklar"]["N02"]["arac_id"] == "A1"
    assert "N02" in istemci.get("/senaryolar/ornek").json()["guvensiz_noktalar"]
    oran = lambda x: x["metrikler"]["karsilanan_talep_yuzde"]
    assert oran(p) < oran(plan)
    assert "N02" in [k["nokta_id"] for k in p["karsilanmayan"]]

    y = istemci.post("/nokta-guvenligi", json=guvenlik(guvenli=True, zaman="2027-02-01T12:30:00+03:00"))
    assert y.json()["etkilenen_araclar"] == ["A1"]
    assert sorted(sira(istemci, plan)) == ["N01", "N02", "N03"]
    p = istemci.get(f"/planlar/{plan['plan_id']}").json()
    assert (p["surum"], p["guvensiz_duraklar"], oran(p)) == (3, {}, oran(plan))
    assert istemci.get("/senaryolar/ornek").json()["guvensiz_noktalar"] == []


def test_ayni_durum_ikinci_kez_rotayi_degistirmez(istemci):
    plan = plan_uret(istemci)
    istemci.post("/nokta-guvenligi", json=guvenlik())
    assert istemci.post("/nokta-guvenligi", json=guvenlik()).json()["etkilenen_araclar"] == []
    assert istemci.get(f"/planlar/{plan['plan_id']}").json()["surum"] == 2


def test_gec_ulasan_eski_bildirim_yeniyi_ezmez(istemci):
    plan = plan_uret(istemci)
    istemci.post("/nokta-guvenligi", json=guvenlik(zaman="2027-02-01T12:00:00+03:00"))
    eski = istemci.post("/nokta-guvenligi", json=guvenlik(guvenli=True, zaman="2027-02-01T11:00:00+03:00"))
    assert (eski.status_code, eski.json()["etkilenen_araclar"]) == (201, [])
    assert sira(istemci, plan) == ["N01", "N03"]


def test_teslim_edilmis_durak_yerinde_kalir_ve_yeni_plan_guvensize_gitmez(istemci):
    plan = plan_uret(istemci)
    istemci.post("/teslimatlar", json={"cihaz_kayit_id": str(uuid4()), "plan_id": plan["plan_id"], "arac_id": "A1",
                                        "nokta_id": "N01", "teslim_edilen": {"su_l": 1}, "zaman": ZAMAN})
    assert istemci.post("/nokta-guvenligi", json=guvenlik(nokta_id="N01")).json()["etkilenen_araclar"] == []
    istemci.post("/nokta-guvenligi", json=guvenlik(nokta_id="N03"))
    assert sira(istemci, plan) == ["N01", "N02"]
    yeni = plan_uret(istemci)
    assert "N03" not in [d["nokta_id"] for r in yeni["araclar"] for d in r["duraklar"]]


def test_bilinmeyen_nokta_reddedilir(istemci):
    plan_uret(istemci)
    y = istemci.post("/nokta-guvenligi", json=guvenlik(nokta_id="N99"))
    assert (y.status_code, y.json()["hata"]) == (404, "nokta_bulunamadi")
