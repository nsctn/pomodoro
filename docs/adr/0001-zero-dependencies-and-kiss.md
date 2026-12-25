# ADR-0001: Sıfır Harici Bağımlılık, Çevrimdışı Öncelik ve KISS

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25

## Bağlam
Pomodoro zamanlayıcıları doğası gereği odaklanmayı destekleyen, hafif, hızlı açılan ve uzun yıllar bakım maliyeti düşük kalması gereken araçlardır. Üçüncü parti UI çerçeveleri, DI kütüphaneleri, JSON ayrıştırıcılar veya analitik SDK'ları APK boyutunu büyütür, derleme süresini uzatır ve bağımlılık kırılmalarına yol açar.

## Karar
1. **`app/build.gradle.kts` içinde sıfır harici kütüphane bağımlılığı** korunacaktır. Yalnızca Android SDK (`android.*`, `org.json.*`) ve Kotlin standart kütüphanesi kullanılır.
2. **%100 Çevrimdışı & Sıfır İzleme:** Uygulama `INTERNET` izni istemez; tüm tercihler ve lokal ses URI izinleri yalnızca cihazda saklanır.
3. **KISS (Keep It Simple, Stupid):**
   - Gerçek bir ihtiyaca dayanmayan soyutlama katmanları, fabrika sınıfları veya aşırı genelleştirmeler eklenmez.
   - Her bileşen yalnızca doğrudan gördüğü işi en okunabilir ve öngörülebilir biçimde yapar.
   - Arayüzde işlevsiz süslemeler yerine sakin, odaklanmayı bozmayan bir tasarım benimsenir.

## Sonuçlar
- Çok küçük APK/AAB boyutu, anlık açılış ve bağımlılık güvenlik açığı riskinin sıfıra inmesi.
- Sistem API'leri (SAF `ACTION_OPEN_DOCUMENT`, `Canvas`, `PathMeasure`, `org.json`, `AudioTrack`, `MediaPlayer`) doğrudan kullanıldığı için ekstra izin veya üçüncü parti köprü gerekmez.
- Bileşenler Android SDK'nın temel sınıfları üzerine kurulu olduğundan her yeni UI öğesinde erişilebilirlik (`>= 48dp` dokunma alanı, `contentDescription`) açıkça gözetilir.
