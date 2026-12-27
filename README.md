<div align="center">

<img src="docs/images/icone.png" width="112" alt="Ícone do Keyout: um cadeado com uma chave">

# Keyout

**Controle parental para Android que funciona 100% no aparelho: sem conta, sem servidor e sem internet.**

[![CI](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)

[Funcionalidades](#funcionalidades) · [Tecnologias](#tecnologias) · [Arquitetura](#arquitetura) · [Como executar](#como-executar) · [Desenvolvimento com IA](#desenvolvimento-com-ia)

</div>

<p align="center">
  <img src="docs/images/apps.webp" width="24%" alt="Lista de apps com o tempo usado hoje e o limite de cada um">
  <img src="docs/images/limite-por-dia.webp" width="24%" alt="Editor com um tempo diferente para cada grupo de dias da semana">
  <img src="docs/images/calendario.webp" width="24%" alt="Calendário com o tempo de tela de cada dia e gráfico de barras">
  <img src="docs/images/bloqueio.webp" width="24%" alt="Tela que pede a senha do responsável quando o tempo de um app acaba">
</p>

## Sobre o projeto

O responsável define quanto tempo cada app pode ser usado por dia. Quando o tempo acaba, o Keyout suspende o app
até a meia-noite, e só a senha do responsável libera mais minutos.

O bloqueio usa o modo **Device Owner**, a API oficial do Android para aparelhos gerenciados. Por isso não depende do
serviço de acessibilidade, e o Android não deixa desinstalar o app enquanto o controle está ativo.

## Funcionalidades

- **Limite por app e por dia da semana.** Por exemplo: 2 h na segunda e na quarta, 1 h na terça e na quinta, 3 h na
  sexta e livre no fim de semana.
- **Bloqueio automático** quando o tempo acaba, mantido depois de reiniciar o aparelho.
- **Mais tempo com a senha:** o responsável escolhe quantos minutos liberar, válidos só naquele dia.
- **Histórico de uso** em calendário, com gráfico do mês e o tempo de cada app no dia escolhido.
- **Pesquisa e filtros** na lista de apps, com o resumo do uso de hoje.
- **Suspensão manual** de um app, mesmo sem limite de tempo.
- **Proteção contra burlas:** a data e a hora ficam travadas enquanto houver limites, e senhas erradas seguidas
  aumentam a espera.
- **Saída segura:** o responsável remove o controle pelo app, e todas as restrições são desfeitas.
- **Tema claro e escuro.**

<p align="center">
  <img src="docs/images/historico-por-app.webp" width="24%" alt="Tempo de uso de cada app no dia escolhido">
  <img src="docs/images/configuracoes.webp" width="24%" alt="Configurações com permissões e proteção">
  <img src="docs/images/apps-escuro.webp" width="24%" alt="Lista de apps no tema escuro">
  <img src="docs/images/calendario-escuro.webp" width="24%" alt="Histórico no tema escuro">
</p>
<p align="center"><sub>Capturas do app em um emulador, com dados de exemplo.</sub></p>

## Tecnologias

| Área | Tecnologia |
|---|---|
| Linguagem | Kotlin, Coroutines e Flow |
| Interface | Jetpack Compose e Material 3 |
| Arquitetura | MVVM com camadas `ui`, `domain` e `data` |
| Injeção de dependência | Hilt |
| Banco de dados | Room, com migrações e esquemas versionados |
| APIs do Android | `DevicePolicyManager`, `UsageStatsManager` e serviço em primeiro plano |
| Segurança | PBKDF2 com salt aleatório para a senha |
| Testes | JUnit, `kotlinx-coroutines-test` e testes instrumentados |
| Qualidade | GitHub Actions, Android Lint e verificação automática da arquitetura |

## Arquitetura

```mermaid
flowchart LR
    ui["ui<br/>Compose + ViewModel"] --> domain["domain<br/>regras em Kotlin puro"]
    data["data<br/>Room + APIs do Android"] --> domain
```

As regras ficam em `domain`, sem dependência do Android, e são testadas sem emulador. O script
[`check_arch.py`](harness/check_arch.py) reprova qualquer import que quebre essa separação.

```text
app/src/main/java/br/com/antoniobaesso/keyout/
├── core/ui              tema e componentes compartilhados
├── di                   módulos do Hilt
└── feature
    ├── devicecontrol    suspensão de apps e Device Owner
    ├── guardian         senha do responsável
    ├── history          calendário e gráficos
    └── limits           medição, limites e bloqueio
```

### Decisões técnicas

- **O uso vem dos eventos do sistema**, e não de um cronômetro. Se o serviço parar, a contagem recupera o que
  foi usado nesse intervalo.
- **A conferência se adapta ao tempo restante** e só roda com a tela ligada, para poupar bateria.
- **A saída de emergência veio antes das restrições:** toda política aplicada é desfeita ao remover o controle.
- **Sem permissão de internet:** o histórico de uso não sai do aparelho.

Mais detalhes em [limites de uso](rag/docs/limites.md), [Device Owner](rag/docs/device-owner.md) e
[interface](rag/docs/interface.md).

## Como executar

**Requisitos:** Android Studio compatível com o Android Gradle Plugin 9.5, Android SDK 37.1 e um emulador com
Android 11 (API 30) ou superior, sem nenhuma conta adicionada.

> [!WARNING]
> Ative o Device Owner só em um emulador ou aparelho de teste: ele dá ao app controle sobre o aparelho.

```bash
git clone https://github.com/antonioBaesso/Keyout.git
cd Keyout
./gradlew assembleDebug
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver
```

Depois, abra o app, crie a senha e permita o acesso ao uso em **Configurações**. O passo a passo, incluindo como
remover o controle, está em [device-owner.md](rag/docs/device-owner.md).

### Testes

```bash
./harness/verify.sh                    # arquitetura, lint, testes e build
./gradlew connectedDebugAndroidTest    # testes no emulador
```

## Desenvolvimento com IA

O Keyout foi desenvolvido com o [Claude Code](https://claude.com/claude-code), em um processo com verificações
automáticas:

- **Documentação consultável:** um servidor MCP local ([`rag.py`](rag/rag.py)) busca nas especificações do projeto
  antes de escrever código.
- **Portão de qualidade:** a tarefa só termina quando arquitetura, lint, testes e build passam.
- **Proteções:** *hooks* bloqueiam ações arriscadas, como apagar testes ou usar `adb` fora do emulador.
- **Revisão dedicada:** um [agente revisor](.claude/agents/revisor-arquitetura.md) procura falhas de arquitetura e de
  segurança.

As regras do processo estão em [CLAUDE.md](CLAUDE.md).

## Situação do projeto

Funcional e testado em emulador. Próximos passos: testes em aparelhos físicos de diferentes fabricantes e revisão de
acessibilidade com o TalkBack.

## Contribuir

Sugestões e pull requests são bem-vindos. Veja [CONTRIBUTING.md](CONTRIBUTING.md).

## Autor

**Antonio Baesso** · [@antonioBaesso](https://github.com/antonioBaesso)
