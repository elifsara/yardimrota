#!/usr/bin/env python3
"""T3 ölçümü: yol kapanması bildiriminden yeni rotanın şoför ekranında görünmesine geçen süre.

İki telefon USB (veya kablosuz adb) ile bilgisayara bağlı olmalı. Kullanım:

    python araclar/t3_olc.py                    # telefonları listeler
    python araclar/t3_olc.py SAHA_SERI SOFOR_SERI --temizle   # denemeden önce eski kayıtları sil
    python araclar/t3_olc.py SAHA_SERI SOFOR_SERI             # denemeden sonra sonuçları hesapla
    python araclar/t3_olc.py SAHA_SERI SOFOR_SERI --arac A1 --csv t3-s1-01.csv

Seri numaraları `adb devices` çıktısındaki ilk sütundur. Telefonların saatleri bilgisayara göre
ölçülüp düzeltilir; telefon saatleri farklı olsa da süre doğru çıkar. Olaylar: mobile OlcumKaydi.kt.
"""
import argparse
import csv
import os
import re
import shutil
import statistics
import subprocess
import sys
import time

ETIKET = "YardimRotaT3"
HEDEF_SN = 10.0
SATIR = re.compile(r"(\w+) t=(\d+)(.*)")


def adb_yolu():
    yol = shutil.which("adb")
    if yol:
        return yol
    for kok in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
                os.path.expanduser("~/Library/Android/sdk"), os.path.expanduser("~/AppData/Local/Android/Sdk")):
        if kok:
            aday = os.path.join(kok, "platform-tools", "adb.exe" if os.name == "nt" else "adb")
            if os.path.exists(aday):
                return aday
    sys.exit("adb bulunamadı. Android SDK platform-tools kurulu olmalı.")


ADB = adb_yolu()


def adb(seri, *arg):
    return subprocess.run([ADB, "-s", seri, *arg], capture_output=True, text=True, encoding="utf-8",
                          errors="replace", check=True).stdout


def saat_farki_ms(seri):
    """Telefon saati - bilgisayar saati (ms). 5 ölçümün en kısa gidiş-dönüşlüsü kullanılır."""
    en_iyi = None
    for _ in range(5):
        once = time.time() * 1000
        cikti = adb(seri, "shell", "date", "+%s%N").strip()
        sonra = time.time() * 1000
        if not cikti.isdigit():
            sys.exit(f"{seri}: telefon saati okunamadı ({cikti!r})")
        telefon = int(cikti[:13])
        gidis_donus = sonra - once
        fark = telefon - (once + sonra) / 2
        if en_iyi is None or gidis_donus < en_iyi[0]:
            en_iyi = (gidis_donus, fark)
    return en_iyi[1]


def olaylar(seri, fark):
    """[(olay, bilgisayar saatine göre ms, ayrıntı)]"""
    sonuc = []
    for satir in adb(seri, "logcat", "-d", "-v", "raw", "-s", f"{ETIKET}:I").splitlines():
        m = SATIR.search(satir)
        if m:
            sonuc.append((m.group(1), int(m.group(2)) - fark, m.group(3).strip()))
    return sonuc


def alan(olay, ad):
    return dict(parca.split("=", 1) for parca in olay[2].split() if "=" in parca).get(ad)


