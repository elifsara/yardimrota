#!/usr/bin/env python3
"""T4: cihaz günlüklerini sunucudaki kayıtlarla karşılaştırır."""
import argparse
import csv
import re
import sqlite3
import subprocess
from collections import Counter
from contextlib import closing
from pathlib import Path

VARSAYILAN_DB = Path(__file__).resolve().parents[2] / "backend" / "yardimrota.db"
TURLER = ("ihtiyac", "yol_kapanmasi", "teslimat")
SATIR = re.compile(r"\b(\w+) t=\d+\s+(.*)")


def kayitlari_oku(satirlar):
    kayitlar, iletimler, retler = Counter(), Counter(), set()
    for satir in satirlar:
        eslesme = SATIR.search(satir)
        if not eslesme:
            continue
        ad, detay = eslesme.groups()
        alan = dict(k.split("=", 1) for k in detay.split() if "=" in k)
        tur, _, olay = ad.rpartition("_")
        if ad == "kayit_reddedildi":
            tur = alan.get("tur", "").lower()
        if tur not in TURLER or olay not in ("kaydedildi", "iletildi", "reddedildi"):
            continue
        if not alan.get("id"):
            raise ValueError(f"{ad} olayında kayıt kimliği eksik.")
        anahtar = (tur, alan["id"])
        if olay == "kaydedildi":
            kayitlar[anahtar] += 1
        elif olay == "iletildi":
            iletimler[anahtar] += 1
        else:
            retler.add(anahtar)
    return kayitlar, iletimler, retler


def sunucuyu_oku(yol, kimlikler):
    bulunan, teslimler = Counter(), Counter()
    with closing(sqlite3.connect(Path(yol).resolve().as_uri() + "?mode=ro", uri=True)) as db:
        db.execute("BEGIN")
        liste = sorted(kimlikler)
        for i in range(0, len(liste), 500):
            parca = liste[i:i + 500]
            soru = ",".join("?" * len(parca))
            bulunan.update(db.execute(
                f"SELECT tur, cihaz_kayit_id FROM saha_kayitlari WHERE cihaz_kayit_id IN ({soru})", parca))
            teslimler.update(k for k, in db.execute(
                f"SELECT cihaz_kayit_id FROM teslimatlar WHERE cihaz_kayit_id IN ({soru})", parca))
    return bulunan, teslimler


def say(satirlar, db, beklenen):
    kayitlar, iletimler, retler = kayitlari_oku(satirlar)
    kimlikler = Counter(k for _, k in kayitlar)
    bulunan, teslimler = sunucuyu_oku(db, kimlikler)
    tablo, hatalar = [], []
    for tur in TURLER:
        grup = [a for a in kayitlar if a[0] == tur]
        if not grup and not beklenen[tur]:
            continue
        sayac = Counter()
        for a in grup:
            k = a[1]
            n = bulunan[a]
            sayac["cihaz"] += kayitlar[a]
            sayac["sunucu"] += n
            sayac["yineli_iletim"] += max(0, iletimler[a] - 1)
            sorunlar = []
            if kayitlar[a] > 1:
                sorunlar.append("cihazda tekrar")
            if kimlikler[k] > 1 or any(bulunan[t, k] for t in TURLER if t != tur):
                sorunlar.append("tür çakışması")
            if not n:
                sayac["eksik"] += 1
                sorunlar.append("sunucuda yok" if iletimler[a] else "iletim doğrulanamadı")
            if n > 1:
                sayac["sunucu_tekrar"] += n - 1
                sorunlar.append("sunucuda tekrar")
            if a in retler:
                sayac["ret"] += 1
                sorunlar.append("sunucu reddetti")
            if tur == "teslimat" and teslimler[k] != 1:
                sayac["teslim_hatasi"] += 1
                sorunlar.append(f"teslimatlar tablosunda {teslimler[k]} satır")
            if sorunlar:
                sayac["hata"] += 1
                hatalar.append(f"{tur} {k}: " + ", ".join(sorunlar))
        hedef = beklenen[tur]
        tablo.append(dict(tur=tur, beklenen=hedef, cihaz=sayac["cihaz"], benzersiz=len(grup),
                          sunucu=sayac["sunucu"], eksik=sayac["eksik"],
                          cihaz_tekrar=sayac["cihaz"] - len(grup), sunucu_tekrar=sayac["sunucu_tekrar"],
                          yineli_iletim=sayac["yineli_iletim"], ret=sayac["ret"],
                          teslim_hatasi=sayac["teslim_hatasi"],
                          sonuc="Geçti" if len(grup) == hedef and not sayac["hata"] else "Kaldı"))
    return tablo, hatalar


