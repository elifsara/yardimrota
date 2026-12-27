# 05 · Teknik tasarım

## Üç alternatif

| Alternatif | Çalışma prensibi | Temel avantaj | Kritik sınırlılık | Karar |
|---|---|---|---|---|
| **A. Web paneli + basit kural** | Koordinatör tabloya talepleri girer, "en yakın nokta önce" kuralı plan üretir | Ucuz, hızlı yapılır | Öncelik yok, sahadan güncel veri gelmez | Elendi (baseline olarak kullanılıyor) |
| **B. Mobil uygulama + sunucuda optimizasyon** | Sahadan gelen ihtiyaç ve yol bilgisiyle sunucu dağıtım ve rotayı optimize eder | İki ölçüt doğrudan ölçülebilir, plan sahaya göre güncellenir | Daha çok geliştirme işi | ✅ **Seçildi** |
| **C. Tamamen çevrimdışı ağ (mesh) / SMS** | Telefonlar birbirine veya SMS ile veri aktarır, plan cihazda hesaplanır | Bağlantı yokken dayanıklı | Donanıma bağımlı, 8 haftada zor | Elendi (B'de çevrimdışı kayıt ile kısmen karşılanıyor) |

**Zorunlu kısıtlar:** Ücretsiz araçlar, 5 kişi, 8 hafta, gerçek saha verisi yok. B bu kısıtların hepsini karşılıyor.

## Blok şema

```mermaid
flowchart LR
  subgraph Mobil[Android uygulaması - Elif + Meryem]
    S[Saha ekranı<br>ihtiyaç, yol kapanması]
    D[Şoför ekranı<br>rota, teslim onayı]
    R[(Room<br>yerel kayıt)]
    W[WorkManager<br>senkronizasyon]
    S --> R
    D --> R
    R --> W
  end
  subgraph Sunucu[Sunucu - Kübra API, Rümeysa algoritma]
    API[FastAPI]
    DB[(SQLite)]
    M1[Aşama 1<br>dağıtım]
    M2[Aşama 2<br>rota CVRP]
    MET[Metrikler]
    API --> DB
    API --> M1 --> M2 --> MET
  end
  SEN[Senaryo JSON<br>Rua] --> API
  W -- HTTPS/JSON --> API
  API -- plan, rota --> D
```

| Blok | Girdi | İşlem | Çıktı |
|---|---|---|---|
| Senaryo | Depolar, noktalar, araçlar, kapalı yollar | Şema doğrulaması | Doğrulanmış senaryo |
| Aşama 1: dağıtım | Stok, talep, öncelik | Öncelik ağırlıklı atama | Depo → nokta → malzeme miktarı |
| Aşama 2: rota | Atamalar, araç kapasitesi (kg), mesafe matrisi | OR-Tools CVRP, süre sınırı | Araç başına durak sırası, varış süreleri |
| Metrikler | Plan | Hesaplama | Karşılanan talep %, ortalama/en uzun teslim süresi, toplam km |
| Mobil saha | Kullanıcı girişi | Yerel kayıt + senkronizasyon | `POST /ihtiyaclar`, `POST /yol-kapanmalari` |
| Mobil şoför | Rota | Harita gösterimi | `POST /teslimatlar` |

## Model ayrıntıları

**Mesafe ve süre:** Senaryoda `yol_agi: "sokak"` ise (S1–S3, karar K9) mesafe gerçek sokak ağında en kısa yoldur (Dijkstra, OpenStreetMap verisi `planlama/veri/sokak_agi.json.gz`, tek yönlere uyulur). Kapalı sokak konumla verilir, en yakın sokak iki kavşak arasında iki yönde kapanır. `kus_ucusu` senaryoda (testler, ilk ölçüm) Haversine × 1,3 yol katsayısı kullanılır, kapalı yol çifti matriste çok büyük bir değer alır. Süre = mesafe / araç hızı + durak başına 10 dk boşaltma.

**Öncelik ağırlıkları (varsayım):** kritik = 3, yüksek = 2, normal = 1. Stok yetmezse önce bütün kritik noktalar talebin %100'üne kadar, sonra yüksek ve normal noktalar orantılı doldurulur.

**Basit plan (baseline):** Her araç kendi deposundan en yakın karşılanmamış noktaya gider, kapasitesi bitene kadar sırayla doldurur. Öncelik dikkate alınmaz.

## Özgünlük hipotezi

Sahadan çevrimdışı toplanan ihtiyaç ve yol bilgisinin, öncelik ağırlıklı dağıtım ve kapasite kısıtlı rotalamayla tek bir mobil akışta birleştirilmesi ve yol kapandığında yeniden planlanması. *Bu bir hipotez; benzer çalışmalar (ör. açık kaynak afet lojistiği araçları) taranıp rapora yazılacak.*

## Fizibilite

| Kaynak | Durum | Maliyet |
|---|---|---|
| Android telefon (en az 1) + bilgisayarlar | Ekipte var (varsayım) | 0 TL |
| OR-Tools, FastAPI, osmdroid, OpenStreetMap | Açık kaynak | 0 TL |
| Sunucu | Testlerde yerel bilgisayar; gösterim için aynı Wi-Fi ağı | 0 TL |

**Kritik teknik belirsizlik:** OR-Tools'un 20 nokta + kapalı yol senaryosunu süre sınırında çözmesi. **Alternatif plan:** açgözlü + 2-opt.
