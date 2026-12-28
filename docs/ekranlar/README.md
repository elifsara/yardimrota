# Ekran taslakları ve gezinme akışı (İP-2, #5)

Ekranlar önce kodda yapıldığı için (#43, #67) taslaklar çalışan uygulamadan çıkarıldı. Görüntüler S1 senaryosu ve gerçek sunucuyla alındı ([docs/ekran-goruntuleri](../ekran-goruntuleri)). Renkler ve karanlık tema #78'de, erişilebilirlik #79'da; bu sayfa **ne nerede, hangi durumda ne görünür** sorusunun cevabıdır.

## Gezinme akışı

```mermaid
flowchart LR
  R["Rol seçimi"] -->|Saha görevlisi| S["Saha: nokta listesi"]
  R -->|Şoför| F["Şoför: araç ve rota"]
  S -->|noktaya dokun| I["İhtiyaç formu<br>(alt sayfa)"]
  I -->|Kaydet / İptal| S
  S -->|Kapalı yol bildir| K["Kapalı yol haritası<br>(tam ekran)"]
  K -->|Bildir / İptal| S
  F -->|durağa dokun| D["Durak detayı<br>(alt sayfa)"]
  D -->|Teslimi onayla / İptal| F
  S -->|geri| R
  F -->|geri| R
```

- Form ve durak detayı ayrı sayfa değil, **alt sayfadır**: liste arkada kalır, geri tuşu alt sayfayı kapatır.
- Kapalı yol haritası tam ekrandır, çünkü yola isabetli dokunmak için alan gerekir.
- Rol seçimi kalıcı değildir; geri ile rol değiştirilir (bir telefonda iki rolü denemek için).

## Her ekranda ortak

| Öğe | Davranış |
|---|---|
| Üst çubuk | Başlık ve senkronizasyon durumu: "Bekleyen kayıt yok" / "3 kayıt gönderilmeyi bekliyor" |
| Çevrimdışı şeridi | Veri önbellekten geliyorsa: "Çevrimdışı · son güncelleme 14:05". Bağlantı gelince kalkar |
| Yükleniyor / hata | Ortada "Yükleniyor…"; hata metni ve "Tekrar dene" |
| Mesajlar | Kayıt sonrası alt bilgi (Snackbar): "Kaydedildi. İnternet gelince gönderilecek." |
| Reddedilen kayıt | Sunucu kabul etmezse saha ekranında "Sunucu 1 kaydı kabul etmedi" ve sebebi |

## Ekranlar

| # | Ekran | İçerik | Eylem | Görüntü |
|---|---|---|---|---|
| 1 | Rol seçimi | Uygulama adı, iki rol kartı (açıklamalı). Sahte veriyle çalışıyorsa uyarı | Rol kartına dokun | ![](../ekran-goruntuleri/rol-secimi.jpg) |
| 2 | Saha: nokta listesi | Noktalar öncelik rengiyle (kritik kırmızı, yüksek turuncu, normal yeşil), kişi sayısı, 4 malzeme talebi. Altta "Kapalı yol bildir" | Noktaya dokun → form | ![](../ekran-goruntuleri/saha-noktalar.jpg) |
| 3 | İhtiyaç formu | Kişi sayısı, öncelik (3 seçenek), su / gıda / battaniye / ilaç. "12,5" ve "12.5" kabul edilir | Kaydet: doğrulama hatası formun altında kırmızı; başarılıysa liste hemen güncellenir | ![](../ekran-goruntuleri/saha-ihtiyac-formu.jpg) |
| 4 | Kapalı yol haritası | Depolar (D), noktalar (numara, öncelik rengi), önceki kapalı yollar (✕). Seçilen yer yarı saydam ✕ ve koordinat | Yola dokun → Bildir (yer seçilmeden pasif) | ![](../ekran-goruntuleri/saha-kapali-yol.jpg) |
| 5 | Şoför: rota | Araç sekmeleri, harita (depo, numaralı duraklar, sokak üzerinden çizgi, kapalı yollar ✕), özet "4 durak · 14,21 km · plan sürümü 1", durak listesi (varış dk, yük) | Araç seç; durağa dokun → detay. Rota 5 sn'de bir kontrol edilir, değişince "Rota güncellendi (sürüm 2)" | ![](../ekran-goruntuleri/sofor-rota.jpg) |
| 6 | Durak detayı | Durak adı, yük listesi düzenlenebilir | Teslimi onayla → durak gri ve "Teslim edildi" | ![](../ekran-goruntuleri/sofor-durak-detayi.jpg) |

Diğer durumlar: [teslim edildi](../ekran-goruntuleri/sofor-teslim-edildi.jpg), [rota güncellendi](../ekran-goruntuleri/sofor-rota-guncellendi.jpg), [çevrimdışı](../ekran-goruntuleri/sofor-cevrimdisi.jpg).

## Boş durumlar

- Saha: "Bu senaryoda ihtiyaç noktası yok."
- Şoför: "Bu araca durak atanmadı." (ör. S2'de stok bitince bir araç boş kalabilir)

## Renkler (#78)

Renkler tek dosyada: `mobile/.../ui/tema/Renkler.kt`. Beyaz yazı ya da numara taşıyan her zemin en az 4,5:1 kontrast verir (WCAG AA).

| Anlam | Renk | Beyaz yazıyla |
|---|---|---|
| Marka, üst çubuk, ana düğme, rota çizgisi | `#C2410C` | 5,2:1 |
| Depo (D) | `#1A237E` | 13,2:1 |
| Kritik / kapalı yol ✕ | `#B3261E` | 6,5:1 |
| Yüksek | `#B54800` | 5,4:1 |
| Normal | `#1B6E20` | 6,4:1 |
| Teslim edildi | `#757575` | 4,6:1 |

- **Karanlık tema:** Telefon karanlık moddaysa koyu, sıcak yüzeyler kullanılır. Üst çubuk koyu turuncuya geçer. Çevrimdışı ve hata şeritleri koyu zemine uyarlanır (yazı/zemin ≥ 7:1). Harita karoları her zaman açık renkli olduğu için harita işaretleri iki temada da aynıdır.
- **Durum çubuğu:** Üst çubuğun olduğu ekranlarda simgeler beyazdır.
- **Uygulama simgesi:** Turuncu zeminde konum iğnesi ve artı. Android 13+ temalı simgede artı iğneden oyulur; önceden tek renge boyanınca kayboluyordu.

![Karanlık tema](../ekran-goruntuleri/sofor-koyu-tema.jpg)

## Açık konular

- Erişilebilirlik (#79): TalkBack etiketleri, dokunma alanları, yazı büyütme.
- Erişilebilirlik: harita işaretleri yalnız renkle ayrılmasın (numara ve ✕ var, öncelik için metin de eklenebilir), dokunma alanları ≥ 48 dp, TalkBack etiketleri.
- Saha telefonunda kendi konumunu haritada göstermek (gerçek kullanımda faydalı, kamp kapsamı dışında olabilir).
