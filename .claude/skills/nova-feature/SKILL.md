---
name: nova-feature
description: Use ao criar ou alterar uma tela ou funcionalidade do app Android em MVVM.
---
1. Consulte `search_docs` sobre MVVM e sobre as APIs envolvidas.
2. `domain`: modelos, interface do repositório e casos de uso (só quando houver regra). Kotlin puro.
3. `data`: DTOs, API Retrofit, mapeadores e implementação do repositório.
4. `ui`: um `UiState` imutável, um `ViewModel` que expõe `StateFlow`, e um Composable sem lógica de negócio.
5. Testes do ViewModel e do repositório, incluindo erro e carregamento.
6. Rode `./harness/verify.sh`.
