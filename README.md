<div align="center">

<img src="docs/readme/mas_icon.jpg" alt="MAS app icon" width="128" style="border-radius: 24px;">

# MAS

*A full open-source AI coding workspace, multi-agent IDE, voice assistant, and Linux terminal for Android.*

**Run Antigravity, Claude Code, OpenCode, Codex, DeepSeek Harness, and on-device models alongside a real Termux Linux terminal, code editor, controllable browser, Jarvis voice assistant, and floating animated assistant character — all inside one Android APK.**

[![Platform](https://img.shields.io/badge/Platform-Android%207%2B%20(arm64%20%2F%20x86__64)-3DDC84?style=flat-square&logo=android&logoColor=white)](#building-from-source)
[![Kotlin](https://img.shields.io/badge/UI-Kotlin%20%2B%20Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Go](https://img.shields.io/badge/Bridge-Go%201.26-00ADD8?style=flat-square&logo=go&logoColor=white)](https://go.dev)
[![License](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

<br>

<img src="docs/readme/hero.webp" alt="MAS mobile workspace: code editor, live browser preview, AI chat, Linux terminal and model picker" width="100%">

</div>

---

## Overview

**MAS** (`ai.mas.app`) is an open-source Android AI coding environment built on top of [antigem/antigem](https://github.com/antigem/antigem) (GPLv3), customized with:

- **MAS rebrand & custom visual identity** — obsidian-indigo crystal **M** adaptive launcher icon, matching launch splash, **MAS** wordmark, monochrome notification icon, and updated labels across the app and built-in guide.
- **Tactile UI polish** — lightweight GPU-accelerated spring press animations and subtle haptics across Settings rows, composer action buttons, header buttons, and bottom navigation tabs ([`MasTapMotion.kt`](app/src/main/java/ai/antigem/ui/components/MasTapMotion.kt)) while keeping the familiar layout intact.
- **Live running indicators** —
  - Animated **in-chat background task row** (`BackgroundTaskSpinnerRow`) with rotating arc, task count, and elapsed timer whenever background work is running after a foreground reply finishes.
  - Animated **Sessions drawer loading ring** (`DrawerRunningSpinner`) replacing static status dots (blue ring for active foreground turns, amber ring for background work).
- **Context & thread continuity layer** — [`MasContextOrchestrator.kt`](app/src/main/java/ai/antigem/data/context/MasContextOrchestrator.kt) wired into `GlobalContext`, `ChatViewModel`, and `AgentMemory` (with saved chat history enabled by default).
- **Optional downloadable skills popup** — clean setup dialog ([`OptionalSkillsDialog.kt`](app/src/main/java/ai/antigem/ui/onboarding/OptionalSkillsDialog.kt)) that asks users after environment setup if they want to download the two optional skill archives from [`optional_skills/`](optional_skills/) instead of pre-bundling them in the APK.

---

## Reference Screenshots

<table>
  <tr>
    <td colspan="4" align="center"><b>Multi-Agent Coding & Live Execution</b></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="docs/readme/screens/agent_picker.webp" alt="Agent picker" width="200"><br><sub>Pick your agent</sub></td>
    <td align="center" width="25%"><img src="docs/readme/screens/chat_agent_working.webp" alt="Agent working live" width="200"><br><sub>Live thinking & edits</sub></td>
    <td align="center" width="25%"><img src="docs/readme/screens/chat_agent_summary.webp" alt="Tool cards and summary" width="200"><br><sub>Tool cards & token stats</sub></td>
    <td align="center" width="25%"><img src="docs/readme/screens/model_picker_usage.webp" alt="Model picker and quotas" width="200"><br><sub>Models & usage limits</sub></td>
  </tr>
  <tr>
    <td colspan="4" align="center"><b>Code Editor, Terminal & Built-in Browser</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/readme/screens/code_editor.webp" alt="Code editor" width="200"><br><sub>Code editor</sub></td>
    <td align="center"><img src="docs/readme/screens/terminal_fastfetch.webp" alt="Termux terminal" width="200"><br><sub>Linux terminal</sub></td>
    <td align="center"><img src="docs/readme/screens/browser_live_preview.webp" alt="Built-in browser" width="200"><br><sub>Live browser preview</sub></td>
    <td align="center"><img src="docs/readme/screens/solar_system.webp" alt="Generated app preview" width="200"><br><sub>Built on the phone</sub></td>
  </tr>
  <tr>
    <td colspan="4" align="center"><b>Themes, Settings, MCP & Jarvis</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/readme/screens/themes_light.webp" alt="Themes gallery" width="200"><br><sub>Light & dark themes</sub></td>
    <td align="center"><img src="docs/readme/screens/settings.webp" alt="Settings" width="200"><br><sub>Settings</sub></td>
    <td align="center"><img src="docs/readme/screens/mcp_presets.webp" alt="MCP presets" width="200"><br><sub>One-tap MCP servers</sub></td>
    <td align="center"><img src="docs/readme/screens/jarvis_settings.webp" alt="Jarvis voice assistant" width="200"><br><sub>Jarvis voice settings</sub></td>
  </tr>
</table>

---

## How the App Is Built (Architecture)

MAS runs **entirely on the Android device** over loopback (`127.0.0.1`) with **no proprietary MAS backend server and no analytics/telemetry** (TelemetryDeck was removed in upstream `2.0.8-beta.2`).

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                       MAS Android App (Kotlin / Compose)                     │
│  Chat · IDE · Terminal · Browser (CDP :9222) · Jarvis · Pets · Notes · Teams │
│           Local MCP Host (AndroidLocalBridgeServer @ 127.0.0.1:8767+)        │
└──────────────────────────┬───────────────────────────────┬───────────────────┘
                           │ HTTP / WebSocket              │ gRPC over HTTP/2
                           │ 127.0.0.1:1236 / 1238 / 1240  │ 127.0.0.1:1237+
┌──────────────────────────┴──────────────────────┐   ┌────┴───────────────────┐
│             agy_ide_bridge (Go 1.26)            │   │    Antigravity Hub     │
│   Bundled in APK as .xz · runs in Termux/chroot │├──►│       agy --hub        │
│   Git · Files · Memory · Checkpoints · Plugins  │   │  (Google's agy CLI)    │
│   Supervises all agent CLIs & relays events     │   └────────────────────────┘
└────────┬────────────────┬────────────────┬──────┴───────────┬────────────────┘
         │ NDJSON stdio   │ HTTP + SSE     │ JSON-RPC stdio   │ JSON-RPC + UDS
┌────────┴───────┐ ┌──────┴───────┐ ┌──────┴───────┐ ┌────────┴────────┐
│  Claude Code   │ │   OpenCode   │ │    Codex     │ │ DeepSeek Harness│
│ 1 proc / chat  │ │opencode serve│ │codex app-srv │ │ dsh --profile   │
└────────────────┘ └──────────────┘ └──────────────┘ └─────────────────┘

Optional on-device / companion engines:
• netcap (Go, bundled in debug APK): VPN / root transparent traffic interceptor + API client
• LiteRT-LM: offline GPU/CPU on-device LLM inference inside the Android process
• Ubuntu chroot (rooted devices): native glibc Ubuntu running a static Linux bridge on ports +100
```

### Repository & Gradle Module Structure

| Module / Directory | Language | Responsibility |
| :--- | :--- | :--- |
| `app/` | Kotlin / Jetpack Compose | Main UI, 10 top-level panes, foreground services, overlays, widgets, 14 built-in MCP servers, onboarding, themes |
| `agy_ide_bridge/` | Go `1.26.12` | Local HTTP/WebSocket bridge supervising agent CLIs, Git, filesystem, storage analyzer, checkpoints, memory, plugins, skills |
| `netcap/` | Go `1.26.12` | Standalone Network Interceptor engine (gVisor TUN / transparent proxy, rules, `goja` scripts, SQLite flow store, Postman-like API client) |
| `chat-models/` | Kotlin | Shared serializable DTOs (`AgentKind`, conversations, messages, tool calls, quotas) |
| `chat-engine/` | Kotlin | Platform-independent trajectory/chat parsing, inline media cache, power policies |
| `pet-engine/` | Kotlin / Compose | Vector pet simulation and 8 built-in animated characters |
| `wire-proto/` | Kotlin / Wire | Generated gRPC/Protobuf clients for Antigravity (`LanguageServerService.proto`, `Voice.proto`) |
| `i18n-core/` | Kotlin | Zero-overhead table-driven localization runtime generated from `app/src/main/assets/i18n/en.json` |
| `termux-terminal-emulator-build/` | Java / NDK C | Compiles `libtermux.so` PTY backend with 16 KB ELF page alignment |
| `termux-am-build/` | Java | Compiles standalone `am.apk` bound to the custom `applicationId` (`ai.mas.app`) |
| `optional_skills/` | ZIP archives | Optional skills hosted separately on GitHub (not bundled in the APK) |

---

## How Antigravity & Other Coding Agents Work in MAS

Each agent runs its **real CLI binary** inside the app's Linux environment (Termux without root/proot, rooted Ubuntu chroot, your own VPS over SSH tunnel, or a paired PC). MAS parses each CLI's structured output into native chat cards, diffs, approvals, subagents, and token stats:

| Agent | Runtime Process | Bridge Protocol | Key Details |
| :--- | :--- | :--- | :--- |
| **Antigravity (`agy`)** | `agy --hub --hub-port=<port>` | gRPC over HTTP/2 + WebSocket | Live quotas, multi-account switching, cloud agent previews, live bidirectional Voice Calls (`Voice.proto`), optional `--no-telemetry` proxy blocking Clearcut uploads (`play.googleapis.com`). Security token header (`x-ag<token>_9qx`) is patched in place on Linux/Android. |
| **Claude Code (`claude`)** | One `claude` process per chat | NDJSON (`stream-json`) over stdio | Supports Claude plan, Console API, or Anthropic-compatible endpoints (OpenRouter, DeepSeek, Kimi, GLM). Handles thinking, fast mode, approvals, rewind/fork, memory, and subagents. |
| **OpenCode (`opencode`)** | One shared `opencode serve` | HTTP + SSE proxy on random loopback port | Runs 200+ providers, free models, or local **Ollama / LM Studio** endpoints. Bridge injects random server password per request; Android runs via bundled glibc loader. |
| **Codex (`codex`)** | One shared `codex app-server` | JSON-RPC over stdio | Plan mode, `/review`, reasoning effort, queued follow-ups, WebRTC voice route, ChatGPT login or custom OpenAI-compatible API endpoint. |
| **DeepSeek Harness (`dsh`)** | One shared `dsh --profile sdk` | JSON-RPC 2.0 + Unix socket | Uses Termux Node.js + JS shims for native deps on arm64. Supports 24 built-in provider presets or custom OpenAI/Anthropic/Gemini endpoints. |
| **On-Device Models** | In-process **LiteRT-LM** | Direct Kotlin API (`.so` downloaded on demand) | Fully offline GPU/CPU inference (e.g., Gemma 4, Qwen 2.5, Gemma 3n) with KV-cache slots and thinking stream. |

### Built-In MCP Servers (Exposed Locally on `127.0.0.1`)

Every agent can connect to MAS's local MCP endpoints (authenticated by `X-Device-Id`):
`/browser` (`browser_mcp`), `/terminal` (`terminal_mcp`), `/android` (`android_automation_mcp` via Accessibility / ADB / Shizuku / Root), `/notes` (`notes_mcp`), `/jarvis` (`jarvis_mcp`), `/theme` (`theme_mcp`), `/language` (`language_mcp`), `/pet` (`pet_mcp`), `/mini_app_developer`, `/extension_developer`, `/team` (`team_mcp`), `/network` (`network_mcp` via `netcap`), `/google_flow`, and stdio `rea-mcp`.

---

## Jarvis — Hands-Free Voice Assistant

**Jarvis** lets you control the entire MAS workspace by voice — even with the screen off or while using other apps:

- **Foreground microphone service & Quick Settings tile** (`JarvisService`, `JarvisTileService`, `JarvisTalkActivity`) for wake-phrase activation, push-to-talk, or headset button triggers.
- **Floating voice orb** (`JarvisFloating` overlay) that stays accessible over any app, showing listening, thinking, speaking, and waiting states.
- **110+ MCP tools (`jarvis_mcp`)** — Jarvis can open/manage chats, dispatch background tasks to agents, inspect the IDE/Git/GitHub/GitLab, coordinate **Teams**, read/adjust settings, check timers, and speak approvals aloud.
- **Flexible voice engines** — offline Android `SpeechRecognizer` / Android TTS by default, or optional OpenAI, Google Cloud TTS, Fish Audio, ElevenLabs, or any custom OpenAI-compatible TTS endpoint.
- **Dedicated 10-area settings** — Agent, Setup, Personality, Waking, Listening & sending, Voice output, Manager & tasks, Approvals, Screen & look, and Jarvis chat.

---

## Special Feature: Floating On-Screen Character (Assistant Pets)

MAS includes an animated **on-screen assistant character** (**Gemmy** and friends) powered by the `:pet-engine` Compose vector engine and custom sprite packs:

- **Floats over other apps** (`PetFloating` using `SYSTEM_ALERT_WINDOW`) — keeps watch while you switch between apps, browse, or lock/unlock your phone.
- **Live agent status at a glance** — reacts dynamically when chats are working, need approval, finish, hit an error, or sit idle; tapping opens the floating chat directly.
- **8 built-in vector characters** — **Gemmy**, **Kitsu**, **Frost**, **Beep**, **Mochi**, **Cinder**, **Mist**, and **Lotl** — each with idle/move/reaction animations (wave, dance, hop, spin, eat, yawn, happy, surprised, love, angry, dizzy).
- **Custom Pet Store & MCP (`pet_mcp`)** — import sprite-sheet ZIP packs, preview actions, tune FPS/size/behavior/power settings, or let agents create and control pets directly.
- **Always-on persistence** — comes back automatically after Android reclaims the app or reboots (when enabled), with an explicit **Exit** action to hide it anytime.

---

## Optional Downloadable Skills

The two video editing skill archives in [`optional_skills/`](optional_skills/) are **not pre-bundled inside the APK**:

- `optional_skills/ai-video-editor.zip`
- `optional_skills/ROBLOX_VIDEO_AUTOMATION_SKILL.zip`

During first-time setup (immediately after local Linux environment setup completes), MAS displays a popup dialog asking if you would like to download either or both skills directly from this repository into your local skills folders. You can also skip them and install manually later.

---

## Other Core Features

- **Code Editor & Git** — Sora Editor with TextMate highlighting, multi-tab editing, project search/replace, diff viewer, GitHub & GitLab (including self-hosted) integration.
- **Linux Terminal & Desktop** — Full Termux PTY/tmux shell, repeating virtual extra keys, custom fonts/colors, optional rooted Ubuntu chroot, and X11 desktop (XFCE/LXQt via companion Termux:X11).
- **Built-in Browser** — Multi-tab WebView browser, Eruda DevTools, Chrome-compatible Node.js extension host, background media playback, and CDP endpoint (`127.0.0.1:9222`) for Playwright/Puppeteer.
- **Teams** — Multi-agent group chats where named AI members have distinct roles, memories, models, routines, tasks, and approval inboxes.
- **Private Space** — Zero-knowledge encrypted vault (`AES-256-GCM`, `Argon2id`, `FLAG_SECURE`, Keystore biometrics, TOTP 2FA codes) hidden from AI agents.
- **Mini Apps (`.agapp`)** — Sandboxed installable mini apps with multi-task windows, alarms, notifications, storage, and guarded MCP access.
- **Network Interceptor & Virtual Screen** — Per-app VPN/root capture, breakpoints, JS scripting, API testing client, and an invisible secondary virtual display for Android app automation.
- **Android Development & REA** — On-phone builders for Kotlin/Compose, Flutter, and React Native, plus optional REA reverse-engineering MCP integration.
- **44 Built-In Themes & Custom Languages** — Light/dark themes with procedural or custom photo wallpapers, blur/glass effects, custom fonts, and downloadable language packs.

---

## Permissions & Safety

- **No analytics / no hidden backend** — everything stays on-device unless you explicitly connect an AI provider, remote server, or download optional assets.
- **Signature-protected IPC** — `TermuxService`, `TermuxApiReceiver`, and `TermuxOpen*` require `${applicationId}.permission.RUN_COMMAND` / `.API` (`protectionLevel="signature"`).
- **Empty Device Admin** — `device_admin_policies.xml` declares `<uses-policies />` strictly as an optional accidental-uninstall shield.
- **Scoped FileProvider** — private folders (`shared_prefs`, `databases`, `app_webview`) are excluded from sharing.
- **Signed deep links & `allowBackup="false"`** — prevents external apps from forging commands and keeps credentials out of cloud backups.
- **Note for distribution:** Because Termux execution, VPN capture, accessibility automation, and all-files access require `targetSdk=28` and special Android permissions, this app is intended for **direct APK sideloading** rather than Google Play.

---

## Building from Source

### Requirements
- **JDK 21**
- **Android SDK** (API `37` / `37.0` / `37.2`, Build-Tools `36.0.0` / `37.0.0`)
- **Android NDK** `27.1.12297006`
- **Go** `1.26.12` or newer
- `xz` utility

### Build Steps

```bash
git clone https://github.com/manojm642009-c/MAS.git
cd MAS
git submodule update --init --depth 1 termux-am termux-terminal-emulator

# Create local.properties pointing to your Android SDK
echo "sdk.dir=/path/to/android-sdk" > local.properties

# Build the arm64 MAS APK (bundles Go bridge, Ubuntu chroot bridge, netcap, and am.apk)
./gradlew :app:assembleDebug \
  -PappId=ai.mas.app \
  -PappName="MAS" \
  -Pnetcap=bundle \
  -Pchroot=true
```

Output APK: `app/build/outputs/apk/debug/antiGem-chroot-debug.apk`

> **Package ID rule:** Termux path relocation rewrites `com.termux` byte-for-byte in binaries, so any custom `-PappId` must be **exactly 10 ASCII characters** including dots (e.g., `ai.mas.app`).

---

## Attribution & License

MAS is built upon the open-source [antigem/antigem](https://github.com/antigem/antigem) project (Copyright © 2026 Santosh Kurmi) and includes UI adaptations referenced from [Mangi-11/Eta](https://github.com/Mangi-11/Eta).

Licensed under the **[GNU General Public License v3.0](LICENSE)** (GPLv3).
