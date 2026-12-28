# Gösterim videosu senaryosu (İP-6, #4)

**Süre:** 2 dk 55 sn hedef (en fazla 3 dk) · **Çekim:** Meryem · **Senaryo:** Elif · **İç hedef:** 21 Şubat 2027

Video, uygulamanın bir afet gününü **tek bir hikâye** olarak anlatır:

1. Saha görevlisi hesapla girer ve ihtiyacı sorulara cevap vererek bildirir.
2. Yol kapanır, şoförün rotası değişir, şoför teslim eder.
3. İnternet kesilince haber telsizle gider, rota telefonda yenilenir.
4. Afetzede en yakın hastaneyi telefonundan ya da iPhone'undan bulur.

Sonuç sayıları en sonda kısaca verilir.

> **Sürüm 2 (29 Aralık 2026).** Sahneler hesaplar, aciliyet soruları, GPS, telsiz ve Herkes ekranı/web sayfasıyla güncellendi. Bazı özellikler henüz açık PR'larda; hepsi birleşmeden çekilecekse uygulama `deneme/entegrasyon` dalından derlenir. Seslendirme bu metinle yeniden yapılacak.

## Hazırlık

- **İki telefon** (Elif ve Meryem, K7). Birinde saha görevlisi, ötekinde şoför açık. Telefon yoksa iki emülatör penceresi yan yana. 10. sahne için bir iPhone (varsa).
- **Sunucu** bilgisayarda çalışır. Uygulama `sahteApi=false` ve `senaryo=s1` ile derlenir (bkz. [mobile/README](../../mobile/README.md)). Telefonlar ve iPhone bilgisayarla aynı Wi-Fi'de olur.
- **Hesaplar:**
  - Şoför hesabı (ör. `sofor.ali`, plaka "34 TMS 01", temsili) önceden açılıp onaylanır.
  - Saha hesabı videoda açılır (3. sahne).
  - Koordinatör hesabı sunucu ilk açılışta kurar: `koordinator`, parola `YARDIMROTA_KOORDINATOR_PAROLA`.
- **Plan:** `POST /planlar` ile S1 için optimize plan önceden kurulur. Videoda bu adım gösterilmez, yalnızca anlatılır.
- **Telsiz benzeticisi** (8. sahne) bilgisayarda açık olur: `python mobile/araclar/telsiz_benzetici.py --port 8001 --gecikme 1-3 --kayip 0`. Videoda kayıp 0 tutulur, mesaj kaçmasın.
- **GPS:** Senaryo bölgesi temsili olduğu için gerçek telefonda "Konumunuz sokak haritasının dışında" yazar. 6. sahnenin GPS kısmı **emülatörde** sahte konumla (`adb emu geo fix 39.2262 38.6800`) çekilir.
- **Ekran kaydı:**
  - Telefonda yerleşik ekran kaydedici ya da `adb shell screenrecord`.
  - Bilgisayar ekranı için OBS veya QuickTime.
  - iPhone'da Denetim Merkezi → Ekran Kaydı.
- **Görüntü düzeni:** Saat sabit, bildirimler kapalı (rahatsız etmeyin modu), pil dolu görünsün.
- **Prova:** Kapatılacak sokağı önceden seçin. A1'in rotasında, deponun hemen kuzeyindeki ana yol uygun. [README görüntüleri](../ekran-goruntuleri/sofor-rota-guncellendi.jpg) bu sokakla alındı. 8. sahne için A1'in **kalan** rotasında ikinci bir sokak seçin.
- **Ses:** Anlatım sonradan ayrı kaydedilir. Müzik yok ya da çok kısık.
- **Veri:** Senaryolar, hastane ve karakollar temsilidir. Ekranda gerçek kişi, kurum ya da afet adı geçmez.

## Sahneler

