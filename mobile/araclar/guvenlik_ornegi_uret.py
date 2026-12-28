"""Telefondaki güvensiz durak hesabı (CevrimdisiRota.duraklariDegistir) için sunucudan örnek üretir (#109).

Sunucunun `nokta_guvenligi` fonksiyonuyla S1 ve S3'te her aracın ikinci durağı güvensiz, sonra yeniden güvenli
bildirilir; S3'te ilk durak teslim edilmiş sayılır. Çıktı: app/src/test/resources/rota/guvenlik-ornekleri.json

    cd backend && python ../mobile/araclar/guvenlik_ornegi_uret.py [çıktı dosyası]
"""
import json
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path.cwd()))
CIKTI = Path(sys.argv[1]) if len(sys.argv) > 1 else KOK / "mobile/app/src/test/resources/rota/guvenlik-ornekleri.json"

from app import planlama  # noqa: E402
from app.models import Senaryo  # noqa: E402
from app.planlama import rota as rota_modulu  # noqa: E402


def ornekler(dosya: str, teslim_sayisi: int) -> list[dict]:
    senaryo = Senaryo(**json.loads((Path.cwd().parent / "data/senaryolar" / dosya).read_text(encoding="utf-8")))
    plan = planlama.plan_uret(senaryo, "optimize")
    sonuc = []
    for rota in plan["araclar"]:
        duraklar = rota["duraklar"]
        if len(duraklar) < 3:
            continue
        teslim = {(rota["arac_id"], duraklar[0]["nokta_id"])} if teslim_sayisi else set()
        nokta = duraklar[1]["nokta_id"]
        kopya = json.loads(json.dumps(plan))
        planlama.nokta_guvenligi(senaryo, kopya, nokta, False, teslim)
        sonra = next(r for r in kopya["araclar"] if r["arac_id"] == rota["arac_id"])
        planlama.nokta_guvenligi(senaryo, kopya, nokta, True, teslim)
        geri = next(r for r in kopya["araclar"] if r["arac_id"] == rota["arac_id"])
        sonuc.append({"senaryo": dosya, "arac_id": rota["arac_id"], "kapali": senaryo.kapali_sokaklar,
                      "teslim_edilen": [n for _, n in teslim], "guvensiz": nokta,
                      "once": rota, "sonra": sonra, "geri": geri})
    return sonuc


if __name__ == "__main__":
    rota_modulu.COZUCU_SURESI_SN = 5.0
    hepsi = ornekler("s1-temel.json", 0) + ornekler("s3-yol-kapanmasi.json", 1)
    CIKTI.write_text(json.dumps(hepsi, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(hepsi)} örnek → {CIKTI}")
