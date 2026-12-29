# Mobil uygulama (Android)

Sorumlular: **Elif** (veri katmanı, senkronizasyon: `data/`, `sync/`) ve **Meryem** (ekranlar, harita: `ui/`). Görevler: [docs/02-roller-ve-gorevler.md](../docs/02-roller-ve-gorevler.md)

## Projeyi açma

1. Android Studio → *Open* → bu `mobile/` klasörü (repo kökünü değil)
2. Gradle senkronizasyonunu bekle, emülatörü seç, ▶ Çalıştır
3. Komut satırından: `./gradlew assembleDebug testDebugUnitTest` (JDK 17 veya 21)

İskelet: AGP 9.4.1, Gradle 9.6, compileSdk/targetSdk 37, minSdk 26. Sürümler `gradle/libs.versions.toml` içinde.

## Neler hazır

| Parça | Dosya | Durum |
|---|---|---|
| Rol seçimi + gezinme | `ui/rol/`, `ui/Navigasyon.kt` | Çalışıyor |
| Saha ekranı: nokta listesi, ihtiyaç formu, kapalı yol haritası | `ui/saha/SahaEkrani.kt`, `KapaliYolHaritasi.kt` | İlk sürüm çalışıyor |
| Şoför ekranı: araç seçimi, harita, durak listesi, teslim | `ui/sofor/SoforEkrani.kt`, `RotaHaritasi.kt` | İlk sürüm çalışıyor |
| Yükleniyor / boş / hata / çevrimdışı durumları | `ui/ortak/Durumlar.kt` | Hazır, metinler `strings.xml`'de |
| Üst çubukta senkron durumu | `ui/ortak/UstCubuk.kt` | Bekleyen kayıt sayısı |
| API arayüzü + DTO'lar | `data/remote/` | docs/07 ile aynı alanlar |
| Kayıt kuyruğu ve önbellek (Room) | `data/local/`, `data/repo/` | Hazır, geçişli (v3) |
| Senkronizasyon (WorkManager) | `sync/` | Hazır, acil gönderim |
| Testler | `app/src/test/`, `app/src/androidTest/` | Birim + cihazda geçiş testi |

