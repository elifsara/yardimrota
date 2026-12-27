# 07 · API sözleşmesi

**Durum: TASLAK.** 24 Ocak 2027'de Kübra (sunucu) ve Elif (mobil) tarafından, Rümeysa'nın plan çıktısı onayıyla dondurulur. Sonraki değişiklikler PR ile ve iki tarafın onayıyla yapılır.

- Biçim: JSON, UTF-8. Zamanlar ISO 8601 (`2027-02-01T10:15:00+03:00`).
- Miktarlar: `su_l` (litre), `gida_koli`, `battaniye`, `ilac_kiti` (adet).
- Mobilden gelen her kayıtta `cihaz_kayit_id` (UUID) bulunur. Sunucu aynı kimliği ikinci kez alırsa kaydı tekrar işlemez, ilk yanıtı döner (çevrimdışı senkronizasyon için).

| Yöntem | Yol | Kim çağırır | Açıklama |
|---|---|---|---|
| GET | `/saglik` | Hepsi | Sunucu ayakta mı |
| POST | `/senaryolar` | Rua (test) | Senaryo JSON yükler → `{ "senaryo_id": "s1" }` |
| GET | `/senaryolar/{senaryo_id}` | Mobil | Depolar, noktalar, araçlar (seçim listeleri için) |
| POST | `/ihtiyaclar` | Mobil (saha) | Bir noktanın güncel ihtiyacı |
| POST | `/yol-kapanmalari` | Mobil (saha) | Kapalı yol bildirimi, ilgili rotalar yeniden planlanır |
| POST | `/planlar` | Koordinatör / test | Plan üretir: `{ "senaryo_id": "s1", "yontem": "basit" \| "optimize" }` |
| GET | `/planlar/{plan_id}` | Hepsi | Plan + metrikler |
| GET | `/planlar/{plan_id}/araclar/{arac_id}/rota` | Mobil (şoför) | Aracın durak listesi |
| POST | `/teslimatlar` | Mobil (şoför) | Teslim onayı |

## Örnekler

`POST /ihtiyaclar`
```json
{
  "cihaz_kayit_id": "6f1c2b9e-8a7d-4c1e-9f00-1b2c3d4e5f60",
  "senaryo_id": "s1",
  "nokta_id": "N03",
  "kisi": 120,
  "oncelik": "kritik",
  "talep": { "su_l": 360, "gida_koli": 24, "battaniye": 120, "ilac_kiti": 6 },
  "zaman": "2027-02-01T10:15:00+03:00"
}
```

`POST /yol-kapanmalari`
```json
{ "cihaz_kayit_id": "…", "senaryo_id": "s3", "a": "N03", "b": "N07", "zaman": "…" }
```

`GET /planlar/{plan_id}/araclar/A1/rota` yanıtı
```json
{
  "plan_id": "p-001",
  "arac_id": "A1",
  "duraklar": [
    { "sira": 1, "nokta_id": "N03", "konum": [38.6810, 39.2260], "varis_dk": 18,
      "yuk": { "su_l": 360, "gida_koli": 24, "battaniye": 120, "ilac_kiti": 6 } }
  ],
  "toplam_km": 23.4
}
```

`POST /teslimatlar`
```json
{
  "cihaz_kayit_id": "…",
  "plan_id": "p-001",
  "arac_id": "A1",
  "nokta_id": "N03",
  "teslim_edilen": { "su_l": 360, "gida_koli": 24, "battaniye": 100, "ilac_kiti": 6 },
  "zaman": "…"
}
```

`GET /planlar/{plan_id}` yanıtındaki metrikler
```json
{
  "metrikler": {
    "karsilanan_talep_yuzde": 93.5,
    "kritik_karsilanan_yuzde": 100.0,
    "ortalama_teslim_dk": 41.2,
    "en_uzun_teslim_dk": 96.0,
    "toplam_km": 118.7,
    "cozum_suresi_sn": 4.1
  }
}
```

Hata yanıtı: `{ "hata": "nokta_bulunamadi", "mesaj": "N99 senaryoda yok" }` (HTTP 4xx).
