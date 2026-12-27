---
name: api-sozlesmesi
description: YardımRota'da docs/07-api-sozlesmesi.md ile backend (FastAPI) ve mobile (Retrofit) kodunun uyumunu kontrol eder. API'ye uç/alan eklerken veya entegrasyon hatasında kullan.
---

# API sözleşmesi uyum kontrolü

1. `docs/07-api-sozlesmesi.md` içindeki uç noktaları ve JSON alanlarını çıkar.
2. `backend/app/` içindeki FastAPI uçlarını ve Pydantic modellerini bul.
3. `mobile/app/src/main/java/com/yardimrota/app/data/remote/` içinde Retrofit arayüzünü (`ApiServisi.kt`: `@GET`, `@POST`) ve DTO sınıflarını (`Dtolar.kt`, Gson `@SerializedName`) bul. JSON alan adı, Kotlin özelliğinin adı değil `@SerializedName` değeridir.
4. Üçlü karşılaştırma tablosu çıkar: uç / sözleşme / backend / mobil / durum (uyumlu, eksik, alan adı farklı, tür farklı).
5. Özellikle kontrol et: `cihaz_kayit_id` her mobil POST'ta var mı ve backend tekrar gelen kaydı tek kez işliyor mu.
6. Sözleşme donmuşsa (24 Ocak 2027 sonrası) kodu sözleşmeye uydurmayı öner; sözleşmeyi değiştirmek gerekiyorsa bunu Kübra ve Elif'in onayına bırakılacak ayrı bir PR olarak öner.