Ekran görüntüleri: [ana README](../README.md#ekran-görüntüleri). Görsel tasarım (renkler, ikonlar, karanlık tema, erişilebilirlik) Meryem'de (#12).

## Bağımlılıklar

| Amaç | Kütüphane |
|---|---|
| Arayüz | Jetpack Compose, Material 3, Navigation Compose |
| Durum | ViewModel, StateFlow |
| Ağ | Retrofit + OkHttp + Gson |
| Yerel kayıt | Room |
| Arka plan senkronizasyon | WorkManager |
| Harita | osmdroid (OpenStreetMap, API anahtarı gerekmez) |

## Paket yapısı

```
com.yardimrota.app
├── data/
│   ├── remote/     # Retrofit arayüzü (docs/07), DTO'lar
│   ├── local/      # Room: BekleyenKayit, Onbellek
│   └── repo/       # Önce yerele yaz, sonra kuyruğa ekle
├── rota/           # Telefonda internetsiz rota: sokak ağı, Dijkstra, durak sırası (#95)
├── sync/           # SenkronWorker (WorkManager)
├── telsiz/         # İmzalı kısa telsiz mesajı, telsiz kanalı (#96)
├── ui/
│   ├── ortak/      # Üst çubuk, durum kutuları, sayı alanları, biçimleme
│   ├── rol/        # Rol seçimi
│   ├── saha/       # İhtiyaç girişi, yol kapanması
│   ├── sofor/      # Harita, rota, teslim onayı
│   └── tema/       # Renkler
└── MainActivity.kt
```

## Ekranlar

1. **Rol seçimi:** Saha görevlisi / Şoför
2. **Saha → İhtiyaç girişi:** nokta seç, kişi sayısı, 4 malzeme, öncelik → *Kaydet* (internet yoksa da kaydedilir)
3. **Saha → Kapalı yol:** tam ekran haritada kapalı yola dokun → *Bildir*
4. **Şoför → Rota:** araç seç, haritada çizgi + numaralı duraklar, alt listede duraklar
5. **Şoför → Durak detayı:** yük listesi, teslim edilen miktarı düzenle → *Teslim edildi*
6. Üst çubukta senkronizasyon durumu: "3 kayıt gönderilmeyi bekliyor" / "Bekleyen kayıt yok"

Taslaklar ve gezinme akışı: [docs/ekranlar](../docs/ekranlar/README.md).

Form ve durak detayı ayrı sayfa değil, **alt sayfa** (`ModalBottomSheet`): ViewModel tek kalır, geri tuşu sayfayı kapatır. Sayı alanları "12,5" ve "12.5" kabul eder.

**Harita (K9):**
- **Şoför:** rota `yol_cizgisi` ile sokakları izler. Alan yoksa (kuş uçuşu senaryo) durakları düz bağlar. Kapalı sokaklar (`kapali_sokaklar`) kırmızı ✕ ile görünür. Plan sürümü değişince senaryo da yeniden okunur.
- **Saha:** "Kapalı yol bildir" tam ekran harita açar. Görevli kapalı yola dokunur, "Bildir" der. Kayıt `{"konum": [enlem, boylam]}` olarak kuyruğa yazılır, sunucu en yakın sokağı iki kavşak arasında kapatır.
- Ortak parçalar `ui/ortak/Harita.kt`. Köşede OpenStreetMap atfı görünür.
- Teslim edilen duraklar plan ve araç anahtarıyla önbellekte tutulur, ekran yeniden açılınca kaybolmaz (#60).

## Ekranlar için veri (Meryem)

Ekranlar veriyi ViewModel'lerden alır, API'ye veya Room'a doğrudan dokunmaz. Sunucu hazır olana kadar `SAHTE_API = true` (`app/build.gradle.kts`): veriler `SahteApiServisi` içinde (3 nokta, 2 araç).

```kotlin
// Saha
val vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)
val durum by vm.durum.collectAsState()          // yukleniyor, noktalar, yuklemeHatasi, mesaj
val hata = vm.ihtiyacKaydet("N01", kisi = 120, oncelik = "kritik", talep = Miktarlar(suL = 360.0))
// hata == null → kaydedildi, liste hemen güncellenir; değilse ekranda göster ("Kişi sayısı negatif olamaz" vb.)
vm.yolKapanmasiBildir(listOf(38.6778, 39.2261))  // haritada dokunulan [enlem, boylam]
vm.mesajGosterildi()                            // Snackbar gösterildikten sonra

// Şoför
val vm: SoforViewModel = viewModel(factory = SoforViewModel.Fabrika)
val durum by vm.durum.collectAsState()          // araclar, seciliArac, rota, teslimEdilenler, hata
vm.aracSec("A1")                                // rota yüklenir, 5 sn'de bir sürüm kontrol edilir
vm.teslimEt("N01", durak.yuk)                   // null → kuyruğa yazıldı
```

Sunucunun reddettiği kayıtlar `KayitDeposu.hataliKayitlar` akışında, `kaliciHata` alanında Türkçe mesajla durur (ör. "Nokta bulunamadı (N99 senaryoda yok)"). Ekran bunu olduğu gibi gösterebilir.

Harita çizgisi: `durum.rota?.cizgiNoktalari(depoKonumu)` depo → (geçişler → durak) × n sırasıyla konum listesi verir. Geçiş noktalarına işaret konmaz, araç orada durmaz (#28).

`viewModel(...)` için `androidx.lifecycle.viewmodel.compose.viewModel` import edilir.

## İnternet yokken okuma (önbellek)

Senaryo, aktif plan ve rota her başarılı yanıtta Room'daki `onbellek` tablosuna yazılır (`OnbellekliVeri`). Ağ yoksa ya da sunucu 5xx dönerse son yanıt gösterilir. 4xx (ör. `plan_yok`) önbelleğe düşmez, çünkü sunucu "yok" diyorsa eski veri yanıltır.

Ekran için: `durum.onbellekZamani` doluysa veri o zamandan (ms) kalmadır. Üstte "Çevrimdışı · son güncelleme 14:32" gibi bir uyarı gösterilmeli.

## İnternetsiz rota ve telsiz (#95, #96)

- **Sokak ağı:** Uygulama açılırken internet varsa sunucudan indirilir (`GET /sokak-agi`, yaklaşık 600 KB) ve telefonda saklanır (`SokakAgiDeposu`). `CevrimdisiRota.yenile()` yeni kapanan sokağa göre aracın kalan rotasını telefonda hesaplar; sonuç sunucuyla aynıdır (`CevrimdisiRotaTest`).
- **Telsiz mesajı:** `YR1;K;s1;<cihaz>;<sıra>;<zaman>;38.67776,39.22614;<imza>`, yaklaşık 140 bayt, en çok 200. İmza ECDSA P-256; gizli anahtar Android Keystore'da (`KeystoreAnahtari`). İmzasız, değiştirilmiş ya da tanınmayan cihazdan gelen mesaj yok sayılır (`TelsizDogrulayici`). Biçimin ayrıntısı `telsiz/TelsizMesaji.kt` başında.
- **Telsiz kanalı:** `TelsizKanali` arayüzü. LoRa modülü olmadan `BenzetimKanali` kullanılır: telefonlar bilgisayardaki benzeticiye bağlanır, benzetici mesajı gecikmeli ve kayıplı diğer telefonlara aktarır.

```bash
python mobile/araclar/telsiz_benzetici.py --port 8001 --gecikme 1-3 --kayip 0.1
adb -s <telefon> reverse tcp:8001 tcp:8001     # her telefon için
```

Atölyede LoRa modülü bulunursa (ör. Meshtastic) `TelsizKanali`'nın yeni bir uygulaması yazılır, gerisi değişmez.

## Veritabanı değişikliği

Telefondaki gönderilmemiş kayıtlar uygulama güncellenince **silinmez**. Şema değişirse:

1. `YardimRotaVeritabani` içinde `version`'ı artır ve yeni bir `Migration` yaz, `MIGRASYONLAR`'a ekle.
2. Derle: Room yeni şemayı `app/schemas/` altına yazar, bu dosyayı commit et.
3. `MigrasyonTest`'e bir test ekle ve emülatörde çalıştır: `./gradlew connectedDebugAndroidTest`

## Çevrimdışı kural

Her kayıt önce Room'a `cihaz_kayit_id = UUID.randomUUID()` ile yazılır, sonra WorkManager ile gönderilir. Sunucu aynı kimliği iki kez işlemez (bkz. [API sözleşmesi](../docs/07-api-sozlesmesi.md)). Test: T4 ([test planı](../docs/06-test-plani.md)).

## Sunucuya bağlanma

Kod değiştirilmez. Ayarlar `mobile/local.properties` dosyasına yazılır (bu dosya commit edilmez, herkesin kendi ayarı):

```properties
yardimrota.sahteApi=false
# Emülatör için bu satır gerekmez (varsayılan http://10.0.2.2:8000/)
yardimrota.sunucu=http://192.168.1.20:8000/
# yardimrota.senaryo=ornek
```

Android Studio'da Gradle eşitlenir, uygulama yeniden kurulur. Komut satırında da verilebilir: `./gradlew installDebug -Pyardimrota.sahteApi=false -Pyardimrota.sunucu=http://192.168.1.20:8000/`

- Bilgisayarın IP'si: macOS `ipconfig getifaddr en0`, Windows `ipconfig` (Wi-Fi → IPv4), Linux `hostname -I`. Sondaki `/` gereklidir.
- Sunucu `--host 0.0.0.0` ile başlatılır, senaryo yüklenip plan üretilir ([sunucu README](../backend/README.md) 2. ve 3. adım).
- Debug sürümü her adrese HTTP ile bağlanabilir (`src/debug/res/xml/network_security_config.xml`), IP eklemeye gerek yok. Release sürümü yalnızca emülatör adresine izin verir.

## Telefon hazırlığı

T3 ve T4 için Elif'in ve Meryem'in telefonları kullanılır (karar K7). Gereken: **Android 8.0 veya üstü**, USB kablosu. iOS gerekmez.

1. **Geliştirici seçenekleri:** Ayarlar → Telefon hakkında → *Yapım numarası*na 7 kez dokunun.
2. **USB hata ayıklama:** Ayarlar → Sistem → Geliştirici seçenekleri → *USB hata ayıklama* açık.
3. Telefonu bilgisayara takın, telefonda çıkan "USB hata ayıklamaya izin ver" sorusuna *İzin ver* deyin. `adb devices` telefonu `device` olarak göstermeli.
4. Telefon ve bilgisayar aynı Wi-Fi'de (ya da bilgisayar telefonun erişim noktasına bağlı). `local.properties`'e bilgisayarın IP'si yazılır ("Sunucuya bağlanma").
5. Android Studio'da cihaz seçilip *Run*. Uygulama telefona kurulur.
6. Telefonun tarayıcısında `http://<bilgisayarın IP'si>:8000/saglik` açılıyorsa bağlantı tamam.

T4 (uçak modu) için ayrıca: telefonda bildirim izni verilsin. Android 12 altında arka planda gönderim bildirimi görünür.

## T3 ölçümü (iki telefon)

Uygulama yol kapanması kaydında, kaydın sunucuya ulaşmasında ve yeni rotanın şoför ekranına gelmesinde `YardimRotaT3` etiketiyle zaman damgalı kayıt yazar (`OlcumKaydi`). `araclar/t3_olc.py` bunları iki telefondan toplar, telefon saatlerini bilgisayara göre düzeltir ve süreyi hesaplar.

1. İki telefon USB ile bağlanır, `python araclar/t3_olc.py` seri numaralarını listeler.
2. `python araclar/t3_olc.py SAHA_SERI SOFOR_SERI --temizle`
3. Şoför telefonunda araç seçilir, ekran açık kalır. Saha telefonunda "Kapalı yol bildir" haritası açılır, şoförün rotasındaki bir sokağa dokunulup bildirilir. Gerekirse tekrarlanır. Şehir içinde tek sokak kapanması yolu çoğu zaman yalnızca birkaç yüz metre uzatır; rota yine yeni sürümle gelir.
4. `python araclar/t3_olc.py SAHA_SERI SOFOR_SERI` her deneme için süreyi, ortancayı ve en kötüyü verir.

Örnek çıktı (emülatör ve yerel sunucu, saha kaydı benzetildi):

```text
 #   gönderim       T3  sonuç
 1     0.1 sn    4.2 sn  geçti  (plan=p-001 surum=2 arac=A1)
 2     0.1 sn    2.7 sn  geçti  (plan=p-001 surum=3 arac=A1)
 3     0.1 sn    1.6 sn  geçti  (plan=p-001 surum=4 arac=A1)
3 ölçüm · ortanca 2.7 sn · en kötü 4.2 sn · hedef ≤ 10 sn
```

Rota değişmeyen bir kapanmada sürüm artmaz, o deneme "yeni rota gelmedi" görünür ve sayılmaz.

## T4 ölçümü (çevrimdışı kayıt)

Uygulama ihtiyaç, yol kapanması ve teslimat için `YardimRotaT3` etiketiyle kaydetme, iletim ve ret olaylarını yazar. Teslimat ölçümünden önce şoför telefonuna bu olayları içeren sürümü kurun. Bekleyen kayıtları önce eşitleyin. `araclar/t4_say.py` her kimliği ve kayıt türünü sunucunun SQLite dosyasındaki `saha_kayitlari` tablosuyla, teslimatları ayrıca `teslimatlar` tablosuyla karşılaştırır. Dosyayı salt okunur açar.

1. Saha telefonu USB ile bağlanır, uygulama sunucuya bağlı açılır ve noktalar görünür.
2. Ayrı bir deneme başlatın. `--temizle` seçili cihazların **tüm logcat geçmişini** siler. Önce varsa T3 ve diğer ölçüm kanıtlarını saklayın. Alternatif olarak yalnızca deneme aralığına ait günlük dosyalarıyla çalışın.
3. Uçak modu açılır, 20 ihtiyaç kaydı girilir ("20 kayıt gönderilmeyi bekliyor" görünür). Uçak modu kapatılır, "Güncel" yazısı beklenir.
4. `python araclar/t4_say.py SAHA_SERI` telefonda oluşan, sunucuya ulaşan ve eksik kayıtları sayar. Veritabanı başka yerdeyse `--db YOL`.

### Karma deneme

S1'de şoförün rotasını ve saha listesini bağlantı varken yükleyin. İki telefonda uçak modunda kayıt girin. Bağlantı geri geldiğinde her iki cihazdaki kuyrukların boşalmasını bekleyin. Komutları `mobile/` dizininde çalıştırın.

```text
python araclar/t4_say.py SAHA_SERI SOFOR_SERI --beklenen 20 --yol 1 --teslimat 1 --csv t4-karma.csv
python araclar/t4_say.py SAHA_SERI SOFOR_SERI --beklenen 4 --yol 2 --teslimat 2 --csv t4-ek.csv
```

`--beklenen` toplam hedeftir. İlk örnek 18 ihtiyaç, 1 kapanma ve 1 teslimat, ikinci örnek yalnızca 2 kapanma ve 2 teslimat bekler. Hedefleri denemeden önce belirleyin. T3 bildirimlerini aynı sayım aralığına dahil etmeyin.

Telefon bağlamadan, aynı denemenin UTF-8 logcat dosyaları ve sunucu veritabanıyla da sayım yapılabilir.

```text
python araclar/t4_say.py --gunluk saha.log --gunluk sofor.log --db test.db --beklenen 4 --yol 2 --teslimat 2 --csv t4-dosya.csv
python -m unittest discover -s araclar -p test_t4_say.py
```

Çıktıdaki Markdown tablosunu rapora kopyalayabilirsiniz. CSV'de yalnızca tür bazında sayılar ve toplam bulunur. Araç eski CSV'nin üzerine yazmaz. Eksik sütunu, cihazda görülen ama sunucuda doğru türle bulunamayan kimlikleri sayar. Cihazda hiç oluşmayan kayıtlar hedef ve benzersiz sayılarının farkından anlaşılır. Yineli iletim, aynı kimlik için fazladan başarılı gönderim olayıdır ve tek başına testi başarısız kılmaz. Tekrar kontrolü kimliğe dayanır. Farklı kimliklerle aynı içeriği göndermek ayrı kayıt sayılır. Çıkış kodları başarı için 0, ölçüt karşılanmadığında 1, kullanım veya dosya hatasında 2'dir.
