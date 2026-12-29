"""Yol yoğun bildirimi (#121): sokak kapanmaz, YOGUNLUK_CARPANI kat uzun sayılır."""
from uuid import uuid4

from test_api_sokak import ZAMAN, ag, kenarlar, plan, sokak_senaryosu  # noqa: F401
from test_planlama_sokak import orta

from app.planlama import sokak


def yogun(istemci, konum, deger=True, senaryo="k", zaman=ZAMAN):
    return istemci.post("/yol-yogunluklari", json={"cihaz_kayit_id": str(uuid4()), "senaryo_id": senaryo,
                                                   "konum": konum, "yogun": deger, "zaman": zaman})


def rota(istemci, plan):
    return istemci.get(f"/planlar/{plan['plan_id']}/araclar/A1/rota").json()


def test_yogun_sokak_rotayi_uzatir_bitince_eski_rota_doner(istemci, ag, plan):
    once = rota(istemci, plan)
    sokak_ = {frozenset((ag.konum[1], ag.konum[2]))}
    assert any(sokak_ & kenarlar(d["yol_cizgisi"]) for d in once["duraklar"])

    y = yogun(istemci, orta(ag, 1, 2))
    assert y.status_code == 201
    assert y.json()["etkilenen_araclar"] == ["A1"]
    assert kenarlar(y.json()["yogun_sokak"]) == sokak_
    sonra = rota(istemci, plan)
    assert sonra["toplam_km"] > once["toplam_km"] and sonra["surum"] == once["surum"] + 1
    assert istemci.get("/senaryolar/k").json()["yogun_sokaklar"] == [list(orta(ag, 1, 2))]

    assert yogun(istemci, orta(ag, 2, 1)).json()["etkilenen_araclar"] == []  # aynı sokak yeniden: değişmez
    y = yogun(istemci, orta(ag, 1, 2), deger=False)
    assert y.json()["etkilenen_araclar"] == ["A1"]
    geri = rota(istemci, plan)
    assert (geri["duraklar"], geri["toplam_km"]) == (once["duraklar"], once["toplam_km"])
    assert istemci.get("/senaryolar/k").json()["yogun_sokaklar"] == []


def test_yogun_sokak_kapali_degil_baska_yol_yoksa_kullanilir(ag):
    """Kapalı yoldan farklı olarak yoğun sokak yine kullanılabilir; yalnızca süre uzar."""
    from test_planlama_sokak import senaryo
    s = senaryo(ag, 0, N01=3, N02=15)
    duz = sokak.SokakHaritasi(s, ag=ag)
    kapali = sokak.SokakHaritasi(s, [orta(ag, 1, 2)], ag=ag)
    yavas = sokak.SokakHaritasi(s, ag=ag, yogun_sokaklar=[orta(ag, 1, 2)])
    for a, b in [("D1", "N01"), ("D1", "N02"), ("N01", "N02")]:
        assert duz.km(a, b) <= yavas.km(a, b) <= min(kapali.km(a, b), duz.km(a, b) * sokak.YOGUNLUK_CARPANI) + 1e-9


def test_kus_ucusu_senaryoda_reddedilir(istemci):
    from test_senaryo import ornek_veri
    istemci.post("/senaryolar", json=ornek_veri())
    assert yogun(istemci, [38.68, 39.22], senaryo="ornek").status_code == 400


def test_gec_ulasan_eski_bildirim_yenisini_ezmez(istemci, ag, plan):
    """Kübra'nın #122 incelemesi: 10.00 yoğun, 12.00 bitti, sonra 11.00 tarihli yoğun ulaşıyor."""
    once = rota(istemci, plan)
    assert yogun(istemci, orta(ag, 1, 2), zaman="2027-02-01T10:00:00+03:00").json()["etkilenen_araclar"] == ["A1"]
    assert yogun(istemci, orta(ag, 1, 2), deger=False,
                 zaman="2027-02-01T12:00:00+03:00").json()["etkilenen_araclar"] == ["A1"]
    # Aynı sokak, ters yönden (farklı konum) ve daha eski zamanla: durum değişmez
    y = yogun(istemci, orta(ag, 2, 1), zaman="2027-02-01T11:00:00+03:00")
    assert (y.status_code, y.json()["etkilenen_araclar"]) == (201, [])
    assert istemci.get("/senaryolar/k").json()["yogun_sokaklar"] == []
    assert rota(istemci, plan)["surum"] == once["surum"] + 2
    # Daha yeni bildirim yine işlenir
    assert yogun(istemci, orta(ag, 1, 2), zaman="2027-02-01T13:00:00+03:00").json()["etkilenen_araclar"] == ["A1"]
