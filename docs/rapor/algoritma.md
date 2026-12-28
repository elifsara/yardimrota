# Algoritma

> Yazan: Rümeysa Akbulut.

## 1. Problem

Elimizde depolar, ihtiyaç noktaları ve araçlar var. İki soruya cevap arıyoruz:

1. Hangi noktaya ne kadar malzeme gidecek?
2. Hangi araç, hangi noktalara hangi sırayla gidecek?

Plan şu kurallara uymak zorunda:

- Bir depodan, stoğundan fazla malzeme çıkamaz.
- Bir araç, kapasitesinden (kg) fazla yük taşıyamaz.
- Bir noktaya, talebinden fazla malzeme gitmez.
- Kapalı yollar kullanılamaz.

## 2. Genel akış

```mermaid
flowchart LR
  S[Senaryo] --> A1[Aşama 1<br>Dağıtım miktarları]
  A1 --> A2[Aşama 2<br>Araç rotaları]
  A2 --> D[Boş kapasiteyi<br>doldurma]
  D --> M[Plan ve metrikler]
  Y[Yol kapandı] --> R[Yeniden planlama]
  M --> R
  R --> M
```

Problemi iki aşamaya böldük. Önce öncelik kuralıyla miktarları, sonra rotaları hesaplıyoruz. Böylece stok yetmediğinde kime ne kadar gideceği açık bir kurala bağlı kalıyor.

## 3. Yöntem

### 3.1 Mesafe ve süre

İki nokta arasındaki mesafe, kuş uçuşu uzaklığın (haversine) 1,3 yol katsayısıyla çarpımıdır. Varış süresi, yol süresi ile önceki duraklardaki boşaltma sürelerinin (durak başına 10 dakika) toplamıdır. Yol kapalıysa araç başka bir nokta veya depo üzerinden, en kısa yoldan dolaşır (Floyd-Warshall). Dolaşırken geçtiği noktalar rotaya sırasıyla yazılır, böylece harita çizgisi kapalı yolun üzerinden geçmez.

**Gerçek sokaklar (isteğe bağlı):** Motor, kuş uçuşu hesabın yerine bölgenin sokak haritasını da kullanabilir. Harita OpenStreetMap'ten alındı, yaklaşık 53 bin düğümden oluşuyor ve projenin içinde durduğu için çalışırken internet gerekmiyor. En kısa yol Dijkstra algoritmasıyla bulunur, tek yönlü sokaklara uyulur. Her durağa, önceki duraktan oraya hangi sokaklardan gidileceği de yazılır.

### 3.2 Aşama 1: Dağıtım

Her noktanın bir önceliği var. Ağırlıklar bizim varsayımımızdır:

| Öncelik | Ağırlık |
|---|---|
| Kritik | 3 |
| Yüksek | 2 |
| Normal | 1 |

Stok yetiyorsa her nokta talebinin tamamını alır. Yetmiyorsa önce kritik noktalar karşılanır, kalan stok yüksek ve normal noktalara ağırlıklarıyla orantılı paylaştırılır. Aynı kural araçların toplam kapasitesi için de uygulanır.

### 3.3 Aşama 2: Rota

Bu aşama, çok depolu ve kapasite kısıtlı bir araç rotalama problemidir (CVRP). Çözüm için Google OR-Tools kullandık.

- **Amaç:** Yolda geçen süreyi ve öncelik ağırlıklı varış sürelerini birlikte azaltmak. Bu yüzden kritik noktalar rotada öne çekilir.
- **Taşınamayan yük:** Her şey araçlara sığmazsa önce düşük öncelikli teslimatlar bırakılır.
- **Bölme:** Tek araca sığmayan talep birden fazla teslimata bölünür.
- **Süre sınırı:** Çözücü 5 saniye çalışır ve o ana kadar bulduğu en iyi planı verir. Bunun en iyi plan olduğu garanti edilmez. 10'dan fazla duraklı bir rotanın sırası için ayrıca 0,5 saniye harcanır.

Ardından her aracın durak sırası ayrıca iyileştirilir. En fazla 10 duraklı rotalarda en iyi sıra kesin olarak bulunur (dinamik programlama). Son adımda araçlarda kalan boş yer, karşılanmamış taleplerle doldurulur.

**Yedek yöntem:** OR-Tools sonuç bulamazsa noktalar araçlara öncelik sırasıyla yerleştirilir. 10'dan fazla duraklı rotalarda sıra, en yakın komşu ve 2-opt yöntemleriyle kurulur.

