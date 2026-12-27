# 02 · Roller ve görevler (5 kişi)

*Güncelleme 27 Aralık 2026: Meryem ve Kübra katıldı, takım lideri Elif oldu. Görevler kalan işlere göre yeniden dağıtıldı.*

## Mevcut durum

| Tamamlanan | Nerede |
|---|---|
| Plan dokümanları (proje kartı, iş paketleri, Gantt, risk, tasarım, test, API taslağı) | `docs/` |
| Sunucu iskeleti: senaryo modeli, `/saglik`, `/senaryolar`, 3 test, CI | `backend/` |
| Android iskeleti: gezinme, harita, Room, WorkManager, API arayüzü | `mobile/` (PR #8) |
| Senaryo biçimi + küçük örnek | `data/` |

**Kalan işlerin hepsi** İP-1…İP-6 kapsamında ve 4 Ocak 2027 (H1) itibarıyla başlıyor.

## Ekip

| Kişi | Ana rol | Yedek olduğu alan | Sahip olduğu klasörler |
|---|---|---|---|
| **Elif Sara Han** (@elifsara) | **Takım lideri** + mobil veri katmanı | Mobil ekranlar | `mobile/.../data/`, `mobile/.../sync/`, proje panosu |
| **Rua Melhem** (@RUAMELHEM) | Veri, test, rapor | Algoritma (basit plan) | `data/`, `docs/06`, rapor |
| **Rümeysa Akbulut** (@RumeysaAkbulut) | Planlama algoritması | Sunucu API | `backend/app/planlama/` |
| **Kübra Tüten** (@KubraTuten) | Sunucu API ve veritabanı | Test (API uçları) | `backend/` (planlama hariç), `.github/workflows/` |
| **Meryem** (@Meryemtekeli) | Mobil ekranlar ve arayüz tasarımı, video | Mobil veri katmanı | `mobile/.../ui/` |

"Sahip" demek, o klasördeki PR'ı **son onaylayan** kişi demek. Herkes her yere katkı verebilir.
Meryem ve Kübra'nın rolleri GitHub'daki açık projelerine bakılarak önerildi. İlk toplantıda birlikte onaylanacak.

### Kim kiminle çalışır

```mermaid
flowchart LR
  Rua[Rua<br>veri, test] -- senaryolar --> Rumeysa[Rümeysa<br>algoritma]
  Rumeysa -- plan fonksiyonu --> Kubra[Kübra<br>API, veritabanı]
  Kubra -- API sözleşmesi --> Elif[Elif<br>lider, mobil veri]
  Elif -- ViewModel, durum --> Meryem[Meryem<br>ekranlar]
  Meryem -- ekran kayıtları --> Rua
```

---

## Elif Sara Han: takım lideri + mobil veri katmanı

### Liderlik
1. **Toplantılar:** Pazartesi 20 dk haftalık toplantı (gündem, not, karar). Perşembe 10 dk yazılı durum güncellemesi.
2. **Pano:** GitHub Projects panosu. Issue'ların atanması, etiket ve kilometre taşı takibi.
3. **Takvim ve risk:** Gantt ve risk kaydının haftalık güncellenmesi (`docs/03`, `docs/04`).
4. **Kararlar:** API sözleşmesi dondurma toplantısını (24 Ocak) yönetir. Kapsam değişikliklerine karar verir.
5. **PR akışı:** 48 saatten uzun bekleyen PR'ları takip eder. `main` hep çalışır durumda kalır.
6. **Teslim:** Son dosya kontrolü ve yükleme (Rua ile birlikte).

### Teknik: mobil veri katmanı
1. `data/remote`: Retrofit uçlarının tamamı, hata yönetimi, sahte (mock) API (H3–H5 boyunca Meryem bunu kullanır).
2. `data/local`: Room tabloları (bekleyen kayıt, önbelleğe alınmış senaryo ve rota).
3. `sync/SenkronWorker`: Bekleyen kayıtları gönderme, tekrar deneme, `cihaz_kayit_id` ile tekil gönderim (T4).
4. ViewModel'ler (`SahaViewModel`, `SoforViewModel`). Meryem'in ekranlarına `StateFlow` ile veri sağlar.

### Gerekli beceriler
Proje yönetimi (GitHub Projects, Gantt, risk), Kotlin, Coroutines/Flow, Retrofit, Room, WorkManager, MVVM.

### Haftalık görevler
| Hafta | Liderlik | Teknik | Çıktı |
|---|---|---|---|
| H1 (4–10 Oca) | Açılış toplantısı, rol onayı, pano kurulumu, PR #8 birleştirme | Meryem'e iskeleti tanıtma | Pano + onaylı roller |
| H2 (11–17 Oca) | Haftalık toplantı, risk güncelleme | API sözleşmesinin mobil tarafı (Kübra ile) | `docs/07` taslağı |
| H3 (18–24 Oca) | **24 Ocak dondurma toplantısı** | Sahte (mock) API, Room şeması | `docs/07` donmuş |
| H4 (25–31 Oca) | Haftalık toplantı | `SahaViewModel`, `KayitDeposu` | Saha verisi ekrana akıyor |
| H5 (1–7 Şub) | Ara değerlendirme (mock ile uçtan uca) | `SoforViewModel`, rota önbelleği | Şoför verisi ekrana akıyor |
| H6 (8–14 Şub) | Entegrasyon takibi | Gerçek API'ye geçiş, `SenkronWorker` | Uçtan uca akış + T4 |
| H7 (15–21 Şub) | Rapor kontrolü, **iç hedef 21 Şubat** | Hata düzeltme | Rapor "Mobil mimari" bölümü |
| H8 (22–28 Şub) | Tampon, son kontrol, yükleme | – | Teslim |

---

## Rua Melhem: veri, test ve rapor

### Sorumluluklar
1. **Gereksinimler (İP-1):** Gereksinim listesi ve kabul ölçütleri.
2. **Senaryolar (İP-1):** `data/senaryolar/` altında S1 Temel, S2 Stok kıtlığı (stok ≈ talebin %70'i), S3 Yol kapanması. Varsayımlar `data/README.md`'de. İstenirse senaryo üreten bir Python betiği (`data/uret.py`).
3. **Basit plan (baseline) tanımı:** "En yakın nokta önce, ilk gelen ilk alır". Kodu Rümeysa yazar, kuralı Rua sabitler.
4. **Test (İP-5):** T1, T2, T3 yürütme, sonuç tablosu, grafikler (pandas + matplotlib), hata issue'ları.
5. **Rapor editörü (İP-6):** Rapor şablonunu kurar, bölümleri toplar, dil ve biçim birliğini sağlar.

### Gerekli beceriler
Python (JSON, pandas, matplotlib), test planlama, teknik yazım.

### Haftalık görevler
| Hafta | Görev | Çıktı |
|---|---|---|
| H1 | Gereksinim listesi, senaryo varsayımları | `docs/01`, `data/README.md` |
| H2 | S1, S2, S3 dosyaları, baseline kuralı | `data/senaryolar/s1–s3.json` |
| H3 | API sözleşmesini test gözüyle gözden geçirme | Yorumlar |
| H4 | Test betiği taslağı, rapor şablonu | `docs/06` şablonu, rapor iskeleti |
| H5 | T1, T2 ilk koşular | İlk sonuç tablosu |
| H6 | T3 + uçtan uca testler, hata issue'ları | Test kayıtları |
| H7 | Grafikler, raporun birleştirilmesi | Rapor taslağı tam |
| H8 | Tampon, son düzeltmeler | Son rapor |

---

## Rümeysa Akbulut: planlama algoritması

Kod `backend/app/planlama/` altında, saf Python fonksiyonları olarak. API'den bağımsız test edilebilir.

### Sorumluluklar
1. **Mesafe/süre matrisi:** Haversine × yol katsayısı, kapalı yollar "geçilemez", önbellek.
2. **Aşama 1, dağıtım:** Öncelik ağırlıklı açgözlü atama (kritik > yüksek > normal). Stok yetmezse kritik noktalar önce. İsteğe bağlı OR-Tools doğrusal programlama.
3. **Aşama 2, rota:** OR-Tools CVRP, süre sınırı ≤ 30 sn. Yedek: en yakın komşu + 2-opt.
4. **Basit plan:** Rua'nın tanımladığı kural, aynı çıktı biçiminde.
5. **Metrikler:** Karşılanan talep %, kritik %, ortalama ve en uzun teslim, toplam km, çözüm süresi.
6. **Yeniden planlama fonksiyonu:** Yol kapanınca kalan rotaları yeniden hesaplama (≤ 10 sn). Kübra bunu API'den çağırır.
7. **Birim testleri:** `backend/tests/test_planlama_*.py`.

### Gerekli beceriler
Python, Google OR-Tools (routing, linear solver), VRP ve açgözlü yöntemler, pytest.

### Haftalık görevler
| Hafta | Görev | Çıktı |
|---|---|---|
| H1 | OR-Tools ön çalışması, küçük örnekte CVRP denemesi | Deneme notu |
| H2 | Mesafe matrisi, kapalı yollar | `planlama/mesafe.py` + test |
| H3 | Plan çıktı biçimini Kübra ile sabitleme | `planlama/` arayüzü |
| H4 | Aşama 1 dağıtım + basit plan | S1'de iki plan |
| H5 | Aşama 2 CVRP + metrikler | `plan_uret(senaryo, yontem)` tam |
| H6 | Yeniden planlama, performans | T3, T5 hedefleri |
| H7 | Hata düzeltme, rapora "Algoritma" bölümü | Rapor bölümü |
| H8 | Tampon | – |

---

## Kübra Tüten: sunucu API ve veritabanı

### Sorumluluklar
1. **API sözleşmesi (İP-2):** `docs/07`'yi Elif ile birlikte tamamlar. 24 Ocak'ta dondurulur.
2. **Veritabanı:** SQLite tabloları (senaryo, ihtiyaç, yol kapanması, plan, teslimat). SQLModel veya sqlite3 kullanılır.
3. **Uç noktalar:** `/ihtiyaclar`, `/yol-kapanmalari`, `/planlar`, `/planlar/{id}`, rota ve `/teslimatlar`. Rümeysa'nın `plan_uret` ve yeniden planlama fonksiyonlarını çağırır.
4. **Tekil kayıt:** Aynı `cihaz_kayit_id` ikinci kez gelirse tekrar işlemez, ilk yanıtı döner (T4'ün sunucu tarafı).
5. **Sahte (mock) yanıtlar:** H3'te bütün uçlar örnek veriyle yanıt verir. Mobil bu sayede beklemeden ilerler.
6. **API testleri ve CI:** `backend/tests/test_api_*.py`, GitHub Actions bakımı.
7. **Gösterim kurulumu:** Sunucunun telefonla aynı Wi-Fi'de çalıştırılması için adım adım rehber (`backend/README.md`).

### Gerekli beceriler
Python, FastAPI, Pydantic, SQLite/SQLModel, REST, pytest, GitHub Actions.

### Haftalık görevler
| Hafta | Görev | Çıktı |
|---|---|---|
| H1 | FastAPI ve iskeletle tanışma, ortam kurulumu | Yerelde `pytest` geçiyor |
| H2 | Veritabanı şeması, API sözleşmesi (Elif ile) | Tablolar + `docs/07` taslağı |
| H3 | Bütün uçlar mock yanıtla, **sözleşme donar** | Mock API |
| H4 | `/ihtiyaclar`, `/yol-kapanmalari`, `/teslimatlar` + tekil kayıt | Gerçek kayıt |
| H5 | `/planlar` ve rota uçlarını Rümeysa'nın fonksiyonuna bağlama | Gerçek plan dönüyor |
| H6 | Yol kapanmasında yeniden planlamayı tetikleme, mobil entegrasyon | Uçtan uca akış |
| H7 | Gösterim kurulumu rehberi, rapora "Sunucu" bölümü | `backend/README.md` |
| H8 | Tampon | – |

---

## Meryem: mobil ekranlar, arayüz tasarımı ve video

Kod `mobile/.../ui/` altında. Veriyi Elif'in ViewModel'lerinden alır. H3–H5 boyunca mock API ile çalışır.

### Sorumluluklar
1. **Ekran taslakları (İP-2):** Figma veya kâğıt: rol seçimi, saha (nokta listesi, ihtiyaç formu, yol kapanması), şoför (harita, durak listesi, durak detayı).
2. **Compose ekranları:** Form doğrulama (negatif sayı yok, zorunlu alanlar), öncelik seçimi, boş/yükleniyor/hata durumları.
3. **Harita:** osmdroid ile rota çizgisi (Polyline), numaralı durak işaretleri (Marker), duraklara dokununca detay.
4. **Erişilebilirlik ve sadelik:** Büyük dokunma alanları, sahada tek elle kullanım, Türkçe metinler `strings.xml`'de.
5. **Video (İP-6):** Ekran kayıtları, 2–3 dk gösterim videosunun kurgusu.

### Gerekli beceriler
Kotlin (C# deneyimi geçişi kolaylaştırır), Jetpack Compose, Material 3, Figma, osmdroid, video kurgusu.

### Haftalık görevler
| Hafta | Görev | Çıktı |
|---|---|---|
| H1 | Android Studio kurulumu, iskeleti çalıştırma, Compose temelleri | Emülatörde uygulama açılıyor |
| H2 | Ekran taslakları, gezinme akışı | Taslaklar `docs/ekranlar/` |
| H3 | Saha: nokta listesi + ihtiyaç formu (mock veri) | Saha ekranları |
| H4 | Saha: yol kapanması, doğrulama, hata durumları | Saha akışı tam |
| H5 | Şoför: harita, rota çizgisi, durak listesi ve detayı | Şoför akışı tam |
| H6 | Gerçek veriyle arayüz düzeltmeleri | Entegre ekranlar |
| H7 | Arayüz cilası, ekran kayıtları, video kurgusu | Video |
| H8 | Tampon | – |

---

## Ortak kurallar

- **Haftalık toplantı:** Pazartesi 20 dk, yöneten Elif. Herkes 3 soruyu cevaplar: geçen hafta ne bitti, bu hafta ne yapılacak, ne engelliyor?
- **Görev takibi:** Her iş bir issue. Sorumlu atanır, `İP-x` ve alan etiketi konur.
- **Kritik tarihler:** 24 Ocak API sözleşmesi donar · 7 Şubat motor ve uygulama mock ile hazır · 14 Şubat uçtan uca akış · 21 Şubat iç hedef.
- **Rapor:** Herkes kendi bölümünü H7'nin ortasına kadar yazar, Rua birleştirir.
- **Görev devri:** Biri bir hafta çalışamayacaksa pazartesi söyler, yedeği devralır.
