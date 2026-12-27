#!/usr/bin/env python3
"""T4 sayımı: uçak modunda girilen ihtiyaç kayıtlarının sunucuya tam bir kez ulaşıp ulaşmadığı.

Saha telefonu USB (veya kablosuz adb) ile bağlı olmalı; sunucu aynı bilgisayarda çalışmalı. Kullanım:

    python araclar/t4_say.py                         # telefonları listeler
    python araclar/t4_say.py SAHA_SERI --temizle     # denemeden önce eski ölçüm kayıtlarını sil
    python araclar/t4_say.py SAHA_SERI               # bağlantı geri geldikten sonra say

Sunucu veritabanı varsayılan olarak backend/yardimrota.db; başkasıysa --db YOL verilir.
Beklenen kayıt sayısı varsayılan 20; değiştirmek için --beklenen N.

Telefonun ölçüm günlüğündeki `ihtiyac_kaydedildi` kimlikleri (OlcumKaydi.kt) sunucunun
saha_kayitlari tablosuyla eşleştirilir. Sunucu aynı cihaz_kayit_id'yi ikinci kez işlemediği için
"tekrar" iki biçimde sayılır: aynı kimliğin birden çok kez iletilmesi (sunucu 200 döner, zararsız)
ve telefonda beklenenden fazla kayıt oluşması (ör. kaydet düğmesine iki kez basılması).
"""
import argparse
import re
import sqlite3
import subprocess
import sys
from collections import Counter
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from t3_olc import ADB, adb, olaylar  # noqa: E402

VARSAYILAN_DB = Path(__file__).resolve().parents[2] / "backend" / "yardimrota.db"


def kimlik(ayrinti):
    m = re.search(r"id=(\S+)", ayrinti)
    return m.group(1) if m else None


def sunucudaki_kimlikler(db_yolu, kimlikler):
    if not Path(db_yolu).exists():
        sys.exit(f"Sunucu veritabanı yok: {db_yolu}. Sunucu bu bilgisayarda mı çalışıyor? --db ile yol verin.")
    db = sqlite3.connect(f"file:{db_yolu}?mode=ro", uri=True)
    try:
        bulunan = set()
        liste = list(kimlikler)
        for i in range(0, len(liste), 500):
            parca = liste[i:i + 500]
            soru = ",".join("?" * len(parca))
            bulunan |= {r[0] for r in db.execute(
                f"SELECT cihaz_kayit_id FROM saha_kayitlari WHERE tur = 'ihtiyac' AND cihaz_kayit_id IN ({soru})",
                parca)}
        return bulunan
    finally:
        db.close()


def say(olay_listesi, sunucuda, beklenen):
    """Sayım sonucunu sözlük olarak döner; ekrana yazma ayrı tutulur ki test edilebilsin."""
    olusan = [kimlik(o[2]) for o in olay_listesi if o[0] == "ihtiyac_kaydedildi"]
    iletim = Counter(kimlik(o[2]) for o in olay_listesi if o[0] == "ihtiyac_iletildi")
    reddedilen = [kimlik(o[2]) for o in olay_listesi if o[0] == "kayit_reddedildi" and "tur=IHTIYAC" in o[2]]
    benzersiz = set(olusan)
    eksik = sorted(benzersiz - sunucuda)
    return {
        "olusan": len(olusan),
        "benzersiz": len(benzersiz),
        "sunucuda": len(benzersiz & sunucuda),
        "eksik": eksik,
        "iletilmedi": sorted(k for k in eksik if k not in iletim),
        "reddedilen": sorted(set(reddedilen)),
        "yineli_iletim": sorted(k for k, n in iletim.items() if n > 1),
        "fazla": max(0, len(benzersiz) - beklenen),
        "gecti": len(benzersiz) == beklenen and not eksik and len(olusan) == len(benzersiz),
    }


def main():
    ap = argparse.ArgumentParser(add_help=False)
    ap.add_argument("seri", nargs="?")
    ap.add_argument("--temizle", action="store_true")
    ap.add_argument("--db", default=str(VARSAYILAN_DB))
    ap.add_argument("--beklenen", type=int, default=20)
    ap.add_argument("-h", "--help", action="store_true")
    arg = ap.parse_args()
    if not arg.seri or arg.help:
        print(subprocess.run([ADB, "devices", "-l"], capture_output=True, text=True).stdout)
        print(__doc__)
        return
    if arg.temizle:
        adb(arg.seri, "logcat", "-c")
        print(f"Eski kayıtlar silindi. Uçak modunu açın, {arg.beklenen} ihtiyaç kaydı girin, "
              "uçak modunu kapatın ve 'Güncel' yazısını bekleyin.")
        return
    olay_listesi = olaylar(arg.seri, 0)
    s = say(olay_listesi, sunucudaki_kimlikler(arg.db, {kimlik(o[2]) for o in olay_listesi
                                                          if o[0] == "ihtiyac_kaydedildi"}), arg.beklenen)
    if not s["olusan"]:
        sys.exit("Telefonda ihtiyaç kaydı yok. Deneme yapıldı mı, doğru telefon mu, --temizle'den sonra mı?")
    print(f"Telefonda oluşan ihtiyaç kaydı : {s['olusan']} ({s['benzersiz']} benzersiz kimlik, beklenen {arg.beklenen})")
    print(f"Sunucuda bulunan             : {s['sunucuda']}")
    print(f"Eksik                        : {len(s['eksik'])}")
    for k in s["eksik"]:
        neden = "hiç iletilmedi (bağlantı geldi mi?)" if k in s["iletilmedi"] else "iletildi ama sunucuda yok"
        if k in s["reddedilen"]:
            neden = "sunucu reddetti (4xx, uygulamadaki kırmızı şeride bakın)"
        print(f"  - {k}: {neden}")
    print("Tekrar (sunucuda)            : 0 (cihaz_kayit_id birincil anahtar)")
    print(f"Aynı kimliğin yineli iletimi : {len(s['yineli_iletim'])} (sunucu ikinci kez işlemedi)")
    if s["fazla"]:
        print(f"Beklenenden fazla kayıt      : {s['fazla']} (aynı kayıt iki kez mi girildi?)")
    print(f"\nT4: {'geçti' if s['gecti'] else 'KALDI'} · ölçüt {arg.beklenen} benzersiz kayıt, 0 eksik, 0 tekrar")


if __name__ == "__main__":
    main()
