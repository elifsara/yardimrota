# Web

## Herkese açık sayfa (`herkes/`)

Uygulaması olmayan herkes için (iPhone dahil) en yakın hastane, karakol, toplanma alanı, yardım dağıtım noktası ve şehir çıkışı. Telefondaki "Herkes" ekranının (#97) tarayıcıdaki karşılığıdır.

- **Adres:** sunucu çalışırken `http://<sunucu>:8000/herkes/`. Başka senaryo için `?senaryo=s3` eklenir.
- **Hesap tarayıcıda yapılır.** Sayfa senaryoyu, sokak ağını (`GET /sokak-agi`) ve aktif planın rotalarını bir kez alır. Konum hiçbir yere gönderilmez.
- **Konum:**
  - iPhone ve Android tarayıcıları konumu yalnızca güvenli bağlantıda (`https` ya da `localhost`) verir.
  - Yerel ağda `http` ile açılınca kişi haritada bulunduğu yere dokunur.
- **Aynı sonuç:** `yakin-yerler.js`, telefondaki `YakinYerler.kt`'nin karşılığıdır.
  - Örnekleri JavaScript üretir: `node web/herkes/test/ornek_uret.mjs`.
  - Telefonun `HerkesWebEsitlikTest`'i aynı girdileri Kotlin'le yeniden hesaplar.
  - Biri değişirse örnekler yeniden üretilir ve iki test de geçmelidir.
- **Harita:** Leaflet 1.9.4 (BSD-2) `herkes/vendor/` altındadır, internetsiz yerel ağda da yüklenir. Karolar OpenStreetMap'ten gelir; internet yoksa harita zemini boş kalır, yerler ve rota yine çizilir.
- Hastane, karakol ve konumlar **temsilidir**.
