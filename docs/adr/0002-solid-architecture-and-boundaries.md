# ADR-0002: SOLID Mimari ve Sorumluluk Sınırları

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25 (2026-12-27 monorepo güncellemesi)

## Bağlam
Harici bağımlılık olmaması, tüm mantığın tek bir sınıfta toplanması anlamına gelmez. Küçük ve sade bir kod tabanında bile katman sınırları net çizilmezse UI kodu, veri kalıcılığı, zamanlama ve ses oynatma birbirine dolanır.

## Karar
Monorepo içindeki hem `android/` hem `ios/` projeleri **SOLID** prensiplerine uygun, birebir eşleşen küçük ve tek sorumlu katmanlara ayrılır:

- **`model/` / `Model/`** — Değişmez (immutable) alan modelleri (`AppTheme`, `ClockFaceSpec`, `PomodoroMode`, `ChimeSound`, `TimerState`). I/O veya UI bağımlılığı içermez.
- **`config/` / `Config/`** — Paylaşılan yapılandırma dosyalarını (`shared/config/*.json`) okuyan, doğrulayan ve önbelleğe alan depolar (`ThemeRepository`, `ClockFaceRepository`, `ConfigParsers`). Yeni seçenekler koda dokunmadan eklenebilir (**OCP**).
- **`service/` / `Service/`** — Yalnızca zamanlayıcı durum makinesi (`TimerService`) ve bildirim/alarm yönetimi (Android ön plan bildirimi + Doze alarmı; iOS `NotificationScheduler`).
- **`ui/` / `UI/`** — Yalnızca görsel sunum ve etkileşim bileşenleri (`CircularTimerView`, `ClockStyleOverlay`, `ThemePickerDialog`/`Sheet`, `SoundPreferenceDialog`/`Sheet`, `InfoDialog`/`Sheet`, açılış animasyonu ve ortak etkileşim yardımcıları). Paneller veri depolarına doğrudan bağlanmak yerine seçenek listelerini parametre olarak alır (**DIP**).
- **`util/` / `Util/`** — Tekil sistem yeteneklerini saran yardımcılar:
  - `PreferencesManager`: Yalnızca anahtar-değer kalıcılığı (`SharedPreferences` / `UserDefaults` — **SRP**).
  - `ChimePlayer`: Dahili sentezlenmiş PCM16 zil ve lokal ses oynatma.
  - `AudioDocumentHelper`: Sistem dosya seçicisi (SAF / `.fileImporter`), kalıcı erişim / kopyalama ve dosya adı çözümleme.
  - `RotationGestureController`: Sensör hareket algılama (`SensorManager` / `CoreMotion`).
  - `StoreActionHelper`: Sistem paylaşım ve mağaza puanlama aksiyonları.
  - `SystemBarHelper` (Android): Edge-to-edge ve sistem çubuğu görünümü.
- **Giriş Noktası:** `MainActivity` (Android) / `DoMateIsApp` + `MainView` (iOS).

## Sonuçlar
- Her dosya kısa, tek odaklı ve kolay test edilebilir kalır.
- Android ve iOS tarafında aynı sorumluluk haritası korunduğundan özellik eşitlemek ve bakım yapmak kolaylaşır.
