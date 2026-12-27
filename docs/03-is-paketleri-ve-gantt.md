# 03 · İş paketleri ve Gantt

## İş kırılım yapısı

| Kod | İş paketi | Teslimat ve kabul ölçütü | Sorumlu | Önce bitmesi gereken |
|---|---|---|---|---|
| İP-1 | Gereksinimler ve senaryo | Gereksinim listesi + 3 senaryo JSON dosyası, şemaya uygun | Rua | – |
| İP-2 | Tasarım | Blok şema, ekran taslakları, donmuş API sözleşmesi | Kübra + Elif (API), Meryem (ekranlar) | İP-1 |
| İP-3 | Planlama motoru | S1'i ≤ 30 sn'de çözen, basit ve optimize plan dönen API | Rümeysa (algoritma), Kübra (API) | İP-2 |
| İP-4 | Mobil uygulama | İhtiyaç girme → rota görme → teslim onayı akışı (mock ile) | Elif (veri, senkron), Meryem (ekranlar) | İP-2 (İP-3 ile paralel) |
| İP-5 | Entegrasyon ve test | Baştan sona akış + 3 senaryonun dolu test tablosu | Rua (+ hepsi) | İP-3, İP-4 |
| İP-6 | Rapor, video ve teslim | Rapor, 2–3 dk video, teslim makbuzu | Rua (rapor), Meryem (video), Elif (teslim) | İP-5 |

## Bağımlılık

```mermaid
flowchart LR
  IP1[İP-1 Gereksinim ve senaryo] --> IP2[İP-2 Tasarım]
  IP2 --> IP3[İP-3 Planlama motoru]
  IP2 --> IP4[İP-4 Mobil uygulama]
  IP3 --> IP5[İP-5 Entegrasyon ve test]
  IP4 --> IP5
  IP5 --> IP6[İP-6 Rapor ve video]
```

İP-3 ve İP-4, API sözleşmesi donduktan sonra **aynı anda** yürür. Mobil taraf bu sürede sahte (mock) API kullanır.

## Gantt (H1 = 4 Ocak 2027 haftası)

| Faaliyet | H1<br>4 Oca | H2<br>11 Oca | H3<br>18 Oca | H4<br>25 Oca | H5<br>1 Şub | H6<br>8 Şub | H7<br>15 Şub | H8<br>22 Şub |
|---|---|---|---|---|---|---|---|---|
| İP-1 Gereksinim ve senaryo (Rua) | ██ | ██ | | | | | | |
| İP-2 Tasarım (Kübra + Elif + Meryem) | | ██ | ██ ◆24 Oca | | | | | |
| İP-3 Planlama motoru (Rümeysa + Kübra) | | | ██ | ██ | ██ | | | |
| İP-4 Mobil uygulama (Elif + Meryem) | | | ██ | ██ | ██ | | | |
| İP-5 Entegrasyon ve test (Rua + hepsi) | | | | | ██ | ██ | ██ | |
| İP-6 Rapor ve video (Rua + Meryem) | | | | | | | ██ ◆21 Şub | |
| Tampon (7 gün) | | | | | | | | ██ |

◆ 24 Ocak: API sözleşmesi donar · ◆ 21 Şubat: iç hedef

```mermaid
gantt
  dateFormat YYYY-MM-DD
  title YardımRota 8 haftalık plan
  section Elif (lider)
  Proje yönetimi             :2027-01-04, 56d
  API sözleşmesi (mobil)     :2027-01-11, 14d
  Mobil veri ve senkron      :2027-01-18, 28d
  section Rua
  İP-1 Gereksinim ve senaryo :2027-01-04, 14d
  İP-5 Test                  :2027-02-01, 21d
  İP-6 Rapor                 :2027-02-15, 7d
  section Rümeysa
  Algoritma ön çalışma       :2027-01-04, 14d
  İP-3 Planlama algoritması  :2027-01-18, 28d
  section Kübra
  Veritabanı ve API sözleşmesi :2027-01-11, 14d
  İP-3 API uçları            :2027-01-25, 21d
  section Meryem
  Ekran taslakları           :2027-01-11, 7d
  İP-4 Ekranlar ve harita    :2027-01-18, 28d
  Video                      :2027-02-15, 7d
  section Kilometre taşları
  API sözleşmesi donar       :milestone, 2027-01-24, 0d
  İç hedef                   :milestone, 2027-02-21, 0d
  Tampon                     :2027-02-22, 7d
```

## Durum (27 Aralık 2026, H1'den önce)

Ekip planın önünde. Gantt'taki tarihler değişmedi; öne çekmek 4 Ocak toplantısında konuşulacak.

| İP | Durum | Kanıt | Kalan |
|---|---|---|---|
| İP-1 | İncelemede | 3 senaryo (#44), gereksinimler G1–G7 (#47) | #47 birleşince biter |
| İP-2 | Büyük ölçüde bitti | API sözleşmesi kodla uyumlu (#6) | Sözleşmenin dondurulması (24 Ocak yerine 4 Ocak önerisi), ekran taslakları (#5, Meryem) |
| İP-3 | Çalışıyor | Basit ve optimize plan, S1–S3'te 5 sn (#48), sunucu API (#11) | Büyük senaryo ölçümleri (#38) |
| İP-4 | İlk sürüm çalışıyor | Mobil veri katmanı (#35), ekranlar (#43), gerçek sunucuyla akış | Görsel tasarım ve gerçek veriyle düzeltmeler (#12, Meryem) |
| İP-5 | Başladı | T1 ve T2 geçti (#48); T3 ve T4 araçları emülatörde denendi (#37, #50) | T3 ve T4 iki telefonla (K7) |
| İP-6 | Başladı | Rapor taslağı ve test bölümü (#49) | Arayüz bölümü, video, teslim |

## Resmî tarihler

Hedef yarışma seçildiğinde buraya resmî tarihler yazılacak ve iç tarihler geriye doğru kaydırılacak.

| Resmî son tarih | İç kontrol tarihi | Hazırlığa başlama | Tampon |
|---|---|---|---|
| *(şartnameden)* | | | |
