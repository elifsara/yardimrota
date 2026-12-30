# Testler ve bulgular

**Rua Melhem · 28 Aralık 2026**

## Deney düzeni

Her senaryoda 3 depo, 5 araç ve 20 noktaya dağılmış 2.000 kişi bulunur. S1'de her malzemenin stoku talebin %115'idir. S2'de yalnızca stoklar değişir ve bu oran %70'e iner. S3'te S1'in dört yol bağlantısı kapatılır.

Basit planda ilk hazır olan araç, yük verebildiği en yakın noktayı seçer. Optimize plan kritik talebe öncelik verir. Her iki yöntem aynı senaryo dosyalarını kullandı. Yerel FastAPI test istemcisi geçici bir veritabanında her senaryo ve yöntem için 10 kez plan üretti. Aşağıdaki değerler toplam 60 API yanıtından hesaplandı. Tekrarlar aynı girdileri kullanır ve bağımsız afet örneklerini temsil etmez.

## Güncel sonuçlar: sokak ağı (K9)

28 Aralık'ta S1–S3 gerçek sokak ağına geçti ve T1/T2 aynı betikle yeniden ölçüldü ([test planı](../06-test-plani.md), [ham veri](../../data/t1-t2-sokak.csv)). İki test de geçti:

| Test | S1 | S2 | S3 | Ölçüt |
|---|---:|---:|---:|---|
| T1 · Optimize, toplam talep | %100 | %70 | %100 | Ortalama ≥ %90 → %90 |
| T1 · S2 kritik talep (basit → optimize) | | %46,4 → %100 | | %100 |
| T2 · Kritik teslim (basit → optimize) | 44,1 → 16,5 dk (%62,6) | | 41,6 → 16,2 dk (%61,1) | ≥ %20 kısa |

Resmî ölçümde her senaryo için 10 tekrarda talep oranları ve teslim süreleri aynı kaldı. Sokak mesafelerinin hesabı dahil optimize planın ortalama çözüm süresi senaryoya göre 6,2–6,5 sn arasında değişti. Tüm noktalar için ortalama teslim süresi S1'de 30,7 dakikadan 32,4 dakikaya, S3'te 31,1 dakikadan 33,4 dakikaya çıktı.

![Sokak ağında karşılanan talep ve kritik teslim süreleri](../../data/t1-t2.png)

### K9 doğrulaması · 28 Aralık 2026

`618dc67` sürümünde [ölçüm betiğini](../../data/t1_t2.py) yeniden çalıştırdık. [60 yeni planı](../../data/t1-t2-sokak-tekrar.csv) senaryo, yöntem ve tekrar numarasına göre resmî veriyle eşleştirdik. Toplam ve kritik talep oranları her satırda aynı kaldı. S1 ve S3 kritik teslim süreleri de eşleşti. Böylece T1 ve T2 sonuçlarını doğruladık.

| Ek gösterge | Resmî ölçüm | Tekrar |
|---|---:|---:|
| S2 optimize · toplam mesafe | 117,7 km | 84,9 km |
| S2 optimize · ortalama teslim | 52,7 dk | 34,1 dk |
| S2 optimize · kritik teslim | 17,9 dk | 20,0 dk |
| S2 optimize · en uzun teslim | 122,7 dk | 80,9 dk |
| S3 basit · ortalama teslim | 31,1 dk | 31,0 dk |

S2 süreleri T2 kapsamı dışındadır. Beş saniyelik arama sınırı optimize planın farklı rotalar üretmesine izin verir. S3 basit plandaki 0,1 dakikalık farkın nedeni belirlenmedi. Tekrarda en uzun plan üretimi 9,37 saniye sürdü. Bu süre telefonla ölçülecek T3 gecikmesinden ayrıdır.

## Sonuçları nasıl okumalı

İki hedef de geçti, ama ikisinin de sınırı var. Bunları açıkça yazıyoruz. Sayılar sokak ağıyla yapılan güncel ölçümden (K9).

- **T1 sınırda geçti ve yöntemleri ayırmıyor.** Ortalama tam %90 çıktı. Bu değeri yöntem değil stok belirliyor. S1 ve S3'te stok talebin %115'i olduğu için iki yöntem de talebin tamamını karşıladı. S2'de stok talebin %70'i olduğu için hiçbir plan %70'i aşamaz. Ortalama bu yüzden (100 + 70 + 100) / 3 = %90 oluyor; basit plan da aynı sonucu alıyor. Stok biraz daha az olsaydı hedef tutmazdı. Yöntemler arasındaki asıl fark kritik talepte: S2'de basit plan kritik talebin %46,4'ünü, optimize plan tamamını karşıladı.
- **T2'deki rakip zayıf.** Basit plan önceliğe hiç bakmıyor, ilk boşalan araç en yakın noktaya gidiyor. Kritik noktaları önce gözeten her yöntem kritik teslimde ona karşı kazanır; %61–63'lük kazancın bir kısmı bundan geliyor. Daha adil bir karşılaştırma için önceliği gözeten basit bir kural da denenmeli. Örneğin araç önce en yakın kritik noktaya, sonra en yakın diğer noktaya gidebilir. Bu karşılaştırmayı yapmadık.
- **Tüm noktaların ortalaması uzadı.** S1'de 1,7, S3'te 2,3 dakika uzadı. Kritik noktalara erken gitmenin bedeli diğer noktaların biraz beklemesi oldu.

## İlk ölçüm · 27 Aralık 2026

İlk ölçümde mesafe kuş uçuşu uzaklığın 1,3 katıydı. K9 ile yol ağı ve beş konum birlikte değiştiği için aşağıdaki sonuçlar tarihsel karşılaştırma amacıyla saklanıyor.

### T1 · Talebin karşılanması

