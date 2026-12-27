# Sokak ağı ve kuş uçuşu mesafe karşılaştırması

**28 Aralık 2026 · İP-5 · Ek deney**

S1'de optimize planın hesaplanan uzunluğu sokak ağıyla **%29,5 arttı**. Kritik teslim süresi 11,7 dakikadan 12,8 dakikaya çıktı. S2'de toplam yol kısaldı ancak kritik teslim süresi 5,1 dakika uzadı. İki model de optimize planda aynı talep oranlarını karşıladı.

Rota ve teslimat değerleri model tahminidir. Gerçek sürüş verisi olmadığı için hangi tahminin sahadaki süreye daha yakın olduğunu bu deneyle belirleyemiyoruz.

![İki mesafe modelinde toplam yol, ortalama ve kritik teslim süreleri](sokak-karsilastirma.png)

## Sonuçlar

Her hücrede önce **kuş uçuşu × 1,3**, ardından **sokak ağı** sonucu yer alır. Mesafe ve teslim süreleri üç tekrarın ortalaması, plan üretimi üç tekrarın ortancasıdır.

| Senaryo | Plan | Toplam km | Ortalama teslim (dk) | Kritik teslim (dk) | Plan üretimi (ms) |
|---|---|---:|---:|---:|---:|
| S1 | Basit | 60,9 → 87,7 | 27,4 → 31,2 | 39,5 → 44,3 | 3 → 3.152 |
| S1 | Optimize | 58,9 → 76,3 | 29,3 → 33,8 | 11,7 → 12,8 | 5.095 → 8.211 |
| S2 | Basit | 36,0 → 38,0 | 18,3 → 18,8 | 28,5 → 34,0 | 44 → 2.508 |
| S2 | Optimize | 96,7 → 87,5 | 46,2 → 34,9 | 15,7 → 20,8 | 5.060 → 8.127 |
| S3* | Basit | 71,1 → 90,4 | 28,4 → 31,4 | 38,2 → 41,9 | 65 → 3.813 |
| S3* | Optimize | 63,3 → 85,5 | 30,0 → 33,8 | 16,8 → 16,3 | 5.074 → 8.934 |

- **Talep karşılanması.** Her iki plan ve mesafe modelinde S1 ile S3* için toplam ve kritik talebin tamamı karşılandı. S2'de toplam oran %70 oldu. Kritik talep basit planda %35,7'den %46,4'e yükseldi. Optimize planda iki modelde de %100 oldu.
- **Teslimat.** Sokak ağında optimize plan, basit plana göre kritik süreyi S1'de %71,1 ve S3*'ta %61,1 kısalttı. İkisinde de tüm noktaların ortalama teslim süresi uzadı. S2'de yalnızca malzeme alan noktalar ortalamaya girdiği için farklı kapsamdaki süreleri T2 kabul ölçütüne uygulamadık.
- **Performans.** Sokak ağıyla optimize plan üretiminin ortancası senaryoya göre 8,13–8,93 saniye arasında değişti. En uzun ölçüm 9,09 saniyeydi. Bunlar ilk plan üretimine aittir. T3'teki bildirimden şoför ekranına kadar geçen süre ayrıca telefonlarla ölçülmelidir.

## S3* için kapanmalar nasıl seçildi?

Katsayılı modelde S3'ün dört nokta çifti doğrudan kapalıdır. Sokak modeli konum ister. Her çift için JSON sırasındaki yönde, açık ağdaki en kısa yolun en uzun ağ kenarının orta noktasını seçtik. Motor bu konumdaki sokak parçasını iki yönde kapattı. Dört parça birbirinden ayrıdır. Kapanma tanımı da değiştiği için S3* farkı yalnızca mesafe hesabına bağlanamaz.

| Bağlantı | Enlem | Boylam |
|---|---:|---:|
| N05–N06 | 38.6796395 | 39.2432065 |
| N02–N07 | 38.6664615 | 39.2377065 |
| N11–N14 | 38.6600230 | 39.1822775 |
| N18–N20 | 38.6762250 | 39.2930040 |

## Kontroller ve tekrar

Motor sürümü `f4ae9e5`, Python 3.11.9, OR-Tools 9.15.6755. [Betik](sokak_olc.py) motoru doğrudan çağırır. Üç senaryo, iki plan, iki mesafe modeli ve üç tekrar [36 ölçüm](sokak-olcum.csv) üretir. Bu ek deney [resmî T1 ve T2 ölçümlerini](../docs/06-test-plani.md) değiştirmez.

Sokak ağı dosyası ölçüm öncesinde belleğe alındı. CSV'deki `toplam_ms` harita oluşturma, planlama ve çıktı üretimini kapsar. Dosyayı ilk okuma, kapanma koordinatlarını seçme, doğrulama ve ağ iletişimi hariçtir. Motorun kendi `cozum_suresi_sn` alanı daha dar bir zaman aralığını ölçer. Beş saniyelik çözücü sınırı nedeniyle farklı bilgisayarlarda rota ve süreler değişebilir.

18 sokak planında her araç için çizgi uzunluğu ile bildirilen mesafe arasındaki fark 20 metreyi aşmadı. S3* rotalarında kapatılan sokak parçalarından geçiş bulunmadı. Backend testlerinin 71'i geçti. Starlette test istemcisi için bir, SWIG türleri için üç kullanımdan kaldırma uyarısı alındı.

Depo kökünde PowerShell ile yeni ölçüm almak için aşağıdaki komutları çalıştırın.

```powershell
backend/.venv/Scripts/python.exe data/sokak_olc.py | Set-Content -Encoding ascii sokak-yeni.csv
Push-Location backend
try { .venv/Scripts/python.exe -m pytest -q } finally { Pop-Location }
```

Sokak ağı © [OpenStreetMap katkıcıları](https://www.openstreetmap.org/copyright), [ODbL 1.0](https://opendatacommons.org/licenses/odbl/).
