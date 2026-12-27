# ADR-0001: Sıfır Harici Bağımlılık, Çevrimdışı Öncelik ve KISS

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25 (2026-12-27 monorepo güncellemesi)

## Bağlam
Pomodoro zamanlayıcıları doğası gereği odaklanmayı destekleyen, hafif, hızlı açılan ve uzun yıllar bakım maliyeti düşük kalması gereken araçlardır. Üçüncü parti UI çerçeveleri, DI kütüphaneleri, JSON ayrıştırıcılar veya analitik SDK'ları paket boyutunu büyütür, derleme süresini uzatır ve bağımlılık kırılmalarına yol açar.

## Karar
1. **Sıfır harici kütüphane bağımlılığı** her iki platformda da korunacaktır:
   - **Android (`android/app/build.gradle.kts`):** Yalnızca Android SDK (`android.*`, `org.json.*`) ve Kotlin standart kütüphanesi.
   - **iOS (`ios/DoMateIs.xcodeproj`):** CocoaPods, Carthage veya üçüncü parti SPM paketi yok; yalnızca Apple SDK'ları (`SwiftUI`, `Foundation`, `AVFoundation`, `CoreMotion`, `UserNotifications`, `StoreKit`, `UniformTypeIdentifiers`).
2. **%100 Çevrimdışı & Sıfır İzleme:** Android'de `INTERNET` izni istenmez; iOS `PrivacyInfo.xcprivacy` içinde `NSPrivacyTracking = false` ve `NSPrivacyCollectedDataTypes = []` beyan edilir. Tüm tercihler ve lokal ses dosyaları yalnızca cihazda saklanır.
3. **KISS (Keep It Simple, Stupid):**
   - Gerçek bir ihtiyaca dayanmayan soyutlama katmanları, fabrika sınıfları veya aşırı genelleştirmeler eklenmez.
   - Her bileşen yalnızca doğrudan gördüğü işi en okunabilir ve öngörülebilir biçimde yapar.
   - Arayüzde işlevsiz süslemeler yerine sakin, odaklanmayı bozmayan bir tasarım benimsenir.

## Sonuçlar
- Çok küçük APK/AAB ve IPA boyutu, anlık açılış ve bağımlılık güvenlik açığı riskinin sıfıra inmesi.
- Sistem API'leri doğrudan kullanıldığı için ekstra izin veya üçüncü parti köprü gerekmez.
- Her yeni UI öğesinde erişilebilirlik (`>= 48dp` / `>= 48pt` dokunma alanı, `contentDescription` / `accessibilityLabel`) açıkça gözetilir.
