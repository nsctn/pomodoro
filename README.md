# Domatis (Android Pomodoro)

Kullanımı zahmetsiz, arayüzü sade ve modern, **sıfır üçüncü parti kütüphane bağımlılığına** sahip bir Android Pomodoro uygulaması.

## Öne Çıkan Özellikler

- **Sıfır Kütüphane Bağımlılığı:** `app/build.gradle.kts` içinde hiçbir harici kütüphane (AndroidX, Material, Compose vb.) yoktur; yalnızca saf Android SDK ve Kotlin standart kütüphanesi kullanılır.
- **Yatay & Dikey Döndürme ile Kontrol (`RotationGestureController`):**
  - **Yatayda sağa çevirme:** Sonraki moda geçer (`Odak → Kısa Mola → Uzun Mola`).
  - **Yatayda sola çevirme:** Önceki moda geçer.
  - **Dikeyde yüzüstü çevirme:** Odaklanmayı otomatik başlatır; tekrar yüzü yukarı çevirince duraklatır.
  - **Dikeyde baş aşağı (180°) çevirme:** Sayacı başlatır veya duraklatır.
  - İsteğe bağlı olarak *Tema ve Ayarlar* penceresinden tek dokunuşla açılıp kapatılabilir.
- **Uyarlanabilir Dikey & Yatay Arayüz:** Telefon döndürüldüğünde ekran kesintisiz biçimde iki sütunlu yatay veya tek sütunlu dikey düzene uyum sağlar.
- **6 Modern Tema (Anlık Renk Geçişli):** Gece Mürekkebi, Keten & Kil, Adaçayı Sükuneti, Kuzey Gece Mavisi, Lavanta Sis ve AMOLED Saf Siyah.
- **Arka Plan Güvenilirliği & Sentezlenmiş Zil:** `SystemClock.elapsedRealtime()` tabanlı `TimerService` ve ses dosyası gerektirmeyen `ChimePlayer`.

## Kurulum ve Çalıştırma

1. ZIP arşivini çıkarın ve `SadePomodoro` klasörünü **Android Studio** (Koala / Ladybug veya üzeri) ile açın (`File > Open`).
2. Gradle senkronizasyonunun tamamlanmasını bekleyin.
3. Android 7.0 (API 24) veya üzeri bir cihazda/emülatörde **Run** tuşuna basın.

## Android Studio Kurmadan APK Üretme (GitHub Actions)

1. `SadePomodoro` klasörünün içeriğini yeni bir GitHub deposuna yükleyin (`.github/workflows/build-apk.yml` dosyası dahil).
2. Deponuzda **Actions** sekmesine girin; **Build Android APK** iş akışı otomatik olarak çalışacaktır (dilerseniz **Run workflow** ile elle de başlatabilirsiniz).
3. İşlem tamamlandığında çalışma sayfasının altındaki **Artifacts** bölümünden **SadePomodoro-debug-apk** dosyasını indirip Android telefonunuza kurabilirsiniz.