def raporla(tablo, hatalar, csv_yolu):
    toplam = {k: sum(r[k] for r in tablo) for k in tablo[0] if k not in ("tur", "sonuc")}
    gecti = all(r["sonuc"] == "Geçti" for r in tablo)
    satirlar = [*tablo, dict(tur="toplam", **toplam, sonuc="Geçti" if gecti else "Kaldı")]
    print("| Tür | Hedef | Cihaz | Benzersiz | Sunucu | Eksik | Cihaz tekrar | Sunucu tekrar | Yineli iletim | Ret | Teslim hatası | Sonuç |")
    print("|---|" + "---:|" * (len(tablo[0]) - 2) + "---|")
    for r in satirlar:
        print("| " + " | ".join(map(str, r.values())) + " |")
    for sorun in hatalar:
        print(sorun)
    if csv_yolu:
        with open(csv_yolu, "x", encoding="utf-8-sig", newline="") as f:
            yaz = csv.DictWriter(f, fieldnames=tablo[0])
            yaz.writeheader()
            yaz.writerows(satirlar)
    return gecti


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("seri", nargs="*", help="Saha ve/veya şoför cihaz seri numarası")
    ap.add_argument("--gunluk", action="append", type=Path, help="Kaydedilmiş logcat dosyası (tekrarlanabilir)")
    ap.add_argument("--temizle", action="store_true", help="Seçili cihazların logcat geçmişini temizle")
    ap.add_argument("--db", type=Path, default=VARSAYILAN_DB)
    ap.add_argument("--csv", type=Path, help="Yeni CSV dosyası")
    ap.add_argument("--beklenen", type=int, default=20, help="Üç tür için toplam hedef (varsayılan 20)")
    ap.add_argument("--yol", type=int, default=0, help="Toplam içindeki kapanma sayısı")
    ap.add_argument("--teslimat", type=int, default=0, help="Toplam içindeki teslimat sayısı")
    arg = ap.parse_args()
    hedef = dict(ihtiyac=arg.beklenen - arg.yol - arg.teslimat,
                 yol_kapanmasi=arg.yol, teslimat=arg.teslimat)
    if arg.beklenen <= 0 or min(hedef.values()) < 0:
        ap.error("Toplam pozitif olmalı. Kapanma ve teslimat sayıları toplamı aşamaz veya negatif olamaz.")
    if arg.gunluk and (arg.seri or arg.temizle):
        ap.error("Dosya okurken telefon veya --temizle kullanılamaz.")
    if len(set(arg.seri)) != len(arg.seri):
        ap.error("Aynı cihaz iki kez belirtildi.")
    try:
        if arg.gunluk:
            satirlar = [s for p in arg.gunluk for s in p.read_text(encoding="utf-8-sig").splitlines()]
        else:
            from t3_olc import ADB, ETIKET, adb
            if not arg.seri:
                subprocess.run([ADB, "devices", "-l"], check=True)
                return 0
            if arg.temizle:
                for seri in arg.seri:
                    adb(seri, "logcat", "-c")
                print("Logcat temizlendi. Deneme hedefi:", hedef)
                return 0
            satirlar = [s for seri in arg.seri
                        for s in adb(seri, "logcat", "-d", "-v", "raw", "-s", f"{ETIKET}:I").splitlines()]
        tablo, hatalar = say(satirlar, arg.db, hedef)
        return 0 if raporla(tablo, hatalar, arg.csv) else 1
    except (OSError, ValueError, sqlite3.Error, subprocess.CalledProcessError) as hata:
        ap.error(str(hata))


if __name__ == "__main__":
    raise SystemExit(main())
