<p align="center">
  <img src="docs/ekran-goruntuleri/rol-secimi.jpg" width="160" alt="YardımRota açılış ekranı">
</p>

<h1 align="center">YardımRota</h1>

<p align="center">
  <b>Afet sonrası yardım dağıtımını planlayan sistem: planlama motoru ve mobil saha uygulaması.</b><br>
  Hangi toplanma alanına ne kadar su, gıda, battaniye ve ilaç gideceğini ve araçların hangi sırayla gideceğini hesaplar.<br>
  Yol kapanınca rotayı yeniden kurar, internet yokken de çalışır.
</p>

<p align="center">
  <a href="https://github.com/elifsara/yardimrota/actions/workflows/backend.yml"><img src="https://github.com/elifsara/yardimrota/actions/workflows/backend.yml/badge.svg" alt="Sunucu testleri"></a>
  <a href="https://github.com/elifsara/yardimrota/actions/workflows/mobile.yml"><img src="https://github.com/elifsara/yardimrota/actions/workflows/mobile.yml/badge.svg" alt="Mobil derleme ve testler"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/lisans-MIT-blue.svg" alt="MIT lisansı"></a>
</p>

> Teknoloji Yarışmaları Araştırma ve Geliştirme Kampı · Modül 3 · Proje 23: *Afet sonrası lojistik planlama*
> Bu bir eğitim projesidir. Testlerde gerçek afet verisi değil, **temsili senaryolar** kullanılır.

## Problem

Afetten sonra depolardaki yardım malzemeleri (su, gıda, battaniye, ilaç) toplanma alanlarına çoğu zaman "ilk isteyene" ya da "en yakına" mantığıyla dağıtılır. Bu yüzden bazı noktalara fazla malzeme gider, kritik noktalara ise geç ulaşılır. *(Bu bir varsayım; ölçülmüş veri yok.)*

## Çözüm

| Parça | Ne yapar |
|---|---|
| **Planlama motoru** (Python, FastAPI, OR-Tools) | Depo stoklarını, ihtiyaç noktalarının taleplerini ve önceliklerini, araç kapasitelerini ve kapalı yolları alır. **Hangi noktaya ne kadar malzeme gideceğini** ve **araçların rotalarını** hesaplar. |
| **Mobil uygulama** (Kotlin, Jetpack Compose) | **Saha görevlisi:** ihtiyaç girer, kapalı yolu bildirir. **Şoför:** rotasını haritada görür, teslimatı onaylar. İnternet yokken de çalışır, bağlantı gelince senkronize olur. |

## Ekran görüntüleri

