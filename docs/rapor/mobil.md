# Mobil uygulama: veri katmanı

> **Taslak.** Yazan: Elif Sara Han · 29 Aralık 2026. Bu bölüm uygulamanın veri, senkronizasyon, önbellek, internetsiz hesap ve telsiz katmanını anlatır. Ekranlar ve harita Meryem'in bölümündedir. Bölüm 13'teki sonuçların çoğu emülatörde ve yerel sunucuyla alındı. T4 telefonda da ölçüldü; T3 iki telefonla ölçülünce bu bölüm güncellenecek.

## 1. Görevi

Uygulamanın dört tür kullanıcısı var:

| Kullanıcı | Ne yapar | Giriş |
|---|---|---|
| Saha görevlisi | İhtiyaç, kapalı ya da yoğun yol, güvensiz nokta bildirir | Hesapla, koordinatör onaylar |
| Şoför | Rotasını görür, teslimatı onaylar, yol durumunu bildirir | Hesapla, koordinatör onaylar |
| Koordinatör | Yeni hesapları onaylar | Hesapla |
| Herkes | En yakın hastane, karakol, toplanma alanı ve şehir çıkışını görür | Girişsiz; iPhone'da web sayfasıyla |

Veri katmanı ekranlarla sunucu arasında durur ve dört sorunu çözer:

- **İnternet kesilince kayıt kaybolmamalı.** Afet bölgesinde bağlantı sık kopar.
- **Aynı kayıt iki kez sayılmamalı.** Bağlantı yanıt gelmeden koparsa telefon kaydı yeniden gönderir.
- **Şoför güncel rotayı görmeli.** Yol kapanınca rota değişir; şoför bunu kısa sürede görmelidir.
- **İnternet hiç yokken de rota yenilenebilmeli.** Yol haritası telefonda olmalı, haber telsizle gelebilmeli.

## 2. Genel yapı

```mermaid
flowchart LR
  subgraph Telefon
    E[Ekranlar<br>Compose] --> VM[ViewModel]
    VM -- kayıt --> KD[KayitDeposu]
    KD --> Q[(Room<br>bekleyen_kayitlar)]
    Q --> W[SenkronWorker]
    VM -- okuma --> OV[OnbellekliVeri]
    OV --> C[(Room<br>onbellek)]
    VM --> R[Telefonda rota hesabı<br>sokak ağı]
    VM <--> T[TelsizMerkezi<br>imzalı mesaj]
    VM --> G[GPS]
  end
  W -- POST + belirteç --> S[Sunucu]
  OV -- GET --> S
  R -. bir kez indirilir .-> S
  T <-. telsiz kanalı .-> T2[Diğer telefonlar]
```

| Araç | Neden seçildi |
|---|---|
| Kotlin, Jetpack Compose | Android'in güncel arayüz araçları, ekipte Android deneyimi var |
| Retrofit + Gson | Sunucu uçlarını Kotlin arayüzü olarak tanımlar, JSON alan adlarını sözleşmeye birebir bağlar |
| Room | Telefonda SQLite'ı tür güvenli kullanır, şema değişikliklerini sürümler |
| WorkManager | Arka plan işini internet gelince çalıştırır, telefon yeniden başlasa da işi unutmaz |
| osmdroid | OpenStreetMap haritası; Google hizmeti gerektirmez |
| Android Keystore | Telsiz imza anahtarı telefondan dışarı çıkmaz |

Ekranlar sunucuya ya da veritabanına doğrudan erişmez, yalnızca ViewModel'in durumunu okur. Bu sayede ekranlar sunucu hazır olmadan sahte bir API ile geliştirilebildi.

## 3. Kayıtların yolu: önce telefona, sonra sunucuya

Saha görevlisi ya da şoför "Kaydet"e bastığında kayıt sunucuya değil, önce telefondaki kuyruğa yazılır. İnternet olmasa da işlem başarılı olur. Kuyruk beş tür kayıt taşır: ihtiyaç, yol kapanması, yol yoğunluğu, nokta güvenliği ve teslimat.

