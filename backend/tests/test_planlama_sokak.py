"""Sokak ağında en kısa yol, sokak kapatma ve yeniden planlama."""
import json
from pathlib import Path

import pytest

from app import planlama
from app.models import Senaryo
from app.planlama import SokakHaritasi, sokak
from app.planlama.mesafe import YASAK
from app.planlama.sokak_hazirla import ag_uret

ADIM = 0.002  # derece; komşu kavşaklar arası yaklaşık 170–220 m


def izgara(tek_yon=(), n=4):
    """n × n kavşak. Düğüm no: satır * n + sütun."""
    kenarlar = [(d, d + 1) for d in range(n * n) if d % n < n - 1] + [(d, d + n) for d in range(n * n - n)]
    return sokak.SokakAgi([(38.67 + i * ADIM, 39.22 + j * ADIM) for i in range(n) for j in range(n)],
                          [(*next((t for t in tek_yon if set(t) == set(k)), k), any(set(t) == set(k) for t in tek_yon))
                           for k in kenarlar])


def senaryo(ag, depo, **noktalar):
    return Senaryo(id="k", ad="Küçük", malzemeler={"su_l": 1},
                   depolar=[{"id": "D1", "ad": "Depo", "konum": ag.konum[depo], "stok": {"su_l": 1000}}],
                   ihtiyac_noktalari=[{"id": k, "ad": k, "konum": ag.konum[d], "kisi": 10, "oncelik": "kritik",
                                       "talep": {"su_l": 100}} for k, d in noktalar.items()],
                   araclar=[{"id": "A1", "depo": "D1", "kapasite_kg": 1000, "hiz_kmsa": 30}],
                   kapali_yollar=[], varsayimlar={"yol_katsayisi": 1.3, "bosaltma_dk": 10})


def orta(ag, a, b):
    return [(x + y) / 2 for x, y in zip(ag.konum[a], ag.konum[b])]


def dugumler(ag, cizgi):
    return [ag.konum.index(tuple(k)) for k in cizgi[1:-1]]


def cizgi_km(cizgi):
    return sum(sokak.kus_ucusu_km(a, b) for a, b in zip(cizgi, cizgi[1:]))


def test_kapali_sokaga_girmeden_en_kisa_yol():
    ag = izgara()
    s = senaryo(ag, 0, N01=3)
    acik, kapali = SokakHaritasi(s, ag=ag), SokakHaritasi(s, [orta(ag, 1, 2)], ag)
    assert dugumler(ag, acik.yol_cizgisi("D1", "N01")) == [0, 1, 2, 3]
    yol = dugumler(ag, kapali.yol_cizgisi("D1", "N01"))
    assert {1, 2} not in [set(k) for k in zip(yol, yol[1:])]
    # En kısa dolaşma: bir sokak yukarı çık, bir sokak in
    assert kapali.km("D1", "N01") == pytest.approx(acik.km("D1", "N01") + 2 * sokak.kus_ucusu_km(ag.konum[0], ag.konum[4]), rel=1e-3)


def test_tek_yone_uyulur():
    ag = izgara(tek_yon=[(1, 0)])  # 1'den 0'a gidilir, 0'dan 1'e gidilmez
    h = SokakHaritasi(senaryo(ag, 0, N01=1), ag=ag)
    assert dugumler(ag, h.yol_cizgisi("N01", "D1")) == [1, 0]
    assert dugumler(ag, h.yol_cizgisi("D1", "N01")) == [0, 4, 5, 1]


def test_butun_sokaklari_kapali_noktaya_ulasilamaz():
    ag = izgara()
    h = SokakHaritasi(senaryo(ag, 5, N01=0, N02=15), [orta(ag, 0, 1), orta(ag, 0, 4), orta(ag, 1, 2),
                                                     orta(ag, 1, 5), orta(ag, 4, 5), orta(ag, 4, 8)], ag)
    assert h.km("D1", "N01") == YASAK and h.yol_cizgisi("D1", "N01") == []
    assert h.km("D1", "N02") < YASAK