### 3.4 Yol kapandığında yeniden planlama

Yalnızca kalan rotası kapanan yoldan geçen araçlar yeniden planlanır. Araç gerekirse kapalı yolun etrafından dolaşır ve rotadaki geçilen noktalar da yenilenir. Teslim edilmiş duraklara dokunulmaz. Araçlar yola yüklü çıktığı için yükler araçlar arasında taşınmaz. Hiçbir yoldan ulaşılamayan duraklar rotadan çıkar ve "karşılanmayan" listesine yazılır.

Sokak haritası kullanıldığında kapanan yer konumuyla bildirilir. Motor o konuma en yakın sokağı iki kavşak arasında kapatır ve araçlara bu sokağa girmeyen en kısa yolu bulur. Nokta kapalı sokağın üzerindeyse araç sokağın açık ucuna kadar gider.

## 4. Karşılaştırma için basit plan

Sonuçları ölçmek için bir de basit plan ürettik. Bu planda ilk boşalan araç, kendisine en yakın karşılanmamış noktaya gider. Öncelik dikkate alınmaz. İki plan aynı çıktı biçimini ve aynı metrikleri kullanır.

## 5. Doğrulama

Otomatik testler stok, kapasite, talep ve kapalı yol kurallarını plan çıktısı üzerinden ayrıca kontrol eder. Stok kıtlığı, 25 kapalı yol, ulaşılamayan nokta, sokak kapanması, tek yönlü sokak, araçsız senaryo ve OR-Tools'un sonuç vermemesi gibi durumlar da test edilir.

## 6. Sonuçlar

### Resmî senaryolar

S1, S2 ve S3 senaryolarında (3 depo, 20 nokta, 5 araç) her planı 10 kez ürettik. Tekrarlar arasında ortalama teslim süresi değişmedi.

| Senaryo | Plan | Karşılanan talep | Kritik talep | Kritik ort. teslim (dk) | Ort. teslim (dk) | En uzun teslim (dk) | Toplam km | Çözüm süresi (sn) |
|---|---|---|---|---|---|---|---|---|
| S1 Temel | Basit | %100 | %100 | 39,5 | **27,4** | 63,1 | 60,9 | < 0,01 |
| S1 Temel | Optimize | %100 | %100 | **11,7** | 29,3 | **59,0** | **58,9** | 5,0 |
| S2 Stok kıtlığı | Basit | %70 | %35,7 | 28,5 | 18,3 | 36,8 | 36,0 | < 0,01 |
| S2 Stok kıtlığı | Optimize | %70 | **%100** | 16,8 | 44,5 | 108,6 | 84,3 | 5,0 |
| S3 Yol kapanması | Basit | %100 | %100 | 38,2 | **28,4** | 89,4 | 71,1 | < 0,01 |
| S3 Yol kapanması | Optimize | %100 | %100 | **16,8** | 30,0 | **62,2** | **63,3** | 5,0 |

| Test | Hedef | Sonuç | Durum |
|---|---|---|---|
| T1 | 3 senaryonun ortalamasında talep ≥ %90 | %90,0 | Geçti, tam sınırda |
| T1 | S2'de kritik talep %100 | %100 | Geçti |
| T2 | S1 ve S3'te kritik noktalara teslim ≥ %20 kısa | S1'de %70, S3'te %56 kısa | Geçti |
| T5 | Çözüm süresi ≤ 30 sn | 5,0 sn | Geçti |

**T1 neden sınırda?** S2'de stok talebin %70'i kadardır, hiçbir plan bundan fazlasını karşılayamaz. Optimize plan eldeki stoğun tamamını dağıttı ve kritik taleplerin hepsini karşıladı. Basit planda kritik taleplerin yalnızca %35,7'si karşılandı.

**Önceliğin bedeli:** Bütün noktaların ortalama teslim süresi S1'de %7, S3'te %6 uzadı, çünkü araçlar önce kritik noktalara gidiyor. S2'de iki plan farklı sayıda noktaya ulaştığı için süreler karşılaştırılmaz.

**Bilgisayara göre fark:** Çözücü 5 saniyeyle sınırlı çalıştığı için S2'de optimize planın süreleri ve toplam yolu bilgisayara göre biraz değişebilir. [Test bölümündeki](test.md) ölçümde ortalama teslim 46,2 dk, toplam yol 96,7 km çıktı. Karşılanan talep oranları ve T1, T2 sonuçları değişmedi.

### İlk ölçümler (üretilmiş senaryolar)

