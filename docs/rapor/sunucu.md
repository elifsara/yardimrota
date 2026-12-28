# Sunucu

> **Taslak.** Yazan: Kübra Tüten. Uçların ilk sürümünü Rümeysa Akbulut geliştirdi. Bölüm 7'deki süreler geliştirme bilgisayarında ölçüldü. İki telefonlu T3 ölçümünden sonra güncellenecek.

## 1. Görevi

Sunucu, mobil uygulama ile planlama motorunu birbirine bağlar:

- Senaryoyu (depolar, ihtiyaç noktaları, araçlar) saklar.
- Sahadan gelen ihtiyaç, yol kapanması ve teslimat kayıtlarını alır.
- Planlama motorunu çalıştırır, planı ve araç rotalarını sunar.
- Yol kapandığında aktif planı günceller.

En önemli gereksinim, internet kesintisinde kayıt kaybolmaması ve aynı kaydın iki kez işlenmemesidir.

## 2. Genel yapı

```mermaid
flowchart LR
  M[Mobil uygulama] -- JSON / HTTP --> A[API<br>main.py]
  A --> D[Veri doğrulama<br>models.py]
  A --> K[Kayıt katmanı<br>depo.py]
  K --> V[(SQLite)]
  A --> P[Planlama motoru<br>planlama/]
```

| Araç | Neden seçildi |
|---|---|
| FastAPI | Gelen veriyi tanımlı modele göre doğrular, deneme sayfasını (`/docs`) kendiliğinden üretir. Planlama motoruyla aynı dilde, Python'dadır |
| SQLite | Ayrı bir veritabanı sunucusu gerektirmez, bütün veri tek dosyadadır. Gösterim ölçeği için yeterlidir |

Planlama motoru API'den ve veritabanından bağımsızdır. Bu sayede iki parça ayrı ayrı geliştirilip test edilebildi.

## 3. API uçları

| Yöntem ve yol | Kullanan | İşlevi |
|---|---|---|
| `GET /saglik` | Hepsi | Sunucunun çalıştığını gösterir |
| `POST /senaryolar` | Test | Senaryo yükler |
| `GET /senaryolar/{senaryo_id}` | Mobil | Senaryoyu verir |
| `GET /senaryolar/{senaryo_id}/aktif-plan` | Şoför | Güncel planın kimliğini ve sürümünü verir |
| `POST /planlar` | Koordinatör, test | Basit veya optimize plan üretir |
| `GET /planlar/{plan_id}` | Hepsi | Planı ve metrikleri verir |
| `GET /planlar/{plan_id}/araclar/{arac_id}/rota` | Şoför | Aracın durak listesini verir |
| `POST /ihtiyaclar` | Saha görevlisi | Noktanın ihtiyacını günceller |
| `POST /yol-kapanmalari` | Saha görevlisi | Konumu bildirilen sokağı kapatır, etkilenen rotaları yeniler |
| `POST /teslimatlar` | Şoför | Teslimatı kaydeder |

Mobil ve sunucu ekipleri alan adlarını ortak bir API sözleşmesinde belirledi. Hatalar tek biçimde döner: bir hata kodu ve Türkçe bir açıklama.

## 4. Veritabanı

| Tablo | İçerik |
|---|---|
| `senaryolar` | Senaryonun güncel hâli |
| `planlar` | Üretilen planlar, yöntemi ve hâlâ geçerli olup olmadığı |
| `plan_duraklari` | Planın ilk hâlindeki araç–durak eşleşmeleri |
| `saha_kayitlari` | Mobilden gelen her kayıt ve ona verilen yanıt |
| `teslimatlar` | Teslim edilen duraklar |
| `ihtiyac_zamanlari` | Her noktanın son geçerli ihtiyaç bildiriminin zamanı |

Senaryo ve planlar JSON olarak saklanır, çünkü her zaman bütün olarak okunup yazılırlar. Bir istek yarıda hata verirse o istekteki bütün değişiklikler geri alınır.

## 5. Çevrimdışı kayıtlar

Telefon, internet yokken kayıtları biriktirir ve bağlantı gelince gönderir. Bu durum üç soruna yol açabilir:

