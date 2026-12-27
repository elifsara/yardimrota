# Toplantı notları

Haftalık toplantı: **pazartesi, 20 dk**, yöneten **Elif**. Perşembe: herkes ilgili issue'ya 2–3 satır yazılı durum yazar.
Yeni toplantı en üste eklenir. Kararlar ayrıca [Karar kaydı](#karar-kaydı) tablosuna işlenir.

---

## H1 · Açılış toplantısı · 4 Ocak 2027 (Pazartesi), 40 dk

**Katılımcılar:** Elif, Rua, Rümeysa, Kübra, Meryem, Nazar

### Gündem
| # | Konu | Süre | Sunan | Beklenen sonuç |
|---|---|---|---|---|
| 1 | Proje özeti: problem, hedef, ölçütler ([01](01-proje-karti.md)) | 5 dk | Elif | Herkes hedef cümlesini biliyor |
| 2 | Roller ve sahiplik ([02](02-roller-ve-gorevler.md)) | 10 dk | Elif | **5 rol onaylandı** veya değişiklik kararı |
| 3 | 8 haftalık takvim ve kritik tarihler ([03](03-is-paketleri-ve-gantt.md)) | 5 dk | Elif | 24 Ocak ve 21 Şubat herkesin takviminde |
| 4 | Çalışma kuralları: dal, commit, PR ([CONTRIBUTING](../CONTRIBUTING.md)) | 5 dk | Elif | Herkes ilk PR'ını nasıl açacağını biliyor |
| 5 | Risk kaydı, özellikle R1 ve R4 ([04](04-risk-kaydi.md)) | 5 dk | Elif | Sınav dönemleri tabloya yazıldı |
| 6 | Herkesin H1 görevi (aşağıda) | 5 dk | Herkes | Herkes ilk issue'sunu üstlendi |
| 7 | Hedef yarışma ve resmî tarihler | 5 dk | Elif | Karar ya da araştırma sorumlusu |

### H1 görevleri (toplantıda onaylanacak)
| Kişi | H1 görevi | Issue |
|---|---|---|
| Elif | Pano kurulumu, mobil mock API ve ViewModel'ler | #10, #7 |
| Rua | Gereksinim listesi, senaryo varsayımları | #1 |
| Rümeysa | OR-Tools ön çalışması, küçük CVRP denemesi | #2 |
| Kübra | Ortam kurulumu, yerelde `pytest`, FastAPI'yi tanıma | #11 |
| Meryem | Android Studio kurulumu, iskeleti emülatörde çalıştırma | #12 |

### Toplantıdan önce herkes
- [ ] GitHub davetini kabul et (Rua bekliyor)
- [ ] Repoyu klonla: `git clone git@github.com:elifsara/yardimrota.git`
- [ ] README ve kendi rol bölümünü oku
- [ ] Sınav ve yoğun haftalarını not al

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
| K6 | 27.12.2026 | **T2 ölçütü değişti.** Eski: bütün noktaların ortalama teslim süresi basit plana göre ≥ %20 kısa. Yeni: **kritik noktaların** ortalama teslim süresi ≥ %20 kısa, S1 ve S3'te ölçülür. Bütün noktaların ortalaması ikincil gösterge olarak raporlanmaya devam eder. S2'de iki plan farklı sayıda kritik noktaya ulaştığı için süre karşılaştırılmaz, kritik talep T1 ile ölçülür. | Eşikler başta tahmindi, ilk testlerden sonra güncelleneceği yazılmıştı. Motor baştan kritik noktaları öne alacak şekilde tasarlandı (öncelik ağırlıklı amaç), yani asıl iddiası bu. **Karar sonuçlar görüldükten sonra alındı:** ilk ölçümde (20 nokta, 4 örnek) bütün noktalardaki kazanç %2–11, kritik noktalarda %0–55 (ort. ~%39); 50–150 noktada (12 örnek) kritik noktalarda %33–54, bütün noktalarda 8 örnekte basit plandan biraz uzun (#38). Eski ölçütün sonucu raporda gizlenmez. | Elif (öneri: Rümeysa) |
