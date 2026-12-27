# 04 · Risk kaydı

Olasılık (O) ve etki (E) 1–5 arası puanlanır. Puan = O × E.
1–4 düşük · 5–9 orta · 10–15 yüksek · 16–25 kritik. Kayıt her pazartesi toplantısında güncellenir (Elif).

| # | Tür | Risk (neden → olay → etki) | O | E | Puan | Önlem ve alternatif plan | Sorumlu | İP |
|---|---|---|---|---|---|---|---|---|
| R1 | Teknik | Mobil ve sunucu farklı alan adları bekler → entegrasyon kırılır → H6 kayar | 2 | 4 | 8 | API sözleşmesini dondurmak, mock sunucuyla geliştirmek, değişiklikler sadece PR ile. **27.12:** Kübra ve Rümeysa sözleşmeyi kodla karşılaştırdı, uyumlu (#6); mobil gerçek sunucuyla çalıştı (#37, #43) | Kübra + Elif | İP-3, İP-4 |
| R2 | Teknik | Senaryo büyüyünce OR-Tools yavaşlar → çözüm > 30 sn → test sınırı aşılır | 1 | 5 | 5 | Çözücüye süre sınırı, önce açgözlü + 2-opt yedeği, mesafe matrisini önbelleğe almak. **27.12:** çözücü 5 sn sınırla çalışıyor, S1–S3 çözümü 5,0 sn (#48) | Rümeysa | İP-3 |
| R3 | Teknik | Çevrimdışı senkronizasyonda aynı kayıt iki kez gider ya da kaybolur → yanlış teslim sayısı | 2 | 4 | 8 | Room'da yerel kayıt, `cihaz_kayit_id` ile tekil işlem, WorkManager tekrar deneme. **27.12:** emülatörde uçak modunda 20 kayıt: 20/20, 0 eksik, 0 tekrar (#50); telefonda T4 bekliyor | Elif | İP-4 |
| R4 | İnsan | Bir üyenin sınav dönemi veya geç katılımı → haftalık kapasite yarıya düşer | 4 | 3 | **12** | Her alanın yedeği belli (bkz. 02), işler küçük issue'lara bölünmüş. **27.12:** Meryem geç katılıyor; ekranların ilk sürümünü Elif yaptı (#43), kalanlar #12'de yazılı | Elif | Hepsi |
| R5 | Kalite | Temsili veri gerçekçi değil → sonuçlar inandırıcı olmaz | 2 | 3 | 6 | Varsayımları belgelemek, talebi nüfusa oranlamak, 3 farklı senaryo. **27.12:** varsayımlar ve basit plan kuralları yazıldı (#47) | Rua | İP-1 |
| R6 | Zaman | Rapor/video son güne kalır → teslim kaçar | 2 | 5 | **10** | 7 gün tampon, H7'de taslak, dosyayı erken yükleyip açıldığını kontrol. **27.12:** rapor taslağı ve test bölümü başladı (#49); video henüz başlamadı | Rua + Elif | İP-6 |
| R7 | Teknik | Test telefonlarından biri iPhone ya da Android 8.0'dan eski → T3/T4 iki gerçek telefonla yapılamaz | 2 | 3 | 6 | K7: Elif'in ve Meryem'in telefonu; olmazsa ekipten başka bir Android telefon, o da yoksa saha tarafı emülatör ve raporda belirtilir. Toplantıdan önce sürümler kontrol edilir | Elif | İP-5 |
| R8 | Kalite | Optimize çözücü süre sınırlı arar → farklı makinede S2 sonuçları değişir → rapordaki sayılar yeniden üretilemez | 3 | 2 | 6 | Ölçüm commit'i, CSV ve makine bilgisi kaydedilir; S1 ve S3 farklı makinede birebir aynı çıktı, S2 T2'ye girmez. Raporda bir cümleyle belirtilir (#48) | Rua + Rümeysa | İP-5 |

**En yüksek iki risk (27 Aralık 2026):** R4 (12) ve R6 (10). R1 ve R2'nin puanı sözleşme kontrolü ve çözücü süre sınırıyla düştü. Önceki en yüksek ikili R1 (16) ve R2 (15) idi.

## Senaryo testi

| Senaryo | Etkilenen | Plan |
|---|---|---|
| OR-Tools S3'te sınırı aşıyor | İP-3, T3 | Açgözlü + 2-opt yedeğiyle teste girilir, OR-Tools sonucu "iyileştirme" olarak rapora eklenir |
| Bir üye 1 hafta yok | İlgili İP | Yedek kişi devralır, kapsam dışı "olsa iyi olur" işler ertelenir |
| Test günü bir telefon gelmiyor | T3, T4 | Saha tarafı emülatörle yapılır, rapora "bir telefon + emülatör" yazılır (K7) |