def test_kapatma_iki_kavsak_arasidir_ve_icindeki_noktaya_acik_uctan_gidilir():
    # 0 - 1 - 2 - 3 düz sokak, 0 ve 3 kavşak; nokta sokağın içindeki 1'de
    konum = [(38.67, 39.22 + i * ADIM) for i in range(4)] + [(38.672, 39.22), (38.672, 39.226), (38.668, 39.22), (38.668, 39.226)]
    ag = sokak.SokakAgi(konum, [(0, 1, 0), (1, 2, 0), (2, 3, 0), (0, 4, 0), (4, 5, 0), (5, 3, 0), (0, 6, 0), (6, 7, 0), (7, 3, 0)])
    assert sorted(ag.sokak_parcasi(orta(ag, 1, 2))) == [0, 1, 2, 3]
    h = SokakHaritasi(senaryo(ag, 4, N01=1), [orta(ag, 1, 2)], ag)
    assert dugumler(ag, h.yol_cizgisi("D1", "N01")) == [4, 0]
    assert h.km("D1", "N01") == pytest.approx(cizgi_km([konum[4], konum[0], konum[1]]))


def test_kapanan_cikmaz_sokagin_sonundaki_noktaya_sokagin_basindan_gidilir():
    ag = izgara()
    konum = [*ag.konum, (38.67 - ADIM, 39.22 + ADIM)]  # 16: kavşak 1'den çıkan çıkmaz sokağın sonu
    ag = sokak.SokakAgi(konum, [(a, b, 0) for a, k in enumerate(ag.bagli) for b in k if a < b] + [(1, 16, 0)])
    h = SokakHaritasi(senaryo(ag, 0, N01=16), [orta(ag, 1, 16)], ag)
    assert dugumler(ag, h.yol_cizgisi("D1", "N01")) == [0, 1]
    assert h.km("D1", "N01") == pytest.approx(cizgi_km([konum[0], konum[1], konum[16]]))


def test_gecersiz_konum_ve_kapali_yol_cifti_reddedilir():
    ag = izgara()
    s = senaryo(ag, 0, N01=3)
    with pytest.raises(ValueError, match="yakınında sokak yok"):
        SokakHaritasi(s, [(38.70, 39.22)], ag)
    with pytest.raises(ValueError, match="konumla bildirilir"):
        SokakHaritasi(s.model_copy(update={"kapali_yollar": [("D1", "N01")]}), ag=ag)
    s.ihtiyac_noktalari[0].konum = (39.0, 39.22)
    with pytest.raises(ValueError, match="haritasının dışında"):
        SokakHaritasi(s, ag=ag)


def test_ag_dosyasi_tek_yon_ve_kopuk_parca():
    def yol(i, nodes, **etiket):
        return {"type": "way", "id": i, "nodes": nodes, "tags": {"highway": "residential", **etiket}}
    ham = {"elements": [{"type": "node", "id": i, "lat": 38 + i / 1000, "lon": 39.0} for i in range(1, 8)]
           + [yol(1, [1, 2, 3]), yol(2, [3, 1], oneway="yes"), yol(3, [4, 2], oneway="-1"), yol(4, [4, 1]),
              yol(5, [5, 6]), yol(6, [1, 7], access="private")]}
    ag = ag_uret(ham)
    assert len(ag["dugumler"]) == 4  # kopuk 5-6 ve özel yol dışarıda
    assert sorted(map(tuple, ag["kenarlar"])) == [(0, 1, 0), (1, 2, 0), (1, 3, 1), (2, 0, 1), (3, 0, 0)]


@pytest.fixture(scope="module")
def s1():
    return Senaryo(**json.loads((Path(__file__).parents[2] / "data/senaryolar/s1-temel.json").read_text(encoding="utf-8")))


@pytest.fixture(scope="module")
def s1_plan(s1):
    return planlama.plan_uret(s1, "optimize", SokakHaritasi(s1))


def test_gercek_haritada_cizgi_mesafeyle_tutar(s1, s1_plan):
    assert s1_plan["metrikler"]["karsilanan_talep_yuzde"] == 100
    for rota in s1_plan["araclar"]:
        assert rota["toplam_km"] == pytest.approx(sum(cizgi_km(d["yol_cizgisi"]) for d in rota["duraklar"]), abs=0.02)
        yer = next(d.konum for d in s1.depolar if d.id == next(a.depo for a in s1.araclar if a.id == rota["arac_id"]))
        for d in rota["duraklar"]:
            assert d["yol_cizgisi"][0] == list(yer) and d["yol_cizgisi"][-1] == list(d["konum"])
            yer = d["konum"]


