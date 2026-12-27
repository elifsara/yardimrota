# 06 · Test planı

Testleri Rua yürütür, sonuç tablosunu o doldurur. Her test S1, S2, S3 senaryolarında **basit plan** ve **optimize plan** için ayrı çalıştırılır.

| Test | Ölçülen değer | Kabul sınırı | Yöntem | Sorumlu |
|---|---|---|---|---|
| T1 | Karşılanan talep (%) | Optimize planda ≥ %90 (3 senaryonun ortalaması); S2'de kritik noktalar %100 | `POST /planlar` sonucu metrikleri | Rua + Rümeysa |
| T2 | Ortalama teslim süresi | Basit plana göre ≥ %20 kısa | Aynı senaryo, 10 tekrar, ortalama | Rua + Rümeysa |
| T3 | Yeniden planlama süresi | Yol kapanması bildiriminden yeni rotaya ≤ 10 sn | S3, mobilden kapanma bildirimi, zaman damgaları | Rua + Kübra + Elif |
| T4 | Çevrimdışı kayıt bütünlüğü | Uçak modunda girilen 20 kaydın 20'si sunucuya **bir kez** ulaşır | Uçak modu → kayıt → bağlantı → sunucuda sayım | Elif + Kübra + Rua |
| T5 (isteğe bağlı) | Çözüm süresi | S1–S3'te ≤ 30 sn | Zamanlayıcı | Rümeysa |

## Sonuç tablosu (testlerde doldurulacak)

| Senaryo | Yöntem | Karşılanan talep % | Kritik nokta % | Ort. teslim (dk) | En uzun teslim (dk) | Toplam km | Çözüm süresi (sn) |
|---|---|---|---|---|---|---|---|
| S1 | Basit | | | | | | |
| S1 | Optimize | | | | | | |
| S2 | Basit | | | | | | |
| S2 | Optimize | | | | | | |
| S3 | Basit | | | | | | |
| S3 | Optimize | | | | | | |
