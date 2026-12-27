# YardımRota

**Afet sonrası yardım dağıtımını planlayan sistem: planlama motoru ve mobil saha uygulaması.**

> Teknoloji Yarışmaları Araştırma ve Geliştirme Kampı · Modül 3 · Proje 23: *Afet sonrası lojistik planlama*
> Bu bir eğitim projesidir. Testlerde gerçek afet verisi değil, **temsili senaryolar** kullanılır.

## Problem

Afetten sonra depolardaki yardım malzemeleri (su, gıda, battaniye, ilaç) toplanma alanlarına çoğu zaman "ilk isteyene" ya da "en yakına" mantığıyla dağıtılır. Bu yüzden bazı noktalara fazla malzeme gider, kritik noktalara ise geç ulaşılır. *(Bu bir varsayım; ölçülmüş veri yok.)*

## Çözüm

| Parça | Ne yapar |
|---|---|
| **Planlama motoru** (Python, FastAPI, OR-Tools) | Depo stoklarını, ihtiyaç noktalarının taleplerini ve önceliklerini, araç kapasitelerini ve kapalı yolları alır. **Hangi noktaya ne kadar malzeme gideceğini** ve **araçların rotalarını** hesaplar. |
| **Mobil uygulama** (Kotlin, Jetpack Compose) | **Saha görevlisi:** ihtiyaç girer, kapalı yolu bildirir. **Şoför:** rotasını haritada görür, teslimatı onaylar. İnternet yokken de çalışır, bağlantı gelince senkronize olur. |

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

**Mobil:** [mobile/README.md](mobile/README.md)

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