Ekranların ilk sürümü: emülatör (Android 16), **S1 senaryosu** (3 depo, 20 nokta, 5 araç) ve gerçek sunucu. Renkler beyaz yazıyla en az 4,5:1 kontrast verir (WCAG AA); telefon karanlık moddaysa uygulama da karanlık temaya geçer ([#78](https://github.com/elifsara/yardimrota/issues/78)). Rotalar gerçek sokak ağıyla planlanır ve haritada sokakları izler; kapalı yol haritaya dokunarak bildirilir (karar K9).

**Saha görevlisi:** ihtiyaç noktalarını görür, güncel ihtiyacı girer, kapalı yolu haritada işaretleyip bildirir. Kayıt önce telefona yazılır, internet gelince gönderilir.

<table>
  <tr>
    <td align="center"><img src="docs/ekran-goruntuleri/saha-noktalar.jpg" width="220" alt="İhtiyaç noktaları listesi"><br><sub>Öncelikli ihtiyaç noktaları</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/saha-ihtiyac-formu.jpg" width="220" alt="İhtiyaç formu"><br><sub>İhtiyaç formu (doğrulamalı)</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/saha-kapali-yol.jpg" width="220" alt="Kapalı yol bildirimi"><br><sub>Kapalı yol: haritada yola dokun</sub></td>
  </tr>
</table>

**Şoför:** aracını seçer, rotasını haritada ve listede görür, teslimatı onaylar. Yol kapanınca yeni rota birkaç saniye içinde kendiliğinden gelir.

<table>
  <tr>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-rota.jpg" width="220" alt="Rota haritası"><br><sub>Rota sokaklardan: depo → numaralı duraklar</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-durak-detayi.jpg" width="220" alt="Durak detayı"><br><sub>Durak detayı ve teslim onayı</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-teslim-edildi.jpg" width="220" alt="Teslim edilen durak"><br><sub>Teslim edilen durak gri</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-rota-guncellendi.jpg" width="220" alt="Rota güncellendi"><br><sub>Sokak kapandı (✕): yeni rota birkaç saniyede geldi</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-cevrimdisi.jpg" width="220" alt="Çevrimdışı rota"><br><sub>Sunucu kapalı: son rota telefondan, teslim kalıcı</sub></td>
    <td align="center"><img src="docs/ekran-goruntuleri/sofor-koyu-tema.jpg" width="220" alt="Karanlık tema"><br><sub>Telefon karanlık moddaysa karanlık tema</sub></td>
  </tr>
</table>

*Harita: © OpenStreetMap katkıcıları. Noktalar ve miktarlar temsilidir.*

## Nasıl çalışır?

```mermaid
flowchart LR
  S["Saha görevlisi<br>(telefon)"] -- "ihtiyaç, kapalı yol" --> A["Sunucu<br>FastAPI + SQLite"]
  A <--> M["Planlama motoru<br>öncelik + OR-Tools"]
  A -- "rota, plan sürümü (5 sn'de bir)" --> F["Şoför<br>(telefon)"]
  F -- "teslim onayı" --> A
```

1. Saha görevlisi ihtiyacı girer ya da kapalı yolu haritada işaretler. Kayıt telefonda bir kuyruğa yazılır ve bağlantı olunca gönderilir. Aynı kayıt iki kez gelirse sunucu bir kez sayar.
2. Motor önce malzemeyi dağıtır (kritik noktalar önce), sonra araç rotalarını gerçek sokak ağında kurar (OpenStreetMap). Kapalı sokağın etrafından dolaşır.
3. Yol kapanınca yalnızca etkilenen araçların rotası yeniden hesaplanır ve plan sürümü artar.
4. Şoför uygulaması sürümü 5 saniyede bir sorar. Değişmişse yeni rotayı indirir. Son rota telefonda saklanır.

## Şu an ne çalışıyor?

| Parça | Durum |
|---|---|
| Planlama motoru | Dağıtım, rota, yeniden planlama, dolaşma noktaları, metrikler. 150 noktaya kadar ölçüldü |
| Sunucu API | Bütün uçlar, tekrar gelen kaydı tek sayma, hata kodları. Otomatik testlerle |
| Mobil veri katmanı | Çevrimdışı kayıt kuyruğu, önbellek, veri koruyan veritabanı geçişleri, T3 ölçüm aracı |
| Mobil ekranlar | İlk sürüm: saha ve şoför akışı uçtan uca çalışıyor. Tasarım sürüyor |
| Sırada | Resmî S1–S3 senaryoları, iki telefonla T3/T4 ölçümü, rapor ve video |

Yol kapanmasından yeni rotanın şoför ekranına gelmesine geçen süre emülatörde **1,6–4,2 sn** ölçüldü (hedef ≤ 10 sn, [ayrıntı](mobile/README.md#t3-ölçümü-iki-telefon)).

## Hedef (SMART)

> **21 Şubat 2027**'ye kadar YardımRota'nın planlama motorunu ve mobil uygulamasını geliştirmek. Temsili bir ilçe senaryosunda (3 depo, 20 ihtiyaç noktası, 5 araç) **talebin en az %90'ını karşılamak** ve **kritik noktalara ortalama teslim süresini basit plana göre en az %20 kısaltmak**. Bunu 3 senaryonun test kayıtları ve bir gösterim videosuyla doğrulamak.

*%90 ve %20 eşikleri başta tahmindi, ilk testlerden sonra güncelleneceği yazılmıştı.* *T2 ölçütü 27.12.2026'da değiştirildi (karar K6, [toplantı notları](docs/toplanti-notlari.md)). Önceki ölçüt bütün noktaların ortalama teslim süresiydi; ilk ölçümlerde bu kazanç %2–11 oldu ve hedef tutmadı. Bu sonuç raporda da gösterilir.*

## Ekip

| Kişi | GitHub | Rol |
|---|---|---|
| **Elif Sara Han** | [@elifsara](https://github.com/elifsara) | **Takım lideri** + mobil veri katmanı: API bağlantısı, yerel kayıt, senkronizasyon |
| **Rua Melhem** | [@RUAMELHEM](https://github.com/RUAMELHEM) | Veri, test, rapor: senaryolar, karşılaştırma planı (baseline), testler, rapor editörlüğü |
| **Rümeysa Akbulut** | [@RumeysaAkbulut](https://github.com/RumeysaAkbulut) | Planlama algoritması: dağıtım, rota (OR-Tools), metrikler, yeniden planlama |
| **Kübra Tüten** | [@KubraTuten](https://github.com/KubraTuten) | Sunucu API ve veritabanı: FastAPI uçları, SQLite, tekil kayıt, CI |
| **Meryem** | [@Meryemtekeli](https://github.com/Meryemtekeli) | Mobil ekranlar ve arayüz tasarımı: saha ve şoför ekranları, harita, video |

Kimin hangi hafta ne yapacağı → **[docs/02-roller-ve-gorevler.md](docs/02-roller-ve-gorevler.md)**

## Dokümanlar

| Dosya | İçerik |
|---|---|
| [01 Proje kartı](docs/01-proje-karti.md) | Problem, hedef kullanıcı, hedef, kapsam |
| [02 Roller ve görevler](docs/02-roller-ve-gorevler.md) | Kişi bazında sorumluluklar, gerekli beceriler, haftalık görevler |
| [03 İş paketleri ve Gantt](docs/03-is-paketleri-ve-gantt.md) | İP-1…İP-6, bağımlılıklar, 8 haftalık takvim |
| [04 Risk kaydı](docs/04-risk-kaydi.md) | 6 risk, olasılık × etki, önlemler |
| [05 Teknik tasarım](docs/05-teknik-tasarim.md) | 3 alternatif, karar tablosu, blok şema, veri modeli |
| [06 Test planı](docs/06-test-plani.md) | Test senaryoları ve kabul sınırları |
| [07 API sözleşmesi](docs/07-api-sozlesmesi.md) | Mobil uygulama ile sunucu arasındaki uç noktalar |
| [08 Geliştirme önerileri](docs/08-gelistirme-onerileri.md) | Ekip geri bildirimlerinden çıkan öneriler (karar bekliyor) |
| [Toplantı notları](docs/toplanti-notlari.md) | Gündem, haftalık notlar, karar kaydı |
| [Rapor taslakları](docs/rapor/) | Algoritma (Rümeysa), sunucu (Kübra), mobil veri katmanı (Elif) |
| [Senaryo veri biçimi](data/README.md) | Senaryo JSON şeması ve küçük örnek |

## Repo yapısı

```
yardimrota/
├── backend/            # Kübra: FastAPI + veritabanı · Rümeysa: app/planlama/
│   ├── app/
│   └── tests/
├── mobile/             # Android (Kotlin + Compose) · Elif: veri/senkron · Meryem: ekranlar
├── data/senaryolar/    # Rua: temsili senaryo JSON dosyaları
├── docs/               # Plan, tasarım, test, rapor
├── .claude/skills/     # Claude Code ile çalışırken kullanılabilecek proje becerileri
└── .github/            # Issue ve PR şablonları
```

## Hızlı başlangıç

**Sunucu**
```bash
cd backend
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload          # http://127.0.0.1:8000/docs
pytest
```

**Mobil:** Android Studio ile `mobile/` klasörünü açıp çalıştırın. Varsayılan olarak örnek veriyle açılır, sunucu gerekmez. Gerçek sunucu ve telefon için → [mobile/README.md](mobile/README.md)

## Takvim özeti

| Hafta | Tarih | Odak |
|---|---|---|
| H1–H2 | 4–17 Ocak 2027 | Gereksinimler, senaryo verisi |
| H2–H3 | 11–24 Ocak | Tasarım, **API sözleşmesi 24 Ocak'ta dondurulur** |
| H3–H5 | 18 Ocak – 7 Şubat | Planlama motoru ve mobil uygulama (paralel) |
| H5–H7 | 1–21 Şubat | Entegrasyon ve testler |
| H7 | 15–21 Şubat | Rapor ve video, **iç hedef 21 Şubat** |
| H8 | 22–28 Şubat | 7 gün tampon |

Hedef bir yarışma seçilirse resmî tarihler güncel şartnameden kontrol edilip takvim geriye doğru kaydırılacak.

## Çalışma kuralları

Dal adları, commit ve PR kuralları için → [CONTRIBUTING.md](CONTRIBUTING.md)

## Lisans

[MIT](LICENSE)

Kod MIT lisanslıdır. `backend/app/planlama/veri/sokak_agi.json.gz` sokak verisi © [OpenStreetMap](https://www.openstreetmap.org/copyright) katkıcılarıdır ve [ODbL 1.0](https://opendatacommons.org/licenses/odbl/) ile lisanslıdır; bu dosya MIT kapsamında değildir. Uygulamadaki harita karoları da OpenStreetMap'tendir, atıf haritanın köşesinde görünür.
