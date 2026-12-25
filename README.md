# DoMateIs (`com.nsctn.domateis`)

Kullanımı zahmetsiz, arayüzü sade ve modern, **sıfır üçüncü parti kütüphane bağımlılığına** sahip bir Android Pomodoro odaklanma uygulaması.

## Öne Çıkan Özellikler

- **Sıfır Kütüphane Bağımlılığı & %100 Çevrimdışı:** `app/build.gradle.kts` içinde hiçbir harici kütüphane (AndroidX, Material, reklam veya analitik SDK'sı vb.) yoktur; internet izni dahi istemez.
- **Yatay & Dikey Döndürme ile Kontrol (`RotationGestureController`):**
  - **Bilekle sağa/sola eğ-bırak:** Sonraki/önceki moda geçer (`Odak → Kısa Mola → Uzun Mola`).
  - **Masaya yüzüstü bırakma (Flip to Focus):** Odaklanmayı otomatik başlatır; telefonu kaldırınca duraklatır.
  - **Dikeyde baş aşağı (180°) çevirme:** Sayacı başlatır veya duraklatır.
  - İsteğe bağlı olarak *Tema ve Ayarlar* penceresinden tek dokunuşla açılıp kapatılabilir.
- **Uyarlanabilir Dikey & Yatay Arayüz:** Telefon ve tabletlerde (Android 16 büyük ekran kurallarıyla tam uyumlu) kesintisiz iki sütunlu yatay veya tek sütunlu dikey düzene uyum sağlar.
- **6 Modern Tema & 4 Saat Kadranı Stili (Konfigürasyon Tabanlı):** Renk paletleri (`assets/config/themes.json`) ve saat kadranı geometrisi (`assets/config/clock_faces.json`) deklaratif JSON dosyalarından yüklenir; canlı önizleme ile anlık değiştirilir.
- **Arka Plan Güvenilirliği, Sentezlenmiş Zil & Lokal Ses:** `SystemClock.elapsedRealtime()` + Doze uyandırmalı `TimerService`, ses dosyası gerektirmeyen `ChimePlayer` ve cihazdan lokal alarm sesi seçimi.
- **Mimari Karar Kayıtları (ADR):** Projenin KISS, SOLID ve sıfır bağımlılık ilkeleri [`docs/adr/README.md`](docs/adr/README.md) altında belgelenmiştir.

---

## Google Play'de Yayınlama Rehberi (Adım Adım)

Uygulama Google Play'in güncel gereksinimlerine (**Android 16 / API 36 hedefi**, **R8 kod küçültme**, **Android App Bundle `.aab`**, **Ön Plan Servisi politikası** ve **Gizlilik Politikası**) uygun hale getirilmiştir.

### 1. Yükleme Anahtarı (Upload Keystore) Oluşturma
Google Play'e yükleyeceğiniz `.aab` paketini imzalamak için bir kez `upload-keystore.jks` oluşturun (bu dosyayı ve şifresini güvenli bir yerde yedekleyin!):

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Ardından proje kök dizinindeki `keystore.properties.example` dosyasını `keystore.properties` adıyla kopyalayıp şifrelerinizi yazın (veya Android Studio'da **Build > Generate Signed App Bundle / APK... > Android App Bundle** menüsünü kullanın).

### 2. İmzalı `.aab` (Android App Bundle) Üretme
Terminalden veya Android Studio üzerinden:

```bash
./gradlew bundleRelease
```

Üretilen Google Play paketi şu konumda yer alır:
`app/build/outputs/bundle/release/app-release.aab`

### 3. Google Play Console'da Doldurulacak Zorunlu Beyanlar
1. **Gizlilik Politikası (Privacy Policy):** `PRIVACY_POLICY.md` dosyasını GitHub Pages, GitHub Gist veya kendi web sitenizde yayınlayıp linkini **Politika > Uygulama içeriği > Gizlilik politikası** alanına yapıştırın.
2. **Veri Güvenliği (Data Safety):** Uygulama hiçbir kişisel veri toplamadığı ve internet izni bile kullanmadığı için *"Uygulamanız gerekli kullanıcı verisi türlerinden herhangi birini topluyor veya paylaşıyor mu?"* sorusuna **Hayır (No)** seçin.
3. **Reklamlar (Ads):** *"Uygulamanız reklam içeriyor mu?"* -> **Hayır**.
4. **Ön Plan Servisi İzni (`FOREGROUND_SERVICE_SPECIAL_USE`) Beyanı:**
   - **Politika > Uygulama içeriği > Ön plan hizmeti izinleri** bölümünde `SPECIAL_USE` açıklamanıza şunu yazabilirsiniz:
     > *"DoMateIs is a Pomodoro productivity timer. When the user explicitly starts a focus or break session, the foreground service maintains the accurate countdown while the screen is off or the user switches apps, displaying a live ongoing notification with remaining time as well as Pause and Reset controls so the user can stop the timer at any time."*
   - **Kısa Ekran Kaydı Videosu (Zorunlu):** 20-30 saniyelik bir ekran kaydında (YouTube liste dışı veya Google Drive herkese açık link):
     1. Uygulamayı açıp **Başlat (Start)** tuşuna bastığınızı,
     2. Ana ekrana dönüp bildirim panelini indirerek canlı geri sayım bildirimini gösterdiğinizi,
     3. Bildirim üzerindeki **Sıfırla (Reset)** veya **Duraklat (Pause)** tuşuna basarak servisin durduğunu gösterin.
5. **Mağaza Görselleri:**
   - Uygulama İkonu: `512 x 512 px` PNG
   - Özellik Grafiği (Feature Graphic): `1024 x 500 px` PNG/JPEG
   - Telefon Ekran Görüntüleri: En az 2–4 adet dikey/yatay ekran görüntüsü.
