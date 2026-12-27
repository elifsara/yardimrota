# Çalışma kuralları

## Dallar
- `main` her zaman çalışır durumda. Doğrudan `main`'e push yok, her iş bir PR ile girer.
- Dal adı: `<alan>/<kısa-açıklama>` → `backend/cvrp-rota`, `mobile/saha-ekrani`, `docs/test-sonuclari`, `data/s2-senaryo`

## Commit mesajları
`tür(alan): ne yapıldı` biçiminde, Türkçe:
- `feat(backend): yol kapanmasında yeniden planlama`
- `fix(mobile): senkronizasyonda çift kayıt`
- `docs: risk kaydı güncellendi`
- `data: s2 stok kıtlığı senaryosu`

## PR
- PR açıklamasında ilgili issue (`Closes #12`) ve iş paketi (`İP-3`) yazılır.
- **Kendi alanın:** Testler geçtiyse PR'ı beklemeden birleştirebilirsin. İnceleme sonradan da yapılabilir, gelen yorumu takip PR'ıyla düzeltirsin.
- **Başkasının alanı:** O alanın sahibi onaylamadan birleştirme.
- **API sözleşmesi (`docs/07-api-sozlesmesi.md`):** Karşı tarafın onayı **zorunlu**. Kübra açarsa Elif, Elif açarsa Kübra onaylar (`.github/CODEOWNERS`, GitHub kuralı). Plan çıktısını değiştiriyorsa Rümeysa'ya da sor.
- `main`'e doğrudan push yok, her değişiklik PR ile girer.
- Alanlar: `backend/app/planlama/` Rümeysa · `backend/` (geri kalanı) ve `.github/workflows/` Kübra · `mobile/.../ui/` Meryem · `mobile/` (geri kalanı) Elif · `data/` ve `docs/06` Rua · diğer `docs/` Elif.

## Issue
- Her iş bir issue. Sorumlu atanır, `İP-x` etiketi ve alan etiketi (`backend`, `mobile`, `veri`, `test`, `rapor`) konur.
- Bir issue en fazla 2–3 günlük iş olmalı; büyükse bölünür.

## Toplantı
Pazartesi 20 dk, yöneten Elif: geçen hafta ne bitti · bu hafta ne yapılacak · ne engelliyor. Notlar issue yorumu ya da `docs/toplanti-notlari.md` olarak tutulur.
