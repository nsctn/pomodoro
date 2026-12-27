# Mimari Karar Kayıtları (ADR)

Bu klasör, **DoMateIs** uygulamasının (`android/` ve `ios/` monorepo) uzun vadeli tasarım ve mühendislik şiarını tanımlar. Yeni bir özellik eklenirken veya mevcut kod yeniden düzenlenirken her iki platformda da aşağıdaki kararlar referans alınır.

## Temel İlkelerimiz
- **Sadelik (KISS):** Gereksiz soyutlama, görsel kalabalık ve aşırılıktan kaçın.
- **Sıfır Harici Bağımlılık:** Android'de yalnızca saf Android SDK + Kotlin; iOS'ta yalnızca saf Apple SDK çerçeveleri + Swift kullan. İnternet izni veya üçüncü parti SDK ekleme.
- **SOLID Sınırları:** Her sınıfın/türün tek bir sorumluluğu olsun; yeni tema ve saat stilleri koda dokunmadan paylaşılan konfigürasyon dosyalarıyla eklenebilsin (OCP).
- **Tek Kaynak Konfigürasyon Standardı:** Hem renk paletleri hem de saat kadranının şekli/geometrisi açık bir şema ile `shared/config/` altından yönetilir ve iki platformun paketine doğrudan gömülür.

## Karar Listesi

| No | Başlık | Durum |
|---|---|---|
| [ADR-0001](0001-zero-dependencies-and-kiss.md) | Sıfır Harici Bağımlılık, Çevrimdışı Öncelik ve KISS | Kabul Edildi |
| [ADR-0002](0002-solid-architecture-and-boundaries.md) | SOLID Mimari ve Sorumluluk Sınırları | Kabul Edildi |
| [ADR-0003](0003-config-driven-appearance-and-clock-standard.md) | Konfigürasyon Tabanlı Görünüm ve Saat Kadranı Standardı | Kabul Edildi |
