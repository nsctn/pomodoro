# ADR-0003: Konfigürasyon Tabanlı Görünüm ve Saat Kadranı Standardı

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25 (2026-12-27 monorepo güncellemesi)

## Bağlam
Hem renk temaları hem de saat kadranının kalınlık, çentik ve tipografi değerleri kod içine gömülü olmak yerine tek bir şemayla yönetilmelidir. Monorepo yapısına geçişle birlikte Android ve iOS'un ayrı kopyalar tutmak yerine doğrudan aynı JSON dosyalarını tüketmesi gerekir.

## Karar
1. **Saat Kadranı Standardı (`ClockFaceSpec`):**
   Saatin görünümü dağınık sabitlerle değil, açık ve doğrulamalı bir şema ile tanımlanır:
   - `shape`: `circle` | `squircle` (saat 12 yönünden saat yönünde ilerleyen standart geometri)
   - `cornerRadiusRatio`: `squircle` köşe yuvarlaklık oranı (`0.0`–`0.48`)
   - `trackStrokeDp` / `progressStrokeDp`: arka plan ve ilerleme çizgi kalınlıkları
   - `tickStyle`: `watch_60` | `quarters_12` | `none`
   - `showTipDot` / `tipDotRadiusDp`: ilerleme ucu işaretçisi
   - `timeTextSizeSp` / `timeWeight` (`light` | `regular` | `medium`) / `showSubtitle`: tipografi ve mod etiketi standardı
2. **Tek Kaynak Deklaratif JSON Konfigürasyonları (`shared/config/`):**
   - `shared/config/themes.json` — Tüm renk paletleri ve çok dilli etiketleri (`labels`).
   - `shared/config/clock_faces.json` — Tüm saat kadranı stilleri ve çok dilli etiketleri (`labels`).
   - **Android:** `android/app/build.gradle.kts` içinde `assets.srcDirs("src/main/assets", "../../shared")` ile `assets/config/` olarak paketlenir.
   - **iOS:** `ios/DoMateIs.xcodeproj` içindeki `config` klasör referansı `../shared/config` dizinine bağlanarak `DoMateIs.app/config/` olarak paketlenir.
   - Eksik/bozuk konfigürasyon durumunda kod güvenli varsayılanlara (`AppTheme.DEFAULT` / `AppTheme.default`, `ClockFaceSpec.DEFAULT` / `ClockFaceSpec.default`) düşer.
3. **Minimalist Ana Ekran Standardı & Canlı Kadran Seçici:**
   - Saat kadranının altındaki 4 döngü noktası kaldırılmıştır; 4 odak sonrası uzun mola kuralı arka planda `TimerService` içinde sessizce çalışmaya devam eder.
   - Ana ekran yalnızca üst çubuk, mod seçici, standart saat kadranı ve temel kontrol butonlarından oluşur.
   - Saate uzun basıldığında `ClockStyleOverlay` arka planı bulanıklaştırıp saati öne çıkarır ve `clock_faces.json` içindeki stilleri dairesel seçim bileziği olarak canlı önizlemeyle sunar. İlk kullanımda tek seferlik sessiz bir ipucu gösterilir.

## Sonuçlar
- Yeni bir tema veya saat kadranı eklemek `shared/config/` altında tek bir JSON girdisiyle **her iki platformda aynı anda** mümkündür (Open/Closed Principle).
- `CircularTimerView` tüm şekil ve çentik geometrisini önbelleğe alır / deterministik çizer ve akıcı kare hızını korur.
