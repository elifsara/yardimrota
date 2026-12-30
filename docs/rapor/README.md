# YardımRota · Afet sonrası yardım dağıtım planlaması

**Proje raporu taslağı · 28 Aralık 2026**

Rapor editörü Rua Melhem · Takım Yankı · Son teslim 30 Aralık 2026

Beş sayfalık özet taslağı [Word](YardimRota-taslak.docx) veya [PDF](YardimRota-taslak.pdf) olarak açabilirsiniz. T3 ölçümleri ile arayüz incelemesi tamamlandığında iki dosya da güncellenecek.

## Özet

YardımRota, saha ekiplerinin bildirdiği ihtiyaçları depo stokları ve araç kapasiteleriyle eşleştirir. Koordinatör dağıtım planını oluşturur, şoför durakları takip eder ve teslimatı onaylar. Bir yol kapandığında sistem etkilenen rotayı yeniden hesaplar.

Sokak ağıyla yapılan [T1 ve T2 ölçümlerinde](test.md) optimize plan, üç senaryonun ortalamasında talebin %90'ını karşıladı. Stok kıtlığında iki yöntem de toplam talebin %70'ini karşılarken kritik talebin karşılanma oranı basit planda %46,4, optimize planda %100 oldu.

Kritik noktalara ortalama teslim süresi temel senaryoda (S1) %62,6, yol kapanmasında (S3) %61,1 kısaldı. Tüm noktalar birlikte değerlendirildiğinde ortalama süre S1'de 1,7 dakika, S3'te 2,3 dakika uzadı.

## Senaryolar

Üç senaryoda da 3 depo, 5 araç ve 20 noktada 2.000 kişi var. S1'de stok her malzeme için talebin %115'i, S2'de %70'idir. S3'te S1'in stokları korunur ve dört sokak parçası kapanır. [K9 kararıyla](../toplanti-notlari.md) sokak ağına geçerken araçların yola erişimini iyileştirmek için üç depo ile N13 ve N18 noktalarının temsili konumları değiştirildi. Üç [senaryo dosyasında](../../data/README.md) da aynı güncel konumlar kullanıldı.

## Bölümler ve sorumlular

| Bölüm | Sorumlu | İçerik |
|---|---|---|
| 1. [Problem ve hedefler](../01-proje-karti.md) | Rua ve Elif | Kullanıcılar, kapsam ve başarı ölçütleri |
| 2. [Senaryolar](../../data/README.md) | Rua | İhtiyaçlar, stoklar ve yol kapanmaları |
| 3. [Algoritma](algoritma.md) | Rümeysa | Dağıtım, rota seçimi ve karşılaştırma yöntemi |
| 4. [Sunucu](sunucu.md) | Kübra | API, kayıt bütünlüğü ve yeniden planlama |
| 5. [Mobil veri katmanı](mobil.md) | Elif | Yerel kayıt, senkronizasyon ve önbellek |
| 6. [Arayüz ve harita](arayuz.md) | Meryem | Taslağı Elif yazdı (#77). Ekranlar, harita, renk ve tema, erişilebilirlik |
| 7. [Testler ve bulgular](test.md) | Rua | T1, T2 ve T4 sonuçları ile T3 ölçüm planı |
| 8. Sonuç ve sınırlılıklar | Rua | T3 ölçümünden sonra güncellenecek |
| Video | Meryem | [Senaryo](video-senaryosu.md) hazır, çekim bekleniyor |

## Sonuç ve sınırlılıklar

Ölçümlerde önceliklendirme, sınırlı stoğun kritik noktalara ulaşan payını artırdı. Bu kazanımın diğer teslimatlara etkisini değerlendirmek için kritik noktaların ve tüm noktaların sürelerini birlikte raporluyoruz.

Hedeflerin ikisi de geçti, ama sınırları var ([ayrıntı](test.md#sonuçları-nasıl-okumalı)). T1'deki %90 tam sınırda ve bu değeri yöntem değil stok belirliyor: basit plan da %90 alıyor. Yöntemlerin farkı kıtlıkta, kritik talepte görülüyor (%46,4'e karşı %100). T2'de karşılaştırdığımız basit plan önceliğe hiç bakmıyor, yani zayıf bir rakip. Önceliği gözeten basit bir kurala karşı ölçüm yapmadık.

Mesafeler [OpenStreetMap](https://www.openstreetmap.org/copyright) sokak ağı üzerinden hesaplanır. Konumlar temsilidir. Model canlı trafik ve değişen yol koşullarını hesaba katmaz. Her kapanma bildirimi yalnızca iki kavşak arasındaki bir sokak parçasını kapsar. Birden fazla sokağı etkileyen bir olay için ayrı bildirimler gerekir.

Samsung Galaxy A24'te uçak modunda oluşturulan 20 ihtiyaç kaydının tamamı bağlantı döndükten sonra 4 saniye içinde sunucuya ulaştı. Kayıp veya çift kayıt görülmedi. Bu sonuç tek cihazdaki ihtiyaç bildirimlerini kapsar. Yol kapanması ve teslimat kayıtlarının telefonda doğrulanması ile iki telefonlu T3 ölçümü bekleniyor.

## Teslim öncesi kontrol

- [x] Takım adı ve kategori (K10).
- [ ] Teslim biçimini 2027 şartnamesinden doğrula.
- [ ] Arayüz taslağını ve ekran açıklamalarını Meryem ile gözden geçir.
- [ ] Algoritma bölümündeki ön denemeleri S1–S3 sonuçlarından ayrı göster.
- [ ] T3 kanıtlarını ekleyip sunucu, mobil ve test bölümlerini karşılaştır.
- [ ] Bölümleri tek belgede birleştir, tablo ve şekil numaralarını kontrol et.
- [ ] Gösterim videosunu (2–3 dk), son raporu ve teslim makbuzunu doğrula.

İlgili kayıtlar [proje kararları](../toplanti-notlari.md), [test planı](../06-test-plani.md) ve [İP-6 teslim görevi](https://github.com/elifsara/yardimrota/issues/4).
