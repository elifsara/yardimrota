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
    assert list(p["guvensiz_duraklar"]["N02"]) == ["A1"]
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


def test_birden_cok_aracin_gittigi_noktada_yuk_kaybolmaz():
    """Kübra'nın #113 incelemesi: S2'de N05'e üç araç gidiyor; yeniden güvenli olunca yalnızca biri dönüyordu."""
    import json
    from pathlib import Path

    from app import planlama
    from app.models import Senaryo
    from app.planlama import rota as rota_modulu

    dosya = Path(__file__).resolve().parents[2] / "data" / "senaryolar" / "s2-stok-kitligi.json"
    s = Senaryo(**json.loads(dosya.read_text(encoding="utf-8")))
    eski = rota_modulu.COZUCU_SURESI_SN
    rota_modulu.COZUCU_SURESI_SN = 2.0
    try:
        plan = planlama.plan_uret(s, "optimize")
    finally:
        rota_modulu.COZUCU_SURESI_SN = eski
    gidenler = {}
    for r in plan["araclar"]:
        for d in r["duraklar"]:
            gidenler.setdefault(d["nokta_id"], []).append(r["arac_id"])
    nokta, araclar = max(gidenler.items(), key=lambda x: len(x[1]))
    assert len(araclar) >= 2, gidenler
    oran = plan["metrikler"]["karsilanan_talep_yuzde"]

    assert sorted(planlama.nokta_guvenligi(s, plan, nokta, False, set())) == sorted(araclar)
    assert sorted(plan["guvensiz_duraklar"][nokta]) == sorted(araclar)
    assert sorted(planlama.nokta_guvenligi(s, plan, nokta, True, set())) == sorted(araclar)
    assert plan["guvensiz_duraklar"] == {}
    assert plan["metrikler"]["karsilanan_talep_yuzde"] == oran
    assert sorted(r["arac_id"] for r in plan["araclar"] for d in r["duraklar"] if d["nokta_id"] == nokta) \
        == sorted(araclar)


def test_rotadan_cikinca_teslim_edilen_durak_geri_gelmez(istemci):
    """Kübra'nın #113 incelemesi: çevrimdışı şoförün teslimi durak çıktıktan sonra ulaşıyor."""
    plan = plan_uret(istemci)
    istemci.post("/nokta-guvenligi", json=guvenlik())
    assert sira(istemci, plan) == ["N01", "N03"]
    y = istemci.post("/teslimatlar", json={"cihaz_kayit_id": str(uuid4()), "plan_id": plan["plan_id"],
                                            "arac_id": "A1", "nokta_id": "N02", "teslim_edilen": {"su_l": 1},
                                            "zaman": ZAMAN})
    assert y.status_code == 201
    y = istemci.post("/nokta-guvenligi", json=guvenlik(guvenli=True, zaman="2027-02-01T12:30:00+03:00"))
    assert y.json()["etkilenen_araclar"] == []
    assert sira(istemci, plan) == ["N01", "N03"]
    assert istemci.get(f"/planlar/{plan['plan_id']}").json()["guvensiz_duraklar"] == {}
