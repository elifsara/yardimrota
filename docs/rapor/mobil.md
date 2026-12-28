# Mobil uygulama: veri katmanı

> **Taslak.** Yazan: Elif Sara Han. Bu bölüm uygulamanın veri, senkronizasyon ve önbellek katmanını anlatır. Ekranlar ve harita Meryem'in bölümündedir. Bölüm 8'deki sonuçların çoğu emülatörde ve yerel sunucuyla alındı; T4 telefonda da ölçüldü, T3 telefon ölçümünden sonra güncellenecek.

## 1. Görevi

Uygulamanın iki kullanıcısı var. Saha görevlisi ihtiyaç ve kapalı yol bildirir, şoför rotasını görüp teslimatı onaylar. Veri katmanı ekranlarla sunucu arasında durur ve üç sorunu çözer:

- **İnternet kesilince kayıt kaybolmamalı.** Afet bölgesinde bağlantı sık kopar.
- **Aynı kayıt iki kez sayılmamalı.** Bağlantı yanıt gelmeden koparsa telefon kaydı yeniden gönderir.
- **Şoför güncel rotayı görmeli.** Yol kapanınca rota değişir, şoför bunu kısa sürede görmelidir.

## 2. Genel yapı

```mermaid
flowchart LR
  subgraph Telefon
    E[Ekranlar<br>Compose] --> VM[ViewModel<br>Saha / Şoför]
    VM -- kayıt --> KD[KayitDeposu]
    KD --> Q[(Room<br>bekleyen_kayitlar)]
    Q --> W[SenkronWorker<br>WorkManager]
    VM -- okuma --> OV[OnbellekliVeri]
    OV --> C[(Room<br>onbellek)]
  end
  W -- POST --> S[Sunucu]
  OV -- GET --> S
```

| Araç | Neden seçildi |
|---|---|
| Kotlin, Jetpack Compose | Android'in güncel arayüz araçları, ekipte Android deneyimi var |
| Retrofit + Gson | Sunucu uçlarını Kotlin arayüzü olarak tanımlar, JSON alan adlarını sözleşmeye birebir bağlar |
| Room | Telefonda SQLite'ı tür güvenli kullanır, şema değişikliklerini sürümler |
| WorkManager | Arka plan işini internet gelince çalıştırır, telefon yeniden başlasa da işi unutmaz |

Ekranlar sunucuya ya da veritabanına doğrudan erişmez, yalnızca ViewModel'in durumunu okur. Bu sayede ekranlar sunucu hazır olmadan sahte bir API ile geliştirilebildi.

## 3. Kayıtların yolu: önce telefona, sonra sunucuya

Saha görevlisi "Kaydet"e bastığında kayıt sunucuya değil, önce telefondaki kuyruğa yazılır. İnternet olmasa da işlem başarılı olur.

1. Kayda benzersiz bir kimlik (`cihaz_kayit_id`, UUID) ve zaman verilir.
2. Kayıt `bekleyen_kayitlar` tablosuna yazılır. Üst çubuk "3 kayıt bekliyor" gösterir.
3. WorkManager, internet varsa hemen, yoksa bağlantı gelince gönderimi başlatır.
4. Sunucunun yanıtına göre:

| Yanıt | Anlamı | Telefon ne yapar |
|---|---|---|
| 201 | Yeni kayıt işlendi | Kuyruktan siler |
| 200 `zaten_islendi` | Bu kimlik daha önce gelmiş | Siler (başarı sayılır) |
| 4xx | Veri geçersiz (bilinmeyen nokta vb.) | Tekrar denemez, kaydı **hatalı** işaretler, Türkçe mesajı saklar |
| 5xx, ağ yok | Geçici sorun | Bekletir, artan aralıklarla tekrar dener |

Aynı kimlik ikinci kez gelirse sunucu kaydı işlemez. Bu sayede telefonun kaydı tekrar göndermesi güvenlidir, çift sayım olmaz.

Sunucunun hata kodları kullanıcıya Türkçe gösterilir: `nokta_bulunamadi` → "Nokta bulunamadı (N99 senaryoda yok)". Doğrulama hatalarının ayrıntısı İngilizce geldiği için yalnızca "Kayıt eksik veya hatalı" yazılır.

## 4. İnternet yokken okuma

