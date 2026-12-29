"""Planlama motoru (İP-3a, sorumlu: Rümeysa). Tasarım: docs/05-teknik-tasarim.md

Aşama 1 (dağıtım): öncelik kuralıyla her noktaya gidecek miktar belirlenir.
Aşama 2 (rota): OR-Tools, depo stokları ve araç kapasiteleri içinde hangi aracın (dolayısıyla
hangi deponun) hangi noktaya hangi sırayla gideceğini birlikte çözer.

Kabuller:
- Her araç tek sefer yapar; son duraktan depoya dönüş süreye ve km'ye katılmaz.
- Varış süresi = yol + önceki duraklardaki boşaltma süreleri.
- Kapalı yol kullanılmaz; araç başka bir nokta veya depo üzerinden en kısa yoldan dolaşır.
"""
import time
from collections import OrderedDict
from functools import lru_cache

from ..models import Senaryo
from .dagitim import basit_plan
from .mesafe import Harita
from .metrikler import ozet, plan_ciktisi, rota_ciktisi
from .ortak import AGIRLIK, EPS
from .rota import optimize_plan, sirala
from . import sokak
from .sokak import SokakHaritasi

__all__ = ["SokakHaritasi", "harita_olustur", "nokta_guvenligi", "plan_uret", "sokak_parcasi", "yeniden_planla",
           "yeniden_planla_sokak", "yeniden_planla_yogunluk", "yeniden_sirala"]


def harita_olustur(senaryo: Senaryo) -> Harita:
    """Senaryonun `yol_agi` alanına göre harita: sokak ağı (kapali_sokaklar ile) ya da kuş uçuşu × yol katsayısı.
    Nokta sokak ağının dışındaysa ValueError."""
    if senaryo.yol_agi == "sokak":
        return sokak_haritasi(senaryo, senaryo.kapali_sokaklar)
    return Harita(senaryo)


# Son kullanılan sokak haritaları. Bir yol kapanmasının yeni haritası, sonraki kapanmanın eski haritasıdır;
# hesaplanmış en kısa yollar böylece bildirimler arasında korunur.
_haritalar: "OrderedDict[tuple, SokakHaritasi]" = OrderedDict()
HARITA_ONBELLEGI = 4


def _harita_anahtari(senaryo: Senaryo, kapali, yogun=None) -> tuple:
    yerler = tuple(sorted((k.id, tuple(k.konum)) for k in [*senaryo.depolar, *senaryo.ihtiyac_noktalari]))
    yogun = senaryo.yogun_sokaklar if yogun is None else yogun
    return (id(sokak.ag_yukle()), yerler, senaryo.varsayimlar.get("bosaltma_dk", 10), tuple(tuple(k) for k in kapali),
            tuple(tuple(k) for k in yogun))


def _sakla(anahtar: tuple, harita: SokakHaritasi) -> SokakHaritasi:
    _haritalar[anahtar] = harita
    _haritalar.move_to_end(anahtar)
    while len(_haritalar) > HARITA_ONBELLEGI:
        _haritalar.popitem(last=False)
    return harita


def sokak_haritasi(senaryo: Senaryo, kapali, yogun=None) -> SokakHaritasi:
    """Aynı yerler, kapalı ve yoğun sokaklar için daha önce kurulan haritayı verir, yoksa kurar.
    `yogun` verilmezse senaryonun `yogun_sokaklar` listesi."""
    yogun = senaryo.yogun_sokaklar if yogun is None else yogun
    anahtar = _harita_anahtari(senaryo, kapali, yogun)
    harita = _haritalar.get(anahtar)
    if harita is None or harita.ag is not sokak.ag_yukle():
        harita = SokakHaritasi(senaryo, kapali, yogun_sokaklar=yogun)
    return _sakla(anahtar, harita)


def sokak_parcasi(konum) -> list[tuple[float, float]]:
    """Konuma en yakın sokağın iki kavşak arasındaki parçası (konumlar). Yakında sokak yoksa ValueError.
    Aynı sokağın farklı yerinden bildirim aynı parçayı ters sırada verebilir; karşılaştırmada küme kullanın."""
    return _parca(sokak.ag_yukle(), tuple(konum))


@lru_cache(maxsize=512)
def _parca(ag, konum) -> list[tuple[float, float]]:
    return [ag.konum[d] for d in ag.sokak_parcasi(konum)]


