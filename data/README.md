# Senaryo veri biçimi

Sorumlu: **Rua**. Dosyalar `data/senaryolar/` altında durur. Küçük biçim örneği: [`senaryolar/ornek-mini.json`](senaryolar/ornek-mini.json).

S1–S3'te 3 depo, 20 ihtiyaç noktası, 2.000 kişi ve 5 araç bulunur. Konumlar, talepler, öncelikler ve araçlar sabittir.

| Senaryo | Her malzeme için toplam stok / toplam talep | Kapalı yollar |
|---|---|---|
| [S1 Temel](senaryolar/s1-temel.json) | %115 | Yok |
| [S2 Stok kıtlığı](senaryolar/s2-stok-kitligi.json) | %70 | Yok |
| [S3 Yol kapanması](senaryolar/s3-yol-kapanmasi.json) | %115 | 4 sokak: N05–N06, N02–N07, N11–N14 ve N18–N20 arasındaki en kısa yolun üzerinde |
| [S4 Barınma kıtlığı](senaryolar/s4-barinma.json) | S1 gibi; çadır %50 | Yok |


S4, S1'in aynısıdır; yalnızca çadır (`cadir`) eklenmiştir (#111). Çadır stoku talebin yarısıdır. Çadır ağır olduğu için (400 × 30 kg = 12.000 kg) araç kapasitesi de yetmez: aynı 5 araçla talebin yaklaşık %62'si karşılanır, kritik noktaların hepsi karşılanır. S4, raporlanmış T1–T2 sonuçlarına girmez.

Dört senaryo da `yol_agi: "sokak"` kullanır (karar K9): mesafeler gerçek sokak ağından hesaplanır, kapalı yollar konumla verilir. S3'ün kapalı sokakları, eskiden kapalı olan nokta çiftleri arasındaki sokak yolunun en uzun parçasının ortasıdır. Sokak ağına geçerken D1 (88 m; tek çıkışı tek yönlü bir sokaktı), D2 (177 m), D3 (274 m), N13 (266 m) ve N18 (660 m; yola 439 m uzaktı) kaydırıldı. Her depo ve noktanın çevresindeki sokaklar tek tek kapatıldığında bütün yerlere ulaşılabildiği denendi.

Koordinatlar **temsilidir**. Bir ilçe merkezi çevresinde rastgele seçilir ve gerçek bir toplanma alanını göstermez.

## Alanlar

| Alan | Tür | Açıklama |
|---|---|---|
| `id` | metin | `s1`, `s2`… |
| `ad` | metin | Senaryo adı |
| `malzemeler` | nesne | Malzeme kodu → birim ağırlık (kg) |
| `depolar[]` | liste | `id`, `ad`, `konum` [enlem, boylam], `stok` {malzeme: miktar} |
| `ihtiyac_noktalari[]` | liste | `id`, `ad`, `konum`, `kisi`, `oncelik` (`kritik` / `yuksek` / `normal`), `talep` {malzeme: miktar}; isteğe bağlı `aciliyet` (sahadan gelen son cevaplar, bkz. `docs/07` "Aciliyet") ve `son_bildirim` (sunucu doldurur; dosyada yazılmaz) |
| `araclar[]` | liste | `id`, `depo` (depo id), `kapasite_kg`, `hiz_kmsa` |
| `yol_agi` | metin | `"sokak"`: mesafeler gerçek sokak ağından (`backend/app/planlama/veri/sokak_agi.json.gz`, © OpenStreetMap katkıcıları, ODbL). `"kus_ucusu"` (varsayılan): kuş uçuşu × `yol_katsayisi`. S1–S3 `"sokak"` kullanır (karar K9) |
| `kapali_sokaklar[]` | liste | Yalnızca `sokak`: kapanan yerlerin `[enlem, boylam]` konumları; en yakın sokak iki kavşak arasında kapanır |
| `yogun_sokaklar[]` | liste | İsteğe bağlı, yalnızca `sokak`: yoğun bildirilen yerler (#121). Sokak kapanmaz, 3 kat uzun sayılır (örnek değer) |
| `kapali_yollar[]` | liste | Yalnızca `kus_ucusu`: `[nokta_a, nokta_b]` çiftleri (depo id de olabilir) |
| `varsayimlar` | nesne | `yol_katsayisi` ve `bosaltma_dk` |
| `onemli_yerler[]` | liste | İsteğe bağlı, herkese açık ekran için (#97): `id`, `ad`, `tur` (`hastane` / `karakol`), `konum`, `durum` (`acik` / `bilinmiyor`, varsayılan `bilinmiyor`). **Temsili noktalardır**, gerçek kurum konumu değil. Planlamada kullanılmaz |
| `sehir_cikislari[]` | liste | İsteğe bağlı: `id`, `ad`, `konum`. Komşu şehre çıkan yolların ağın sınırındaki noktaları (temsili) |
| `guvensiz_noktalar[]` | liste | İsteğe bağlı: güvensiz bildirilen ihtiyaç noktalarının kimlikleri (#109). Araç gönderilmez, talep karşılanmayan sayılır. Sunucu `POST /nokta-guvenligi` ile günceller |

## Senaryo varsayımları

| Varsayım | Değer |
|---|---|
| Su | Kişi başı günlük 3 L |
| Gıda | 5 kişiye 1 koli (5 kg) |
| Battaniye | Kişi başı 1 adet (2 kg) |
| İlaç kiti | 20 kişiye 1 kit (1 kg) |
| Çadır (yalnızca S4) | 5 kişiye 1 çadır (30 kg) |
| Yol katsayısı | Kuş uçuşu × 1,3 (yalnızca `kus_ucusu`; S1–S3 sokak ağını kullanır) |
| Durak boşaltma süresi | 10 dk |

Her noktada kişi sayısı 20'nin katıdır. Günlük toplam talep 6.000 L su, 400 koli gıda, 2.000 battaniye ve 100 ilaç kitidir. Suyun litre başına ağırlığını 1 kg kabul edince toplam yük 12.100 kg olur.

Her araç 3.000 kg kapasiteyle tek sefer yapar ve 30 km/sa hızla gider. Teslim süresine önceki duraklardaki boşaltmalar dahildir. Son duraktan depoya dönüş hesaba katılmaz. Kapalı sokak iki kavşak arasında, iki yönde kullanılamaz; araç başka sokaklardan dolaşır. Tek yönlü sokaklara uyulur.

## Basit plan

[Karşılaştırma algoritması](../backend/app/planlama/dagitim.py) “en yakın nokta önce, ilk gelen ilk alır” kuralını uygular. Noktanın öncelik düzeyi seçimi etkilemez.

1. Tüm araçlar kendi depolarında aynı anda hazırdır. Her adımda en erken hazır olan araç seçilir.
2. Araç, bulunduğu yerden ulaşabildiği ve henüz uğramadığı noktalar arasından talebinin en az bir kısmını karşılayabildiği en yakın noktayı seçer. Hazır olma süresi veya mesafe eşitse JSON'daki sıra belirleyicidir.
3. Malzemeler talep kaydındaki sırayla ayrılır. Miktarı kalan talep, aracın bağlı olduğu deponun stoku ve kalan taşıma kapasitesi sınırlar. Ayrılan miktar hemen stoktan ve talepten düşülür. Kalan talebi başka bir araç karşılayabilir.
4. Aracın yeni hazır olma zamanı, varışa 10 dakika eklenerek hesaplanır. Teslimat yapabileceği nokta kalmayan araç planlamadan çıkar. Tüm araçlar çıktığında plan tamamlanır.
