"""Backend ortamında çalıştırın. CSV standart çıktıya, kapanmalar stderr'e gider."""
import csv
import sys
from itertools import pairwise
from pathlib import Path
from time import perf_counter

DATA = Path(__file__).resolve().parent
sys.path.insert(0, str(DATA.parent / "backend"))

from app.models import Senaryo
from app.planlama import SokakHaritasi, plan_uret
from app.planlama.mesafe import Harita, kus_ucusu_km
from app.planlama.sokak import ag_yukle


def kapanmalar(acik, ciftler):
    harita = SokakHaritasi(acik)
    konumlar, yasak = [], set()
    for a, b in ciftler:
        yol = harita.yol_cizgisi(a, b)[1:-1]
        x, y = max(pairwise(yol), key=lambda c: kus_ucusu_km(*c))
        orta = tuple((i + j) / 2 for i, j in zip(x, y))
        parca = [harita.ag.konum[i] for i in harita.ag.sokak_parcasi(orta)]
        kenarlar = {frozenset(k) for k in pairwise(parca)}
        if frozenset((tuple(x), tuple(y))) not in kenarlar or yasak & kenarlar:
            raise ValueError(f"Geçersiz veya yinelenen kapanma: {a}-{b}")
        yasak.update(kenarlar)
        konumlar.append(orta)
        print(a, b, orta, file=sys.stderr)
    return konumlar, yasak


def dogrula(plan, yasak):
    for arac in plan["araclar"]:
        km = 0
        for d in arac["duraklar"]:
            yol = d["yol_cizgisi"]
            if not yol or any(frozenset(map(tuple, k)) in yasak for k in pairwise(yol[1:-1])):
                raise ValueError(f"Eksik veya kapalı yol: {d['nokta_id']}")
            km += sum(kus_ucusu_km(*k) for k in pairwise(yol))
        if abs(km - arac["toplam_km"]) > 0.02:
            raise ValueError(f"Çizgi ve rota uzunluğu uyuşmuyor: {arac['arac_id']}")


def olc():
    ag_yukle()
    for kod in ("s1", "s2", "s3"):
        dosya = next((DATA / "senaryolar").glob(kod + "-*.json"))
        s = Senaryo.model_validate_json(dosya.read_bytes())
        acik = s.model_copy(update={"kapali_yollar": []})
        kapali, yasak = kapanmalar(acik, s.kapali_yollar)
        for tekrar in range(1, 4):
            for yontem in ("basit", "optimize"):
                for model in (("katsayi", "sokak") if tekrar % 2 else ("sokak", "katsayi")):
                    sokak = model == "sokak"
                    basla = perf_counter()
                    h = SokakHaritasi(acik, kapali) if sokak else Harita(s)
                    plan = plan_uret(acik if sokak else s, yontem, h)
                    ms = round((perf_counter() - basla) * 1000, 2)
                    if sokak:
                        dogrula(plan, yasak)
                    yield dict(senaryo=kod, tekrar=tekrar, yontem=yontem, model=model,
                               toplam_ms=ms, **plan["metrikler"])


if __name__ == "__main__":
    for i, satir in enumerate(olc()):
        if i == 0:
            tablo = csv.DictWriter(sys.stdout, fieldnames=satir, lineterminator="\n")
            tablo.writeheader()
        tablo.writerow(satir)
        sys.stdout.flush()
