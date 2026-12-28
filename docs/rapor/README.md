# YardımRota · Afet sonrası yardım dağıtım planlaması

**Proje raporu taslağı · 27 Aralık 2026**

Rapor editörü Rua Melhem · İç teslim hedefi 21 Şubat 2027

Beş sayfalık özet taslağı [Word](YardimRota-taslak.docx) veya [PDF](YardimRota-taslak.pdf) olarak açabilirsiniz. T3 ve T4 telefon ölçümleri ile arayüz incelemesi tamamlandığında iki dosya da güncellenecek.

## Özet

YardımRota, saha ekiplerinin bildirdiği ihtiyaçları depo stokları ve araç kapasiteleriyle eşleştirir. Koordinatör dağıtım planını oluşturur, şoför durakları takip eder ve teslimatı onaylar. Bir yol kapandığında sistem etkilenen rotayı yeniden hesaplar.

Üç temsili senaryoda optimize plan, toplam talebin ortalama %90'ını karşıladı. Stok kıtlığında iki yöntem de toplam talebin %70'ini karşıladı. Optimize plan bu stoğu dağıtırken kritik talebin tamamını karşılayabildi. Temel senaryoda ve yol kapanması senaryosunda kritik noktalar daha erken teslimat aldı. Tüm noktaların ortalama teslim süresi ise sırasıyla 1,9 ve 1,6 dakika uzadı.

## Bölümler ve sorumlular

| Bölüm | Sorumlu | İçerik |
|---|---|---|
| 1. [Problem ve hedefler](../01-proje-karti.md) | Rua ve Elif | Kullanıcılar, kapsam ve başarı ölçütleri |
| 2. [Senaryolar](../../data/README.md) | Rua | İhtiyaçlar, stoklar ve yol kapanmaları |
| 3. [Algoritma](algoritma.md) | Rümeysa | Dağıtım, rota seçimi ve karşılaştırma yöntemi |
| 4. [Sunucu](sunucu.md) | Kübra | API, kayıt bütünlüğü ve yeniden planlama |
| 5. [Mobil veri katmanı](mobil.md) | Elif | Yerel kayıt, senkronizasyon ve önbellek |
| 6. [Arayüz ve harita](arayuz.md) | Meryem | Taslağı Elif yazdı (#77). Ekranlar, harita, renk ve tema, erişilebilirlik |
| 7. [Testler ve bulgular](test.md) | Rua | T1 ve T2 sonuçları, T3 ve T4 ölçüm planı |
| 8. Sonuç ve sınırlılıklar | Rua | Telefon ölçümlerinden sonra güncellenecek |
| Video | Meryem | [Senaryo](video-senaryosu.md) hazır, çekim bekleniyor |

## Sonuç ve sınırlılıklar

Ölçümlerde önceliklendirme, sınırlı stoğun kritik noktalara ulaşan payını artırdı. Bu kazanımın diğer teslimatlara etkisini değerlendirmek için kritik noktaların ve tüm noktaların sürelerini birlikte raporluyoruz.

Hedeflerin ikisi de geçti, ama sınırları var ([ayrıntı](test.md#sonuçları-nasıl-okumalı)). T1'deki %90 tam sınırda ve bu değeri yöntem değil stok belirliyor: basit plan da %90 alıyor. Yöntemlerin farkı kıtlıkta, kritik talepte görülüyor (%35,7'ye karşı %100). T2'de karşılaştırdığımız basit plan önceliğe hiç bakmıyor, yani zayıf bir rakip. Önceliği gözeten basit bir kurala karşı ölçüm yapmadık.

Koordinatlar temsilidir. Mesafeler kuş uçuşu uzaklıktan sabit bir katsayıyla hesaplanır. Gerçek trafik, değişken yol koşulları ve saha personelinin işlem süreleri bu deneyin kapsamı dışındadır. Mobil bildirim gecikmesi ve çevrimdışı kayıt bütünlüğü için telefon ölçümleri bekleniyor.

## Teslim öncesi kontrol

- [ ] Takım adı, kategori ve teslim biçimini doğrula.
- [ ] Arayüz bölümünü ve açıklamalı ekran görüntülerini ekle.
- [ ] Algoritma bölümündeki ön denemeleri S1–S3 sonuçlarından ayrı göster.
- [ ] T3 ve T4 kanıtlarını ekleyip sunucu, mobil ve test bölümlerini karşılaştır.
- [ ] Bölümleri tek belgede birleştir, tablo ve şekil numaralarını kontrol et.
- [ ] Gösterim videosunu (2–3 dk), son raporu ve teslim makbuzunu doğrula.

İlgili kayıtlar [proje kararları](../toplanti-notlari.md), [test planı](../06-test-plani.md) ve [İP-6 teslim görevi](https://github.com/elifsara/yardimrota/issues/4).
