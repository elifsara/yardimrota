# Arayüz ve harita

> **Taslak.** Yazan: Elif Sara Han, Meryem Tekeli'nin bölümü için (#77); Meryem düzenleyecek. Bu bölüm iki kullanıcının ekranlarını, haritayı ve tasarım kararlarını anlatır. Verinin telefonda nasıl saklanıp gönderildiği [mobil veri katmanı](mobil.md) bölümündedir.

## 1. Kullanıcılar ve ilke

Uygulamayı iki kişi kullanır:

- **Saha görevlisi:** Toplanma alanındadır. İhtiyacı girer ve gördüğü kapalı yolu bildirir.
- **Şoför:** Araçtadır. Rotasını izler ve teslimatı onaylar.

İkisi de zor koşullarda, çoğu zaman ayakta, tek elle ve kesik bağlantıyla çalışır. Bu yüzden ekranlar üç ilkeyle tasarlandı:

- **Az adım:** Her iş en fazla iki dokunuşla başlar. Formlar ayrı sayfa değil alt sayfadır, liste arkada kalır.
- **Durum hep görünür:** Üst çubukta bekleyen kayıt sayısı yazar. Bağlantı yoksa "Çevrimdışı · son güncelleme 14:05" şeridi çıkar.
- **Renk tek başına anlam taşımaz:** Öncelik her yerde adıyla da yazar.

## 2. Ekranlar ve akış

Altı ekran var. Ayrıntılı taslak ve gezinme şeması [docs/ekranlar](../ekranlar/README.md) sayfasında.

| Ekran | Ne yapılır |
|---|---|
| Rol seçimi | Saha görevlisi ya da şoför. Bir telefonda iki rolü denemek için kalıcı değildir |
| Saha: nokta listesi | Noktalar öncelik etiketiyle, kişi sayısı ve dört malzeme talebi |
| İhtiyaç formu | Kişi sayısı, öncelik, su / gıda / battaniye / ilaç; "12,5" ve "12.5" kabul edilir |
| Kapalı yol haritası | Tam ekran harita; görevli kapalı yola dokunur, "Bildir" der |
| Şoför: rota | Araç seçimi, sokakları izleyen rota çizgisi, numaralı duraklar, kapalı yollar ✕, durak listesi |
| Durak detayı | Yük listesi; eksik teslimde miktar düzeltilir, "Teslimi onayla" |

Kaydedilen ihtiyaç kayıt kuyruktayken de listede yeni değeriyle görünür (#68). Teslim edilen durak gri olur ve uygulama yeniden açılsa da öyle kalır (#60).

## 3. Harita

- **Karolar:** OpenStreetMap, osmdroid kütüphanesiyle. Atıf haritanın köşesinde görünür.
- **Şoför haritası:** Rota çizgisi sunucunun verdiği sokak çizgisini (`yol_cizgisi`) izler, yani araç gerçekten hangi sokaktan gidecekse çizgi oradan geçer.
- **İşaretler:**
  - Depo lacivert "D".
  - Duraklar sıra numarasıyla ve öncelik renginde.
  - Teslim edilen durak gri.
  - Kapalı sokaklar kırmızı ✕.
- **Rota güncellemesi:** Plan değişince "Rota güncellendi (sürüm 2)" bildirimi çıkar, harita ve liste yenilenir.

**Kapalı yolu haritadan bildirme (karar K9):** İlk sürümde görevli iki nokta seçip "bu ikisi arasındaki yol kapalı" diyordu. Bu hem gerçekçi değildi (görevli noktaların arasındaki yolu bilmez), hem de çizgileri kuş uçuşu gösteriyordu.

Şimdi görevli haritada yolun üzerine dokunuyor. Seçilen yer yarı saydam ✕ ile işaretleniyor, "Bildir" ile konum kuyruğa yazılıyor. Sunucu en yakın sokağı iki kavşak arasında kapatıyor. Haritada depolar, noktalar ve önceden kapanan yollar görünür, böylece görevli neyin zaten bildirildiğini görür.

## 4. Renk ve tema

Ana renk turuncu (yardım), ikincil renk lacivert (depo). Renkler tek dosyada tanımlı (`ui/tema/Renkler.kt`). Beyaz yazı ya da numara taşıyan her zemin en az **4,5:1** kontrast verir (WCAG AA).

İlk sürümde üç renk bu ölçütü geçmiyordu ve koyulaştırıldı (#87):

| | Önce | Sonra |
|---|---|---|
| Yüksek öncelik | 3,1:1 | 5,4:1 |
| Marka turuncusu (üst çubuk, düğmeler) | 3,8:1 | 5,2:1 |
| Teslim edildi (gri) | 2,7:1 | 4,6:1 |

- **Karanlık tema:** Telefon karanlık moddaysa uygulama da koyu, sıcak yüzeylere geçer. Üst çubuk koyu turuncu olur, bilgi şeritleri koyu zemine uyarlanır. Harita karoları her zaman açık renkli olduğu için harita işaretleri iki temada aynıdır.
- **Uygulama simgesi:** Turuncu zeminde konum iğnesi ve içinde artı. Android 13 ve sonrasındaki tek renkli (temalı) simgede artı iğneden oyulur.

## 5. Erişilebilirlik

- **Öncelik:** Saha ve şoför listelerinde etiketle yazar. Harita yalnızca ek ipucudur (#88).
- **Ekran okuyucu (TalkBack):** Haritaların kısa bir açıklaması var, örneğin "Rota haritası: 4 durak, 1 kapalı yol. Duraklar aşağıdaki listede." Liste satırları tek parça okunur. Aynı bilgi iki kez okunmaz.
- **Yazı büyütme:** Ekranlar %200 yazı boyutunda denendi. Üst çubuk yazıyla birlikte uzar, satırlar alt satıra geçer, hiçbir şey kesilmez.
- **Dokunma alanları:** Düğme, araç seçimi, kart ve simge düğmeleri en az 48 dp.

## 6. Doğrulama

- **Emülatör:** Android 16, gerçek sunucu, S1. Açık ve karanlık temada, %100 ve %200 yazı boyutunda bütün akış denendi. [README](../../README.md)'deki ekran görüntüleri bu denemeden.
- **Telefon:** Samsung Galaxy A24, Android 16. Şoför ekranı rotayı sokaklarla gösterdi. Uçak modunda 20 ihtiyaç kaydı girildi; liste yeni değerleri hemen gösterdi ve kayıtların hepsi bağlantı gelince gitti (T4).

## 7. Sınırlılıklar

- **Harita işaretleri ekran okuyucuyla tek tek okunmaz.** Aynı bilgi listede var.
- **Kapalı yolu bildirmek görerek dokunmayı gerektirir.** Sesli ya da adresle bildirme yok.
- **Haritalar internet ister.** Karolar önceden indirilmez; çevrimdışıyken daha önce görülen bölge önbellekten gösterilir, yeni bölge boş kalır.
- **Saha görevlisinin kendi konumu haritada gösterilmez.** Gerçek kullanımda faydalı olurdu, kamp kapsamı dışında bırakıldı.
- **Tasarım kullanıcıyla denenmedi.** Ekranlar takım içinde denendi, gerçek bir saha görevlisi ya da şoförle kullanılabilirlik testi yapılmadı.
