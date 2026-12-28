"""Gerçek sokak ağı üzerinde en kısa yol. Kapanan sokağa girilmez, tek yönlere uyulur.

`SokakHaritasi`, `Harita` yerine `plan_uret` ve `yeniden_planla_sokak`a verilir. Harita dosyada durduğu için
internet gerekmez. Veri © OpenStreetMap katkıcıları (ODbL), dosyayı üreten: sokak_hazirla.py
"""
import gzip
import heapq
import json
import math
from functools import lru_cache
from pathlib import Path

from ..models import Senaryo
from .mesafe import YASAK, Harita, kus_ucusu_km

AG_DOSYASI = Path(__file__).parent / "veri" / "sokak_agi.json.gz"
EN_COK_UZAKLIK_KM = 1.0  # yola bundan uzak nokta bu haritanın dışındadır
KAPATMA_UZAKLIGI_KM = 0.1  # bildirilen konumun en çok bu kadar yakınında sokak aranır


class SokakAgi:
    def __init__(self, dugumler: list, kenarlar: list):
        self.konum = [tuple(d) for d in dugumler]
        self.komsular: list[dict[int, float]] = [{} for _ in dugumler]  # gidilebilen komşu -> km
        self.bagli: list[set[int]] = [set() for _ in dugumler]  # yöne bakmadan
        for a, b, tek_yon in kenarlar:
            km = kus_ucusu_km(self.konum[a], self.konum[b])
            self.komsular[a][b] = km
            if not tek_yon:
                self.komsular[b][a] = km
            self.bagli[a].add(b)
            self.bagli[b].add(a)
        # Konum aramaları bütün ağı tarar (~0,1 sn); aynı konum her haritada yeniden sorulduğu için saklanır.
        self._yakin: dict[tuple, tuple[int, float]] = {}
        self._parca: dict[tuple, list[int]] = {}

    def en_yakin_dugum(self, konum) -> tuple[int, float]:
        """Sokak ağının konuma en yakın düğümü ve uzaklığı (km)."""
        anahtar = tuple(konum)
        if anahtar not in self._yakin:
            self._yakin[anahtar] = self._en_yakin_dugum(konum)
        return self._yakin[anahtar]

    def _en_yakin_dugum(self, konum) -> tuple[int, float]:
        olcek = math.cos(math.radians(konum[0]))
        i = min(range(len(self.konum)), key=lambda d: (self.konum[d][0] - konum[0]) ** 2
                + ((self.konum[d][1] - konum[1]) * olcek) ** 2)
        return i, kus_ucusu_km(self.konum[i], konum)

    def sokak_parcasi(self, konum) -> list[int]:
        """Konuma en yakın sokağın iki kavşak arasındaki parçası, düğüm sırasıyla."""
        anahtar = tuple(konum)
        if anahtar not in self._parca:
            self._parca[anahtar] = self._sokak_parcasi(konum)
        return list(self._parca[anahtar])

    def _sokak_parcasi(self, konum) -> list[int]:
        olcek = math.cos(math.radians(konum[0]))

        def uzaklik(kenar):  # derece; bu ölçekte düzlem kabulü yeterli
            (y1, x1), (y2, x2) = ((self.konum[d][0] - konum[0], (self.konum[d][1] - konum[1]) * olcek) for d in kenar)
            dy, dx = y2 - y1, x2 - x1
            uzunluk = dx * dx + dy * dy
            t = max(0.0, min(1.0, -(x1 * dx + y1 * dy) / uzunluk)) if uzunluk else 0.0
            return math.hypot(x1 + t * dx, y1 + t * dy)

        a, b = en_yakin = min(((a, b) for a, k in enumerate(self.bagli) for b in k if a < b), key=uzaklik)
        if math.radians(uzaklik(en_yakin)) * 6371.0 > KAPATMA_UZAKLIGI_KM:
            raise ValueError(f"{tuple(konum)} konumunun {KAPATMA_UZAKLIGI_KM * 1000:.0f} m yakınında sokak yok")
        parca = [a, b]
        for _ in range(2):  # iki uca doğru kavşağa kadar uzat
            while len(self.bagli[parca[-1]]) == 2 and parca[0] != parca[-1]:
                parca.append(next(k for k in self.bagli[parca[-1]] if k != parca[-2]))
            parca.reverse()
        return parca


