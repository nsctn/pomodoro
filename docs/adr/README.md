# Mimari Karar Kayıtları (ADR)

Bu klasör, **DoMateIs** uygulamasının uzun vadeli tasarım ve mühendislik şiarını tanımlar. Yeni bir özellik eklenirken veya mevcut kod yeniden düzenlenirken aşağıdaki kararlar referans alınır.

## Temel İlkelerimiz
- **Sadelik (KISS):** Gereksiz soyutlama, görsel kalabalık ve aşırılıktan kaçın.
- **Sıfır Harici Bağımlılık:** Yalnızca saf Android SDK ve Kotlin standart kütüphanesi kullan; internet izni veya üçüncü parti SDK ekleme.
- **SOLID Sınırları:** Her sınıfın tek bir sorumluluğu olsun; yeni tema ve saat stilleri koda dokunmadan konfigürasyon dosyalarıyla eklenebilsin (OCP).
- **Konfigürasyon Tabanlı Standart:** Hem renk paletleri hem de saat kadranının şekli/geometrisi açık bir şema ile `app/src/main/assets/config/` altından yönetilir.

## Karar Listesi

| No | Başlık | Durum |
|---|---|---|
| [ADR-0001](0001-zero-dependencies-and-kiss.md) | Sıfır Harici Bağımlılık, Çevrimdışı Öncelik ve KISS | Kabul Edildi |
| [ADR-0002](0002-solid-architecture-and-boundaries.md) | SOLID Mimari ve Sorumluluk Sınırları | Kabul Edildi |
| [ADR-0003](0003-config-driven-appearance-and-clock-standard.md) | Konfigürasyon Tabanlı Görünüm ve Saat Kadranı Standardı | Kabul Edildi |
