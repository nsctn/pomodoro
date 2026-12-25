# ADR-0002: SOLID Mimari ve Sorumluluk Sınırları

- **Durum:** Kabul Edildi
- **Tarih:** 2026-12-25

## Bağlam
Harici bağımlılık olmaması, tüm mantığın `MainActivity` veya tek bir sınıfta toplanması anlamına gelmez. Küçük ve sade bir kod tabanında bile katman sınırları net çizilmezse UI kodu, veri kalıcılığı, servis zamanlaması ve ses oynatma birbirine dolanır.

## Karar
Kod tabanı **SOLID** prensiplerine uygun, küçük ve tek sorumlu paketlere ayrılır:

- **`model/`** — Değişmez (immutable) alan modelleri (`AppTheme`, `ClockFaceSpec`, `PomodoroMode`, `ChimeSound`). İş mantığı veya Android View/I/O bağımlılığı içermez.
- **`config/`** — Yapılandırma dosyalarını (`assets/config/*.json`) okuyan, doğrulayan ve önbelleğe alan depolar (`ThemeRepository`, `ClockFaceRepository`, `ConfigParsers`). Yeni seçenekler koda dokunmadan eklenebilir (**OCP**).
- **`service/`** — Yalnızca zamanlayıcı durum makinesi, ön plan bildirimi ve Doze uyandırma alarmı (`TimerService`).
- **`ui/`** — Yalnızca görsel sunum ve etkileşim bileşenleri (`CircularTimerView`, `UiEffects`, `ThemePickerDialog`, `SoundPreferenceDialog`, `InfoDialog`, `GifSplashOverlay`). Diyaloglar veri depolarına doğrudan bağlanmak yerine seçenek listelerini parametre olarak alır (**DIP**).
- **`util/`** — Tekil sistem yeteneklerini saran yardımcılar:
  - `PreferencesManager`: Yalnızca `SharedPreferences` anahtar-değer kalıcılığı (JSON veya model çözümü yapmaz — **SRP**).
  - `ChimePlayer`: Dahili sentezlenmiş zil ve lokal ses oynatma.
  - `AudioDocumentHelper`: SAF dosya seçici, kalıcı URI izni ve dosya adı çözümleme.
  - `SystemBarHelper`: Edge-to-edge ve sistem çubuğu görünümü.
  - `RotationGestureController`: Sensör hareket algılama.
- **`MainActivity`** — Yaşam döngüsü, servis bağlantısı ve alt bileşenlerin orkestrasyonundan sorumludur.

## Sonuçlar
- Her dosya kısa, tek odaklı ve kolay test edilebilir kalır.
- KISS ile denge korunur: gereksiz arayüz (interface) enflasyonu olmadan yalnızca gerçek sınırlar ayrılır.
