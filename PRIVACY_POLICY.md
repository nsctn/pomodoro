# Privacy Policy / Gizlilik Politikası — DoMateIs (Android & iOS)

**Effective Date / Yürürlük Tarihi:** December 27, 2026  
**Application / Uygulama:** DoMateIs (`com.nsctn.domateis`)  
**Developer / Geliştirici:** Enes Çetin (`nsctn`)

---

## English

### 1. Overview
**DoMateIs** is an offline, distraction-free Pomodoro focus and break timer application for Android, iPhone, and iPad. We respect your privacy completely: **DoMateIs does not collect, store, transmit, or share any personal or sensitive user data.**

### 2. Data Collection and Usage
- **No Personal Data Collected:** DoMateIs does not require user registration, login, or any personal information (such as name, email address, phone number, location, or device identifiers).
- **100% Offline Operation:** The application makes zero network requests, does not request internet permission on Android (`android.permission.INTERNET`), and never communicates with external servers.
- **Zero Third-Party SDKs or Trackers:** DoMateIs contains no analytics libraries, advertising networks, crash-reporting SDKs, or third-party tracking code.
- **Local Preferences Only:** App settings (such as selected color theme, clock style, duration preset, sound toggle, gesture toggle, active timer state, and daily focus counter) are stored exclusively locally on your device using Android's `SharedPreferences` or Apple's `UserDefaults` (declared with reason `CA92.1` in `PrivacyInfo.xcprivacy`). Clearing app data or uninstalling the app permanently deletes these preferences and any imported custom alarm audio file.

### 3. Permissions Used
DoMateIs requests only the minimum system capabilities required to operate a countdown timer:
- **Android:**
  - **Foreground Service (`FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`):** Keeps the user-initiated countdown running reliably when the screen is off or another app is open, with Pause and Reset controls.
  - **Notifications (`POST_NOTIFICATIONS`):** Displays the live countdown notification and session-completion alerts.
  - **Vibration (`VIBRATE`):** Provides gentle haptic feedback and completion alerts.
- **iOS / iPadOS:**
  - **Local Notifications (`UserNotifications`):** Alerts you when a focus or break session finishes in the background or while the screen is locked.
  - **Haptics & Audio (`UIKit` / `AVFoundation`):** Provides gentle tactile feedback, synthesized completion chimes, and playback of an optional local audio file selected via the system Files picker.
- **Motion Sensors (Optional on Both Platforms):** Accelerometer and gyroscope data are processed strictly in real time in device memory (never recorded or transmitted) when rotation/flip gestures are enabled in settings.

### 4. Children's Privacy
DoMateIs does not knowingly collect any personal information from anyone, including children under the age of 13.

### 5. Changes to This Policy
If this Privacy Policy is updated in future versions of the app, the revised policy and effective date will be posted on this page.

### 6. Contact
If you have any questions about this Privacy Policy, you may contact the developer via the contact email listed on the Google Play Store or App Store page for **DoMateIs**.

---

## Türkçe

### 1. Genel Bakış
**DoMateIs**, Android, iPhone ve iPad için geliştirilmiş sade, reklamsız ve çevrimdışı çalışan bir Pomodoro odaklanma ve mola zamanlayıcısıdır. Gizliliğinize tam saygı duyuyoruz: **DoMateIs hiçbir kişisel veya hassas kullanıcı verisini toplamaz, işlemez, sunuculara iletmez veya üçüncü taraflarla paylaşmaz.**

### 2. Veri Toplama ve Kullanım
- **Kişisel Veri Toplanmaz:** Uygulama üyelik, giriş veya herhangi bir kişisel bilgi (ad, e-posta, konum, cihaz kimliği vb.) talep etmez.
- **%100 Çevrimdışı Çalışma:** Uygulama hiçbir dış sunucuyla bağlantı kurmaz; Android sürümünde internet erişim izni (`android.permission.INTERNET`) dahi istemez.
- **Sıfır Üçüncü Parti Kütüphane ve İzleyici:** Uygulamada reklam ağı, analitik aracı veya üçüncü parti izleme (tracking) SDK'sı bulunmaz.
- **Yalnızca Cihaz İçi Tercihler:** Seçtiğiniz tema, saat kadranı, süre profili, ses/hareket ayarı, aktif sayaç durumu ve günlük odak sayacı yalnızca kendi cihazınızda (Android `SharedPreferences` / iOS `UserDefaults`, `PrivacyInfo.xcprivacy` içinde `CA92.1` gerekçesiyle beyanlı) yerel olarak tutulur. Uygulamayı sildiğinizde tüm bu ayarlar ve seçtiğiniz özel ses dosyası tamamen silinir.

### 3. Kullanılan İzinler
- **Android:**
  - **Ön Plan Servisi (`FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`):** Ekran kapalıyken veya başka bir uygulamadayken geri sayımın kesintisiz sürmesi ve bildirimde Duraklat/Sıfırla kontrollerinin gösterilmesi için kullanılır.
  - **Bildirimler (`POST_NOTIFICATIONS`):** Aktif geri sayım bildirimini ve süre bitiş uyarısını göstermek için kullanılır.
  - **Titreşim (`VIBRATE`):** Dokunsal geri bildirim ve süre bitiş uyarısı için kullanılır.
- **iOS / iPadOS:**
  - **Yerel Bildirimler (`UserNotifications`):** Uygulama arka plandayken veya ekran kilitliyken seans bitişini bildirmek için kullanılır.
  - **Dokunsal Geri Bildirim & Ses (`UIKit` / `AVFoundation`):** Nazik titreşim, sentezlenmiş zil sesleri ve Dosyalar uygulamasından seçilen lokal ses dosyasını çalmak için kullanılır.
- **Hareket Sensörleri (İsteğe Bağlı):** İvmeölçer/jiroskop verisi yalnızca döndürme/çevirme hareketleri açıkken cihaz belleğinde anlık işlenir; hiçbir şekilde kaydedilmez veya iletilmez.

### 4. İletişim
Bu Gizlilik Politikası ile ilgili sorularınız için **DoMateIs** Google Play veya App Store mağaza sayfasında yer alan geliştirici iletişim bilgileri üzerinden bizimle iletişime geçebilirsiniz.
