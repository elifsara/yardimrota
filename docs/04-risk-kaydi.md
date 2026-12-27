# 04 · Risk kaydı

Olasılık (O) ve etki (E) 1–5 arası puanlanır. Puan = O × E.
1–4 düşük · 5–9 orta · 10–15 yüksek · 16–25 kritik. Kayıt her pazartesi toplantısında güncellenir (Elif).

| # | Tür | Risk (neden → olay → etki) | O | E | Puan | Önlem ve alternatif plan | Sorumlu | İP |
|---|---|---|---|---|---|---|---|---|
| R1 | Teknik | Mobil ve sunucu farklı alan adları bekler → entegrasyon kırılır → H6 kayar | 4 | 4 | **16** | API sözleşmesini 24 Ocak'ta dondurmak, mock sunucuyla geliştirmek, değişiklikler sadece PR ile | Kübra + Elif | İP-3, İP-4 |
| R2 | Teknik | Senaryo büyüyünce OR-Tools yavaşlar → çözüm > 30 sn → test sınırı aşılır | 3 | 5 | **15** | Çözücüye süre sınırı, önce açgözlü + 2-opt yedeği, mesafe matrisini önbelleğe almak | Rümeysa | İP-3 |
| R3 | Teknik | Çevrimdışı senkronizasyonda aynı kayıt iki kez gider ya da kaybolur → yanlış teslim sayısı | 3 | 4 | 12 | Room'da yerel kayıt, `cihaz_kayit_id` ile tekil işlem, WorkManager tekrar deneme | Elif | İP-4 |
| R4 | İnsan | Bir üyenin sınav dönemi → haftalık kapasite yarıya düşer | 4 | 3 | 12 | Her alanın yedeği belli (bkz. 02), işler küçük issue'lara bölünmüş | Elif | Hepsi |
| R5 | Kalite | Temsili veri gerçekçi değil → sonuçlar inandırıcı olmaz | 3 | 3 | 9 | Varsayımları belgelemek, talebi nüfusa oranlamak, 3 farklı senaryo | Rua | İP-1 |
| R6 | Zaman | Rapor/video son güne kalır → teslim kaçar | 2 | 5 | 10 | 7 gün tampon, H7'de taslak, dosyayı erken yükleyip açıldığını kontrol | Rua + Elif | İP-6 |

**En yüksek iki risk:** R1 (16) ve R2 (15). Gantt'ta İP-3 ve İP-4'e denk geliyor; H3 sonundaki dondurma toplantısı bu ikisinin ana önlemi.

## Senaryo testi

| Senaryo | Etkilenen | Plan |
|---|---|---|
| OR-Tools S3'te sınırı aşıyor | İP-3, T3 | Açgözlü + 2-opt yedeğiyle teste girilir, OR-Tools sonucu "iyileştirme" olarak rapora eklenir |
| Bir üye 1 hafta yok | İlgili İP | Yedek kişi devralır, kapsam dışı "olsa iyi olur" işler ertelenir |