@lru_cache(maxsize=1)
def ag_yukle() -> SokakAgi:
    veri = json.loads(gzip.decompress(AG_DOSYASI.read_bytes()))
    return SokakAgi(veri["dugumler"], veri["kenarlar"])


# Yoğun sokak bu kadar kat uzun sayılır (#121). ÖRNEK değer; sahadan gözlemle belirlenmeli.
YOGUNLUK_CARPANI = 3.0


class SokakHaritasi(Harita):
    """Depo ve noktalar arası sokak mesafesi (km). `kapali_sokaklar`: kapanan yerlerin [enlem, boylam] konumları.

    Kapanan parça iki kavşak arasıdır ve iki yönde de kullanılmaz. Kapalı sokağın içindeki noktaya araç
    sokağın açık ucuna kadar gider; kalan kısım mesafeye eklenir.

    `yogun_sokaklar` (#121): yoğun bildirilen yerlerin konumları. Parça kapanmaz, YOGUNLUK_CARPANI kat uzun sayılır.
    Süre km / hız ile bulunduğu için yoğun sokaktaki km gerçek uzunluk değil, süre eşdeğeridir.
    """

    def __init__(self, senaryo: Senaryo, kapali_sokaklar=(), ag: SokakAgi | None = None, yogun_sokaklar=()):
        if senaryo.kapali_yollar:
            raise ValueError("Sokak haritasında kapalı yol nokta çiftiyle değil, konumla bildirilir")
        self.ag = ag or ag_yukle()
        self.konum = {k.id: k.konum for k in [*senaryo.depolar, *senaryo.ihtiyac_noktalari]}
        self.bosaltma_dk = senaryo.varsayimlar.get("bosaltma_dk", 10)
        self.kapali_sokaklar = [tuple(k) for k in kapali_sokaklar]
        self._kapali = self._kenarlar(self.kapali_sokaklar)
        self._yogun = self._kenarlar(yogun_sokaklar)
        self._girisleri_kur()
        self._sonuc: dict[str, tuple[dict, dict]] = {}  # başlangıç -> (km, önceki düğüm)
        self._ust: SokakHaritasi | None = None  # kapat() ile türetildiyse sonuçları ödünç alınan harita
        self._yeni_kapali: set[tuple[int, int]] = set()

    def _kenarlar(self, konumlar) -> set[tuple[int, int]]:
        parcalar = [self.ag.sokak_parcasi(k) for k in konumlar]
        return {k for p in parcalar for a, b in zip(p, p[1:]) for k in ((a, b), (b, a))}

    def _girisleri_kur(self):
        self._giris = {}  # nokta -> {araçla varılan düğüm: noktaya kalan km}
        for id_, konum in self.konum.items():
            dugum, uzak = self.ag.en_yakin_dugum(konum)
            if uzak > EN_COK_UZAKLIK_KM:
                raise ValueError(f"{id_} sokak haritasının dışında: en yakın yol {uzak:.1f} km uzakta")
            self._giris[id_] = self._acik_uclar(dugum, uzak)

    def kapat(self, yeni_kapali) -> "SokakHaritasi":
        """Bu harita + yeni kapanan sokaklar. Yeniden planlamada eski ve yeni harita birlikte kullanılır;
        yeni kapanan kenar bir başlangıcın en kısa yol ağacında yoksa o başlangıcın mesafeleri değişmez ve
        eski hesap ödünç alınır (kenar silmek ağaç dışındaki hiçbir en kısa yolu uzatmaz)."""
        yeni = object.__new__(SokakHaritasi)
        yeni.ag, yeni.konum, yeni.bosaltma_dk, yeni._yogun = self.ag, self.konum, self.bosaltma_dk, self._yogun
        yeni.kapali_sokaklar = [*self.kapali_sokaklar, *(tuple(k) for k in yeni_kapali)]
        yeni._yeni_kapali = self._kenarlar(yeni_kapali) - self._kapali
        yeni._kapali = self._kapali | yeni._yeni_kapali
        yeni._girisleri_kur()
        yeni._sonuc = {}
        yeni._ust = self
        self._ust = None  # zincir uzamasın: bu harita artık yalnızca bir sonrakine ödünç verir
        return yeni

    def _acik_uclar(self, dugum: int, km: float) -> dict[int, float]:
        """Düğüm kapalı sokağın içinde ya da çıkmaz ucundaysa sokağın açık uçları, değilse kendisi. Kavşaktan öteye geçilmez:
        ucun çevresindeki bütün sokaklar da kapalıysa noktaya ulaşılamaz."""
        uclar, gorulen, yigin = {}, {dugum}, [(dugum, km)]
        while yigin:
            d, uzak = yigin.pop()
            if len(self.ag.bagli[d]) > 2 or any((d, k) not in self._kapali for k in self.ag.bagli[d]):
                uclar[d] = uzak
                continue
            for k in self.ag.bagli[d] - gorulen:
                gorulen.add(k)
                yigin.append((k, uzak + kus_ucusu_km(self.ag.konum[d], self.ag.konum[k])))
        return uclar

    def _hesapla(self, a: str) -> tuple[dict, dict]:
        """Dijkstra: a'dan bütün düğümlere. İlk sorulduğunda hesaplanır, sonra saklanır."""
        if a not in self._sonuc and self._ust is not None and self._giris[a] == self._ust._giris[a]:
            uzak, onceki = self._ust._hesapla(a)
            if not any(onceki.get(k) == d for d, k in self._yeni_kapali):
                self._sonuc[a] = uzak, onceki
        if a not in self._sonuc:
            uzak, onceki, bitti = dict(self._giris[a]), {}, set()
            kuyruk = [(km, d) for d, km in uzak.items()]
            heapq.heapify(kuyruk)
            while kuyruk:
                km, d = heapq.heappop(kuyruk)
                if d in bitti:
                    continue
                bitti.add(d)
                for k, w in self.ag.komsular[d].items():
                    if (d, k) in self._yogun:
                        w *= YOGUNLUK_CARPANI
                    if km + w < uzak.get(k, YASAK) and (d, k) not in self._kapali:
                        uzak[k], onceki[k] = km + w, d
                        heapq.heappush(kuyruk, (km + w, k))
            self._sonuc[a] = uzak, onceki
        return self._sonuc[a]

    def _varis(self, a: str, b: str) -> tuple[float, int | None]:
        uzak, _ = self._hesapla(a)
        return min(((uzak.get(d, YASAK) + km, d) for d, km in self._giris[b].items()), default=(YASAK, None))

    def km(self, a: str, b: str) -> float:
        return 0.0 if a == b else self._varis(a, b)[0]

    def ara_noktalar(self, a: str, b: str) -> list[str]:
        return []  # araç sokaktan gider, başka ihtiyaç noktası üzerinden dolaşmaz

    def yol_cizgisi(self, a: str, b: str) -> list[list[float]]:
        """a'dan b'ye haritada çizilecek yol, uçlar dahil. Ulaşılamıyorsa boş."""
        km, dugum = self._varis(a, b)
        if a == b or km == YASAK:
            return []
        onceki, yol = self._hesapla(a)[1], []
        while dugum is not None:
            yol.append(list(self.ag.konum[dugum]))
            dugum = onceki.get(dugum)
        return [list(self.konum[a]), *yol[::-1], list(self.konum[b])]
