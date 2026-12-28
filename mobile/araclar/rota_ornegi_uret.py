"""Telefondaki internetsiz rota hesabı (#95) için karşılaştırma örnekleri üretir.

Sunucunun planlama motoruyla S1 ve S3'te plan yapar, rotaların üzerindeki sokakları kapatır ve
sunucunun yeni rotasını kaydeder. Kotlin testi (CevrimdisiRotaTest) aynı girdiyle aynı sonucu bekler.

    cd backend && python ../mobile/araclar/rota_ornegi_uret.py
"""
import json
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(KOK / "backend"))

from app import planlama  # noqa: E402
from app.models import Senaryo  # noqa: E402
from app.planlama import rota as rota_modulu  # noqa: E402
from app.planlama.rota import TAM_COZUM_SINIRI  # noqa: E402

CIKTI = KOK / "mobile/app/src/test/resources/rota/sunucu-ornekleri.json"


def ornekler(dosya: str, teslim_sayisi: int) -> list[dict]:
    veri = json.loads((KOK / "data/senaryolar" / dosya).read_text(encoding="utf-8"))
    senaryo = Senaryo(**veri)
    plan = planlama.plan_uret(senaryo, "optimize")
    sonuc = []
    for rota in plan["araclar"]:
        duraklar = rota["duraklar"]
        if not 2 <= len(duraklar) <= TAM_COZUM_SINIRI:
            continue
        teslim = [rota["arac_id"], duraklar[0]["nokta_id"]] if teslim_sayisi else None
        bacak = duraklar[1]["yol_cizgisi"]
        a, b = bacak[len(bacak) // 2 - 1], bacak[len(bacak) // 2]
        kapanan = [round((a[0] + b[0]) / 2, 6), round((a[1] + b[1]) / 2, 6)]
        kopya = json.loads(json.dumps(plan))
        teslimler = {tuple(teslim)} if teslim else set()
        degisen = planlama.yeniden_planla_sokak(senaryo, kopya, list(senaryo.kapali_sokaklar), [kapanan], teslimler)
        sonra = next(r for r in kopya["araclar"] if r["arac_id"] == rota["arac_id"])
        sonuc.append({"senaryo": dosya, "arac_id": rota["arac_id"], "onceki_kapali": senaryo.kapali_sokaklar,
                      "yeni_kapali": [kapanan], "teslim_edilen": [teslim[1]] if teslim else [],
                      "once": rota, "sonra": sonra, "degisti": rota["arac_id"] in degisen})
    return sonuc


if __name__ == "__main__":
    rota_modulu.COZUCU_SURESI_SN = 5.0
    hepsi = ornekler("s1-temel.json", 0) + ornekler("s3-yol-kapanmasi.json", 1)
    CIKTI.write_text(json.dumps(hepsi, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(hepsi)} örnek, {sum(o['degisti'] for o in hepsi)} tanesinde rota değişti → {CIKTI.relative_to(KOK)}")
