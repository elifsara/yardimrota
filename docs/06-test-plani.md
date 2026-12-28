# 06 · Test planı

Rua, S1–S3 için **basit plan** ve **optimize plan** sonuçlarını ayrı kaydeder. T2 yalnızca S1 ve S3'ü kapsar. T3 ve T4 mobil uygulamada ölçülür.

| Test | Ölçülen değer | Kabul sınırı | Yöntem | Sorumlu |
|---|---|---|---|---|
| T1 | Karşılanan talep (%) | Optimize planda ≥ %90 (3 senaryonun ortalaması); S2'de kritik noktalar %100 | `POST /planlar` sonucu metrikleri | Rua + Rümeysa |
| T2 | Kritik noktaların ortalama teslim süresi (K6) | S1 ve S3'te basit plana göre ≥ %20 kısa. Bütün noktaların ortalaması ikincil gösterge olarak tabloya yazılır. S2'de süre karşılaştırılmaz (kritik talep T1'de) | Aynı senaryo, 10 tekrar, ortalama. `POST /planlar` metriklerinden (`kritik_ortalama_teslim_dk`) | Rua + Rümeysa |
| T3 | Yeniden planlama süresi | Yol kapanması bildiriminden yeni rotanın şoför ekranında görünmesine ≤ 10 sn | S1, iki telefon, `mobile/araclar/t3_olc.py` (bkz. mobil README "T3 ölçümü") | Rua + Kübra + Elif |
| T4 | Çevrimdışı kayıt bütünlüğü | Uçak modunda girilen 20 kaydın 20'si sunucuya **bir kez** ulaşır | Uçak modu → kayıt → bağlantı → sunucuda sayım | Elif + Kübra + Rua |
| T5 (isteğe bağlı) | Çözüm süresi | S1–S3'te ≤ 30 sn | Zamanlayıcı | Rümeysa |

## T1 ve T2 sonuçları · sokak ağı (K9) · 28 Aralık 2026

Karar K9 ile S1–S3 gerçek sokak ağına geçti: mesafeler OpenStreetMap sokaklarından hesaplanır, S3'ün dört kapalı yolu konumla verilir. Sokak ağında tek çıkışı kalan D1 deposu ile yola uzak D2, D3, N13 ve N18 birkaç yüz metre kaydırıldı (bkz. [data/README](../data/README.md)). Aşağıdaki sonuçlar resmî sonuçlardır; kuş uçuşu × 1,3 ile alınan ilk ölçüm aşağıda karşılaştırma için duruyor.

**T1 geçti.** Optimize planın karşıladığı talep üç senaryonun ortalamasında %90. S2'de iki yöntem de toplam talebin %70'ini karşılarken kritik talebin karşılanma oranı basit planda %46,4, optimize planda %100.

**T2 geçti.** Kritik noktalara ortalama teslim S1'de %62,6, S3'te %61,1 kısaldı. Tüm noktaların ortalama teslim süresi S1'de 1,7 dk, S3'te 2,3 dk uzadı.

| Senaryo | Basit (dk) | Optimize (dk) | Kazanç (%) |
|---|---|---|---|
| S1 | 44,1 | 16,5 | 62,6 |
| S3 | 41,6 | 16,2 | 61,1 |

| Senaryo | Yöntem | Karşılanan talep % | Kritik nokta % | Ort. teslim (dk) | En uzun teslim (dk) | Toplam km | Çözüm süresi (sn) |
|---|---|---|---|---|---|---|---|
| S1 | Basit | 100 | 100,0 | 30,7 | 86,3 | 85,2 | 1,2 |
| S1 | Optimize | 100 | 100,0 | 32,4 | 69,7 | 73,1 | 6,2 |
| S2 | Basit | 70 | 46,4 | 18,4 | 39,7 | 36,6 | 1,0 |
| S2 | Optimize | 70 | 100,0 | 52,7 | 122,7 | 117,7 | 6,2 |
| S3 | Basit | 100 | 100,0 | 31,1 | 83,8 | 88,6 | 1,4 |
| S3 | Optimize | 100 | 100,0 | 33,4 | 81,7 | 83,5 | 6,5 |

Her değer 10 tekrarın ortalamasıdır; 10 tekrar her senaryoda birebir aynı çıktı. Çözüm süresine sokak mesafelerinin hesabı dahildir (T5 sınırı 30 sn). [60 ölçümün ham verisi](../data/t1-t2-sokak.csv), betik aynı: `data/t1_t2.py`.

![Sokak ağında talep karşılama ve kritik teslim süreleri](../data/t1-t2.png)

## İlk ölçüm: kuş uçuşu × 1,3 · 27 Aralık 2026

K9'dan önceki mesafe hesabıyla, eski konumlarla. Karşılaştırma için saklanır.

**T1 geçti.** Optimize planın karşıladığı talep üç senaryonun ortalamasında tam %90 oldu. Basit plan da bu orana ulaştı. Fark stok kıtlığında ortaya çıktı. S2'de iki yöntem de toplam talebin %70'ini karşılarken kritik talebin karşılanma oranı %35,7'den %100'e çıktı.

**T2 geçti.** Her iki yöntem de S1 ve S3'te her tekrarda aynı beş kritik noktaya ulaştı. Kritik noktalara teslim hızlanırken tüm noktaların ortalama teslim süresi S1'de 1,9 dk, S3'te 1,6 dk uzadı. S2'de iki yöntemin ulaştığı noktalar farklı olduğundan süreleri karşılaştırmadık.

| Senaryo | Basit (dk) | Optimize (dk) | Kazanç (%) |
|---|---|---|---|
| S1 | 39,5 | 11,7 | 70,4 |
| S3 | 38,2 | 16,8 | 56,0 |

![İlk ölçümde talep karşılama ve kritik teslim süreleri](../data/t1-t2-ilk.png)

### Tüm noktalar için sonuçlar

| Senaryo | Yöntem | Karşılanan talep % | Kritik nokta % | Ort. teslim (dk) | En uzun teslim (dk) | Toplam km | Çözüm süresi (sn) |
|---|---|---|---|---|---|---|---|
| S1 | Basit | 100 | 100 | 27,4 | 63,1 | 60,9 | <0,01 |
| S1 | Optimize | 100 | 100 | 29,3 | 59,0 | 58,9 | 5,013 |
| S2 | Basit | 70 | 35,7 | 18,3 | 36,8 | 36,0 | <0,01 |
| S2 | Optimize | 70 | 100 | 46,2 | 108,6 | 96,7 | 5,016 |
| S3 | Basit | 100 | 100 | 28,4 | 89,4 | 71,1 | <0,01 |
| S3 | Optimize | 100 | 100 | 30,0 | 62,2 | 63,3 | 5,014 |

Tablodaki her değer 10 tekrarın ortalamasıdır. Kritik nokta yüzdesi, kritik talebin kg cinsinden karşılanan payıdır. Teslim sürelerine yalnızca malzeme alan noktalar girer. Çözüm süresi sunucunun bildirdiği hesaplama süresidir.

### Ölçümü tekrarlama

Backend sürümü `b12a851`. [Ölçüm betiği](../data/t1_t2.py) FastAPI TestClient ve geçici veritabanıyla üç senaryoyu yükler. Her senaryoda iki yöntem için onar kez `POST /planlar` çağırır. [60 ölçümün ham verisi](../data/t1-t2.csv) karşılaştırma için saklanır.

Optimize plan için arama süresi 5 saniyeyle sınırlıdır. [İkinci bilgisayardaki ölçümde](https://github.com/elifsara/yardimrota/pull/48#pullrequestreview-6523255080) S1 ve S3 sonuçları aynı çıktı. S2’de optimize planın ortalama teslim süresi 46,2 yerine 44,5 dakika, toplam mesafesi 96,7 yerine 84,3 km oldu. S2’nin talep karşılama oranları değişmedi. S2 süreleri T2 hesabına girmediği için iki testin sonucu da aynı kaldı.

Backend bağımlılıkları kuruluysa depo kökünde PowerShell ile yeni bir çıktı alın.

```powershell
backend/.venv/Scripts/python.exe data/t1_t2.py | Set-Content -Encoding ascii t1-t2-yeni.csv
```

## T3 ve T4 öncesi yerel sunucu provası · 28 Aralık 2026

[Prova betiği](../data/sunucu_provasi.py) S1 senaryosunu geçici SQLite dosyalarında çalıştırır. Depo kökünde PowerShell ile yeni bir ölçüm alınabilir.

```powershell
backend/.venv/Scripts/python.exe data/sunucu_provasi.py | Set-Content -Encoding ascii sunucu-prova-yeni.csv
```

- **Rota güncellemesi.** Aynı başlangıç planının bağımsız kopyalarında A1 güzergâhındaki 10 farklı sokak parçası tek tek kapatıldı. Her denemede sürüm 1'den 2'ye çıktı, duraklar korundu ve yeni yol çizgisi kapalı parçadan geçmedi. FastAPI TestClient ile kapanma isteğinin başlangıcından güncel rotanın alınmasına kadar geçen süre [10 denemede](../data/sunucu-prova.csv) ortalama 2,310 saniye, en fazla 2,897 saniyeydi. Telefon bağlantısı, sürüm sorgulama aralığı ve çizim süresi bu ölçüme dahil değildir.
- **Yeniden gönderim.** Bir veritabanında 20 ihtiyaç, diğerinde 18 ihtiyaç, 1 yol kapanması ve 1 teslimat kaydı işlendi. İlk işlem süreci sonlandıktan sonra yeni bir süreç aynı dosyaları açıp kayıtları aynı kimliklerle ters sırada gönderdi. İki grupta da 20 ilk istek `201 islendi`, 20 tekrar `200 zaten_islendi` döndürdü. Her grupta 20 benzersiz satır kaldı. Karma gruptaki teslimat sayısı bir olarak kaldı.

Bu prova cihazdaki kayıt kuyruğunu ve gerçek çevrimdışı gönderimi sınamaz.

## T4 sonucu · telefon · 28 Aralık 2026

**T4 geçti.** Samsung Galaxy A24 (Android 16), uygulama debug sürümü, sunucu aynı bilgisayarda (USB ile `adb reverse`), S1.

1. Telefon uçak moduna alındı, saha ekranından N01–N04'e beşer kez, toplam **20 ihtiyaç kaydı** girildi. Üst çubuk "20 kayıt gönderilmeyi bekliyor" gösterdi, sunucuda 0 kayıt vardı.
2. Uçak modu kapatılınca **4 sn** içinde 20 kaydın hepsi sunucuya ulaştı, üst çubuk "Bekleyen kayıt yok" oldu.
3. `mobile/araclar/t4_say.py`: telefonda 20 benzersiz kimlik, sunucuda 20, **eksik 0, tekrar 0**.
4. Sunucu kapatılıp aynı veritabanıyla açıldı, aynı 20 kayıt yeniden gönderildi: 20'si de `200 zaten_islendi`, sunucudaki kayıt sayısı 20 kaldı.
5. Her noktada son girilen değer geçerli (N01 212, N02 219, N03 226, N04 233 kişi).

Kayıtlar arayüzden `adb` dokunuşlarıyla girildi; uçak modu `cmd connectivity airplane-mode` ile açılıp kapatıldı.

![Uçak modunda 20 kayıt bekliyor](ekran-goruntuleri/t4-telefon-bekliyor.jpg)

T3 ön denemesinde yeni rota telefonda 4,1 saniyede göründü. [#70](https://github.com/elifsara/yardimrota/issues/70) için S1'de iki telefonla 10 geçerli ölçüm yapılacak. Yalnızca aktif rotayı değiştiren kapanmalar sayılacak. Ortalama ve en uzun süre raporlanacak.
