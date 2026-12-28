from concurrent.futures import ThreadPoolExecutor
from uuid import uuid4

import pytest
from test_senaryo import ornek_veri

from app.planlama import rota

ZAMAN = "2027-02-01T10:15:00+03:00"


@pytest.fixture(autouse=True)
def yuklu(istemci, monkeypatch):
    monkeypatch.setattr(rota, "COZUCU_SURESI_SN", 0.5)
    assert istemci.post("/senaryolar", json=ornek_veri()).status_code == 200


def plan_uret(istemci, yontem="optimize"):
    y = istemci.post("/planlar", json={"senaryo_id": "ornek", "yontem": yontem})
    assert y.status_code == 200
    return y.json()


def ihtiyac(**degisen):
    return {"cihaz_kayit_id": str(uuid4()), "senaryo_id": "ornek", "nokta_id": "N03", "kisi": 10,
            "oncelik": "kritik", "talep": {"su_l": 30}, "zaman": ZAMAN, **degisen}


def kapanma(a, b, **degisen):
    return {"cihaz_kayit_id": str(uuid4()), "senaryo_id": "ornek", "a": a, "b": b, "zaman": ZAMAN, **degisen}


@pytest.mark.parametrize("yontem", ["basit", "optimize"])
def test_plan_ve_rota(istemci, yontem):
    plan = plan_uret(istemci, yontem)
    assert istemci.get(f"/planlar/{plan['plan_id']}").json() == plan
    assert set(plan["metrikler"]) == {"karsilanan_talep_yuzde", "kritik_karsilanan_yuzde", "ortalama_teslim_dk",
                                      "kritik_ortalama_teslim_dk", "en_uzun_teslim_dk", "toplam_km", "cozum_suresi_sn"}
    rota = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert set(rota) == {"plan_id", "arac_id", "duraklar", "toplam_km", "surum"}
    assert rota["surum"] == 1
    assert set(rota["duraklar"][0]) == {"sira", "nokta_id", "konum", "gecilecek_noktalar", "varis_dk", "yuk"}


def test_ihtiyac_senaryoyu_gunceller(istemci):
    assert istemci.post("/ihtiyaclar", json=ihtiyac()).status_code == 201
    n3 = istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]
    assert (n3["kisi"], n3["oncelik"], n3["talep"]) == (10, "kritik", {"su_l": 30})


def test_gec_ulasan_eski_ihtiyac_yeniyi_ezmez(istemci):
    def gonder(kisi, zaman):
        y = istemci.post("/ihtiyaclar", json=ihtiyac(kisi=kisi, zaman=zaman))
        assert (y.status_code, y.json()["durum"]) == (201, "islendi")
        return istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]["kisi"]

    assert gonder(200, "2027-02-01T11:00:00+03:00") == 200
    assert gonder(50, "2027-02-01T10:00:00+03:00") == 200
    assert gonder(60, "2027-02-01T07:30:00Z") == 200  # 10:30+03:00, saat dilimi farklı
    assert gonder(210, "2027-02-01T11:30:00+03:00") == 210
    istemci.post("/senaryolar", json=ornek_veri())  # yeniden yükleme zamanları da sıfırlar
    assert gonder(50, "2027-02-01T10:00:00+03:00") == 50


def test_oncelik_degisince_duraklar_yeniden_siralanir(istemci):
    plan = plan_uret(istemci)
    sira = lambda: [d["nokta_id"] for d in istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()["duraklar"]]
    assert sira() == ["N01", "N02", "N03"]
    istemci.post("/ihtiyaclar", json=ihtiyac(nokta_id="N01", oncelik="normal", zaman="2027-02-01T10:00:00+03:00"))
    y = istemci.post("/ihtiyaclar", json=ihtiyac(nokta_id="N03", oncelik="kritik"))
    assert (y.status_code, y.json()["etkilenen_araclar"]) == (201, ["A1"])
    assert sira().index("N03") < sira().index("N01")
    rota = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert rota["surum"] >= 2
    assert [d["sira"] for d in rota["duraklar"]] == [1, 2, 3]


