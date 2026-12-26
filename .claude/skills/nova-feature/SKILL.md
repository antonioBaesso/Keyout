---
name: nova-feature
description: Use ao criar ou alterar uma tela ou funcionalidade do app Android em MVVM.
---
O app é 100% local: sem backend, sem rede e sem permissão INTERNET.
Pacotes em `app/src/main/java/br/com/antoniobaesso/keyout/feature/<nome>/`.

1. Consulte `search_docs` sobre MVVM e sobre as APIs envolvidas.
2. `domain`: modelos, interface do repositório ou controlador e casos de uso (só quando houver regra). Kotlin puro.
3. `data`: implementação das interfaces com Room ou APIs do Android, e mapeadores. O módulo Hilt fica em `di/`.
4. `ui`: um `UiState` imutável, um `ViewModel` que expõe `StateFlow`, e um Composable sem lógica de negócio.
5. Testes do ViewModel, dos casos de uso e do repositório, incluindo erro e carregamento.
6. Se usar `DevicePolicyManager`: toda política nova precisa ser desfeita também na saída de emergência.
7. Rode `./harness/verify.sh`.
