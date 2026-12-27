# CLAUDE.md

YardımRota: afet sonrası yardım dağıtım planlama sistemi (eğitim projesi, temsili veri).

- Dil: Doküman, commit mesajı, kod içi yorum ve değişken adları **Türkçe** (Türkçe karaktersiz tanımlayıcılar: `ihtiyac_noktalari`).
- Takım lideri: Elif. Klasör sahipleri: `backend/app/planlama/` Rümeysa, `backend/` (geri kalanı) Kübra, `mobile/.../ui/` Meryem, `mobile/` (geri kalanı) Elif, `data/` ve `docs/06` Rua, diğer `docs/` Elif. Başkasının alanında büyük değişiklik önerirken PR açıklamasında belirt.
- PR kuralı: kendi alanında testler geçince beklemeden birleştirilir; başkasının alanı sahibinin onayıyla; `docs/07` değişikliği CODEOWNERS ile karşı tarafın onayına bağlı (bkz. CONTRIBUTING.md).
- API sözleşmesi tek doğru kaynak: `docs/07-api-sozlesmesi.md`. Kod ile sözleşme çelişirse önce sözleşmeyi güncelleyen PR.
- Mobil Room şeması değişirse: version artır, Migration yaz, `mobile/app/schemas/` dosyasını commit et, `MigrasyonTest`'e test ekle (yıkıcı geçiş yok).
- Senaryo biçimi: `data/README.md`, model: `backend/app/models.py`. İkisi birlikte değişir.
- Gerçek afet verisi, gerçek kişi veya kurum bilgisi eklenmez.
- Sunucu testleri: `cd backend && pytest`.
- Proje becerileri: `.claude/skills/` (`senaryo-dogrula`, `plan-karsilastir`, `api-sozlesmesi`).