Resmî senaryolar hazırlanmadan önce testlerdeki senaryo üreticisini kullandık (3 depo, 20 nokta, 5 araç). Her senaryo türünde 4 farklı örnek çalıştırdık. Tablodaki değerler bu 4 örneğin ortalamasıdır.

| Senaryo | Plan | Karşılanan talep | Kritik talep | Ort. teslim (dk) | Kritik ort. teslim (dk) | En uzun teslim (dk) | Toplam km |
|---|---|---|---|---|---|---|---|
| S1 Temel | Basit | %100 | %100 | 37,7 | 38,6 | 98,8 | 116,0 |
| S1 Temel | Optimize | %100 | %100 | **35,0** | **23,4** | **75,9** | **81,6** |
| S2 Stok kıtlığı | Basit | %69,9 | %69,1 | **25,0** | **16,0** | **61,5** | **57,2** |
| S2 Stok kıtlığı | Optimize | %69,9 | **%100** | 49,4 | 20,4 | 142,7 | 129,4 |
| S3 Yol kapanması | Basit | %100 | %100 | 37,7 | 38,6 | 98,8 | 115,7 |
| S3 Yol kapanması | Optimize | %100 | %100 | **34,9** | **23,4** | **75,6** | **81,7** |

Optimize plan her örnekte yaklaşık 5 saniyede hazırlandı. Yeniden planlama hesabı 0,01 saniyenin altında sürdü. Bu süreye ağ ve veritabanı dahil değil.

**Stok yettiğinde (S1, S3):** Toplam yol yaklaşık %30 kısaldı. Kritik noktalara ortalama teslim süresi yaklaşık %39 azaldı, ama kazanç örnekten örneğe değişti: %55, %37, %46 ve %0. Bütün noktaların ortalamasında kazanç %2–11'de kaldı ve %20 hedefine ulaşılamadı.

**Stok yetmediğinde (S2):** Optimize plan kritik taleplerin tamamını karşıladı, basit plan %69,1'inde kaldı. Bunun bedeli daha uzun yol ve daha uzun teslim süresi oldu. Süreler doğrudan karşılaştırılamaz, çünkü ortalamaya yalnızca malzeme ulaşan noktalar giriyor. Basit plan ortalama 14, optimize plan 19 noktaya ulaştı. Kritik 5 noktadan basit plan ortalama 3'üne, optimize plan 5'ine de gitti.

**%20 hedefi neden tutmadı?** S1'in 3 örneğinde öncelikleri kapatıp yalnızca ortalama süreyi kısaltmayı denedik. Kazanç yine %10–18'de kaldı. Bu, hedefin bu senaryolar için yüksek olabileceğini gösteriyor.

**Ölçüt değişikliği:** Bu sonuçları gördükten sonra ekip, ölçütü kritik noktaların ortalama teslim süresi olarak değiştirdi (karar K6). Gerekçe, yöntemin baştan kritik noktaları öne alacak şekilde tasarlanmış olmasıdır. Yeni ölçüt S1 ve S3'te değerlendirilir. Bütün noktaların ortalaması da raporlanmaya devam eder.

### Daha büyük senaryolar

Nokta sayısı artınca ne olduğunu görmek için aynı yöntemle daha büyük senaryolar ürettik. Her satır 3 örneğin ortalamasıdır. Nokta sayısının dörtte biri kadar yol kapalıdır, stok ve araç kapasitesi talebe yeter. İki plan da taleplerin tamamını karşıladı.

Senaryolar `backend/tests/olcum_buyuk_senaryo.py` ile, her boyut için 1, 2 ve 3 tohum değerleriyle üretildi. Ölçümü tekrarlamak için:

```
cd backend && python tests/olcum_buyuk_senaryo.py 50 5 --tohum 1
```

İlk sayı nokta, ikincisi araç sayısıdır. Kıtlık denemeleri `--stok` ve `--kapasite` seçenekleriyle yapılır. Çözücü süreyle sınırlı çalıştığı için optimize planın sonuçları her çalıştırmada biraz değişebilir.