| Sorun | Çözüm |
|---|---|
| Yanıt telefona ulaşmaz, telefon aynı kaydı yeniden gönderir | Her kaydın benzersiz bir kimliği (`cihaz_kayit_id`) vardır. Aynı kimlik ikinci kez gelirse sunucu kaydı işlemez, "zaten işlendi" yanıtı verir |
| Eski bir ihtiyaç bildirimi, yenisinden sonra ulaşır | Kayıttaki zamana bakılır, en yeni bildirim geçerli kalır |
| Şoför teslimatı yapar, ama kayıt ulaşmadan durak yol kapanması yüzünden rotadan çıkar | Durak planın ilk hâlinde o aracın rotasındaysa teslimat kabul edilir |

Veri değiştiren istekler sırayla işlenir. Böylece aynı kayıt aynı anda birkaç kez gelse de bir kez işlenir.

## 6. Yol kapandığında

Planlar gerçek sokak ağıyla yapılır (karar K9). Saha görevlisi haritada kapalı yola dokunur, uygulama bu yerin konumunu gönderir. Sunucu konumun 100 metre yakınındaki en yakın sokağı bulur, iki kavşak arasında ve iki yönde kapatır.

```mermaid
sequenceDiagram
  participant S as Saha görevlisi
  participant A as Sunucu
  participant P as Planlama motoru
  participant F as Şoför
  S->>S: Kaydı telefondaki kuyruğa yaz
  S->>A: Yol kapandı (konum)
  A->>P: En yakın sokağı bul, aktif planı yenile
  P-->>A: Rotası değişen araçlar
  A->>A: Plan sürümünü 1 artır
  A-->>S: Kayıt işlendi, kapanan sokağın çizgisi
  F->>A: Sürüm değişti mi? (5 saniyede bir)
  A-->>F: Yeni sürüm
  F->>A: Rotamı ver
  A-->>F: Güncel rota
```

Sürüm yalnızca en az bir aracın rotası değişirse artar. Şoför uygulaması da rotayı yalnızca sürüm değişince yeniden indirir. Aynı sokak yeniden bildirilirse rota ve sürüm değişmez.

Yanıttaki `kapanan_sokak`, kapatılan parçanın harita çizgisidir. Rota yanıtında da her durak için izlenecek sokakların çizgisi (`yol_cizgisi`) bulunur.

Sokak ağıyla birlikte dört hata kodu eklendi:

| Hata kodu | Ne zaman döner |
|---|---|
| `konum_gerekli` | Sokak ağlı senaryoda yol, konum yerine iki noktayla bildirilirse |
| `nokta_cifti_gerekli` | Kuş uçuşu senaryoda yol, iki nokta yerine konumla bildirilirse |
| `sokak_bulunamadi` | Konumun 100 metre yakınında sokak yoksa |
| `sokak_agi_disinda` | Yüklenen senaryoda bir depo veya nokta sokak ağına 1 kilometreden uzaksa ya da kapalı sokak konumunda sokak yoksa |

Yolun iki nokta arasında kapatıldığı kuş uçuşu biçimi, testler ve eski senaryolar için korunur.

## 7. Doğrulama ve ilk ölçümler

Sunucu tarafında 79 otomatik test var. Bunların 23'ü API uçlarını sınar: tekrar gelen ve eşzamanlı kayıtlar, geç ulaşan bildirimler, yol kapanması, hata yanıtları. Bu 23 testin 8'i sokak ağı içindir. Testler, sunucu kodunu değiştiren her birleştirme isteğinde GitHub Actions üzerinde çalışır.

### İlk ölçüm: kuş uçuşu mesafe

Süreleri, testlerdeki senaryo üreticisiyle hazırlanan 4 örnekte ölçtük (3 depo, 20 nokta, 5 araç). İstekler aynı bilgisayardan HTTP ile gönderildi, bu yüzden Wi-Fi gecikmesi dahil değildir.

| Ölçüm | Tekrar | Ortalama | En uzun |
|---|---|---|---|
| Optimize plan üretme | 4 | 5,0 sn | 5,1 sn |
| Yol kapanması bildirimi ve yeniden planlama | 40 | 13 ms | 37 ms |
| İhtiyaç bildirimi | 20 | 9 ms | 11 ms |

40 yol kapanması bildiriminin hepsinde en az bir rota değişti.

### Sokak ağı

S1, S2 ve S3'ün her birinde plan üretildi ve rotaların üzerindeki sekizer sokak art arda kapatıldı. Bildirimler API'ye aynı süreç içinden gönderildi, ağ gecikmesi dahil değildir. 24 bildirimin hiçbirinden sonra araçlar yeni kapatılan sokaktan geçmedi.

