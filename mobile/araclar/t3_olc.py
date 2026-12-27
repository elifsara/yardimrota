#!/usr/bin/env python3
"""T3 ölçümü: yol kapanması bildiriminden yeni rotanın şoför ekranında görünmesine geçen süre.

İki telefon USB (veya kablosuz adb) ile bilgisayara bağlı olmalı. Kullanım:

    python araclar/t3_olc.py                    # telefonları listeler
    python araclar/t3_olc.py SAHA_SERI SOFOR_SERI --temizle   # denemeden önce eski kayıtları sil
    python araclar/t3_olc.py SAHA_SERI SOFOR_SERI             # denemeden sonra sonuçları hesapla

Seri numaraları `adb devices` çıktısındaki ilk sütundur. Telefonların saatleri bilgisayara göre
ölçülüp düzeltilir; telefon saatleri farklı olsa da süre doğru çıkar. Olaylar: mobile OlcumKaydi.kt.
"""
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


def eslestir(saha, sofor):
    """Her bildirim için: (kaydedildi, iletildi veya None, ekranda veya None)."""
    kayitlar = [o for o in saha if o[0] == "yol_kapanmasi_kaydedildi"]
    iletimler = {re.search(r"id=(\S+)", o[2]).group(1): o for o in saha if o[0] == "yol_kapanmasi_iletildi"}
    ekranda = sorted(o for o in sofor if o[0] == "yeni_rota_ekranda")
    sonuc = []
    for i, k in enumerate(kayitlar):
        sonraki = kayitlar[i + 1][1] if i + 1 < len(kayitlar) else float("inf")
        kid = re.search(r"id=(\S+)", k[2]).group(1)
        rota = next((e for e in sorted(ekranda, key=lambda e: e[1]) if k[1] <= e[1] < sonraki), None)
        sonuc.append((k, iletimler.get(kid), rota))
    return sonuc


def main():
    if len(sys.argv) < 3:
        print(subprocess.run([ADB, "devices", "-l"], capture_output=True, text=True).stdout)
        print(__doc__)
        return
    saha_seri, sofor_seri = sys.argv[1], sys.argv[2]
    if "--temizle" in sys.argv:
        for s in {saha_seri, sofor_seri}:
            adb(s, "logcat", "-c")
        print("Eski kayıtlar silindi. Şoför ekranında aracı seçin, sonra saha ekranından yolu kapatın.")
        return
    fark_saha, fark_sofor = saat_farki_ms(saha_seri), saat_farki_ms(sofor_seri)
    print(f"Saat farkı (telefon - bilgisayar): saha {fark_saha:+.0f} ms, şoför {fark_sofor:+.0f} ms")
    sonuclar = eslestir(olaylar(saha_seri, fark_saha), olaylar(sofor_seri, fark_sofor))
    if not sonuclar:
        sys.exit("Saha telefonunda yol kapanması kaydı yok. Deneme yapıldı mı, doğru telefon mu?")
    sureler = []
    print(f"\n{'#':>2}  {'gönderim':>9}  {'T3':>7}  sonuç")
    for n, (kayit, iletim, rota) in enumerate(sonuclar, 1):
        gonderim = f"{(iletim[1] - kayit[1]) / 1000:.1f} sn" if iletim else "yok"
        if rota:
            sure = (rota[1] - kayit[1]) / 1000
            sureler.append(sure)
            print(f"{n:>2}  {gonderim:>9}  {sure:5.1f} sn  {'geçti' if sure <= HEDEF_SN else 'KALDI'}  ({rota[2]})")
        else:
            print(f"{n:>2}  {gonderim:>9}  {'-':>7}  yeni rota gelmedi (şoför ekranı açık mıydı, rota değişti mi?)")
    if sureler:
        print(f"\n{len(sureler)} ölçüm · ortanca {statistics.median(sureler):.1f} sn · en kötü {max(sureler):.1f} sn"
              f" · hedef ≤ {HEDEF_SN:.0f} sn")


if __name__ == "__main__":
    main()