Senaryo, aktif plan ve rota her başarılı yanıtta telefondaki `onbellek` tablosuna yazılır. Bağlantı yoksa ya da sunucu geçici hata (5xx) verirse son yanıt gösterilir ve ekran "Çevrimdışı · son güncelleme …" uyarısı verir. Şoför sahada bağlantıyı kaybetse de rotası ekranda kalır, teslimatları kuyruğa yazmaya devam eder. Ekran açıkken bağlantı koparsa uyarı 5 saniyelik sürüm kontrolünde çıkar, bağlantı gelince kalkar. Teslim edilen duraklar da önbellekte plan ve araç anahtarıyla tutulur; uygulama kapanıp açılsa da durak "teslim edildi" görünür (#60).

Saha görevlisinin girdiği ihtiyaç, kayıt kuyruktayken de listede yeni değeriyle görünür. Liste önbellekten yeniden yüklense de eski değere dönmez (#68).

Sunucu "yok" derse (4xx, ör. `plan_yok`) önbellek kullanılmaz. Silinmiş ya da hiç üretilmemiş bir plan eski kopyadan gösterilirse şoförü yanıltır.

## 5. Rota güncellemesi

Yol kapanınca sunucu planı yeniden hesaplar ve plan sürümünü (`surum`) bir artırır. Şoför ekranı açıkken uygulama sürümü **5 saniyede bir** sorar, değişmişse rotayı yeniden indirir. Saha görevlisi kapalı yolu haritada yolun üzerine dokunarak bildirir; kayıt yalnızca konumu taşır (`{"konum": [enlem, boylam]}`), sunucu en yakın sokağı iki kavşak arasında kapatır (karar K9). Bu bildirim "acil iş" olarak gönderilir, böylece Android'in pil tasarrufu gönderimi geciktirmez.

T3'ün hedefi "yol kapanması bildiriminden yeni rotanın şoför ekranında görünmesine ≤ 10 sn" olarak belirlendi. Beklenen en kötü süre: sahadan gönderim yaklaşık 1–2 sn + sorma aralığı 5 sn + rota indirme 1 sn'nin altı ≈ **7 sn**.

Plan sokak ağıyla yapıldığı için rota yanıtı her durak için sokak çizgisini de verir (`yol_cizgisi`, araç başına 7–18 KB, sıkıştırılmış 2–4 KB). Uygulama haritayı bu çizgiyle çizer; kapalı sokaklar kırmızı ✕ ile görünür. Çizgi yalnızca plan sürümü değişince indirilir. Kuş uçuşu senaryoda bu alan gelmez, uygulama durakları geçilecek noktalar (`gecilecek_noktalar`) üzerinden düz bağlar.

## 6. Uygulama güncellenince veriler

Telefonda gönderilmeyi bekleyen kayıtlar uygulama güncellendiğinde silinmez. Veritabanı şeması her değiştiğinde bir geçiş (migration) yazılır ve şema dosyası repoda saklanır. Geliştirme sırasında iki değişiklik oldu: hatalı kayıt alanı (sürüm 2) ve önbellek tablosu (sürüm 3).

## 7. Sunucu olmadan geliştirme

`SahteApiServisi` sunucuyla aynı arayüzü uygular ve örnek senaryoyu (3 nokta, 2 araç, dolaşmalı bir rota) döndürür. Tekrar gelen kayda gerçek sunucu gibi 200 verir. Ekranlar bu sayede sunucu bitmeden geliştirilebildi. Gerçek sunucuya geçmek için tek bir ayar (`SAHTE_API`) değiştirilir.

## 8. Doğrulama

| Test | Nerede | Kapsam | Sonuç |
|---|---|---|---|
| Birim testleri | Bilgisayar, her PR'da GitHub Actions | Senkronizasyon kuralları, ViewModel doğrulamaları, önbellek, hata mesajları, JSON alan adları | 33 test, 32 geçti, 1 atlandı |
| Gerçek sunucu testi | Bilgisayar + yerel sunucu | Uygulamanın kendi istemcisiyle okuma ve yazma uçları | Geçti (aşağıda) |
| Geçiş testi | Emülatör (Android 16) | Sürüm 1 ve 2'de yazılmış kayıtlar sürüm 3'te korunuyor mu | 2 test geçti |
| Gerçek güncelleme | Emülatör | Eski sürüm kurulu, bekleyen kayıt var, yeni sürüm üzerine kuruldu | Kayıt korundu, çökme yok |

Gerçek sunucu testinde sunucunun verdiği yanıtlar:

| Adım | Sunucu | Telefon |
|---|---|---|
| Senaryo, aktif plan, rota | 200 | Alanlar doğru çözüldü |
| İhtiyaç, teslimat, yol kapanması | 201 | Kuyruktan silindi |
| Aynı üç kayıt yeniden | 200 `zaten_islendi` | Başarı sayıldı, sunucuda tek kayıt kaldı |
| Yol kapanmasından sonra aktif plan | Sürüm arttı | – |
| Bilinmeyen nokta | 404 | Hatalı işaretlendi, tekrar denenmedi |

Bu test T4'ün telefon tarafının mantığını doğrular. **Telefonda T4 (28.12, Samsung A24, Android 16):** uçak modunda girilen 20 ihtiyaç kaydı bağlantı gelince 4 sn içinde sunucuya ulaştı; 0 eksik, 0 tekrar. Sunucu yeniden başlatılıp aynı kayıtlar tekrar gönderildiğinde hiçbiri ikinci kez işlenmedi. İki telefonla T3, yeniden planlama hızlandırıldıktan sonra ölçülecek.

## 9. Sınırlılıklar

- Bağlantı şifresiz (HTTP) ve kullanıcı girişi yok. Yalnızca güvenilen yerel ağda gösterim içindir.
- Hangi ihtiyaç bildiriminin en yeni olduğu telefonun saatine göre belirlenir. Saati yanlış bir telefon karışıklık yaratabilir.
- Sorma aralığı 5 sn olduğu için rota değişikliği en geç birkaç saniye sonra görünür. Anlık bildirim (push) kullanılmadı.
- Önbellek yalnızca son yanıtı tutar. Şoför çevrimdışıyken başka bir araca geçerse o aracın rotası daha önce açılmadıysa görünmez.
- Telefonda henüz uçtan uca test yapılmadı (ekranlar tamamlanınca yapılacak).