Süreler, sunucu başka iş yapmazken ölçüldü:

| Senaryo | Plan üretme (1 tekrar) | Yol kapanması, ortalama (8 tekrar) | Yol kapanması, en uzun |
|---|---|---|---|
| S1 | 7,0 sn | 1,8 sn | 2,0 sn |
| S2 | 7,4 sn | 2,2 sn | 2,4 sn |
| S3 | 6,9 sn | 1,8 sn | 1,9 sn |

Yol kapanması süresi, bildirimin alınmasını ve yeniden planlamayı kapsar.

**Hızlandırma:** Sokak ağının ilk sürümünde her bildirim, yaklaşık 53 bin düğümlü ağda en kısa yolları hem eski hem yeni durum için baştan hesaplıyordu. S1'de aynı sekiz sokakla bir bildirim ortalama 5,3, en uzun 6,2 saniye sürüyordu. Şimdi son haritalar bellekte tutuluyor ve yalnızca kapanan sokaktan etkilenen yollar yeniden hesaplanıyor. S1'de ortalama süre yaklaşık üçte birine indi.

Hızlandırmanın sonucu değiştirmediği ayrıca denetlendi: S1 ve S3'te art arda kapanmalardan sonra 3174 yer çiftinin mesafesi ve yol çizgisi, baştan hesaplananla aynı çıktı.

Bellekteki haritalar sunucu kapanınca silinir. Bu yüzden yeniden başlatmadan sonraki ilk bildirim daha uzun sürebilir.

### T3 ve T4

**Yeniden planlama (T3):** Hedef 10 saniyedir. T3 süresi yeni rota şoförün ekranında görününce biter (karar K4). Bunun için şoför uygulaması sürümü 5 saniyede bir sorar, saha kayıtları da beklemeden gönderilir. Emülatör ve yerel sunucuyla yapılan ön denemede yeni rota ekrana 1,6–4,2 saniyede geldi, ancak bu deneme kuş uçuşu mesafeyle yapıldı. Sokak ağında en uzun yeniden planlama 2,4 saniye sürdü. Buna 5 saniyelik sorma aralığı eklenince en kötü durumda yaklaşık 7,4 saniye beklenir. Telefonların ağ gecikmesi bu hesaba dahil değildir, iki telefonla ölçüm henüz yapılmadı.

**Kayıt bütünlüğü (T4):** 20 ihtiyaç kaydı gönderildi, sunucu kapatılıp yeniden açıldı ve aynı kayıtlar tekrar gönderildi. İkinci gönderimin hepsi "zaten işlendi" yanıtı aldı, veritabanında 20 kayıt kaldı. Mobil uygulamanın kendi gönderme koduyla da denendi: üç kayıt (ihtiyaç, teslimat, yol kapanması) iki kez gönderildi, ikincisinde "zaten işlendi" yanıtı alındı. Samsung A24 ile yapılan [T4 testinde](test.md) 20 ihtiyaç kaydı bağlantı döndükten sonra 4 saniye içinde eksiksiz ulaştı.

## 8. Sınırlılıklar

- Kullanıcı girişi yoktur ve bağlantı şifresizdir (HTTP). Sistem yalnızca güvenilen bir yerel ağda gösterim için uygundur.
- Plan üretilirken sunucu diğer isteklere yanıt veremez. Bu bekleme kuş uçuşu ölçümde yaklaşık 4–5 saniyeydi, sokak ağında yaklaşık 7 saniyedir. Gerçek kullanımda planlama ayrı bir süreçte çalıştırılmalıdır.
- En yeni ihtiyaç bildirimi telefonun saatine göre seçilir. Saati yanlış olan bir telefon yanlış bildirimin geçerli kalmasına yol açabilir.
- Rotadan çıkmış bir durağın geç gelen teslimatı kaydedilir, ama plan metriklerine yansımaz.
- Yeni bir ihtiyaç bildiriminde öncelik değiştiyse yalnızca durak sırası güncellenir; araçların yükü değişmez, artan talep bir sonraki plan üretiminde dikkate alınır. Yeni plan da yapılmış teslimatları hesaba katmaz, bu yüzden teslimatlar başlamadan üretilmelidir.