def plan_uret(senaryo: Senaryo, yontem: str, harita: Harita | None = None) -> dict:
    """`harita` verilmezse senaryonun `yol_agi` alanına göre seçilir (bkz. harita_olustur)."""
    basla = time.perf_counter()
    harita = harita or harita_olustur(senaryo)
    # Güvensiz bildirilen noktaya araç gönderilmez; talebi karşılanmayan olarak sayılır (#109).
    gidilen = senaryo.model_copy(update={"ihtiyac_noktalari": [
        n for n in senaryo.ihtiyac_noktalari if n.id not in set(senaryo.guvensiz_noktalar)]})
    planlar = basit_plan(gidilen, harita) if yontem == "basit" else optimize_plan(gidilen, harita)
    return plan_ciktisi(senaryo, planlar, time.perf_counter() - basla, harita)


def yeniden_planla(senaryo: Senaryo, plan: dict, a: str, b: str,
                   teslim_edilen: set[tuple[str, str]]) -> list[str]:
    """a-b yolu kapandı: kalan rotası bundan etkilenen araçların durak sırasını günceller.

    `teslim_edilen`: (arac_id, nokta_id) çiftleri. Teslim edilen duraklar değişmez.
    Araç yüklü olduğu için yükler araçlar arasında taşınmaz; hiçbir yoldan ulaşılamayan durak rotadan
    çıkar ve `karsilanmayan` listesinde görünür. `plan` yerinde değişir, rotası değişen araçlar döner.
    """
    basla = time.perf_counter()
    harita = Harita(senaryo)
    onceki = Harita(senaryo.model_copy(
        update={"kapali_yollar": [c for c in senaryo.kapali_yollar if set(c) != {a, b}]}))
    return _rotalari_guncelle(senaryo, plan, onceki, harita, teslim_edilen, basla)


def yeniden_planla_sokak(senaryo: Senaryo, plan: dict, onceki_kapali: list, yeni_kapali: list,
                         teslim_edilen: set[tuple[str, str]]) -> list[str]:
    """`yeniden_planla`nın sokak haritasıyla çalışanı. Listeler kapanan sokakların konumlarıdır:
    `onceki_kapali` plan yapılırken bilinenler, `yeni_kapali` sonradan bildirilenler."""
    basla = time.perf_counter()
    onceki = sokak_haritasi(senaryo, onceki_kapali)
    harita = _sakla(_harita_anahtari(senaryo, [*onceki_kapali, *yeni_kapali]), onceki.kapat(yeni_kapali))
    return _rotalari_guncelle(senaryo, plan, onceki, harita, teslim_edilen, basla)


def yeniden_planla_yogunluk(senaryo: Senaryo, plan: dict, onceki_yogun: list,
                            teslim_edilen: set[tuple[str, str]]) -> list[str]:
    """Yoğun sokaklar değişti (#121): `onceki_yogun` eski liste, `senaryo.yogun_sokaklar` yenisi.
    Yoğunluk eklenince bacak uzar, kalkınca kısalır; ikisinde de etkilenen araçlar yeniden sıralanır."""
    basla = time.perf_counter()
    onceki = sokak_haritasi(senaryo, senaryo.kapali_sokaklar, onceki_yogun)
    harita = sokak_haritasi(senaryo, senaryo.kapali_sokaklar)
    return _rotalari_guncelle(senaryo, plan, onceki, harita, teslim_edilen, basla, iki_yonlu=True)


def yeniden_sirala(senaryo: Senaryo, plan: dict, nokta_id: str, teslim_edilen: set[tuple[str, str]]) -> list[str]:
    """`nokta_id`nin önceliği değişti (senaryoda güncel): bu noktaya yük taşıyan araçların kalan durakları
    yeni önceliklerle yeniden sıralanır. Yükler değişmez; artan talep bir sonraki plana yansır.
    `plan` yerinde değişir, rotası değişen araçlar döner."""
    basla = time.perf_counter()
    return _rotalari_guncelle(senaryo, plan, None, harita_olustur(senaryo), teslim_edilen, basla,
                              etkilendi=lambda yukler, yol: nokta_id in yukler)


