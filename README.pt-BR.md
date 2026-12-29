<div align="center">

<img src="docs/images/icone.png" width="112" alt="Ícone do Keyout: um cadeado com uma chave">

# Keyout

[English](README.md) · **Português**

**Controle parental para Android que funciona 100% no aparelho: sem conta, sem servidor e sem internet.**

[![CI](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
[![Licença MIT](https://img.shields.io/badge/Licen%C3%A7a-MIT-blue)](LICENSE)

[Funcionalidades](#funcionalidades) · [Telas](#telas) · [Com ou sem Device Owner](#com-ou-sem-device-owner) · [Tecnologias](#tecnologias) · [Arquitetura](#arquitetura) · [Como executar](#como-executar) · [Desenvolvimento com IA](#desenvolvimento-com-ia)

</div>

<p align="center">
  <img src="docs/images/pt/blocking.gif" width="320" alt="O tempo do YouTube acaba, o Keyout cobre o vídeo com a tela de senha e a senha do responsável libera mais 15 minutos">
</p>
<p align="center"><sub>O tempo do YouTube acaba, e a senha do responsável libera mais 15 minutos. Gravado no emulador com a proteção básica e levemente acelerado.</sub></p>

## Sobre o projeto

O responsável define quanto tempo cada app pode ser usado por dia. Quando o tempo acaba, o Keyout bloqueia o app
até a meia-noite, e só a senha do responsável libera mais minutos.

Há dois modos de proteção: a **básica**, que funciona em qualquer celular compatível, e a **completa**, que usa o
Device Owner, a API oficial do Android para aparelhos gerenciados. Nenhuma delas usa o serviço de acessibilidade.

## Funcionalidades

- **Limite por app e por dia da semana.** Por exemplo: 2 h na segunda e na quarta, 1 h na terça e na quinta, 3 h na
  sexta e livre no fim de semana.
- **Bloqueio automático** quando o tempo acaba, mantido depois de reiniciar o aparelho.
- **Mais tempo com a senha:** o responsável escolhe quantos minutos liberar, válidos só naquele dia.
- **Histórico de uso** em calendário, com gráfico do mês e o tempo de cada app no dia escolhido.
- **Pesquisa e filtros** na lista de apps, com o resumo do uso de hoje.
- **Suspensão manual** de um app, mesmo sem limite de tempo.
- **Dois modos de proteção,** com ou sem Device Owner.
- **Proteção contra burlas:** senhas erradas seguidas aumentam a espera e, na proteção completa, a data e a hora ficam
  travadas enquanto houver limites, e outros usuários, o convidado e o modo seguro ficam indisponíveis.
- **Saída segura:** o responsável desativa a proteção pelo app, com a senha, e todas as restrições são desfeitas.
- **Tema claro e escuro.**
- **Inglês e português,** conforme o idioma do aparelho.

## Telas

Capturas do app no emulador, com dados de exemplo.

### Claro

<p align="center">
  <img src="docs/images/pt/lock-light.webp" width="24%" alt="Tela que pede a senha para abrir o Keyout">
  <img src="docs/images/pt/apps-light.webp" width="24%" alt="Lista de apps com o resumo do uso de hoje">
  <img src="docs/images/pt/limits-light.webp" width="24%" alt="Apps com limite, um deles com o tempo esgotado">
  <img src="docs/images/pt/schedule-light.webp" width="24%" alt="Editor com um tempo diferente para cada dia da semana">
</p>
<p align="center">
  <img src="docs/images/pt/calendar-light.webp" width="24%" alt="Calendário e gráfico com o tempo de tela de cada dia">
  <img src="docs/images/pt/history-light.webp" width="24%" alt="Tempo de uso de cada app no dia escolhido">
  <img src="docs/images/pt/settings-light.webp" width="24%" alt="Configurações com as permissões e a proteção em uso">
  <img src="docs/images/pt/blocked-light.webp" width="24%" alt="Tela que pede a senha do responsável quando o tempo de um app acaba">
</p>

### Escuro

<p align="center">
  <img src="docs/images/pt/lock-dark.webp" width="24%" alt="Tela que pede a senha para abrir o Keyout (tema escuro)">
  <img src="docs/images/pt/apps-dark.webp" width="24%" alt="Lista de apps com o resumo do uso de hoje (tema escuro)">
  <img src="docs/images/pt/limits-dark.webp" width="24%" alt="Apps com limite, um deles com o tempo esgotado (tema escuro)">
  <img src="docs/images/pt/schedule-dark.webp" width="24%" alt="Editor com um tempo diferente para cada dia da semana (tema escuro)">
</p>
<p align="center">
  <img src="docs/images/pt/calendar-dark.webp" width="24%" alt="Calendário e gráfico com o tempo de tela de cada dia (tema escuro)">
  <img src="docs/images/pt/history-dark.webp" width="24%" alt="Tempo de uso de cada app no dia escolhido (tema escuro)">
  <img src="docs/images/pt/settings-dark.webp" width="24%" alt="Configurações com as permissões e a proteção em uso (tema escuro)">
  <img src="docs/images/pt/blocked-dark.webp" width="24%" alt="Tela que pede a senha do responsável quando o tempo de um app acaba (tema escuro)">
</p>

## Com ou sem Device Owner

O modo é escolhido em **Configurações**, dentro do app.

| | Básica (sem Device Owner) | Completa (com Device Owner) |
|---|---|---|
| Limites por dia da semana e histórico | ✅ | ✅ |
| Mais tempo com a senha | ✅ | ✅ |
| Como bloqueia | O Keyout cobre o app com a tela de senha | O Android suspende o app |
| Continua depois de reiniciar | ✅ | ✅ |
| Impede desinstalar o Keyout | ❌ | ✅ |
| Impede forçar a parada do Keyout | ❌ | ✅ |
| Trava a data e a hora | ❌ | ✅ |
| Bloqueia outros usuários, convidado e modo seguro | ❌ | ✅ |
| Se o acesso ao uso for desligado | Nada é bloqueado | Os apps com limite ficam bloqueados |
| Ativação | Pelo app, com duas permissões | Por `adb`, em um aparelho sem contas |

- **Básica:** para controlar o próprio uso ou testar o app no seu celular. Quem conhece o Android consegue desligá-la.
- **Completa:** para um aparelho só da criança, em que a proteção precisa resistir a tentativas de burlar.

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
| Qualidade | GitHub Actions (com emulador), Android Lint e verificação automática da arquitetura |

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
    ├── devicecontrol    modos de proteção e suspensão de apps
    ├── guardian         senha do responsável
    ├── history          calendário e gráficos
    └── limits           medição, limites e bloqueio
```

### Decisões técnicas

- **O uso vem dos eventos do sistema**, e não de um cronômetro. Se o serviço parar, a contagem recupera o que
  foi usado nesse intervalo.
- **A conferência se adapta ao tempo restante** e só roda com a tela ligada, para poupar bateria.
- **A saída de emergência veio antes das restrições:** toda política aplicada é desfeita ao remover o controle.
- **As mesmas regras nos dois modos:** só a forma de bloquear muda, atrás de uma interface em `domain`.
- **Sem permissão de internet:** o histórico de uso não sai do aparelho. A senha, os limites e o histórico também ficam
  fora dos backups e das transferências do Android.

Mais detalhes em [limites de uso](rag/docs/limites.md), [Device Owner](rag/docs/device-owner.md) e
[interface](rag/docs/interface.md).

## Como executar

### Instalar o app

Baixe o APK da [última versão](https://github.com/antonioBaesso/Keyout/releases/latest) em um celular com Android 11 ou
superior, abra o arquivo e permita a instalação por essa fonte. Depois, crie a senha, anote o código de recuperação e
escolha a [proteção](#proteção-básica).

Para desinstalar, veja [como remover o Keyout](docs/remover.md).

### Compilar o projeto

**Requisitos:** Android Studio compatível com o Android Gradle Plugin 9.5, Android SDK 37.1 e um celular ou emulador
com Android 11 (API 30) ou superior. No celular, ative a depuração USB.

```bash
git clone https://github.com/antonioBaesso/Keyout.git
cd Keyout
./gradlew assembleDebug
adb install -t app/build/outputs/apk/debug/app-debug.apk
```

Abra o app, crie a senha e anote o código de recuperação. Depois, escolha a proteção:

### Proteção básica

1. Em **Configurações**, toque em **Ativar proteção básica**.
2. Permita o **acesso ao uso** e a opção **sobrepor a outros apps**.
3. Na aba **Apps**, defina o tempo de cada app.

Para desligar, use **Desativar proteção**, no fim de **Configurações**.

### Proteção completa

> [!WARNING]
> O Device Owner dá ao app controle sobre o aparelho e só foi testado em emulador. Não use no seu celular principal.

O aparelho não pode ter nenhuma conta adicionada no momento da ativação.

```bash
adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver
```

Depois, permita o **acesso ao uso** em **Configurações**. O passo a passo, incluindo como remover o controle, está em
[device-owner.md](rag/docs/device-owner.md).

### Testes

```bash
./harness/verify.sh    # arquitetura, lint, testes e build
```

Os testes instrumentados rodam só em emulador, como descrito em
[device-owner.md](rag/docs/device-owner.md#teste-instrumentado-só-em-emulador-com-o-device-owner-ativo).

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

Funcional e testado em emulador e em um Samsung Galaxy S25.

Próximos passos:

- [Revisão de acessibilidade com o TalkBack](https://github.com/antonioBaesso/Keyout/issues/9)
- [Testes em aparelhos de outros fabricantes](https://github.com/antonioBaesso/Keyout/issues/10)

## Contribuir

Sugestões e pull requests são bem-vindos. Veja [CONTRIBUTING.md](CONTRIBUTING.md).

## Licença

[MIT](LICENSE)

## Autor

**Antonio Baesso** · [@antonioBaesso](https://github.com/antonioBaesso)