Karşılanma oranı, teslim edilen talebin kilogram cinsinden toplam talebe oranıdır. Kritik sütunlarında yalnızca kritik noktaların talebi hesaba katılır.

| Senaryo | Basit, toplam | Optimize, toplam | Basit, kritik | Optimize, kritik |
|---|---:|---:|---:|---:|
| S1 Temel | %100 | %100 | %100 | %100 |
| S2 Stok kıtlığı | %70 | %70 | %35,7 | %100 |
| S3 Yol kapanması | %100 | %100 | %100 | %100 |

**T1 geçti.** Optimize planın üç senaryodaki toplam karşılama oranlarının aritmetik ortalaması %90 ile hedefe tam olarak ulaştı. S2'de kritik talebin tamamı karşılandı. Basit plana göre fark 64,3 yüzde puandır.

### T2 · Kritik noktalara teslim süresi

Bir noktaya birden fazla araç uğradığında son teslimatın varış zamanı kullanıldı. Her tekrarda iki yöntem de S1 ve S3'te aynı beş kritik noktaya ulaştı. Süre kazancı, iki yöntemin ortalama süreleri arasındaki farkın basit plan süresine bölünmesiyle hesaplandı.

| Senaryo | Kritik, basit | Kritik, optimize | Kritik süre kazancı | Tümü, basit | Tümü, optimize |
|---|---:|---:|---:|---:|---:|
| S1 | 39,5 dk | 11,7 dk | %70,4 | 27,4 dk | 29,3 dk |
| S3 | 38,2 dk | 16,8 dk | %56,0 | 28,4 dk | 30,0 dk |

**T2 geçti.** Kritik noktalarda her iki senaryo da %20 hedefini aştı. İlk hedef tüm noktaların ortalama süresini %20 kısaltmaktı. Ekip ilk ölçümleri gördükten sonra [K6 kararıyla](../toplanti-notlari.md) kritik noktaları esas aldı. S1 ve S3'te tüm noktaların ortalaması uzadığı için ilk hedef karşılanmadı. S2'de iki yöntem farklı sayıda kritik noktaya ulaştığından süre karşılaştırması yapılmadı.

![İlk ölçümde karşılanan talep ve kritik teslim süreleri](../../data/t1-t2-ilk.png)

## T3 ve T4 · Telefon ölçümleri

[Sunucu provasında](../06-test-plani.md) A1 rotası 10 ayrı sokak kapanmasında güncellendi. Yerel API üzerinden güncel rotayı alma süresi ortalama 2,31 saniye, en fazla 2,90 saniyeydi. Ayrı yapılan iki 20 kayıtlık denemede sunucu uygulaması yeni bir süreçte açıldıktan sonra yeniden gönderilen 40 isteğin tamamını tanıdı. Çift kayıt oluşmadı.

T3 için S1'de iki telefonla 10 geçerli ölçüm bekleniyor. T4'te Elif Sara Han'ın Samsung Galaxy A24 (Android 16) ile yaptığı [ihtiyaç kaydı testi](../06-test-plani.md) geçti. [Ekran görüntüsünde](../ekran-goruntuleri/t4-telefon-bekliyor.jpg) 20 kayıt bekliyor. Yol kapanması ve teslimat kayıtları bu telefon denemesine dahil değildi.

| Test | Uygulama ve kanıt | Kabul ölçütü | Sonuç |
|---|---|---|---|
| T3 | S1'de aktif rotadaki açık bir yolu saha telefonundan kapat. [Ölçüm aracıyla](../../mobile/araclar/t3_olc.py) bildirim ve şoför ekranındaki yeni rota zamanlarını kaydet. | Fark ≤ 10 sn | Bekliyor |
| T4 | Uçak modunda 20 farklı kayıt oluştur. Bağlantı dönünce cihaz kayıt kimliklerini sunucudakilerle eşleştir. Eksik ve yinelenen kayıtları ayrı say. | 20 benzersiz kayıt, 0 eksik, 0 tekrar | **Geçti** (28.12, telefon): 20/20 kayıt 4 sn'de ulaştı, 0 eksik, 0 tekrar; sunucu yeniden açılınca tekrar gönderilen 20 kaydın hepsi `zaten_islendi` |

Her denemede tarih, cihaz modeli, Android sürümü, uygulama ve sunucu sürümleri, ağ koşulları ve ölçüm dosyası kaydedilecek.

## İlk ölçümün tekrarlanabilirliği

Optimize plan için arama süresi 5 saniyeyle sınırlıdır. [İkinci bilgisayardaki ölçümde](https://github.com/elifsara/yardimrota/pull/48#pullrequestreview-6523255080) S1 ve S3 sonuçları aynı çıktı. S2’de optimize planın ortalama teslim süresi 46,2 yerine 44,5 dakika, toplam mesafesi 96,7 yerine 84,3 km oldu. S2’nin talep karşılama oranları değişmedi. S2 süreleri T2 hesabına girmediği için iki testin sonucu da aynı kaldı.

## İlk ölçümün kaynakları

Deneyde [backend b12a851](https://github.com/elifsara/yardimrota/tree/b12a85167949815111f308c7c42a37f1b622c22a/backend) kullanıldı. [Ölçüm betiği](https://github.com/elifsara/yardimrota/blob/64e84947fd34541b147c570d40c6093d7583d4ea/data/t1_t2.py), [ham veriler](https://github.com/elifsara/yardimrota/blob/64e84947fd34541b147c570d40c6093d7583d4ea/data/t1-t2.csv) ve [ayrıntılı sonuç tablosu](https://github.com/elifsara/yardimrota/blob/64e84947fd34541b147c570d40c6093d7583d4ea/docs/06-test-plani.md) aynı ölçüm sürümüne aittir.
