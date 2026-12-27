# DoMateIs (`com.nsctn.domateis`) — Android & iOS Monorepo

Kullanımı zahmetsiz, arayüzü sade ve modern, **sıfır üçüncü parti kütüphane bağımlılığına** sahip native **Android (Kotlin)** ve **iOS (Swift / SwiftUI)** Pomodoro odaklanma uygulaması.

## Depo Yapısı

```text
SadePomodoro/
├── android/            # Native Android projesi (Kotlin, saf Android SDK)
├── ios/                # Native iOS / iPadOS projesi (Swift, SwiftUI, Xcode)
├── shared/
│   └── config/         # Tek kaynak (Single Source of Truth) JSON konfigürasyonları
│       ├── themes.json
│       └── clock_faces.json
├── docs/adr/           # Ortak Mimari Karar Kayıtları (ADR)
├── .github/workflows/  # Android APK/AAB derleme + IronBee Android & iOS CI doğrulaması
└── .ironbee/           # IronBee yerel doğrulama ayarları (android + ios)
```

## Öne Çıkan Özellikler

- **Sıfır Harici Bağımlılık & %100 Çevrimdışı:**
  - Android: `android/app/build.gradle.kts` içinde sıfır harici kütüphane; internet izni dahi istemez.
  - iOS: `ios/DoMateIs.xcodeproj` içinde CocoaPods/Carthage/üçüncü parti SPM paketi yok; `PrivacyInfo.xcprivacy` içinde yalnızca `UserDefaults` (`CA92.1`) beyanlıdır.
- **Yatay & Dikey Döndürme ile Kontrol (`RotationGestureController`):**
  - **Bilekle sağa/sola eğ-bırak:** Sonraki/önceki moda geçer (`Odak → Kısa Mola → Uzun Mola`).
  - **Masaya yüzüstü bırakma (Flip to Focus):** Odaklanmayı otomatik başlatır; telefonu kaldırınca duraklatır.
  - **Dikeyde baş aşağı (180°) çevirme:** Sayacı başlatır veya duraklatır.
- **Uyarlanabilir Dikey & Yatay Arayüz:** Telefon ve tabletlerde kesintisiz iki sütunlu yatay veya tek sütunlu dikey düzene uyum sağlar.
- **6 Modern Tema & 4 Saat Kadranı Stili (Tek Kaynak JSON):** Renk paletleri (`shared/config/themes.json`) ve saat kadranı geometrisi (`shared/config/clock_faces.json`) hem Android APK/AAB hem de iOS `.app` paketine doğrudan gömülür; canlı önizleme ve uzun basmalı dairesel kadran seçiciyle (`ClockStyleOverlay`) anlık değiştirilir.
- **Arka Plan Güvenilirliği, Sentezlenmiş Zil & Lokal Ses:**
  - Android: `SystemClock.elapsedRealtime()` + Doze uyandırmalı `TimerService`, `AudioTrack` sentezi ve SAF lokal ses seçimi.
  - iOS: `Date` tabanlı kesintisiz geri sayım + `UNUserNotificationCenter` yerel bildirimleri, `AVFoundation` PCM16/WAV sentezi ve Files üzerinden lokal ses seçimi (ilk 12 sn WAV olarak `Library/Sounds/` altına kopyalanır).
- **Mimari Karar Kayıtları (ADR):** Ortak KISS, SOLID ve sıfır bağımlılık ilkeleri [`docs/adr/README.md`](docs/adr/README.md) altında belgelenmiştir.

---

## Derleme ve Doğrulama

### Android
```bash
cd android
gradle assembleDebug bundleRelease --no-daemon
```
Üretilen Google Play paketi: `android/app/build/outputs/bundle/release/app-release.aab`

### iOS (macOS + Xcode)
```bash
xcodebuild -project ios/DoMateIs.xcodeproj -scheme DoMateIs -sdk iphonesimulator build
```
Veya doğrudan `ios/DoMateIs.xcodeproj` dosyasını Xcode'da açıp çalıştırın.

### IronBee Doğrulaması
Repo hem **Android** (`android.enable: true`) hem **iOS** (`ios.enable: true`) doğrulama döngüleri için yapılandırılmıştır:
- Android CI: `.github/workflows/ironbee.yml` (`ubuntu-latest`)
- iOS CI: `.github/workflows/ironbee-ios.yml` (`macos-15`)

---

## Google Play'de Yayınlama Rehberi (Android)

Uygulama Google Play'in güncel gereksinimlerine (**Android 16 / API 36 hedefi**, **R8 kod küçültme**, **Android App Bundle `.aab`**, **Ön Plan Servisi politikası** ve **Gizlilik Politikası**) uygun hale getirilmiştir.

### 1. Yükleme Anahtarı (Upload Keystore) Oluşturma
`android/` dizininde bir kez `upload-keystore.jks` oluşturun:

```bash
cd android
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Ardından `android/keystore.properties.example` dosyasını `android/keystore.properties` adıyla kopyalayıp şifrelerinizi yazın.

### 2. İmzalı `.aab` Üretme
```bash
cd android
gradle bundleRelease --no-daemon
```

### 3. Google Play Console Beyanları
1. **Gizlilik Politikası:** `PRIVACY_POLICY.md` URL'ini ekleyin.
2. **Veri Güvenliği (Data Safety):** Hiçbir veri toplanmadığı ve internet izni bulunmadığı için **Hayır (No)**.
3. **Reklamlar (Ads):** **Hayır**.
4. **Ön Plan Servisi (`FOREGROUND_SERVICE_SPECIAL_USE`):** Canlı geri sayım bildirimi ile Pause/Reset kontrollerini ve 20-30 saniyelik ekran kaydı videosunu ekleyin.

---

## App Store'da Yayınlama Notları (iOS)

1. `ios/DoMateIs.xcodeproj` dosyasını Xcode'da açıp **Signing & Capabilities** sekmesinden **Team** seçin (`com.nsctn.domateis`, v1.2.2, build 6).
2. App Store Connect'te uygulama oluşturulduktan sonra `ios/DoMateIs/Util/StoreActionHelper.swift` içindeki `appStoreWebUrlString` değerini gerçek App Store linkiyle (`idXXXXXXXXXX`) güncelleyin.
3. **App Privacy:** `PrivacyInfo.xcprivacy` beyanına uygun şekilde *"Data Not Collected"* seçilebilir.
4. **Gizlilik Politikası:** `PRIVACY_POLICY.md` URL'ini ekleyin.
