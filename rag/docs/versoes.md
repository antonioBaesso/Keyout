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

## Não verificadas
Hilt, Retrofit, Coroutines, Room e Ktor: consultar a versão estável atual antes de adicionar.
