# Arquitetura MVVM

## Camadas
ui (Compose + ViewModel) -> domain (modelos, repositórios, casos de uso) <- data (Retrofit, Room).

## Estado no ViewModel
O ViewModel expõe um único StateFlow de UiState imutável e recebe eventos por funções.
A tela coleta com collectAsStateWithLifecycle. O ViewModel não guarda Context nem referência à view.

```kotlin
data class ItemsUiState(val loading: Boolean = false, val items: List<Item> = emptyList(), val error: String? = null)

@HiltViewModel
class ItemsViewModel @Inject constructor(private val repository: ItemRepository) : ViewModel() {
    private val _state = MutableStateFlow(ItemsUiState())
    val state = _state.asStateFlow()

    fun load() = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null) }
        try {
            val items = repository.items()
            _state.update { it.copy(loading = false, items = items) }
        } catch (e: IOException) {
            _state.update { it.copy(loading = false, error = "Sem conexão") }
        }
    }
}
```

## Microsserviços
Os microsserviços ficam no backend. O app fala somente com o API gateway, usando os contratos em contracts/.
