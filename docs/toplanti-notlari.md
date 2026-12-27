# Toplantı notları

Haftalık toplantı: **pazartesi, 20 dk**, yöneten **Elif**. Perşembe: herkes ilgili issue'ya 2–3 satır yazılı durum yazar.
Yeni toplantı en üste eklenir. Kararlar ayrıca [Karar kaydı](#karar-kaydı) tablosuna işlenir.

---

## H1 · Açılış toplantısı · 4 Ocak 2027 · **yapılmadı (K8)**

> Ekip planın önünde olduğu için toplantı yapılmadı. Gündemdeki konular aşağıdaki issue'larda yazılı karara bağlanır: roller ve H1 görevleri #10, sözleşmenin dondurulması #6 (önce #56), ekranların devri #12, telefon testi günü #3, sokak rotalaması #54. Gündem başvuru için duruyor.

**Katılımcılar:** Elif, Rua, Rümeysa, Kübra, Meryem, Nazar

### Gündem
| # | Konu | Süre | Sunan | Beklenen sonuç |
|---|---|---|---|---|
| 1 | Proje özeti: problem, hedef, ölçütler ([01](01-proje-karti.md)) | 5 dk | Elif | Herkes hedef cümlesini biliyor |
| 2 | Roller ve sahiplik ([02](02-roller-ve-gorevler.md)) | 10 dk | Elif | **5 rol onaylandı** veya değişiklik kararı |
| 3 | 8 haftalık takvim, kritik tarihler ve durum tablosu ([03](03-is-paketleri-ve-gantt.md#durum-27-aralık-2026-h1den-önce)) | 5 dk | Elif | 21 Şubat herkesin takviminde; ekip önde olduğu için tarihleri öne çekme kararı |
| 4 | Çalışma kuralları: dal, commit, PR ([CONTRIBUTING](../CONTRIBUTING.md)) | 3 dk | Elif | Herkes PR kuralını (K3) biliyor |
| 5 | Risk kaydı, özellikle R4 ve R6 ([04](04-risk-kaydi.md)) | 5 dk | Elif | Sınav dönemleri tabloya yazıldı, video için başlangıç tarihi |
| 6 | Herkesin H1 görevi (aşağıda) | 5 dk | Herkes | Herkes ilk issue'sunu üstlendi |
| 7 | Hedef yarışma ve resmî tarihler | 5 dk | Elif | Karar ya da araştırma sorumlusu |
| 8 | Toplantıya kadar yapılanlar (aşağıda) ve alınan kararlar K3–K7 | 5 dk | Elif | Herkes kuralları ve ölçütleri biliyor |
| 9 | Ekranlar (#12): ilk sürüm Elif'te, Meryem'in devralacağı kısım ve tarihi | 3 dk | Elif + Meryem | Meryem'in ilk PR tarihi |
| 10 | Telefon testleri T3 ve T4: tarih ve telefonlar (K7) | 2 dk | Elif + Rua | Test günü belli |
| 11 | API sözleşmesi son okuma ([07](07-api-sozlesmesi.md), #6): Kübra ve Rümeysa kodla uyumlu buldu | 2 dk | Kübra | Sözleşmeye "DONDU" yazıldı (24 Ocak yerine) |

### Toplantıya kadar yapılanlar (27 Aralık itibarıyla)
- Planlama motoru, sunucu API'si ve mobil veri katmanı `main`'de, testleri otomatik çalışıyor (sunucu ve mobil CI)
- Mobil ekranların ilk sürümü (#43): ihtiyaç girme → rota görme → teslim onayı akışı çalışıyor
- S1–S3 senaryo dosyaları (#44)
- Gereksinimler G1–G7 ve senaryo varsayımları proje kartında (#47)
- **T1 ve T2 geçti** (#48): optimize plan talebin ortalama %90'ını karşıladı, S2'de kritik noktalar %100 (basit planda %35,7); kritik noktalara teslim S1'de %70,4, S3'te %56,0 kısa
- Emülatörde T3 ön ölçümü 1,6–4,2 sn (hedef ≤ 10 sn), T4 ön denemesi 20/20 kayıt, 0 eksik, 0 tekrar (#50)
- Rapor taslağı ve test bölümü (#49), risk kaydı ve Gantt durumu güncel (#51)
- Duyurulacak kararlar: K3 hızlı PR kuralı, K4 T3'ün şoför ekranında bitmesi, K6 T2 ölçütü, K7 telefonlar

### H1 görevleri (toplantıda onaylanacak)
İlk plandaki H1 görevleri (kurulum, ön çalışma) büyük ölçüde bitti. H1 için kalan işler:

| Kişi | H1 görevi | Issue |
|---|---|---|
| Elif | T3 ve T4 telefon testlerinin günü ve hazırlığı, haftalık pano ve risk takibi | #3, #10 |
| Rua | Test bölümüne S2 yeniden üretilebilirlik notu, telefon testlerinde ölçüm ve kayıt | #3, #4 |
| Rümeysa | Büyük senaryo ölçümleri ve algoritma bölümü | #38, #2 |
| Kübra | Sözleşmenin dondurulması, telefon testlerinde sunucu | #6, #3 |
| Meryem | Ekran taslakları ve ekranların görsel tasarımı (ilk sürüm `main`'de) | #5, #12 |

### Toplantıdan önce herkes
- [x] GitHub davetini kabul et
- [ ] Repoyu klonla: `git clone git@github.com:elifsara/yardimrota.git`
- [ ] README ve kendi rol bölümünü oku
- [ ] Sınav ve yoğun haftalarını not al
- [ ] Elif ve Meryem: telefonun Android sürümüne bak (en az 8.0), geliştirici seçeneklerini aç ([mobil README](../mobile/README.md#telefon-hazırlığı))

### Notlar
*(toplantıda doldurulacak)*

### Kararlar
*(toplantıda doldurulacak)*

---

## Şablon (her hafta kopyala)

```markdown
## Hx · Haftalık toplantı · gg Ay 2027

**Katılımcılar:**

| Kişi | Geçen hafta bitti | Bu hafta | Engel |
|---|---|---|---|
| Elif | | | |
| Rua | | | |
| Rümeysa | | | |
| Kübra | | | |
| Meryem | | | |

**Risk kaydı değişikliği:**
**Kararlar:**
```

---

## Karar kaydı

| # | Tarih | Karar | Gerekçe | Karar veren |
|---|---|---|---|---|
| K1 | 27.12.2026 | Takım lideri Elif; görevler 5 kişiye dağıtıldı | Meryem ve Kübra katıldı | Elif |
| K2 | 27.12.2026 | Mobil JSON için Gson | Ekipte Gson deneyimi var | Elif |
| K3 | 27.12.2026 | Kendi alanında PR testler geçince beklemeden birleştirilir; API sözleşmesi karşı tarafın onayına bağlı (GitHub kuralı) | Ekip hızlı ilerliyor, ama sözleşme dört kez onaysız değişti | Elif |
| K4 | 27.12.2026 | T3 süresi şoför ekranında biter: şoför 5 sn'de bir sorar, saha kaydı acil gönderilir | Şoför için önemli olan ekrandaki rota (PR #25) | Elif |
| K5 | 27.12.2026 | Rota yanıtına `gecilecek_noktalar` eklenecek | Harita kapalı yolun üstünden çizgi çizmesin (#28) | Elif |
| K7 | 27.12.2026 | T3 ve T4 telefon testleri **Elif'in ve Meryem'in telefonlarıyla** yapılır (biri saha, biri şoför). İki telefon da Android 8.0 veya üstü olmalı. **iOS gerekmez.** | Uygulama yalnızca Android (proje kartında iOS kapsam dışı). Biri iPhone ise ikinci Android telefon ekipten bulunur; o da yoksa saha tarafı emülatörle yapılır ve raporda belirtilir. | Elif |
| K6 | 27.12.2026 | **T2 ölçütü değişti.** Eski: bütün noktaların ortalama teslim süresi basit plana göre ≥ %20 kısa. Yeni: **kritik noktaların** ortalama teslim süresi ≥ %20 kısa, S1 ve S3'te ölçülür. Bütün noktaların ortalaması ikincil gösterge olarak raporlanmaya devam eder. S2'de iki plan farklı sayıda kritik noktaya ulaştığı için süre karşılaştırılmaz, kritik talep T1 ile ölçülür. | Eşikler başta tahmindi, ilk testlerden sonra güncelleneceği yazılmıştı. Motor baştan kritik noktaları öne alacak şekilde tasarlandı (öncelik ağırlıklı amaç), yani asıl iddiası bu. **Karar sonuçlar görüldükten sonra alındı:** ilk ölçümde (20 nokta, 4 örnek) bütün noktalardaki kazanç %2–11, kritik noktalarda %0–55 (ort. ~%39); 50–150 noktada (12 örnek) kritik noktalarda %33–54, bütün noktalarda 8 örnekte basit plandan biraz uzun (#38). Eski ölçütün sonucu raporda gizlenmez. | Elif (öneri: Rümeysa) |
| K8 | 27.12.2026 | 4 Ocak açılış toplantısı yapılmaz; kararlar ilgili issue veya PR'da yazılı alınır ve bu tabloya işlenir. Haftalık toplantı gerektiğinde yapılır, perşembe yazılı durum devam eder. | Ekip planın önünde, gündemin çoğu GitHub'da zaten konuşuldu | Elif |
| K9 | 28.12.2026 | **Sistem gerçek sokak ağına geçer.** S1–S3 OpenStreetMap sokaklarıyla planlanır; kapalı yol saha ekranında haritaya dokunarak **konumla** bildirilir, sunucu en yakın sokağı iki kavşak arasında kapatır. T1/T2 sokak ağıyla yeniden ölçülür; kuş uçuşu × 1,3 sonuçları "ilk ölçüm" olarak raporda kalır. Uygulama #61 (sunucu), #63 (veri), #64 (mobil). | Düz çizgiler ve "iki nokta arası yol" seçimi gerçekçi değildi; motor (#54) hazırdı. Sokak ağıyla da T1 %90, T2 S1 %62,6 / S3 %61,1 | Elif |