def test_oncelik_degismeyen_ihtiyac_rotayi_degistirmez(istemci):
    plan = plan_uret(istemci)
    y = istemci.post("/ihtiyaclar", json=ihtiyac(nokta_id="N01", oncelik="kritik", kisi=500))
    assert y.json()["etkilenen_araclar"] == []
    assert istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()["surum"] == 1


def test_teslim_edilen_durak_yeniden_siralamada_yerinde_kalir(istemci):
    plan = plan_uret(istemci)
    istemci.post("/teslimatlar", json={"cihaz_kayit_id": str(uuid4()), "plan_id": plan["plan_id"], "arac_id": "A1",
                                        "nokta_id": "N01", "teslim_edilen": {"su_l": 1}, "zaman": ZAMAN})
    istemci.post("/ihtiyaclar", json=ihtiyac(nokta_id="N03", oncelik="kritik"))
    duraklar = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()["duraklar"]
    assert duraklar[0]["nokta_id"] == "N01"
    assert [d["nokta_id"] for d in duraklar[1:]] == ["N03", "N02"]


def test_tekrar_gelen_kayit_tek_kez_islenir(istemci):
    ilk = ihtiyac()
    yanit = istemci.post("/ihtiyaclar", json=ilk)
    assert (yanit.status_code, yanit.json()) == (
        201, {"cihaz_kayit_id": ilk["cihaz_kayit_id"], "durum": "islendi", "etkilenen_araclar": []})
    istemci.post("/ihtiyaclar", json=ihtiyac(kisi=99))
    tekrar = istemci.post("/ihtiyaclar", json=ilk)
    assert (tekrar.status_code, tekrar.json()) == (
        200, {"cihaz_kayit_id": ilk["cihaz_kayit_id"], "durum": "zaten_islendi", "etkilenen_araclar": []})
    assert istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]["kisi"] == 99


def test_eszamanli_ayni_kayit_bir_kez_islenir(istemci):
    kayit = ihtiyac()
    with ThreadPoolExecutor(8) as havuz:
        yanitlar = list(havuz.map(lambda _: istemci.post("/ihtiyaclar", json=kayit), range(20)))
    assert sorted(y.status_code for y in yanitlar) == [200] * 19 + [201]


def test_hatali_kayit_kimligi_tuketmez(istemci):
    kayit = ihtiyac(nokta_id="N99")
    assert istemci.post("/ihtiyaclar", json=kayit).status_code == 404
    assert istemci.post("/ihtiyaclar", json={**kayit, "nokta_id": "N03"}).status_code == 201


def test_ayni_kimlik_baska_turde_reddedilir(istemci):
    kayit = ihtiyac()
    istemci.post("/ihtiyaclar", json=kayit)
    y = istemci.post("/yol-kapanmalari", json=kapanma("N01", "N02", cihaz_kayit_id=kayit["cihaz_kayit_id"]))
    assert (y.status_code, y.json()["hata"]) == (400, "kayit_kimligi_cakisti")


def test_yol_kapaninca_rota_ve_surum_degisir(istemci):
    plan = plan_uret(istemci)
    yol = ["D1"] + [d["nokta_id"] for d in plan["araclar"][0]["duraklar"]]
    kayit = kapanma(yol[0], yol[1])
    y = istemci.post("/yol-kapanmalari", json=kayit)
    assert (y.status_code, y.json()["etkilenen_araclar"]) == (201, ["A1"])
    assert istemci.post("/yol-kapanmalari", json=kayit).json()["durum"] == "zaten_islendi"
    yeni = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert yeni["duraklar"][0]["nokta_id"] != yol[1]
    assert yeni["surum"] == 2
    assert istemci.get("/senaryolar/ornek/aktif-plan").json()["surum"] == 2


def test_rotayi_etkilemeyen_kapanma_surumu_artirmaz(istemci):
    plan = plan_uret(istemci)
    # N02-N03 kapalı olduğu için rota D1 -> N01 -> N02 -> (D1) -> N03; N01-N03 yolu kullanılmıyor.
    assert [d["nokta_id"] for d in plan["araclar"][0]["duraklar"]] == ["N01", "N02", "N03"]
    y = istemci.post("/yol-kapanmalari", json=kapanma("N01", "N03"))
    assert y.json()["etkilenen_araclar"] == []
    assert istemci.get("/senaryolar/ornek/aktif-plan").json()["surum"] == 1


