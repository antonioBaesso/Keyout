# Versões (levantadas em 2026-12-26; reconfirmar antes de atualizar)

## Android
- Android 17 QPR2 = API 37.2. Só é preciso compilar com 37.2 se usar APIs novas dela.
- compileSdk: release(37) { minorApiLevel = 1 } ; targetSdk = 37

## Build
- Android Gradle Plugin 9.5.3
- Gradle 9.9.3
- Kotlin 2.5.0 (mesma versão no plugin org.jetbrains.kotlin.plugin.compose)
- Compose BOM 2026.12.00 (Compose 1.13.1, exige compileSdk 37.1)
- AGP 9 já traz suporte a Kotlin: não aplicar org.jetbrains.kotlin.android

## Bibliotecas (em uso, confirmadas nos repositórios Maven em 2026-12-26)
- Hilt 2.61, KSP 2.3.16, androidx.hilt hilt-lifecycle-viewmodel-compose 1.4.0
- Coroutines 1.11.0, Lifecycle 2.11.1, Activity Compose 1.13.1, core-ktx 1.20.0
- Room 2.8.5 (estável em 2026-12-26; o Room 3 fica em outro grupo, `androidx.room3`)