def eslestir(saha, sofor, arac=None):
    """Her bildirim için: (kaydedildi, iletildi veya None, ekranda veya None)."""
    kayitlar = sorted((o for o in saha if o[0] == "yol_kapanmasi_kaydedildi"), key=lambda o: o[1])
    iletimler = {alan(o, "id"): o for o in saha if o[0] == "yol_kapanmasi_iletildi" and alan(o, "id")}
    ekranda, gorulen = [], set()
    for o in sorted(sofor, key=lambda o: o[1]):
        if o[0] != "yeni_rota_ekranda" or alan(o, "kaynak") == "telsiz":
            continue
        anahtar = (alan(o, "plan"), alan(o, "surum"), alan(o, "arac"))
        if not all(anahtar) or anahtar in gorulen or (arac and anahtar[2] != arac):
            continue
        gorulen.add(anahtar)
        ekranda.append(o)
    sonuc = []
    for i, k in enumerate(kayitlar):
        sonraki = kayitlar[i + 1][1] if i + 1 < len(kayitlar) else float("inf")
        iletim = iletimler.get(alan(k, "id"))
        if iletim and not k[1] <= iletim[1] < sonraki:
            iletim = None
        rota = next((e for e in ekranda if k[1] <= e[1] < sonraki), None)
        sonuc.append((k, iletim, rota))
    return sonuc


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("saha", nargs="?")
    ap.add_argument("sofor", nargs="?")
    ap.add_argument("--temizle", action="store_true")
    ap.add_argument("--arac", help="Yalnızca bu aracın ekran olaylarını eşleştir")
    ap.add_argument("--csv", help="Denemeleri yeni bir CSV dosyasına yaz")
    args = ap.parse_args()
    if not args.saha and not args.sofor:
        print(subprocess.run([ADB, "devices", "-l"], capture_output=True, text=True).stdout)
        print(__doc__)
        return
    saha_seri, sofor_seri = args.saha, args.sofor
    if not sofor_seri or saha_seri == sofor_seri:
        ap.error("Saha ve şoför için iki farklı cihaz belirtin.")
    if args.temizle:
        for s in {saha_seri, sofor_seri}:
            adb(s, "logcat", "-c")
        print("Eski kayıtlar silindi. Şoför ekranında aracı seçin, sonra saha ekranından yolu kapatın.")
        return
    fark_saha, fark_sofor = saat_farki_ms(saha_seri), saat_farki_ms(sofor_seri)
    print(f"Saat farkı (telefon - bilgisayar): saha {fark_saha:+.0f} ms, şoför {fark_sofor:+.0f} ms")
    sonuclar = eslestir(olaylar(saha_seri, fark_saha), olaylar(sofor_seri, fark_sofor), args.arac)
    if not sonuclar:
        sys.exit("Saha telefonunda yol kapanması kaydı yok. Deneme yapıldı mı, doğru telefon mu?")
    try:
        raporla(sonuclar, args.csv)
    except FileExistsError:
        ap.error("CSV dosyası zaten var. Yeni bir dosya adı seçin.")


def raporla(sonuclar, csv_yolu=None):
    sureler, satirlar = [], []
    print(f"\n{'#':>2}  {'gönderim':>9}  {'T3':>7}  sonuç")
    for n, (kayit, iletim, rota) in enumerate(sonuclar, 1):
        gonderim_sn = (iletim[1] - kayit[1]) / 1000 if iletim else None
        gonderim = f"{gonderim_sn:.3f} sn" if iletim else "yok"
        sure = None
        if not iletim:
            durum = "iletim doğrulanamadı"
        elif not rota:
            durum = "yeni rota gelmedi"
        else:
            sure = (rota[1] - kayit[1]) / 1000
            sureler.append(sure)
            durum = "geçti" if sure <= HEDEF_SN else "KALDI"
        t3 = f"{sure:.3f}" if sure is not None else ""
        print(f"{n:>2}  {gonderim:>9}  {t3 + ' sn' if t3 else '-':>9}  {durum}", rota[2] if rota else "")
        satirlar.append([n, f"{gonderim_sn:.3f}" if iletim else "", t3, durum,
                         *(alan(rota, k) if rota else "" for k in ("plan", "surum", "arac"))])
    if csv_yolu:
        with open(csv_yolu, "x", newline="", encoding="utf-8") as dosya:
            tablo = csv.writer(dosya)
            tablo.writerow(["deneme", "gonderim_sn", "t3_sn", "durum", "plan", "surum", "arac"])
            tablo.writerows(satirlar)
    if sureler:
        print(f"\n{len(sureler)} ölçüm · ortalama {statistics.mean(sureler):.3f} sn"
              f" · ortanca {statistics.median(sureler):.3f} sn · en kötü {max(sureler):.3f} sn"
              f" · hedef ≤ {HEDEF_SN:.0f} sn")
    if len(sureler) < 10:
        print(f"10 ölçüm için en az {10 - len(sureler)} ek deneme gerekiyor.")


if __name__ == "__main__":
    main()