1. Kayda benzersiz bir kimlik (`cihaz_kayit_id`, UUID) ve zaman verilir.
2. Kayıt `bekleyen_kayitlar` tablosuna yazılır. Üst çubuk "3 kayıt bekliyor" gösterir.
3. WorkManager, internet varsa hemen, yoksa bağlantı gelince gönderimi başlatır.
4. Sunucunun yanıtına göre:

| Yanıt | Anlamı | Telefon ne yapar |
|---|---|---|
| 201 | Yeni kayıt işlendi | Kuyruktan siler |
| 200 `zaten_islendi` | Bu kimlik daha önce gelmiş | Siler (başarı sayılır) |
| 401 / 403 (`oturum_gecersiz`, `hesap_onaysiz`) | Kişinin durumu: hesap onay bekliyor ya da yeniden giriş gerekli | **Silmez, bekletir.** Onay gelince ya da giriş yapılınca gönderilir |
| Diğer 4xx | Veri geçersiz (bilinmeyen nokta vb.) | Tekrar denemez, kaydı **hatalı** işaretler, Türkçe mesajı saklar |
| 5xx, ağ yok | Geçici sorun | Bekletir, artan aralıklarla tekrar dener |

Aynı kimlik ikinci kez gelirse sunucu kaydı işlemez. Bu sayede telefonun kaydı tekrar göndermesi güvenlidir, çift sayım olmaz.

Sunucunun hata kodları kullanıcıya Türkçe gösterilir: `nokta_bulunamadi` → "Nokta bulunamadı (N99 senaryoda yok)". Doğrulama hatalarının ayrıntısı İngilizce geldiği için yalnızca "Kayıt eksik veya hatalı" yazılır.

## 4. İnternet yokken okuma