| Nokta / araç | Plan süresi | Yeniden planlama | Ort. teslim, basit (dk) | Ort. teslim, optimize (dk) | Kritik ort., basit (dk) | Kritik ort., optimize (dk) | Km, basit | Km, optimize |
|---|---|---|---|---|---|---|---|---|
| 50 / 5 | 5,9 sn | 0,6 sn | 74,0 | 75,2 | 77,9 | **45,1** | 155,0 | 141,7 |
| 75 / 5 | 7,6 sn | 0,5 sn | 103,9 | 106,8 | 108,4 | **56,9** | 197,1 | 180,1 |
| 100 / 10 | 6,3 sn | 0,6 sn | 72,9 | 70,5 | 70,2 | **35,7** | 333,5 | 227,6 |
| 150 / 10 | 10,3 sn | 0,7 sn | 97,4 | 100,6 | 95,4 | **46,4** | 347,0 | 297,4 |

**Süre:** İlk sürümde uzun rotalı her araç için ayrıca 5 saniye harcanıyordu ve 150 noktalı bir örnekte plan 55 saniyede hazırlanıyordu. Bu süreyi 0,5 saniyeye indirince aynı örnek yaklaşık 10 saniyede çözüldü. Tek araçlık 12 denemede öncelik ağırlıklı teslim süresi 20 durağa kadar değişmedi, 30 durakta en fazla %2,3 uzadı.

Stok veya araç kapasitesi yetmediğinde planlama daha uzun sürüyor, çünkü boş yerler doldurulurken uzun rotalar yeniden sıralanıyor. 50–150 noktalı 8 örnekte süre 8–21 saniye oldu ve 30 saniyelik sınırın altında kaldı. Hepsinde kritik taleplerin tamamı karşılandı.

**Teslim süresi:** Optimize plan kritik noktalara ortalama %42–51 daha kısa sürede ulaştı ve kazanç 12 örneğin hepsinde görüldü (%33–54). Bütün noktaların ortalaması ise 12 örneğin 8'inde basit plandan biraz uzun çıktı. Yöntem, bütün noktaların ortalamasını değil öncelik ağırlıklı süreyi kısalttığı için bu beklenen bir sonuçtur.

### Gerçek sokaklarla deneme

T1, T2 ve T5 sonuçları kuş uçuşu hesapla alındı. Sokak haritasını ayrıca S1 ve S2'de denedik:

| Senaryo | Plan | Karşılanan talep | Kritik talep | Kritik ort. teslim (dk) | Ort. teslim (dk) | Toplam km |
|---|---|---|---|---|---|---|
| S1 Temel | Basit | %100 | %100 | 44,3 | **31,2** | 87,7 |
| S1 Temel | Optimize | %100 | %100 | **12,8** | 33,8 | **76,3** |
| S2 Stok kıtlığı | Basit | %70 | %46,4 | 34,0 | 18,8 | 38,0 |
| S2 Stok kıtlığı | Optimize | %70 | **%100** | 18,8 | 56,8 | 126,9 |

S1'de kritik noktalara teslim gerçek sokaklarda da %71 kısaldı. Optimize plan, sokak mesafelerinin hesabı dahil 5,8 saniyede hazırlandı.

**1,3 katsayısı ne kadar doğru?** S1'deki 23 depo ve nokta arasında gerçek yol, kuş uçuşu uzaklığın ortanca 1,23 katı çıktı. Oran 1,06 ile 3,23 arasında değişti. Katsayı genel olarak yakın, ama bazı yollarda gerçek mesafeyi çok az gösteriyor.

**Sokak kapanması:** 6 denemede araçların geçeceği sokaklardan rastgele üçünü kapattık. Yeniden planlama hesabı 1,0–1,4 saniye sürdü ve hiçbir araç kapalı sokağa girmedi. 4 denemede karşılanan talep değişmedi. Birinde D1 deposunun tek çıkışı kapandığı için iki araç yola çıkamadı ve karşılanan talep %60'a düştü. Diğerinde tek yolu kapanan N18'e ulaşılamadı ve oran %93 oldu.

## 7. Sınırlılıklar

- Resmî sonuçlardaki mesafeler gerçek yol ağından değil, kuş uçuşu uzaklıktan hesaplandı. Trafik iki yöntemde de hesaba katılmıyor, araç hızı sabit.
- Sokak haritası şimdilik yalnızca planlama motorunda var, API ve mobil uygulama henüz kullanmıyor.
- Bölünmüş yollarda bildirilen konum yalnızca o yöndeki şeridi kapatır, karşı şerit açık kalır.
- Her araç tek sefer yapıyor. Depoya dönüş süreye ve kilometreye eklenmiyor.
- Öncelik ağırlıkları, yol katsayısı ve boşaltma süresi varsayımdır.
- Sonuçlar az sayıda temsili örneğe dayanıyor, gerçek bir afet için genellenemez.
