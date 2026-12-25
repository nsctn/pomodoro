# ADR-0003: Konfigürasyon Tabanlı Görünüm ve Saat Kadranı Standardı

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25

## Bağlam
Başlangıçta hem renk temaları hem de saat kadranının kalınlık, çentik ve tipografi değerleri doğrudan Kotlin sınıflarının içine gömülüydü. Ayrıca saatin altındaki 4 döngü noktası (cycle dots) görsel olarak dikkat dağıtıyor ve gerçek bir fayda sunmuyordu. Hem renk hem de saat şekli/geometrisi için tutarlı bir standart ve kolayca genişletilebilir bir yapılandırma mekanizması gereklidir.

## Karar
1. **Saat Kadranı Standardı (`ClockFaceSpec`):**
   Saatin görünümü dağınık sabitlerle değil, açık ve doğrulamalı bir şema ile tanımlanır:
   - `shape`: `circle` | `squircle` (saat 12 yönünden saat yönünde ilerleyen standart geometri)
   - `cornerRadiusRatio`: `squircle` köşe yuvarlaklık oranı (`0.0`–`0.48`)
   - `trackStrokeDp` / `progressStrokeDp`: arka plan ve ilerleme çizgi kalınlıkları
   - `tickStyle`: `watch_60` | `quarters_12` | `none`
   - `showTipDot` / `tipDotRadiusDp`: ilerleme ucu işaretçisi
   - `timeTextSizeSp` / `timeWeight` (`light` | `regular` | `medium`) / `showSubtitle`: tipografi ve mod etiketi standardı
2. **Deklaratif JSON Konfigürasyon Dosyaları (`assets/config/`):**
   - `app/src/main/assets/config/themes.json` — Tüm renk paletleri ve çok dilli etiketleri (`labels`).
   - `app/src/main/assets/config/clock_faces.json` — Tüm saat kadranı stilleri ve çok dilli etiketleri (`labels`).
   - Yerelleştirilmiş etiketlerin JSON içinde tutulması sayesinde yeni bir tema veya saat stili eklemek için yalnızca ilgili JSON dosyası düzenlenir; R8 `isShrinkResources = true` altında kaynak silinmesi riski de ortadan kalkar.
   - Eksik/bozuk konfigürasyon durumunda kod güvenli varsayılanlara (`AppTheme.DEFAULT`, `ClockFaceSpec.DEFAULT`) düşer.
3. **Minimalist Ana Ekran Standardı & Canlı Kadran Seçici:**
   - Saat kadranının altındaki 4 döngü noktası kaldırılmıştır; 4 odak sonrası uzun mola kuralı arka planda `TimerService` içinde sessizce çalışmaya devam eder.
   - Ana ekran yalnızca üst çubuk, mod seçici, standart saat kadranı ve temel kontrol butonlarından oluşur.
   - Saate uzun basıldığında `ClockStyleOverlay` arka planı bulanıklaştırıp (API 31+ `RenderEffect`, altı için yarı saydam perde) saati öne çıkarır ve `clock_faces.json` içindeki stilleri dairesel seçim bileziği olarak canlı önizlemeyle sunar. İlk kullanımda ek bir engelleyici onboarding modalı açmak yerine, ana ekranda tek seferlik sessiz bir ipucu gösterilir.

## Sonuçlar
- Yeni bir tema veya saat kadranı eklemek tek bir JSON girdisiyle mümkündür (Open/Closed Principle).
- `CircularTimerView` tüm şekil ve çentik geometrisini `onSizeChanged` / `applySpec` aşamasında önbelleğe alır; `onDraw` içinde nesne tahsisi (allocation) yapmadan 60fps akıcılığını korur.