Senaryo, aktif plan ve rota her başarılı yanıtta telefondaki `onbellek` tablosuna yazılır. Bağlantı yoksa ya da sunucu geçici hata (5xx) verirse son yanıt gösterilir ve ekran "Çevrimdışı · son güncelleme …" uyarısı verir. Şoför sahada bağlantıyı kaybetse de rotası ekranda kalır, teslimatları kuyruğa yazmaya devam eder. Teslim edilen duraklar da önbellekte tutulur; uygulama kapanıp açılsa da durak "teslim edildi" görünür (#60).

Saha görevlisinin girdiği ihtiyaç, kayıt kuyruktayken de listede yeni değeriyle görünür (#68).

Sunucu "yok" derse (4xx, ör. `plan_yok`) önbellek kullanılmaz. Silinmiş ya da hiç üretilmemiş bir plan eski kopyadan gösterilirse şoförü yanıltır.

## 5. Rota güncellemesi

Yol kapanınca sunucu planı yeniden hesaplar ve plan sürümünü (`surum`) bir artırır. Şoför ekranı açıkken uygulama sürümü **5 saniyede bir** sorar, değişmişse rotayı yeniden indirir. Saha görevlisi kapalı yolu haritada yolun üzerine dokunarak bildirir; kayıt yalnızca konumu taşır, sunucu en yakın sokağı iki kavşak arasında kapatır (karar K9). Bu bildirim "acil iş" olarak gönderilir, böylece Android'in pil tasarrufu gönderimi geciktirmez.

T3'ün hedefi "yol kapanması bildiriminden yeni rotanın şoför ekranında görünmesine ≤ 10 sn" olarak belirlendi. Beklenen en kötü süre: sahadan gönderim yaklaşık 1–2 sn + sorma aralığı 5 sn + rota indirme 1 sn'nin altı ≈ **7 sn**. Ön denemede yeni rota telefonda 4,1 saniyede göründü.

Rota yanıtı her durak için sokak çizgisini de verir (`yol_cizgisi`). Uygulama haritayı bu çizgiyle çizer; kapalı sokaklar kırmızı ✕, yoğun sokaklar turuncu "!" ile görünür.

## 6. İnternet hiç yokken rota: sokak ağı telefonda

Sunucuya hiç ulaşılamazsa beş saniyelik sorma işe yaramaz. Bu yüzden telefon, internet varken bölgenin sokak ağını bir kez indirir (`GET /sokak-agi`, yaklaşık 600 KB) ve saklar. Ağ değişmediyse sunucu 304 döner, yeniden indirilmez.

Telefonda sunucudaki hesabın Kotlin karşılığı çalışır: sokak mesafesi (Dijkstra), kapalı sokağın iki kavşak arası kapatılması, durakların öncelik ağırlıklı sıralanması. Telsizle bir kapanma haberi gelince şoförün kalan rotası telefonda yenilenir; teslim edilen duraklar yerinde kalır, yükler araçlar arasında taşınmaz. Sunucu sonradan yeni sürüm verirse onunki geçerli olur.

Telefonla sunucunun aynı sonucu vermesi şarttır; yoksa şoför internet gelince farklı bir rotaya atlar. Bunu **eşitlik testleri** denetler: sunucu örnek girdiler için kendi sonucunu bir dosyaya yazar, telefonun birim testi aynı girdileri Kotlin'le yeniden hesaplar ve karşılaştırır.

| Kural | Örnek | Sonuç |
|---|---|---|
| Kapanmayla rota yenileme | 10 senaryo/araç | Aynı duraklar, km ±0,01, varış ±0,1 dk |
| Güvensiz durağın çıkması ve geri gelmesi | 10 | Aynı |
| Yoğun sokak mesafesi | 506 nokta çifti | Aynı |
| Aciliyetten öncelik | 19 | Aynı |
| Herkes ekranı (telefon ve web) | 345 sonuç | Aynı |

İnternet yokken harita karoları da gelmez. Bu durumda harita zemini olarak indirilen sokak ağı çizilir (#108), böylece şoför sokakları yine görür.

## 7. Telsiz: internetsiz haber

Depremde baz istasyonları çökebilir. Uygulama kısa, imzalı mesajlarla telefondan telefona haber taşır (#96):

```
YR1;K;s1;Xb3kQ9aZ;17;1766923200;38.67765,39.22589;<imza>
```

- **Türler:** `K` kapalı yol, `I` ihtiyaç, `G` nokta güvenliği. Mesaj en çok 200 bayttır (LoRa paketi sınırı).
- **İmza:** Her telefonun Android Keystore'da bir ECDSA P-256 anahtarı vardır. Açık anahtarlar internet varken sunucuya kaydedilir ve şoför telefonuna indirilir. İmzası tutmayan ya da tanınmayan cihazdan gelen mesaj kullanılmaz; böylece sahte "yol kapandı" haberi rotayı değiştiremez.
- **Tekrar:** (cihaz, sıra) çifti aynı mesajın iki kez işlenmesini önler.
- **Kanal:** Uygulamanın geri kalanı yalnızca `TelsizKanali` arayüzünü bilir. Şimdilik bilgisayardaki bir benzetici kullanılıyor: mesajları gecikmeli ve kayıplı aktarıyor, 200 bayttan uzununu düşürüyor. Atölyede LoRa modülü bulunursa yalnızca bu arayüzün yeni bir uygulaması yazılır.

## 8. Saha bildirimleri

**Aciliyet soruları (#110).** Saha görevlisi önceliği kendisi seçmez; birkaç soruya cevap verir, öncelik cevaplardan hesaplanır. Böylece iki görevli aynı durumu farklı derecelendirmez. Sorular: **güvenli içme suyu** kaç saat yeter, ilacı biten hasta ya da yaralı sayısı, hassas kişi (bebek, yaşlı, engelli) sayısı, barınak (açıkta, çadır/araç, bina), hava soğuk mu, son yardım kaç saat önce geldi.

- **Kritik:** güvenli su 6 saatten az yeter, ilacı biten hasta ya da yaralı var, ya da kişiler açıkta ve hava soğuk.
- **Yüksek:** güvenli su 24 saatten az; hassas kişilerin oranı %20 ya da üstü; kişiler açıkta; çadırda ya da araçta ve hava soğuk; hiç yardım gelmemiş ya da son yardım 24 saatten önce.
- Eşikler örnektir, uzmanla belirlenecek.

Deprem sonrası şebeke ya da kuyu suyu toprak ve çamur karıştığı için içilmez; "su var" yalnızca şişe ya da dağıtılmış güvenli su demektir. Ekran sonucu ve gerekçesini ("Güvenli su 6 saatten az") canlı gösterir. Kural telefonda ve sunucuda aynıdır (19 örnekle denetlenir). Öncelik değişirse sunucu o noktaya yük taşıyan aracın kalan duraklarını yeniden sıralar.

**Kontrol edilecek noktalar (#119).** Hiç bildirim gelmeyen nokta sorunsuz sayılmaz; listenin başında "Hiç bildirim yok · kontrol edilecek" diye görünür. Bildirim gelen noktada son bildirimin zamanı yazar.

**Nokta güvenliği (#109).** Görevli bir noktayı "güvenli değil" bildirince araç oraya gönderilmez: durak rotadan çıkar, yük araçta bekler, talep karşılanmamış sayılır. Nokta yeniden güvenli bildirilince durak aynı araca geri eklenir. Haber telsizle de gider.

**Yol yoğun (#121).** Kapalı ile açık arasında bir durum: sokak kapanmaz ama 3 kat uzun sayılır. Rota başka bir yol daha kısaysa oradan gider. "Yoğunluk bitti" bildirimi yoğunluğu kaldırır; kapalı yolu açmaz.

**Çadır (#111).** Barınma ihtiyacı için çadır malzemesi eklendi; senaryoda yoksa alan görünmez. S4 "Barınma kıtlığı" senaryosu bunu kullanır.

## 9. Hesaplar ve onay

Grup değerlendirmesindeki öneriyle (#98) saha görevlisi ve şoför hesapla girer. Herkes ekranı girişsiz kalır.

- **Hesap açma:** kullanıcı adı, parola, ad, bağlı olduğu kuruluş. Şoför ayrıca plaka, araç türü (kamyonet, kamyon, tır, otomobil) ve kapasite; saha görevlisi görev bölgesi girer.
- **Onay:** Yeni hesap "Onay bekleniyor" ekranında kalır. Koordinatör kendi ekranından kuruluşu ve araç bilgisini kontrol edip onaylar. Onaysız hesabın bildirimleri plana girmez; telefonda silinmez, onay gelince gönderilir (Bölüm 3).
- **Oturum:** Giriş bir kez internetle yapılır. Belirteç telefonda saklanır, her isteğe eklenir; internet yokken saklanan oturumla devam edilir.
- **Rol:** Sunucu her kaydı rolüne göre denetler: ihtiyacı saha görevlisi, teslimatı şoför gönderir; yol durumunu ikisi de bildirebilir.
- **Geçiş dönemi:** Girişsiz eski kayıtlar şimdilik kabul edilir. Bütün telefonlar güncellenince sunucuda tek ayarla (`YARDIMROTA_ZORUNLU_GIRIS=1`) giriş zorunlu olur.

## 10. GPS

Telefonun GPS'i uydudan çalışır, internet istemez (#128). Konum **yalnızca telefonda** kullanılır, sunucuya gönderilmez; gerçek araç takibi kapsam dışıdır.

- **Şoför:** Haritada "Buradasınız" noktası ve sıradaki durağa **sokaktan** mesafe ile süre: "Sıradaki durak Toplanma alanı 1: sokaktan 0,4 km · yaklaşık 1 dk". Kapalı yollar kapalı, yoğun yollar uzun sayılır.
- **Saha görevlisi:** "Bulunduğum yer" düğmesi konumu seçili yer yapar; görevli durduğu yolu tek dokunuşla bildirir.
- Senaryo bölgesi temsili olduğu için gerçek telefonda "Konumunuz sokak haritasının dışında" yazar. Gösterimde emülatörün sahte konumu kullanılır.

## 11. Herkes ekranı ve web sayfası

Afetzedenin en çok sorduğu "en yakın hastane, toplanma alanı nerede, şehirden nasıl çıkarım" sorusu için girişsiz bir ekran var (#97). Kişi haritada bulunduğu yere dokunur; her tür için en yakın yer **açık yollardan** hesaplanır ve yolu çizilir. Hastane ve karakollar temsilidir; durumu bilinmeyenler belirtilir.

Yardım araçlarının geçtiği sokaklar "yardım koridoru" sayılır ve kişinin hesabında 3 kat uzun tutulur: yakında başka bir yol varsa rota koridordan kaçınır, kaçınamıyorsa "Araçlara yol verin" uyarısı çıkar. Kalabalığın yardım araçlarının yolunu tıkamaması için.

Uygulama yalnızca Android'de çalışır. iPhone'u olanlar için aynı ekran bir **web sayfası** olarak da var (`/herkes/`). Hesap tarayıcıda yapılır, konum gönderilmez; sonuçlar telefonla aynıdır (345 örnekle denetlenir).

## 12. Uygulama güncellenince veriler

Telefonda gönderilmeyi bekleyen kayıtlar uygulama güncellendiğinde silinmez. Veritabanı şeması her değiştiğinde bir geçiş (migration) yazılır ve şema dosyası repoda saklanır. Şema şu an sürüm 3'tedir: hatalı kayıt alanı (sürüm 2) ve önbellek tablosu (sürüm 3). Sonradan eklenen kayıt türleri (yoğunluk, güvenlik) mevcut tabloya sığdığı için şema değişmedi. Oturum ve sokak ağı veritabanının dışında, uygulama dosyalarında tutulur.

## 13. Doğrulama

| Test | Nerede | Kapsam | Sonuç |
|---|---|---|---|
| Birim testleri | Bilgisayar, her PR'da GitHub Actions | Senkronizasyon, ViewModel, önbellek, hata mesajları, oturum, telsiz imzası, GPS mesafesi | 77 test, 76 geçti, 1 atlandı |
| Eşitlik testleri | Bilgisayar | Telefon hesabı = sunucu hesabı (Bölüm 6) | Hepsi aynı |
| Geçiş testi | Emülatör (Android 16) | Sürüm 1 ve 2'de yazılmış kayıtlar sürüm 3'te korunuyor mu | 2 test geçti |
| Gerçek sunucu, emülatör | Emülatör + yerel sunucu | Hesap aç → onay bekle → koordinatör onaylar → bildirim gönder; aciliyet formu; yol yoğun; GPS mesafesi; web sayfası | Geçti |
| T4, telefon | Samsung Galaxy A24, Android 16 | Uçak modunda 20 ihtiyaç kaydı | 4 sn içinde sunucuda; 0 eksik, 0 tekrar |

T4'te sunucu yeniden başlatılıp aynı kayıtlar tekrar gönderildiğinde hiçbiri ikinci kez işlenmedi. T3, iki telefonla S1 senaryosunda ölçülecek.

## 14. Sınırlılıklar

- **Bağlantı şifresiz (HTTP).** Belirteç ağda açık gider; yalnızca güvenilen yerel ağda gösterim içindir. Aynı nedenle tarayıcılar web sayfasında konum vermez, kişi haritaya dokunur.
- **Belirtecin süresi dolmaz,** sunucu tarafında çıkış yok. Telefon kaybolursa koordinatörün hesabı kapatması gerekir (henüz ekranı yok).
- **Telsiz bir benzetici.** Gerçek LoRa modülüyle denenmedi; menzil ve gecikme ölçülmedi.
- Hangi ihtiyaç bildiriminin en yeni olduğu telefonun saatine göre belirlenir. Saati yanlış bir telefon karışıklık yaratabilir.
- Sorma aralığı 5 sn olduğu için rota değişikliği birkaç saniye sonra görünür. Anlık bildirim (push) kullanılmadı.
- Şoförün girdiği araç kapasitesi henüz plana girmiyor; plan senaryodaki araç bilgisini kullanır.
- Yeniden planlama aracın GPS konumundan değil, son teslim edilen duraktan başlar.
- iPhone uygulaması yok; iPhone'da yalnızca herkese açık web sayfası açılır.
- Hastane, karakol, şehir çıkışları ve bütün konumlar temsilidir.