def nokta_guvenligi(senaryo: Senaryo, plan: dict, nokta_id: str, guvenli: bool,
                    teslim_edilen: set[tuple[str, str]]) -> list[str]:
    """Nokta güvensiz bildirildi (`guvenli` False) ya da yeniden güvenli (#109).

    Güvensiz: noktaya yük taşıyan **her** aracın kalan rotasından durak çıkar, kalan duraklar yeniden sıralanır.
    Yük araçta kalır ve `plan["guvensiz_duraklar"][nokta][arac]` altında tutulur; talep karşılanmayan sayılır.
    Yeniden güvenli: her aracın bekleyen yükü aynı araca geri eklenir ve kalan duraklar yeniden sıralanır. Durak
    rotadan çıktıktan sonra teslim edildiyse (çevrimdışı şoför) geri eklenmez. Teslim edilen duraklar değişmez.
    `plan` yerinde değişir, rotası değişen araçlar döner.
    """
    basla = time.perf_counter()
    harita = harita_olustur(senaryo)
    bekleyen = plan.setdefault("guvensiz_duraklar", {})
    araclar = {x.id: x for x in senaryo.araclar}
    oncelik = {n.id: AGIRLIK[n.oncelik] for n in senaryo.ihtiyac_noktalari}
    rotalar, degisen = [], []
    for rota in plan["araclar"]:
        arac = araclar[rota["arac_id"]]
        gecmis = [d for d in rota["duraklar"] if (arac.id, d["nokta_id"]) in teslim_edilen]
        yukler = {d["nokta_id"]: d["yuk"] for d in rota["duraklar"] if (arac.id, d["nokta_id"]) not in teslim_edilen}
        if not guvenli and nokta_id in yukler:
            bekleyen.setdefault(nokta_id, {})[arac.id] = yukler.pop(nokta_id)
        elif guvenli and arac.id in bekleyen.get(nokta_id, {}):
            yuk = bekleyen[nokta_id].pop(arac.id)
            if (arac.id, nokta_id) in teslim_edilen:  # rotadan çıktıktan sonra teslim edilmiş: geri gelmez
                rotalar.append(rota)
                continue
            yukler[nokta_id] = yuk
        else:
            rotalar.append(rota)
            continue
        yer = gecmis[-1]["nokta_id"] if gecmis else arac.depo
        sira = sirala(harita, yer, arac.hiz_kmsa, {n: oncelik[n] for n in yukler})
        rotalar.append(rota_ciktisi(harita, arac, [(n, yukler[n]) for n in sira], gecmis))
        degisen.append(arac.id)
    if guvenli and not bekleyen.get(nokta_id, True):
        del bekleyen[nokta_id]
    if degisen:
        plan.update(araclar=rotalar, **ozet(senaryo, rotalar, time.perf_counter() - basla))
    return degisen


def _rotalari_guncelle(senaryo: Senaryo, plan: dict, onceki: Harita | None, harita: Harita,
                       teslim_edilen: set[tuple[str, str]], basla: float, iki_yonlu: bool = False,
                       etkilendi=None) -> list[str]:
    """`etkilendi(yukler, yol)` verilmezse kalan yolunun bir bacağı `onceki` haritaya göre değişen araç etkilenir.
    `iki_yonlu`: bacak kısalınca da yeniden sırala (yoğunluk kalkınca); kapanmada yalnızca uzayan bakılır."""
    if etkilendi is None:
        # Doğrudan ya da dolaşırken kapanan yolu kullanan bacak uzar; eşit uzunlukta başka yol varsa
        # yalnızca geçilecek noktalar değişir.
        def etkilendi(yukler, yol):
            return any(harita.km(x, y) > onceki.km(x, y) + EPS
                       or (iki_yonlu and harita.km(x, y) < onceki.km(x, y) - EPS)
                       or harita.ara_noktalar(x, y) != onceki.ara_noktalar(x, y)
                       or harita.yol_cizgisi(x, y) != onceki.yol_cizgisi(x, y)
                       for x, y in zip(yol, yol[1:]))
    araclar = {x.id: x for x in senaryo.araclar}
    oncelik = {n.id: AGIRLIK[n.oncelik] for n in senaryo.ihtiyac_noktalari}
    rotalar, degisen = [], []
    for rota in plan["araclar"]:
        arac = araclar[rota["arac_id"]]
        gecmis = [d for d in rota["duraklar"] if (arac.id, d["nokta_id"]) in teslim_edilen]
        yukler = {d["nokta_id"]: d["yuk"] for d in rota["duraklar"] if (arac.id, d["nokta_id"]) not in teslim_edilen}
        yer = gecmis[-1]["nokta_id"] if gecmis else arac.depo
        yol = [yer, *yukler]
        if etkilendi(yukler, yol):
            sira = sirala(harita, yer, arac.hiz_kmsa, {n: oncelik[n] for n in yukler})
            yeni = rota_ciktisi(harita, arac, [(n, yukler[n]) for n in sira], gecmis)
            if yeni != rota:  # aynı yol yeniden bildirildiyse ya da sıra değişmediyse rota zaten günceldir
                degisen.append(arac.id)
                rota = yeni
        rotalar.append(rota)
    if degisen:
        plan.update(araclar=rotalar, **ozet(senaryo, rotalar, time.perf_counter() - basla))
    return degisen
