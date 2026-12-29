<div align="center">

<img src="docs/images/icone.png" width="112" alt="Keyout icon: a padlock with a key">

# Keyout

**English** · [Português](README.pt-BR.md)

**Parental control for Android that runs 100% on the device: no account, no server, no internet.**

[![CI](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/antonioBaesso/Keyout/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
[![MIT License](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

[Features](#features) · [Screens](#screens) · [With or without Device Owner](#with-or-without-device-owner) · [Tech stack](#tech-stack) · [Architecture](#architecture) · [Getting started](#getting-started) · [Built with AI](#built-with-ai)

</div>

<p align="center">
  <img src="docs/images/en/blocking.gif" width="320" alt="YouTube runs out of time, Keyout covers the video with the password screen, and the parent password allows 15 more minutes">
</p>
<p align="center"><sub>YouTube runs out of time, and the parent password allows 15 more minutes. Recorded on the emulator with basic protection, slightly sped up.</sub></p>

## About

A parent sets how long each app can be used per day. When time runs out, Keyout blocks the app until midnight, and
only the parent password allows more minutes.

There are two protection modes: **basic**, which works on any compatible phone, and **full**, which uses Device Owner,
Android's official API for managed devices. Neither uses the accessibility service.

## Features

- **Limits per app and per day of the week.** For example: 2 h on Monday and Wednesday, 1 h on Tuesday and Thursday,
  3 h on Friday, and free on weekends.
- **Automatic blocking** when time runs out, which persists after a reboot.
- **More time with the password:** the parent chooses how many minutes to allow, for that day only.
- **Usage history** in a calendar, with a monthly chart and the time spent on each app on the selected day.
- **Search and filters** in the app list, with a summary of today's usage.
- **Manual suspension** of any app, even without a time limit.
- **Two protection modes,** with or without Device Owner.
- **Tamper resistance:** repeated wrong passwords increase the wait and, in full protection, date and time stay locked
  while any limit exists, and other users, guest mode and safe mode are unavailable.
- **Safe exit:** the parent turns protection off in the app, with the password, and every restriction is undone.
- **Light and dark themes.**
- **English and Portuguese,** following the device language.

## Screens

Screenshots of the app on the emulator, with sample data.

### Light

<p align="center">
  <img src="docs/images/en/lock-light.webp" width="24%" alt="Password screen that opens Keyout">
  <img src="docs/images/en/apps-light.webp" width="24%" alt="App list with today’s usage summary">
  <img src="docs/images/en/limits-light.webp" width="24%" alt="Apps with a limit, one of them out of time">
  <img src="docs/images/en/schedule-light.webp" width="24%" alt="Editor with a different time for each day of the week">
</p>
<p align="center">
  <img src="docs/images/en/calendar-light.webp" width="24%" alt="Calendar and chart with the screen time of each day">
  <img src="docs/images/en/history-light.webp" width="24%" alt="Time spent on each app on the selected day">
  <img src="docs/images/en/settings-light.webp" width="24%" alt="Settings with the permissions and the protection in use">
  <img src="docs/images/en/blocked-light.webp" width="24%" alt="Screen asking for the parent password when an app runs out of time">
</p>

### Dark

<p align="center">
  <img src="docs/images/en/lock-dark.webp" width="24%" alt="Password screen that opens Keyout (dark theme)">
  <img src="docs/images/en/apps-dark.webp" width="24%" alt="App list with today’s usage summary (dark theme)">
  <img src="docs/images/en/limits-dark.webp" width="24%" alt="Apps with a limit, one of them out of time (dark theme)">
  <img src="docs/images/en/schedule-dark.webp" width="24%" alt="Editor with a different time for each day of the week (dark theme)">
</p>
<p align="center">
  <img src="docs/images/en/calendar-dark.webp" width="24%" alt="Calendar and chart with the screen time of each day (dark theme)">
  <img src="docs/images/en/history-dark.webp" width="24%" alt="Time spent on each app on the selected day (dark theme)">
  <img src="docs/images/en/settings-dark.webp" width="24%" alt="Settings with the permissions and the protection in use (dark theme)">
  <img src="docs/images/en/blocked-dark.webp" width="24%" alt="Screen asking for the parent password when an app runs out of time (dark theme)">
</p>

## With or without Device Owner

The mode is chosen in **Settings**, inside the app.

| | Basic (without Device Owner) | Full (with Device Owner) |
|---|---|---|
| Limits per day of the week and history | ✅ | ✅ |
| More time with the password | ✅ | ✅ |
| How it blocks | Keyout covers the app with the password screen | Android suspends the app |
| Persists after a reboot | ✅ | ✅ |
| Prevents uninstalling Keyout | ❌ | ✅ |
| Prevents force-stopping Keyout | ❌ | ✅ |
| Locks date and time | ❌ | ✅ |
| Blocks other users, guest mode and safe mode | ❌ | ✅ |
| If usage access is turned off | Nothing is blocked | Apps with a limit stay blocked |
| Activation | In the app, with two permissions | Through `adb`, on a device with no accounts |

- **Basic:** to manage your own usage or try the app on your phone. Someone who knows Android can turn it off.
- **Full:** for a device used only by the child, where protection must resist attempts to bypass it.

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin, Coroutines and Flow |
| UI | Jetpack Compose and Material 3 |
| Architecture | MVVM with `ui`, `domain` and `data` layers |
| Dependency injection | Hilt |
| Database | Room, with migrations and versioned schemas |
| Android APIs | `DevicePolicyManager`, `UsageStatsManager` and a foreground service |
| Security | PBKDF2 with a random salt for the password |
| Testing | JUnit, `kotlinx-coroutines-test` and instrumented tests |
| Quality | GitHub Actions (including an emulator), Android Lint and an automated architecture check |

## Architecture

```mermaid
flowchart LR
    ui["ui<br/>Compose + ViewModel"] --> domain["domain<br/>rules in pure Kotlin"]
    data["data<br/>Room + Android APIs"] --> domain
```

The rules live in `domain`, with no Android dependency, and are tested without an emulator. The
[`check_arch.py`](harness/check_arch.py) script rejects any import that breaks this separation.

```text
app/src/main/java/br/com/antoniobaesso/keyout/
├── core/ui              theme and shared components
├── di                   Hilt modules
└── feature
    ├── devicecontrol    protection modes and app suspension
    ├── guardian         parent password
    ├── history          calendar and charts
    └── limits           measuring, limits and blocking
```

### Technical decisions

- **Usage comes from system events**, not from a stopwatch. If the service stops, the count recovers what was used in
  the meantime.
- **Checks adapt to the remaining time** and only run while the screen is on, to save battery.
- **The emergency exit came before the restrictions:** every applied policy is undone when control is removed.
- **Same rules in both modes:** only the way of blocking changes, behind an interface in `domain`.
- **No internet permission:** the usage history never leaves the device. The password, limits and history are also
  excluded from Android backups and device transfers.

More details, in Portuguese: [usage limits](rag/docs/limites.md), [Device Owner](rag/docs/device-owner.md) and
[interface](rag/docs/interface.md).

## Getting started

### Install the app

Download the APK from the [latest release](https://github.com/antonioBaesso/Keyout/releases/latest) on a phone running
Android 11 or higher, open it, and allow installing from that source. Then create the password, write down the recovery
code and choose the [protection](#basic-protection).

To uninstall, see [how to remove Keyout](docs/removing.md).

### Build from source

**Requirements:** an Android Studio version compatible with Android Gradle Plugin 9.5, Android SDK 37.1, and a phone or
emulator running Android 11 (API 30) or higher. On a phone, turn on USB debugging.

```bash
git clone https://github.com/antonioBaesso/Keyout.git
cd Keyout
./gradlew assembleDebug
adb install -t app/build/outputs/apk/debug/app-debug.apk
```

Open the app, create the password and write down the recovery code. Then choose the protection:

### Basic protection

1. In **Settings**, tap **Turn on basic protection**.
2. Allow **usage access** and **display over other apps**.
3. In the **Apps** tab, set the time for each app.

To turn it off, use **Turn off protection**, at the bottom of **Settings**.

### Full protection

> [!WARNING]
> Device Owner gives the app control over the device and has only been tested on an emulator. Don't use it on your main
> phone.

The device can't have any account added when you activate it.

```bash
adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver
```

Then allow **usage access** in **Settings**. The full walkthrough, including how to remove control, is in
[device-owner.md](rag/docs/device-owner.md) (in Portuguese).

### Tests

```bash
./harness/verify.sh    # architecture, lint, tests and build
```

Instrumented tests run only on an emulator, as described in
[device-owner.md](rag/docs/device-owner.md#teste-instrumentado-só-em-emulador-com-o-device-owner-ativo).

## Built with AI

Keyout was developed with [Claude Code](https://claude.com/claude-code), in a process with automated checks:

- **Searchable documentation:** a local MCP server ([`rag.py`](rag/rag.py)) searches the project specs before any code
  is written.
- **Quality gate:** a task is only done when architecture, lint, tests and build pass.
- **Guardrails:** hooks block risky actions, such as deleting tests or using `adb` outside the emulator.
- **Dedicated review:** a [reviewer agent](.claude/agents/revisor-arquitetura.md) looks for architecture and security
  flaws.

The process rules are in [CLAUDE.md](CLAUDE.md) (in Portuguese).

## Project status

Working, and tested on an emulator and on a Samsung Galaxy S25.

Roadmap:

- [Accessibility review with TalkBack](https://github.com/antonioBaesso/Keyout/issues/9)
- [Testing on devices from other manufacturers](https://github.com/antonioBaesso/Keyout/issues/10)

## Contributing

Suggestions and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) (in Portuguese).

## License

[MIT](LICENSE)

## Author

**Antonio Baesso** · [@antonioBaesso](https://github.com/antonioBaesso)
