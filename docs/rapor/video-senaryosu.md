# Gösterim videosu senaryosu (İP-6, #4)

**Süre:** 2 dk 45 sn hedef (en fazla 3 dk) · **Çekim:** Meryem · **Senaryo:** Elif · **İç hedef:** 21 Şubat 2027

Video, uygulamanın bir yol kapanmasına nasıl tepki verdiğini **tek bir hikâye** olarak anlatır. Sırası şöyle: saha görevlisi ihtiyaç girer, sonra yol kapanır, şoförün rotası değişir ve şoför teslim eder. Sonuç sayıları en sonda kısaca verilir.

## Hazırlık

- **İki telefon** (Elif ve Meryem, K7). Birinde saha görevlisi, ötekinde şoför açık. Telefon yoksa iki emülatör penceresi yan yana.
- **Sunucu** bilgisayarda çalışır. Uygulama `sahteApi=false` ve `senaryo=s1` ile derlenir (bkz. [mobile/README](../../mobile/README.md)).
- **Plan:** `POST /planlar` ile S1 için optimize plan önceden kurulur. Videoda bu adım gösterilmez, yalnızca anlatılır.
- **Ekran kaydı:**
  - Telefonda yerleşik ekran kaydedici ya da `adb shell screenrecord`.
  - Bilgisayar ekranı için OBS veya QuickTime.
- **Görüntü düzeni:** Saat sabit, bildirimler kapalı (rahatsız etmeyin modu), pil dolu görünsün.
- **Prova:** Kapatılacak sokağı önceden seçin. A1'in rotasında, deponun hemen kuzeyindeki ana yol uygun. [README görüntüleri](../ekran-goruntuleri/sofor-rota-guncellendi.jpg) bu sokakla alındı.
- **Ses:** Anlatım sonradan ayrı kaydedilir, sessiz bir odada, telefonun mikrofonuyla yeter. Müzik yok ya da çok kısık.
- **Veri:** Senaryolar temsilidir. Ekranda gerçek kişi, kurum ya da afet adı geçmez.

## Sahneler

| # | Süre | Ekranda | Anlatım |
|---|---|---|---|
| 1 | 0:00–0:15 | Proje adı ve tek cümle: "Afet sonrası yardım dağıtım planlaması". Altında takım adları | "Afetten sonraki ilk saatlerde depolardaki su, gıda, battaniye ve ilacın hangi noktaya, hangi araçla, hangi sırayla gideceğine karar vermek gerekir. YardımRota bu planı yapar ve yollar değiştikçe günceller." |
| 2 | 0:15–0:30 | Bilgisayar: S1 haritası ya da README'deki mimari şema (saha → sunucu → şoför) | "Sistemin üç parçası var. Saha görevlisi ihtiyacı bildirir, sunucu dağıtımı ve rotaları gerçek sokak ağı üzerinde hesaplar, şoför rotasını telefonda görür." |
| 3 | 0:30–0:40 | Telefon 1: rol seçimi → **Saha görevlisi** | "Uygulamada iki rol var. Önce saha görevlisiyle başlıyoruz." |
| 4 | 0:40–1:00 | Nokta listesi; bir noktaya dokun, kişi sayısını ve suyu artır, önceliği **Kritik** yap, **Kaydet**. Listede değerin hemen değiştiği görünsün | "Görevli bir toplanma alanındaki güncel ihtiyacı giriyor. İnternet olmasa da kayıt telefonda saklanır, bağlantı gelince gönderilir." |
| 5 | 1:00–1:25 | **Kapalı yol bildir** → harita açılır, yakınlaş, kapalı sokağa dokun (✕ çıkar) → **Bildir** | "Bir yol kapandı. Görevli haritada yolun üzerine dokunuyor. Sunucu en yakın sokağı iki kavşak arasında kapatıyor ve etkilenen araçların rotasını yeniden hesaplıyor." |
| 6 | 1:25–1:50 | Telefon 2 (önceden açık, A1 seçili): birkaç saniye içinde **"Rota güncellendi"** bildirimi gelir, haritada kırmızı ✕ görünür, çizgi sokağın etrafından dolaşır. Mümkünse iki telefon yan yana | "Şoförün ekranı açık. Birkaç saniye içinde yeni rota geliyor: kapalı sokak işaretli, araç etrafından dolaşıyor. Plan sürümü de bir arttı." |
| 7 | 1:50–2:10 | Telefon 2: ilk durağa dokun → yük listesi → **Teslimi onayla**. Durak griye döner | "Şoför durağa vardığında teslim ettiği miktarı onaylıyor. Eksik teslim olduysa miktarı düzeltebiliyor." |
| 8 | 2:10–2:25 | Wi-Fi'yi kapat (ya da sunucuyu durdur): **Çevrimdışı** şeridi çıkar, rota ekranda kalır | "Bağlantı koptuğunda son rota telefonda kalır ve şoför çalışmaya devam eder. Bekleyen kayıtlar bağlantı gelince gönderilir." |
| 9 | 2:25–2:40 | Bilgisayar: 3 satırlık tablo (aşağıda) ya da Rua sokak ağı verisiyle yeniden çizince [T1/T2 grafiği](../../data/t1-t2.png) | "Üç temsili senaryoda optimize plan talebin ortalama yüzde doksanını karşıladı. Kritik noktalara teslim, basit plana göre yaklaşık yüzde altmış daha erken. Stok yetmediğinde de kritik ihtiyacın tamamı karşılandı." |
| 10 | 2:40–2:45 | Proje adı, depo adresi (github.com/elifsara/yardimrota), MTA kampı | "YardımRota. Dinlediğiniz için teşekkürler." |

**9. sahne için tablo** (T1/T2 sokak ağı, [test planı](../06-test-plani.md)):

| | Basit plan | Optimize plan |
|---|---|---|
| Talep karşılama (ortalama) | %90 | %90 |
| Stok kıtlığında kritik talep | %46 | %100 |
| Kritik noktalara teslim (S1) | 44 dk | 17 dk |

T3 ölçüldüğünde (yol kapanmasından şoför ekranına süre) 6. sahnenin anlatımına sayı eklenir: "… ortalama X saniyede yeni rota geliyor."

## Çekim notları

- Her sahneyi ayrı çekip sonra birleştirin. Hata olursa yalnızca o sahne tekrarlanır.
- Dokunuşlar görünsün: Geliştirici seçenekleri → **Dokunmaları göster**.
- Harita sahnelerinde (5, 6) yakınlaştırmayı çekimden önce ayarlayın, kayıtta yavaş hareket edin.
- 6. sahne en önemlisi: kayıt açıkken iki telefon birden kadrajda olsun ya da ekran bölünsün. Bildirim kaçarsa sahne tekrarlanır. Sunucuda yeni bir sokak kapatmak yeter, plan sıfırlanmaz.
- Altyazı: anlatım metni yukarıda hazır, videoya altyazı olarak da eklenebilir (ses kapalı izleyenler için).
- Kurgu: ücretsiz bir araç yeter (ör. CapCut, Clipchamp, iMovie). Çıktı 1080p, MP4.

## Kontrol listesi

- [ ] Prova çekimi (Meryem + Elif), süre ≤ 3 dk
- [ ] T3 sayısı 6. sahneye eklendi
- [ ] Ekranda gerçek kişi/kurum adı, kişisel bildirim yok
- [ ] Haritada OpenStreetMap atfı görünüyor
- [ ] Video `docs/rapor/` altında bağlantıyla verildi (dosya büyükse sürümler sayfasına ya da Drive'a)
