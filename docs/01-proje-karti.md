# 01 · Proje kartı

| Alan | Cevap |
|---|---|
| Takım adı | *(belirlenecek)* |
| Proje adı | YardımRota: afet sonrası yardım dağıtım planlama sistemi |
| Kaynak öneri | Oturum 6, Proje 23: *Afet sonrası lojistik planlama* |
| Çözülecek problem | Afetten sonra yardım malzemesinin ihtiyaç noktalarına önceliğe göre ve hızlı dağıtılamaması |
| Hedef kullanıcı | Dağıtımı koordine eden ekip, saha görevlileri, yardım aracı şoförleri |
| Hedef yarışma / kategori | *(belirlenecek; resmî şartnameden doğrulanacak)* |
| Öngörülen çıktı | Planlama motoru + Android uygulaması + test raporu + gösterim videosu |

## Problem cümlesi

Afetten sonra bir ilçedeki **saha koordinatörleri**, sınırlı araç ve stokla onlarca toplanma alanına yardım dağıtırken **hangi noktaya ne kadar, hangi sırayla** malzeme gönderileceğine elle karar veriyor. Bu yüzden **kritik noktalar geç besleniyor, bazı noktalarda malzeme fazla kalıyor**.
*Bugünkü durum için ölçülmüş veri yok. Basit planın (en yakın nokta önce) senaryodaki sonucu başlangıç değeri kabul edilecek.*

## SMART hedef

| Bileşen | Cevap |
|---|---|
| Ürün veya prototip | Planlama motoru (API) + Android uygulaması |
| Performans ölçütü ve eşik | Karşılanan talep ≥ %90; **kritik noktaların** ortalama teslim süresi basit plana göre ≥ %20 kısa (K6) |
| Tamamlanma tarihi | 21 Şubat 2027 (iç hedef), tampon 22–28 Şubat |
| Test ve kabul kanıtı | 3 senaryonun test tablosu + gösterim videosu |
| Kapsam dışı | Gerçek afet verisi, GPS donanımı, resmî kurum sistemleriyle bağlantı, iOS |

> 21 Şubat 2027'ye kadar YardımRota'nın planlama motorunu ve mobil uygulamasını geliştirmek. Temsili bir ilçe senaryosunda (3 depo, 20 ihtiyaç noktası, 5 araç) talebin en az %90'ını karşılamak ve kritik noktalara ortalama teslim süresini basit plana göre en az %20 kısaltmak. Bunu 3 senaryonun test kayıtları ve bir gösterim videosuyla doğrulamak.

*T2 ölçütü 27.12.2026'da değiştirildi (karar K6, [toplantı notları](toplanti-notlari.md)). Önceki ölçüt bütün noktaların ortalama teslim süresiydi; ilk ölçümlerde bu kazanç %2–11 oldu ve hedef tutmadı. Bu sonuç raporda da gösterilir.*

## Gereksinimler ve kabul ölçütleri

| Kimlik | Gereksinim | Kabul ölçütü |
|---|---|---|
| G1 | Senaryoyu yükleme | [S1, S2 ve S3](../data/README.md) dosyalarının her biri sunucudaki `Senaryo` modelinden geçer. |
| G2 | Dağıtım ve rota planlama | Her iki yöntem araç başına sıralı durakları, yükleri ve varış sürelerini verir. Depo stoku, araç kapasitesi ve nokta talebi aşılmaz. Kapalı yollardan geçilmez. |
| G3 | Öncelikli dağıtım | Optimize planın kg üzerinden karşıladığı talep oranı üç senaryonun aritmetik ortalamasında en az %90, S2'de kritik noktalar için %100 olur (T1). |
| G4 | Kritik noktalara hızlı teslim | S1 ve S3'te kritik noktaların ortalama teslim süresi basit plana göre en az %20 kısalır (T2, K6). |
| G5 | Saha kaydı ve çevrimdışı çalışma | Saha görevlisi bir nokta seçip kişi sayısı, öncelik ve malzeme talebiyle ihtiyaç kaydı oluşturur. Bağlantı geri geldiğinde çevrimdışı girilen 20 kaydın her biri sunucuda tam bir kez görünür (T4). |
| G6 | Yol kapanmasına tepki | Saha görevlisinin kapanma bildiriminden itibaren en geç 10 saniyede etkilenen şoförün ekranında güncel rota görünür (T3, K4). |
| G7 | Teslim onayı | Şoför sıralı durakları görür ve teslimatı onaylar. Onaylanan durak yeniden planlamada bekleyen teslimatlar arasına girmez. |

Ölçüm yöntemi ve sonuçlar [test planında](06-test-plani.md), karşılaştırma kuralı [basit plan tanımında](../data/README.md#basit-plan) yer alır.

## Kapsam

| # | Tür | Madde |
|---|---|---|
| 1 | Dahil | Öncelik ağırlıklı dağıtım ve araç rotası üreten planlama motoru |
| 2 | Dahil | Saha (ihtiyaç girişi, yol kapanması) ve şoför (rota, teslim onayı) ekranları olan Android uygulaması |
| 3 | Dahil | İnternet yokken kayıt tutma ve sonradan senkronizasyon |
| 4 | Dahil | 3 temsili senaryo, test tablosu, rapor, video |
| 5 | Kapsam dışı | Gerçek saha kullanımı, gerçek araç takibi, kullanıcı yetkilendirmesinin tam güvenlik denetimi |
| 6 | Kısıt ve varsayım | Ücretsiz araçlar (OpenStreetMap, OR-Tools); 5 kişi, 8 hafta; mesafeler OpenStreetMap sokak ağından hesaplanır (K9; ilk ölçümde kuş uçuşu × yol katsayısı) |
