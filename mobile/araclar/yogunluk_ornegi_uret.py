"""Telefondaki SokakHaritasi'nın yoğun sokak hesabı (#121) için sunucudan örnek üretir.

S1'de A1'in ikinci bacağındaki en uzun sokak yoğun sayılır; depo ve noktalar arası bütün km'ler yazılır.
Çıktı: app/src/test/resources/rota/yogunluk-ornekleri.json

    cd backend && python ../mobile/araclar/yogunluk_ornegi_uret.py [çıktı dosyası]
"""
import json
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path.cwd()))
CIKTI = Path(sys.argv[1]) if len(sys.argv) > 1 else KOK / "mobile/app/src/test/resources/rota/yogunluk-ornekleri.json"

from app import planlama  # noqa: E402
from app.models import Senaryo  # noqa: E402
from app.planlama import sokak  # noqa: E402

if __name__ == "__main__":
    senaryo = Senaryo(**json.loads((KOK / "data/senaryolar/s1-temel.json").read_text(encoding="utf-8")))
    plan = planlama.plan_uret(senaryo, "optimize")
    cizgi = plan["araclar"][0]["duraklar"][1]["yol_cizgisi"][1:-1]
    a, b = max(zip(cizgi, cizgi[1:]), key=lambda k: sokak.kus_ucusu_km(*k))
    yer = [(x + y) / 2 for x, y in zip(a, b)]
    harita = sokak.SokakHaritasi(senaryo, yogun_sokaklar=[yer])
    duz = sokak.SokakHaritasi(senaryo)
    idler = [*(d.id for d in senaryo.depolar), *(n.id for n in senaryo.ihtiyac_noktalari)]
    km = {f"{x}-{y}": round(harita.km(x, y), 6) for x in idler for y in idler if x != y}
    farkli = sum(abs(harita.km(*k.split("-")) - duz.km(*k.split("-"))) > 1e-9 for k in km)
    CIKTI.write_text(json.dumps({"yogun": [yer], "carpan": sokak.YOGUNLUK_CARPANI, "km": km}) + "\n", encoding="utf-8")
    print(f"{len(km)} çift, {farkli} tanesi yoğunluktan etkilendi → {CIKTI}")