| # | Süre | Ekranda | Anlatım |
|---|---|---|---|
| 1 | 0:00–0:12 | Proje adı ve tek cümle: "Afet sonrası yardım dağıtım planlaması". Altında takım adları | "Afetten sonraki ilk saatlerde su, gıda, battaniye ve ilacın hangi noktaya, hangi araçla, hangi sırayla gideceğine karar vermek gerekir. YardımRota bu planı yapar ve yollar değiştikçe günceller." |
| 2 | 0:12–0:25 | Bilgisayar: README'deki mimari şema (saha → sunucu → şoför; telsiz; herkes) | "Saha görevlisi ihtiyacı bildirir, sunucu dağıtımı gerçek sokak ağı üzerinde planlar, şoför rotasını telefonda görür. Afetzedeler de en yakın güvenli yeri bulabilir." |
| 3 | 0:25–0:42 | Telefon 1: rol seçimi → **Saha görevlisi** → **Hesap aç** (ad, kuruluş, bölge) → "Onay bekleniyor". Kesme: koordinatör ekranı, hesap kartında **Onayla**. Telefon 1 ana ekrana geçer | "Sahada çalışanlar hesapla girer. Yeni hesabı koordinatör, bağlı olduğu kuruluşu kontrol ederek onaylar. Böylece sahte bildirim plana giremez." |
| 4 | 0:42–1:02 | Nokta listesi: en üstte "Hiç bildirim yok · kontrol edilecek". O noktaya dokun, kişi sayısını gir, soruları yanıtla: güvenli su 4 saat yeter, ilacı biten 1 kişi. **Kritik** ve gerekçesi canlı çıkar → **Kaydet** | "Hiç haber gelmeyen nokta sorunsuz sayılmaz, listenin başında kalır. Görevli önceliği kendisi seçmez, sorulara cevap verir. Depremden sonra şebeke suyu içilemediği için yalnızca güvenli su sayılır. Burada su dört saat yetiyor: nokta kritik oluyor." |
| 5 | 1:02–1:20 | **Kapalı yol bildir** → harita açılır, kapalı sokağa dokun (✕ çıkar) → **Bildir** | "Bir yol kapandı. Görevli haritada yolun üzerine dokunuyor. Sunucu sokağı iki kavşak arasında kapatıyor ve etkilenen araçların rotasını yeniden hesaplıyor." |
| 6 | 1:20–1:45 | Telefon 2 (A1 açık): **"Rota güncellendi"**, kırmızı ✕, çizgi sokağın etrafından dolaşır. İki telefon yan yana. Kesme (emülatör): mavi "Buradasınız" noktası ve "Sıradaki durak …: sokaktan 0,4 km · yaklaşık 1 dk" | "Şoförün ekranında birkaç saniye içinde yeni rota beliriyor; araç kapalı sokağın etrafından dolaşıyor. GPS internet istemez: şoför sıradaki durağa sokaktan ne kadar kaldığını görüyor. Konum telefondan çıkmaz." |
| 7 | 1:45–1:57 | Telefon 2: ilk durağa dokun → yük listesi → **Teslimi onayla**. Durak griye döner | "Şoför durağa vardığında teslim ettiği miktarı onaylıyor." |
| 8 | 1:57–2:20 | Sunucuyu durdur: iki telefonda **Çevrimdışı** şeridi. Telefon 1: ikinci sokağı kapat; üst çubukta "1 kayıt bekliyor". Telefon 2: birkaç saniye sonra rota yenilenir, ✕ görünür, "Rota telsizle gelen bilgiye göre telefonda yenilendi" | "Deprem baz istasyonlarını da yıkabilir. İnternet yokken kapanma haberi kısa, imzalı bir telsiz mesajıyla gider. Şoförün telefonunda sokak haritası zaten var; yeni rotayı kendisi hesaplıyor. Sahte mesaj imzası tutmadığı için kabul edilmez." |
| 9 | 2:20–2:30 | Sunucuyu yeniden başlat: şerit kalkar, bekleyen kayıt sayısı sıfıra iner | "Bağlantı gelince telefonda bekleyen kayıtlar sunucuya gider, hiçbiri iki kez sayılmaz." |
| 10 | 2:30–2:45 | Telefon 1: rol seçimi → **Herkes**. Haritaya dokun → en yakın hastane, karakol, toplanma alanı, şehir çıkışı; birine dokun, yol çizilir, "Araçlara yol verin" uyarısı. Kesme: aynı sayfa iPhone Safari'de (`/herkes/`) | "Afetzede giriş yapmadan en yakın hastaneyi, toplanma alanını ve şehirden çıkışı açık yollardan görür. Yolu yardım araçlarının güzergâhındaysa uyarılır. Uygulaması olmayanlar, iPhone dahil, aynı sayfayı tarayıcıdan açar." |
| 11 | 2:45–2:55 | Aşağıdaki tablo ya da [T1/T2 grafiği](../../data/t1-t2.png) | "Temsili senaryolarda optimize plan, kritik noktalara basit plandan yaklaşık yüzde altmış daha kısa sürede ulaştı. Stok yetmediğinde de kritik ihtiyacın tamamını karşıladı." |
| 12 | 2:55–3:00 | Proje adı, depo adresi (github.com/elifsara/yardimrota), MTA kampı | "YardımRota. Dinlediğiniz için teşekkürler." |

