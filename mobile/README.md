# Mobil uygulama (Android)

Sorumlular: **Elif** (veri katmanı, senkronizasyon: `data/`, `sync/`) ve **Meryem** (ekranlar, harita: `ui/`). Görevler: [docs/02-roller-ve-gorevler.md](../docs/02-roller-ve-gorevler.md)

## Projeyi açma

1. Android Studio → *Open* → bu `mobile/` klasörü (repo kökünü değil)
2. Gradle senkronizasyonunu bekle, emülatörü seç, ▶ Çalıştır
3. Komut satırından: `./gradlew assembleDebug testDebugUnitTest` (JDK 17 veya 21)

İskelet: AGP 9.4.1, Gradle 9.6, compileSdk/targetSdk 37, minSdk 26. Sürümler `gradle/libs.versions.toml` içinde.

## İskelette hazır olanlar

| Parça | Dosya | Durum |
|---|---|---|
| Rol seçimi + gezinme | `ui/rol/`, `ui/Navigasyon.kt` | Çalışıyor |
| Saha ekranı | `ui/saha/SahaEkrani.kt` | Boş, TODO listesi içinde |
| Şoför ekranı + OpenStreetMap haritası | `ui/sofor/SoforEkrani.kt` | Harita çalışıyor, rota TODO |
| Üst çubukta senkron durumu | `ui/ortak/UstCubuk.kt` | Room'daki bekleyen kayıt sayısını gösteriyor |
| API arayüzü + DTO'lar | `data/remote/` | docs/07 ile aynı alanlar |
| Bekleyen kayıt tablosu (Room) | `data/local/` | Hazır |
| "Önce yerele yaz" deposu | `data/repo/KayitDeposu.kt` | Hazır |
| Senkronizasyon (WorkManager) | `sync/SenkronWorker.kt` | Planlama hazır, gönderme TODO |
| Birim testi | `app/src/test/.../ApiSozlesmesiTest.kt` | JSON alan adlarını sözleşmeyle karşılaştırıyor |

## Bağımlılıklar

| Amaç | Kütüphane |
|---|---|
| Arayüz | Jetpack Compose, Material 3, Navigation Compose |
| Durum | ViewModel, StateFlow |
| Ağ | Retrofit + OkHttp + Gson |
| Yerel kayıt | Room |
| Arka plan senkronizasyon | WorkManager |
| Harita | osmdroid (OpenStreetMap, API anahtarı gerekmez) |

## Paket yapısı (öneri)

```
com.yardimrota.app
├── data/
│   ├── remote/     # Retrofit arayüzü (docs/07), DTO'lar
│   ├── local/      # Room: BekleyenKayit, Ihtiyac, Teslimat
│   └── repo/       # Önce yerele yaz, sonra kuyruğa ekle
├── sync/           # SenkronWorker (WorkManager)
├── ui/
│   ├── rol/        # Rol seçimi
│   ├── saha/       # İhtiyaç girişi, yol kapanması
│   └── sofor/      # Harita, rota, teslim onayı
└── MainActivity.kt
```

## Ekranlar

1. **Rol seçimi:** Saha görevlisi / Şoför
2. **Saha → İhtiyaç girişi:** nokta seç, kişi sayısı, 4 malzeme, öncelik → *Kaydet* (internet yoksa da kaydedilir)
3. **Saha → Yol kapanması:** iki nokta seç → *Bildir*
4. **Şoför → Rota:** araç seç, haritada çizgi + numaralı duraklar, alt listede duraklar
5. **Şoför → Durak detayı:** yük listesi, teslim edilen miktarı düzenle → *Teslim edildi*
6. Üst çubukta senkronizasyon durumu: "3 kayıt bekliyor" / "Güncel"

## Ekranlar için veri (Meryem)

Ekranlar veriyi ViewModel'lerden alır, API'ye veya Room'a doğrudan dokunmaz. Sunucu hazır olana kadar `SAHTE_API = true` (`app/build.gradle.kts`): veriler `SahteApiServisi` içinde (3 nokta, 2 araç).

```kotlin
// Saha
val vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)
val durum by vm.durum.collectAsState()          // yukleniyor, noktalar, yuklemeHatasi, mesaj
val hata = vm.ihtiyacKaydet("N01", kisi = 120, oncelik = "kritik", talep = Miktarlar(suL = 360.0))
// hata == null → kaydedildi; değilse ekranda göster ("Kişi sayısı negatif olamaz" vb.)
vm.yolKapanmasiBildir("N02", "N03")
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

## Veritabanı değişikliği

Telefondaki gönderilmemiş kayıtlar uygulama güncellenince **silinmez**. Şema değişirse:

1. `YardimRotaVeritabani` içinde `version`'ı artır ve yeni bir `Migration` yaz, `MIGRASYONLAR`'a ekle.
2. Derle: Room yeni şemayı `app/schemas/` altına yazar, bu dosyayı commit et.
3. `MigrasyonTest`'e bir test ekle ve emülatörde çalıştır: `./gradlew connectedDebugAndroidTest`

## Çevrimdışı kural

Her kayıt önce Room'a `cihaz_kayit_id = UUID.randomUUID()` ile yazılır, sonra WorkManager ile gönderilir. Sunucu aynı kimliği iki kez işlemez (bkz. [API sözleşmesi](../docs/07-api-sozlesmesi.md)). Test: T4 ([test planı](../docs/06-test-plani.md)).

## Sunucuya bağlanma

Emülatörden yerel sunucu: `http://10.0.2.2:8000/`. Gerçek telefon: bilgisayarla aynı Wi-Fi'de bilgisayarın IP'si, sunucu `uvicorn app.main:app --host 0.0.0.0`.