def test_gercek_haritada_sokak_kapaninca_yalniz_etkilenen_araclar_yeni_yol_alir(s1, s1_plan):
    ag = sokak.ag_yukle()
    once = json.loads(json.dumps(s1_plan))  # API planı JSON olarak saklar
    plan = json.loads(json.dumps(s1_plan))
    ilk = plan["araclar"][0]["duraklar"][0]
    cizgi = plan["araclar"][0]["duraklar"][1]["yol_cizgisi"][1:-1]
    a, b = max(zip(cizgi, cizgi[1:]), key=lambda k: sokak.kus_ucusu_km(*k))
    kapanan = [(x + y) / 2 for x, y in zip(a, b)]
    parca = {frozenset(k) for k in (lambda p: zip(p, p[1:]))([ag.konum[d] for d in ag.sokak_parcasi(kapanan)])}
    assert frozenset((tuple(a), tuple(b))) in parca

    def geciyor(rota, bas=0):
        return any(frozenset(map(tuple, k)) in parca for d in rota["duraklar"][bas:]
                   for k in zip(d["yol_cizgisi"], d["yol_cizgisi"][1:]))

    degisen = planlama.yeniden_planla_sokak(s1, plan, [], [kapanan], {("A1", ilk["nokta_id"])})
    assert "A1" in degisen
    assert plan["araclar"][0]["duraklar"][0] == ilk  # teslim edilen durak aynı kalır
    for eski, yeni in zip(once["araclar"], plan["araclar"]):
        assert not geciyor(yeni, bas=yeni["arac_id"] == "A1")
        assert (yeni["arac_id"] in degisen) == (yeni != eski)
        assert {d["nokta_id"] for d in yeni["duraklar"]} == {d["nokta_id"] for d in eski["duraklar"]}
    assert planlama.yeniden_planla_sokak(s1, plan, [kapanan], [kapanan], {("A1", ilk["nokta_id"])}) == []


def test_varsayilan_hesap_sozlesmedeki_alanlari_degistirmez(s1):
    kus_ucusu = s1.model_copy(update={"yol_agi": "kus_ucusu"})
    duraklar = [d for r in planlama.plan_uret(kus_ucusu, "basit")["araclar"] for d in r["duraklar"]]
    assert duraklar and not any("yol_cizgisi" in d for d in duraklar)


def test_gercek_haritada_yogun_sokak_eklenip_kalkinca_rota_geri_doner(s1, s1_plan):
    """#121: yoğun sokak eklenince ve kalkınca etkilenen araç yeniden sıralanır; teslim edilen durak değişmez.
    Yeniden sıralama öncelik ağırlıklı varış süresine bakar, km'ye değil: km kısalabilir de."""
    once = json.loads(json.dumps(s1_plan))
    plan = json.loads(json.dumps(s1_plan))
    cizgi = plan["araclar"][0]["duraklar"][1]["yol_cizgisi"][1:-1]
    a, b = max(zip(cizgi, cizgi[1:]), key=lambda k: sokak.kus_ucusu_km(*k))
    yer = [(x + y) / 2 for x, y in zip(a, b)]
    teslim = {("A1", plan["araclar"][0]["duraklar"][0]["nokta_id"])}
    s = s1.model_copy(update={"yogun_sokaklar": [yer]})
    degisen = planlama.yeniden_planla_yogunluk(s, plan, [], teslim)
    assert "A1" in degisen
    a1 = plan["araclar"][0]
    assert a1["duraklar"][0] == once["araclar"][0]["duraklar"][0]
    assert {d["nokta_id"] for d in a1["duraklar"]} == {d["nokta_id"] for d in once["araclar"][0]["duraklar"]}
    # Yoğunluk kalkınca rotanın her bacağı yoğunluksuz haritadaki en kısa yol olur (gerekirse yeniden sıralanır).
    planlama.yeniden_planla_yogunluk(s1, plan, [yer], teslim)
    duz = SokakHaritasi(s1)
    for r in plan["araclar"]:
        yol = [next(a.depo for a in s1.araclar if a.id == r["arac_id"]), *(d["nokta_id"] for d in r["duraklar"])]
        assert [d["yol_cizgisi"] for d in r["duraklar"]] == [duz.yol_cizgisi(x, y) for x, y in zip(yol, yol[1:])]
    assert plan["araclar"][0]["duraklar"][0] == once["araclar"][0]["duraklar"][0]