**11. sahne için tablo** (T1/T2 sokak ağı, [test planı](../06-test-plani.md)):

| | Basit plan | Optimize plan |
|---|---|---|
| Talep karşılama (ortalama) | %90 | %90 |
| Stok kıtlığında kritik talep | %46 | %100 |
| Kritik noktalara teslim (S1) | 44 dk | 17 dk |

T3 ölçüldüğünde 6. sahnenin anlatımına sayı eklenir: "… ortalama X saniyede yeni rota beliriyor."

## Çekim notları

- Her sahneyi ayrı çekip sonra birleştirin. Hata olursa yalnızca o sahne tekrarlanır.
- Dokunuşlar görünsün: Geliştirici seçenekleri → **Dokunmaları göster**.
- Harita sahnelerinde (5, 6, 8, 10) yakınlaştırmayı çekimden önce ayarlayın, kayıtta yavaş hareket edin.
- **6. ve 8. sahneler en önemlisi:** kayıt açıkken iki telefon birden kadrajda olsun ya da ekran bölünsün. Bildirim kaçarsa sahne tekrarlanır. Yeni bir sokak kapatmak yeter, plan sıfırlanmaz.
- 3. sahnede form doldurma uzun sürer: alanları hızlı yazın ya da kurguda hızlandırın (×2).
- 4. sahnede kart en üstte "kontrol edilecek" görünsün diye o noktaya çekimden önce bildirim girmeyin.
- 8. sahnede sunucu `Ctrl+C` ile durdurulur; telsiz benzeticisi açık kalır. Benzetici bilgisayardan Wi-Fi ile çalışır, gerçek LoRa değildir. Anlatıma eklemek gerekmez ama soru gelirse böyle söylenir.
- Altyazı: anlatım metni yukarıda hazır, videoya altyazı olarak da eklenebilir.
- Kurgu: ücretsiz bir araç yeter (ör. CapCut, Clipchamp, iMovie). Çıktı 1080p, MP4.

## Kontrol listesi

- [ ] Prova çekimi (Meryem + Elif), süre ≤ 3 dk
- [ ] T3 sayısı 6. sahneye eklendi
- [ ] Seslendirme yeni metinle yeniden yapıldı
- [ ] Ekranda gerçek kişi/kurum adı, kişisel bildirim yok
- [ ] Haritada OpenStreetMap atfı görünüyor
- [ ] Video `docs/rapor/` altında bağlantıyla verildi (dosya büyükse sürümler sayfasına ya da Drive'a)