def test_plansiz_yol_kapanmasi_kaydedilir(istemci):
    y = istemci.post("/yol-kapanmalari", json=kapanma("N01", "N02"))
    assert (y.status_code, y.json()["etkilenen_araclar"]) == (201, [])
    assert ["N01", "N02"] in istemci.get("/senaryolar/ornek").json()["kapali_yollar"]


def test_aktif_plan_son_optimize_plandir(istemci):
    def aktif():
        return istemci.get("/senaryolar/ornek/aktif-plan")

    assert (aktif().status_code, aktif().json()["hata"]) == (404, "plan_yok")
    plan_uret(istemci, "basit")
    assert aktif().status_code == 404
    plan_uret(istemci)
    ikinci = plan_uret(istemci)
    plan_uret(istemci, "basit")
    assert aktif().json() == {"plan_id": ikinci["plan_id"], "surum": 1, "arac_idleri": ["A1"]}
    istemci.post("/senaryolar", json=ornek_veri())  # yeniden yüklenen senaryonun eski planı geçersiz
    assert aktif().status_code == 404


def test_teslimat(istemci):
    plan = plan_uret(istemci)
    kayit = {"cihaz_kayit_id": str(uuid4()), "plan_id": plan["plan_id"], "arac_id": "A1",
             "nokta_id": plan["araclar"][0]["duraklar"][0]["nokta_id"], "teslim_edilen": {"su_l": 5}, "zaman": ZAMAN}
    assert istemci.post("/teslimatlar", json=kayit).status_code == 201
    y = istemci.post("/teslimatlar", json={**kayit, "cihaz_kayit_id": str(uuid4()), "arac_id": "A9"})
    assert y.status_code == 404


def test_rotadan_cikan_duragin_cevrimdisi_teslimati_kabul_edilir(istemci):
    plan = plan_uret(istemci)
    for uc in ("D1", "N02", "N03"):  # N01'e hiç yol kalmaz
        istemci.post("/yol-kapanmalari", json=kapanma("N01", uc))
    rota = istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()
    assert "N01" not in [d["nokta_id"] for d in rota["duraklar"]]
    kayit = {"cihaz_kayit_id": str(uuid4()), "plan_id": plan["plan_id"], "arac_id": "A1",
             "nokta_id": "N01", "teslim_edilen": {"su_l": 360}, "zaman": ZAMAN}
    assert istemci.post("/teslimatlar", json=kayit).status_code == 201
    y = istemci.post("/teslimatlar", json={**kayit, "cihaz_kayit_id": str(uuid4()), "nokta_id": "N99"})
    assert (y.status_code, y.json()["hata"]) == (404, "nokta_bulunamadi")


def test_hatalar_sozlesme_biciminde(istemci):
    istekler = [
        (istemci.get("/planlar/p-999"), 404, "plan_bulunamadi"),
        (istemci.get("/planlar/abc"), 404, "plan_bulunamadi"),
        (istemci.get("/senaryolar/yok/aktif-plan"), 404, "senaryo_bulunamadi"),
        (istemci.post("/planlar", json={"senaryo_id": "yok"}), 404, "senaryo_bulunamadi"),
        (istemci.post("/ihtiyaclar", json=ihtiyac(nokta_id="N99")), 404, "nokta_bulunamadi"),
        (istemci.post("/ihtiyaclar", json=ihtiyac(talep={"cadir": 1})), 400, "bilinmeyen_malzeme"),
        (istemci.post("/ihtiyaclar", json=ihtiyac(talep={"su_l": -1})), 422, "gecersiz_istek"),
    ]
    for yanit, durum, hata in istekler:
        assert yanit.status_code == durum
        assert set(yanit.json()) == {"hata", "mesaj"}
        assert yanit.json()["hata"] == hata
