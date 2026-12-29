# 07 · API sözleşmesi

**Durum: DONDU (28.12.2026).** Sunucu: Kübra, mobil: Elif, plan çıktısı: Rümeysa. Sokak ağı değişiklikleri (karar K9, #61) dahildir. Bundan sonraki değişiklikler PR ile ve iki tarafın (Kübra, Elif) onayıyla yapılır; plan çıktısı değişiyorsa Rümeysa'ya da sorulur.

- Biçim: JSON, UTF-8. Zamanlar ISO 8601 (`2027-02-01T10:15:00+03:00`).
- Miktarlar: `su_l` (litre), `gida_koli`, `battaniye`, `ilac_kiti` (adet).
- Mobilden gelen her kayıtta `cihaz_kayit_id` (UUID) bulunur. Sunucu aynı kimliği ikinci kez alırsa kaydı tekrar işlemez, 200 `zaten_islendi` döner (çevrimdışı senkronizasyon için; bkz. [yanıt kuralları](#mobil-kayıtların-yanıt-kuralları-post-ihtiyaclar-yol-kapanmalari-teslimatlar)).

| Yöntem | Yol | Kim çağırır | Açıklama |
|---|---|---|---|
| GET | `/saglik` | Hepsi | Sunucu ayakta mı |
| POST | `/senaryolar` | Rua (test) | Senaryo JSON yükler → `{ "senaryo_id": "s1" }` |
| GET | `/senaryolar/{senaryo_id}` | Mobil | Depolar, noktalar, araçlar (seçim listeleri için; yanıt senaryo JSON'unun aynısı). Sokak ağlı senaryoda `kapali_sokaklar` o ana kadar kapanan yerlerdir. Herkese açık ekran için isteğe bağlı `onemli_yerler` ve `sehir_cikislari` de gelir (biçim: `data/README.md`); eski sunucuda yoksa ekran yalnızca toplanma alanlarını ve depoları gösterir |
| GET | `/sokak-agi` | Mobil | İnternetsiz rota hesabı için sokak ağı; bkz. [sokak ağı](#sokak-ağı-get-sokak-agi) |
| GET | `/herkes/` | Herkes (tarayıcı) | Herkese açık web sayfası (HTML). Yalnızca yukarıdaki okuma uçlarını kullanır, kayıt göndermez; bkz. `web/README.md` |
| GET | `/senaryolar/{senaryo_id}/aktif-plan` | Mobil (şoför) | Şoförün kullanacağı güncel plan: `{ "plan_id": "p-001", "surum": 3, "arac_idleri": ["A1", "A2"] }`. Plan yoksa 404 `plan_yok` |
| POST | `/ihtiyaclar` | Mobil (saha) | Bir noktanın güncel ihtiyacı; öncelik değiştiyse ilgili rotalar yeniden sıralanır |
| POST | `/yol-kapanmalari` | Mobil (saha) | Kapalı yol bildirimi (sokak ağında konumla), ilgili rotalar yeniden planlanır |
| POST | `/planlar` | Koordinatör / test | Plan üretir: `{ "senaryo_id": "s1", "yontem": "basit" \| "optimize" }`. Son üretilen optimize plan senaryonun **aktif planı** olur |
| GET | `/planlar/{plan_id}` | Hepsi | Plan + metrikler |
| GET | `/planlar/{plan_id}/araclar/{arac_id}/rota` | Mobil (şoför) | Aracın durak listesi |
| POST | `/teslimatlar` | Mobil (şoför) | Teslim onayı |
| POST | `/yol-yogunluklari` | Mobil (saha, şoför) | Sokak yoğun ya da yoğunluk bitti; ilgili rotalar yeniden sıralanır (#121) |
| POST | `/hesaplar` | Mobil (şoför, saha) | Hesap açar; hesap onaysız başlar (#98, [Hesaplar ve giriş](#hesaplar-ve-giriş)) |
| POST | `/oturumlar` | Mobil | Giriş: `{ "kullanici_adi", "parola" }` → `{ "belirtec", "hesap" }` |
| GET | `/hesaplar/ben` | Mobil | Oturumun hesabı (onaylandı mı) |
| GET | `/hesaplar?durum=bekleyen` | Koordinatör | Onay bekleyen hesaplar (`hepsi` ile tümü) |
| POST | `/hesaplar/{hesap_id}/onay` | Koordinatör | Hesabı onaylar |
| POST | `/cihaz-anahtarlari` | Mobil | Telsiz imza anahtarını kaydeder; bkz. [telsiz mesajı](#telsiz-mesajı-cihazdan-cihaza) |
| GET | `/cihaz-anahtarlari` | Mobil (şoför) | Güvenilen telefon anahtarları |
| POST | `/nokta-guvenligi` | Mobil (saha, şoför) | Nokta güvensiz ya da yeniden güvenli; aktif planda durak çıkar ya da geri gelir. Bkz. [nokta güvenliği](#nokta-güvenliği) |

## Örnekler

`POST /ihtiyaclar`
```json
{
  "cihaz_kayit_id": "6f1c2b9e-8a7d-4c1e-9f00-1b2c3d4e5f60",
  "senaryo_id": "s1",
  "nokta_id": "N03",
  "kisi": 120,
  "oncelik": "kritik",
  "talep": { "su_l": 360, "gida_koli": 24, "battaniye": 120, "ilac_kiti": 6 },
  "zaman": "2027-02-01T10:15:00+03:00"
}
```
Yanıt (201): `{ "cihaz_kayit_id": "…", "durum": "islendi", "etkilenen_araclar": ["A1"] }`. Noktanın önceliği değiştiyse aktif planda bu noktaya yük taşıyan araçların kalan durakları yeni önceliğe göre yeniden sıralanır ve plan sürümü artar. Yükler değişmez: kişi sayısı ve talep değişikliği bir sonraki plan üretimine yansır. Öncelik aynıysa ya da sıra değişmediyse `etkilenen_araclar` boş döner.

`POST /yol-kapanmalari`

Senaryonun `yol_agi` değeri `"sokak"` ise (S1–S3, karar K9) kapanan yer **konumla** bildirilir. Saha görevlisi haritada yola dokunur; sunucu o konumun 100 m yakınındaki en yakın sokağı iki kavşak arasında, iki yönde kapatır.
```json
{ "cihaz_kayit_id": "…", "senaryo_id": "s3", "konum": [38.6795, 39.2291], "zaman": "…" }
```
Yanıt (201): `{ "cihaz_kayit_id": "…", "durum": "islendi", "etkilenen_araclar": ["A1"], "kapanan_sokak": [[38.6791, 39.2284], [38.6798, 39.2297]] }`. `kapanan_sokak` kapatılan parçanın çizgisidir, haritada gösterilir. Aynı sokak yeniden bildirilirse rota değişmez, `etkilenen_araclar` boş döner.

`yol_agi` `"kus_ucusu"` olan senaryoda (testler, eski biçim) yol iki nokta ile bildirilir: `{ …, "a": "N03", "b": "N07", … }`. Bir istekte ya `konum` ya da `a` ve `b` bulunur.

`GET /planlar/{plan_id}/araclar/A1/rota` yanıtı
```json
{
  "plan_id": "p-001",
  "arac_id": "A1",
  "duraklar": [
    { "sira": 1, "nokta_id": "N03", "konum": [38.6810, 39.2260],
      "gecilecek_noktalar": [ { "id": "N01", "konum": [38.6690, 39.2350] } ], "varis_dk": 18,
      "yuk": { "su_l": 360, "gida_koli": 24, "battaniye": 120, "ilac_kiti": 6 } }
  ],
  "toplam_km": 23.4,
  "surum": 3
}
```

`gecilecek_noktalar`: Araç kapalı yolun etrafından dolaşıyorsa, bir önceki duraktan (ilk durakta depodan) bu durağa giderken geçtiği nokta ve depolar, sırasıyla. Bacağın iki ucu listeye girmez. Dolaşma yoksa boş liste `[]` döner, alan her durakta bulunur. Araç bu noktalarda durmaz, harita çizgisi bunların üzerinden çizilir.

`yol_cizgisi`: Sokak ağlı senaryoda (`yol_agi: "sokak"`) her durakta bulunur: bir önceki duraktan (ilk durakta depodan) bu durağa sokaklar üzerinden çizilecek `[enlem, boylam]` listesi, **iki uç dahil**. Bu senaryolarda `gecilecek_noktalar` boştur, araç başka nokta üzerinden değil sokaklardan dolaşır. Kuş uçuşu senaryoda `yol_cizgisi` yoktur; mobil o zaman depo → `gecilecek_noktalar` → durak düz çizgisini çizer. Aracın bütün rotası yaklaşık 7–18 KB (gzip ile 2–4 KB); rota yalnızca `surum` değişince çekildiği için 5 sn'lik sorguyu büyütmez.

`POST /teslimatlar`
```json
{
  "cihaz_kayit_id": "…",
  "plan_id": "p-001",
  "arac_id": "A1",
  "nokta_id": "N03",
  "teslim_edilen": { "su_l": 360, "gida_koli": 24, "battaniye": 100, "ilac_kiti": 6 },
  "zaman": "…"
}
```

`POST /planlar` ve `GET /planlar/{plan_id}` yanıtı (ikisi aynı)
```json
{
  "plan_id": "p-001",
  "senaryo_id": "s1",
  "yontem": "optimize",
  "surum": 1,
  "araclar": [
    { "arac_id": "A1", "duraklar": [ "… rota yanıtındaki duraklarla aynı biçim …" ], "toplam_km": 23.4 }
  ],
  "karsilanmayan": [
    { "nokta_id": "N03", "oncelik": "normal", "eksik": { "su_l": 26, "gida_koli": 2 } }
  ],
  "metrikler": {
    "karsilanan_talep_yuzde": 93.5,
    "kritik_karsilanan_yuzde": 100.0,
    "ortalama_teslim_dk": 41.2,
    "kritik_ortalama_teslim_dk": 24.6,
    "en_uzun_teslim_dk": 96.0,
    "toplam_km": 118.7,
    "cozum_suresi_sn": 4.1
  }
}
```

`ortalama_teslim_dk` bütün noktaların, `kritik_ortalama_teslim_dk` yalnızca kritik noktaların ortalamasıdır (T2, karar K6). Hiç malzeme alamayan nokta ikisine de girmez. Malzeme alan nokta yoksa değer 0'dır.

Hata yanıtı: `{ "hata": "nokta_bulunamadi", "mesaj": "N99 senaryoda yok" }` (HTTP 4xx).

| `hata` | HTTP | Ne zaman |
|---|---|---|
| `senaryo_bulunamadi` | 404 | Senaryo yüklenmemiş |
| `plan_yok` | 404 | Senaryonun aktif planı yok |
| `plan_bulunamadi` | 404 | Bu kimlikte plan yok |
| `arac_bulunamadi` | 404 | Araç planda yok |
| `nokta_bulunamadi` | 404 | Nokta senaryoda ya da aracın rotasında yok |
| `bilinmeyen_malzeme` | 400 | Senaryoda tanımlı olmayan malzeme kodu |
| `gecersiz_yol` | 400 | Yolun iki ucu aynı |
| `konum_gerekli` | 400 | Sokak ağlı senaryoya `a`/`b` ile kapanma bildirildi |
| `nokta_cifti_gerekli` | 400 | Kuş uçuşu senaryoya `konum` ile kapanma bildirildi |
| `sokak_bulunamadi` | 400 | Bildirilen konumun 100 m yakınında sokak yok |
| `sokak_agi_disinda` | 400 | `POST /senaryolar`: bir depo veya nokta sokak ağına 1 km'den uzak, ya da kapalı sokak konumunda sokak yok |
| `kayit_kimligi_cakisti` | 400 | Aynı `cihaz_kayit_id` başka türde bir kayıtta kullanılmış |
| `gecersiz_istek` | 422 | Eksik alan, yanlış tür veya negatif miktar |
| `kullanici_adi_alinmis` | 409 | `POST /hesaplar`: kullanıcı adı alınmış |
| `giris_hatali` | 401 | `POST /oturumlar`: kullanıcı adı ya da parola yanlış |
| `oturum_gerekli` / `oturum_gecersiz` | 401 | Belirteç yok ya da geçersiz (bkz. Hesaplar ve giriş) |
| `hesap_onaysiz` | 403 | Hesap koordinatör onayı bekliyor |
| `yetki_yok` | 403 | Rol bu işi yapamaz |
| `hesap_bulunamadi` | 404 | Onaylanacak hesap yok |

## Sokak ağı (GET /sokak-agi)

Telefon internet varken ağı indirip saklar; bağlantı yokken rotayı kendi hesaplar (öneri #92, iş #95).

- Gövde gzip'li JSON'dur (`Content-Encoding: gzip`, yaklaşık 600 KB; açılmış hâli birkaç MB). OkHttp bunu kendiliğinden açar.
- Biçim: `{ "kaynak": "© OpenStreetMap katkıcıları, ODbL 1.0", "dugumler": [[enlem, boylam], …], "kenarlar": [[a, b, tek_yon], …] }`. `a` ve `b` düğüm sıra numarasıdır; `tek_yon` 1 ise yalnızca a'dan b'ye gidilir. Kenar uzunluğu iki düğüm arası kuş uçuşu km'dir (sunucudaki hesapla aynı).
- `ETag` ağın sürümüdür. Telefon sonraki indirmede `If-None-Match` gönderir; ağ değişmediyse yanıt **304**, gövde boştur.
- Kapalı sokaklar ağda yoktur; `GET /senaryolar/{senaryo_id}` yanıtındaki `kapali_sokaklar` konumlarından bulunur (her konum, 100 m içindeki en yakın sokağın iki kavşak arası parçasını kapatır).

## Telsiz mesajı (cihazdan cihaza)

İnternet yokken saha telefonu kapalı yol ve ihtiyaç bildirimini telsizle de yayınlar; şoför telefonu mesajı doğrulayıp rotayı kendisi yeniler (#96). Bu mesaj sunucudan geçmez, ama biçimi iki uygulama arasında sözleşmedir.

```
YR1;<tür>;<senaryo>;<cihaz>;<sıra>;<zaman>;<içerik>;<imza>
YR1;K;s1;k3dfXuFQ;7;1798470000;38.67776,39.22614;<86 harf>
YR1;I;s1;k3dfXuFQ;8;1798470100;N04,k,120,400,24,120,6;<86 harf>
```

| Alan | Açıklama |
|---|---|
| tür | `K` kapalı yol, `I` ihtiyaç |
| cihaz | Gönderenin açık anahtarından türeyen kimlik: SHA-256 özetinin ilk 6 baytı, base64url (8 harf) |
| sıra | Gönderen cihazda artan sayı. (cihaz, sıra) aynı mesajın iki kez işlenmesini önler |
| zaman | Unix saniyesi |
| içerik | `K`: `enlem,boylam`, 5 basamak. `I`: `nokta,öncelik,kişi,su_l,gida_koli,battaniye,ilac_kiti`, öncelik `k`/`y`/`n` |
| imza | Kendisinden önceki metnin ECDSA P-256 / SHA-256 imzası, ham r‖s (64 bayt), base64url, dolgusuz |

- Mesaj en çok **200 bayttır** (LoRa paketi); kapalı yol yaklaşık 140 bayt.
- Alıcı yalnızca `GET /cihaz-anahtarlari` listesindeki anahtarların mesajını kabul eder; imzasız, değiştirilmiş ya da tanınmayan mesaj yok sayılır.
- Telsizle gelen bilgi geçicidir. Bağlantı gelince sunucunun planı (`surum`) yerini alır; kayıt ayrıca normal yoldan (`POST /yol-kapanmalari`, `/ihtiyaclar`) gönderilir.

`POST /cihaz-anahtarlari`
```json
{ "acik_anahtar": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE…", "rol": "saha" }
```
`acik_anahtar` X.509 biçiminde ECDSA P-256 açık anahtardır (base64, 91 bayt). `rol`: `saha`, `sofor` ya da `koordinator`. Yanıt 201 (yeni) ya da 200 (aynı anahtar yeniden): `{ "cihaz": "k3dfXuFQ", "rol": "saha" }`. Biçim yanlışsa 400 `gecersiz_anahtar`.

`GET /cihaz-anahtarlari` → `{ "anahtarlar": [ { "cihaz": "k3dfXuFQ", "rol": "saha", "acik_anahtar": "…" } ] }`

Şimdilik kaydolan her telefon güvenilir sayılır; hesaplar ve koordinatör onayı gelince (#98) yalnızca onaylı cihazlar listelenecek.

## Nokta güvenliği

`POST /nokta-guvenligi`
```json
{ "cihaz_kayit_id": "…", "senaryo_id": "s1", "nokta_id": "N04", "guvenli": false, "zaman": "2027-02-01T10:15:00+03:00" }
```

- `guvenli: false`: Nokta güvensiz, oraya araç gönderilmez. Aktif planda noktaya yük taşıyan **her** aracın kalan rotasından durak çıkar, kalan duraklar yeniden sıralanır, `surum` artar. Yük araçta kalır ve plandaki `guvensiz_duraklar` altında nokta ve araç başına tutulur: `{ "N04": { "A1": {…yük…}, "A3": {…yük…} } }`. Talep `karsilanmayan` listesinde görünür.
- `guvenli: true`: Her aracın bekleyen yükü aynı araca geri eklenir, kalan duraklar yeniden sıralanır. Durak rotadan çıktıktan sonra o araç için teslimat işlendiyse (çevrimdışı şoför) durak geri eklenmez.
- Teslim edilmiş durak değişmez. Yeni üretilen plan güvensiz noktaya araç göndermez.
- Güvensiz noktalar senaryonun `guvensiz_noktalar` listesinde durur (`GET /senaryolar/{id}`).
- Noktanın daha yeni bir güvenlik bildirimi varsa eski kayıt saklanır ama durumu değiştirmez. Durum zaten bildirilen gibiyse de bir şey değişmez.
- Yanıt (201): `{ "cihaz_kayit_id": "…", "durum": "islendi", "etkilenen_araclar": ["A1"] }`. Bilinmeyen nokta: 404 `nokta_bulunamadi`.

## Mobil kayıtların yanıt kuralları (POST /ihtiyaclar, /yol-kapanmalari, /teslimatlar)

| Durum | HTTP | Gövde | Mobil ne yapar |
|---|---|---|---|
| Yeni kayıt işlendi | 201 | `{ "cihaz_kayit_id": "…", "durum": "islendi" }` | Kaydı yerel kuyruktan siler |
| Aynı `cihaz_kayit_id` daha önce işlenmiş | 200 | `{ "cihaz_kayit_id": "…", "durum": "zaten_islendi" }` | Kaydı siler (başarı sayılır) |
| Aynı `cihaz_kayit_id` başka türde bir kayıtta kullanılmış | 400 | Hata yanıtı: `kayit_kimligi_cakisti` | Tekrar denemez, kaydı **hatalı** olarak işaretler |
| Geçersiz veri (bilinmeyen nokta, negatif miktar…) | 400 / 404 / 422 | Hata yanıtı | Tekrar denemez, kaydı **hatalı** olarak işaretler, kullanıcıya gösterir |
| Sunucu hatası | 5xx | – | Daha sonra tekrar dener (üstel bekleme) |
| Ağ yok / zaman aşımı | – | – | Daha sonra tekrar dener |

`POST /ihtiyaclar` için ek kural: Aynı nokta için birden çok bildirim gelirse `zaman` değeri en yeni olan geçerlidir. Geç ulaşan eski bildirim saklanır ama ihtiyacı değiştirmez, yanıtı yine 201 `islendi` olur. Senaryo yeniden yüklenince bu karşılaştırma sıfırlanır.

### Aciliyet (POST /ihtiyaclar, isteğe bağlı)

Görevli önceliği seçmek yerine gördüğünü girebilir (#110). İstekte `aciliyet` varsa öncelik sunucuda hesaplanır, `oncelik` alanı yok sayılır. Hesap `backend/app/planlama/aciliyet.py` içindedir; telefon aynı kuralla önceliği ekranda gösterir. **Eşikler örnektir**, uzmanla belirlenecek.

```json
"aciliyet": { "su_saat": 4, "ilac_yarali": 2, "hassas": 18, "barinak": "gecici", "soguk": true, "son_yardim_saat": null }
```

| Alan | Anlamı |
|---|---|
| `su_saat` | Güvenli içme suyu (şişe, dağıtılan) kaç saat yeter. Şebeke ve kuyu suyu sayılmaz: depremden sonra toprak ve çamur karışır |
| `ilac_yarali` | İlacı biten hasta ya da yaralı kişi sayısı (≤ `kisi`) |
| `hassas` | Bebek, yaşlı, engelli sayısı (≤ `kisi`) |
| `barinak` | `acikta` / `gecici` (çadır, araç) / `bina` |
| `soguk` | Hava soğuk ya da yağışlı |
| `son_yardim_saat` | Son yardım kaç saat önce geldi; `null`: hiç gelmedi |

| Öncelik | Örnek eşik (biri yeter) | Gerekçe kodu |
|---|---|---|
| `kritik` | su < 6 saat | `su_6` |
| | ilacı biten hasta ya da yaralı var | `ilac_yarali` |
| | açıkta ve hava soğuk | `acikta_soguk` |
| `yuksek` | su < 24 saat | `su_24` |
| | hassas kişi oranı ≥ %20 | `hassas_20` |
| | açıkta | `acikta` |
| | geçici barınakta ve hava soğuk | `gecici_soguk` |
| | son yardım ≥ 24 saat önce / hiç gelmedi | `yardim_24` / `yardim_hic` |
| `normal` | geri kalanı | – |

Yanıt (201) hesaplananı da döner: `{ "cihaz_kayit_id": "…", "durum": "islendi", "oncelik": "kritik", "gerekce": ["su_6", "ilac_yarali"] }`. Gerekçeler yalnızca seçilen düzeyin nedenleridir. Son cevaplar noktada `aciliyet` olarak saklanır ve `GET /senaryolar/{id}` ile döner.

Her ihtiyaç bildirimi (cevaplı ya da cevapsız) uygulanınca noktanın `son_bildirim` alanı bildirimin `zaman` değeri olur. `null` ise noktadan hiç bildirim gelmemiştir. Böyle bir nokta "sorunsuz" değil, **kontrol edilecek** sayılır; telefon bunu saha listesinde gösterir. Plan bu alana bakmaz.

`POST /teslimatlar` için ek kural: Durak, plan üretildiğinde bu aracın rotasındaysa teslimat kabul edilir. Şoför çevrimdışıyken yol kapanması yüzünden rotadan çıkmış olsa da kayıt kaybolmaz.

## Yol yoğunluğu (POST /yol-yogunluklari)

Yalnızca `yol_agi: "sokak"` olan senaryoda. Konuma en yakın sokak iki kavşak arasında yoğun sayılır. Sokak **kapanmaz**: plan ondan kaçınır, ama başka yol yoksa ya da dolaşmak daha uzunsa yine kullanır. Yoğun sokak `YOGUNLUK_CARPANI` (örnek: 3) kat uzun sayılır. Süre km / hızla hesaplandığı için yoğun sokaktaki km gerçek uzunluk değil, **süre eşdeğeridir**.

```json
{ "cihaz_kayit_id": "…", "senaryo_id": "s1", "konum": [38.6795, 39.2291], "yogun": true, "zaman": "…" }
```

`yogun: false` yoğunluğun bittiğini bildirir. Yanıt (201): `{ "cihaz_kayit_id": "…", "durum": "islendi", "etkilenen_araclar": ["A1"], "yogun_sokak": [[…], […]] }`. Durum zaten bildirildiği gibiyse (aynı sokak yeniden yoğun, yoğun olmayan sokağa "bitti") rota değişmez, `etkilenen_araclar` boş döner. Aynı sokak parçası için daha yeni `zaman`lı bir bildirim işlendiyse geç ulaşan eski bildirim saklanır ama durumu değiştirmez (`/ihtiyaclar`'daki gibi); sokak farklı konumlarla bildirilse de karşılaştırma parçaya göre yapılır. Rotası değişen araç varsa `surum` 1 artar. Yoğun yerler senaryonun `yogun_sokaklar` listesinde tutulur. Kuş uçuşu senaryoda 400 `sokak_agi_gerekli`.

## Hesaplar ve giriş

Basit hâli (#98, docs/08 bölüm 6). Gösterimde **temsili** hesaplar kullanılır.

`POST /hesaplar` (201):
```json
{ "kullanici_adi": "sofor.ali", "parola": "en az 8 karakter", "rol": "sofor",
  "ad": "Ali (temsili)", "kurulus": "Kurum A (temsili)",
  "plaka": "00 TMS 01", "arac_turu": "kamyon", "kapasite_kg": 3000 }
```
- `rol`: `sofor` ya da `saha`.
- Şoförde `plaka`, `arac_turu` (`kamyonet` / `kamyon` / `tir` / `otomobil`) ve `kapasite_kg` zorunludur. Saha görevlisinde `gorev_bolgesi` zorunludur.
- `kullanici_adi` küçük harf, rakam ve `.` `_` `-` içerebilir (3–32 karakter).

Yanıt parolasız hesaptır: `{ "hesap_id": 2, "kullanici_adi": "sofor.ali", "rol": "sofor", "onayli": false, "ad": …, … }`. Aynı kullanıcı adı alınmışsa 409 `kullanici_adi_alinmis`.

`POST /oturumlar` başarılı girişte 201 döner: `{ "belirtec": "…", "hesap": { … } }`. Telefon belirteci saklar ve kayıtlarla birlikte `Authorization: Bearer <belirtec>` başlığında gönderir. Giriş bir kez internetle yapılır; belirtecin süresi dolmaz.

**Onay:** Herkes kendini bir kuruluşa bağlı yazabildiği için yeni hesap onaysız başlar. Koordinatör `POST /hesaplar/{id}/onay` ile onaylar. Koordinatör hesabı temsilidir: kullanıcı adı `koordinator`, parolası `YARDIMROTA_KOORDINATOR_PAROLA` ortam değişkeninden gelir.

**Kayıt uçları** (`/ihtiyaclar`, `/yol-kapanmalari`, `/yol-yogunluklari`, `/nokta-guvenligi`, `/teslimatlar`):

| Durum | HTTP | `hata` |
|---|---|---|
| Belirteç yok | Kabul edilir (geçiş dönemi) | – |
| Belirteç yok ve sunucu `YARDIMROTA_ZORUNLU_GIRIS=1` ile çalışıyor | 401 | `oturum_gerekli` |
| Belirteç geçersiz | 401 | `oturum_gecersiz` |
| Hesap onaysız: bildirim plana girmez | 403 | `hesap_onaysiz` |
| Rol uygun değil: ihtiyacı saha görevlisi, teslimatı şoför gönderir | 403 | `yetki_yok` |

Telefon `oturum_gerekli`, `oturum_gecersiz` ve `hesap_onaysiz` alınca kaydı **silmez ve hatalı da işaretlemez, bekletir**: kişi giriş yapınca ya da hesap onaylanınca kayıt gönderilir ve bir kez işlenir. Bu hatalar kaydın değil kişinin durumudur; kayıt kaybolmamalı. `giris_hatali` ve `yetki_yok` genel kurala uyar: tekrar denenmez, kayıt hatalı işaretlenir.

Bilinen sınır: `YARDIMROTA_ZORUNLU_GIRIS=1` iken de `POST /senaryolar` ve `POST /planlar` girişsiz çalışır (test ve koordinatör araçları). Koordinatör parolası `YARDIMROTA_KOORDINATOR_PAROLA` ile verilir; verilmezse sunucu açılışta uyarı yazar. Parolalar PBKDF2-SHA256 ile tuzlu özet olarak saklanır; belirteçlerin yalnızca özeti tutulur. Bağlantı henüz HTTP; gerçek kullanımda HTTPS gerekir.

## Rota güncellemesi

- Yol kapanması işlendiğinde aktif planda en az bir aracın rotası değişirse `surum` değeri 1 artar. Hiçbir rota değişmezse aynı kalır.
- `POST /ihtiyaclar` mevcut planı ve `surum` değerini değiştirmez, bir sonraki `POST /planlar` çağrısına yansır.
- Şoför uygulaması `GET /senaryolar/{senaryo_id}/aktif-plan` ile `surum` değerini **5 sn'de bir** (ve ekranı aşağı çekince) sorar. Değer değişmişse rotayı yeniden çeker.
- `POST /yol-kapanmalari` yanıtına isteğe bağlı olarak `"etkilenen_araclar": ["A1"]` eklenebilir.
