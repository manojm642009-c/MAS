<p align="center">
  <img src="docs/mas_media/mas_hero.jpg" alt="MAS — Android AI Coding Studio & Multi-Agent Workspace" width="100%" />
</p>

<h1 align="center">MAS</h1>

<p align="center">
  <strong>Your pocket AI coding studio, Linux shell, voice assistant, and floating screen companion — all running directly on Android.</strong>
</p>

<p align="center">
  <a href="https://github.com/manojm642009-c/MAS/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK-6366F1?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK" />
  </a>
  <a href="#how-it-works">
    <img src="https://img.shields.io/badge/Architecture-Local--First%20Bridge-06B6D4?style=for-the-badge" alt="Local-First Bridge" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPLv3-22C55E?style=for-the-badge" alt="GPLv3 License" />
  </a>
</p>

---

## What Is MAS?

**MAS** (`ai.mas.app`) turns an Android phone into a full local-first AI developer workspace. No hosted MAS backend, no analytics trackers, and no forced cloud relay — every agent process, terminal session, browser tab, and local MCP tool talks strictly over `127.0.0.1` right on your device.

You can code with **Antigravity**, **Claude Code**, **OpenCode**, **Codex**, **DeepSeek Harness**, or **offline on-device models**, talk hands-free through **Jarvis**, and keep a live animated **on-screen assistant character** floating above your apps to track active work.

### Download the APK

Grab the ready-to-install ARM64 build directly from **[GitHub Releases](https://github.com/manojm642009-c/MAS/releases/latest)** (`MAS-v3-skills-popup-arm64-debug.apk`).

> Because MAS runs a real Termux Linux userland, overlays, VPN inspection, and optional automation tools, it targets API `28` and is distributed as a direct sideload APK rather than via Google Play.

---

## Inside the App

Real captures from MAS running on Android:

<p align="center">
  <table>
    <tr>
      <td align="center" width="50%">
        <img src="docs/mas_media/mas_chat_preview.jpg" alt="MAS active chat with live spinner and floating companion" width="310" />
        <br />
        <sub><b>Live Agent Chat</b> — background tool progress, active <i>Stewing…</i> spinner, quota readout, voice mode &amp; floating companion</sub>
      </td>
      <td align="center" width="50%">
        <img src="docs/mas_media/mas_drawer_preview.jpg" alt="MAS sessions drawer with Mini Apps, Accounts and floating pet" width="310" />
        <br />
        <sub><b>Sessions Drawer</b> — quick access to Mini Apps, Accounts, searchable chat history, active status indicator &amp; floating companion</sub>
      </td>
    </tr>
  </table>
</p>

### What's Custom in This MAS Build

| Area | What Changed |
| :--- | :--- |
| **Brand & Identity** | Rebranded as **MAS** (`ai.mas.app`) with a custom obsidian-indigo crystal **M** launcher icon, launch splash wordmark, monochrome notification icon, `Downloads/MAS` export folder, and `MAS` APK naming. |
| **Motion & Feel** | Lightweight GPU-accelerated spring tap animations and soft haptics (`MasTapMotion.kt`) across composer buttons, navigation tabs, header actions, and Settings rows. |
| **Live Task Spinners** | Animated in-chat background spinner row (`BackgroundTaskSpinnerRow`) plus animated Sessions drawer activity rings (`DrawerRunningSpinner`) for foreground and background runs. |
| **Context Continuity** | Lightweight local continuity layer (`MasContextOrchestrator.kt`) connected to `GlobalContext`, `ChatViewModel`, and `AgentMemory` (chat history saving enabled by default). |
| **Optional Skills Setup** | Clean post-setup prompt (`OptionalSkillsDialog.kt`) offering optional skill downloads from this repo instead of inflating the APK. |

---

## How It Works

MAS keeps all heavy work inside the phone using a three-layer local setup:

```mermaid
flowchart TB
    subgraph UI["MAS Android App (Kotlin + Jetpack Compose)"]
        Chat["Multi-Agent Chat & Threads"]
        Tools["IDE · Browser (CDP :9222) · Terminal · Notes · Teams"]
        Overlays["Jarvis Voice Orb · Floating Assistant Pet"]
        MCP["Local MCP Host (127.0.0.1:8767+)"]
    end

    subgraph Bridge["Go 1.26 Local Bridge (agy_ide_bridge)"]
        Hub["HTTP / WebSocket Router (:1236 / :1238 / :1240)"]
        Sup["Process Supervisor · Git · Files · Checkpoints · Skills"]
    end

    subgraph Agents["Agent CLIs & On-Device Engines"]
        AGY["Antigravity (agy --hub · gRPC)"]
        CL["Claude Code (NDJSON stdio)"]
        OC["OpenCode (HTTP + SSE)"]
        CX["Codex (JSON-RPC stdio)"]
        DS["DeepSeek Harness (JSON-RPC + UDS)"]
        LM["LiteRT-LM (In-Process Offline Models)"]
    end

    UI <-->|Loopback HTTP / WS| Bridge
    UI <-->|gRPC over HTTP/2| AGY
    Bridge <--> AGY
    Bridge <--> CL
    Bridge <--> OC
    Bridge <--> CX
    Bridge <--> DS
    UI <-->|Direct Kotlin API| LM
```

### Multi-Agent Support Under the Hood

Every supported coding agent runs its **real runtime** inside MAS's embedded Linux space (rootless Termux, rooted Ubuntu chroot, or your own remote host over SSH):

- **Antigravity (`agy`)** — Runs `agy --hub` over gRPC/HTTP2 + WebSocket with live quota display, multi-account switching, live voice calls (`Voice.proto`), and an optional `--no-telemetry` proxy flag.
- **Claude Code (`claude`)** — One isolated process per conversation over NDJSON (`stream-json`), supporting plans, Console API, or compatible gateways (OpenRouter, DeepSeek, Kimi, GLM).
- **OpenCode (`opencode`)** — Shared `opencode serve` proxy with per-request password protection, connecting 200+ providers or local Ollama / LM Studio servers.
- **Codex (`codex`)** — Shared `codex app-server` over JSON-RPC with plan mode, `/review`, reasoning effort controls, and ChatGPT or OpenAI-compatible login.
- **DeepSeek Harness (`dsh`)** — Runs via Termux Node.js + Unix socket with 24 provider presets or custom endpoints.
- **Offline LiteRT-LM** — Runs quantized models (e.g., Gemma / Qwen) directly inside the Android process with GPU/CPU acceleration when offline.

### Local MCP Endpoints

Connected agents can call built-in MCP servers exposed locally on `127.0.0.1` (protected by `X-Device-Id`):
`/browser`, `/terminal`, `/android` (Accessibility / ADB / Shizuku / Root), `/notes`, `/jarvis`, `/theme`, `/language`, `/pet`, `/team`, `/network`, `/mini_app_developer`, `/extension_developer`, `/google_flow`, and stdio `rea-mcp`.

---

## Signature Features: Jarvis & Floating Assistant Character

<p align="center">
  <img src="docs/mas_media/mas_voice_pet.jpg" alt="Jarvis Voice Assistant and Floating On-Screen Character" width="100%" />
</p>

### 1. Jarvis — Hands-Free Voice Control

Jarvis turns the entire MAS studio into a voice-driven workspace that works even while you're in another app or your screen is locked:

- **Always-ready triggers** — foreground mic service (`JarvisService`), Quick Settings tile (`JarvisTileService`), wake phrase, push-to-talk, and headset button support.
- **Floating voice orb** — clean overlay showing live *listening*, *thinking*, *speaking*, and *waiting* states over any screen.
- **110+ MCP actions** — start/switch chats, delegate background work, query Git/GitHub/GitLab, coordinate agent Teams, handle timers, and confirm approvals by voice.
- **Bring your own voice** — offline Android SpeechRecognizer & TTS out of the box, or switch to OpenAI, ElevenLabs, Fish Audio, Google Cloud TTS, or any compatible TTS endpoint.

### 2. Floating On-Screen Character (Assistant Pets)

A standout feature of MAS is its **live animated character hovering directly over your screen** (powered by `:pet-engine` and Android overlay windows):

- **Stays with you across apps** — floats cleanly while you browse, switch chats, or wait for builds; tap it anytime to open the compact floating chat.
- **Visual status reactions** — reacts automatically as agents work, wait for approval, complete tasks, hit errors, or go idle.
- **8 built-in animated characters** — **Gemmy**, **Kitsu**, **Frost**, **Beep**, **Mochi**, **Cinder**, **Mist**, and **Lotl**, with playful animations (wave, hop, dance, spin, happy, surprised, yawn, love, angry, dizzy).
- **Customizable & scriptable** — import custom sprite-sheet ZIP packs, adjust size/FPS/behavior, or drive it via `pet_mcp`. Dismiss anytime with **Exit**.

---

## More Built Into MAS

- **Code Editor & Git** — Sora Editor with TextMate highlighting, multi-tab workspace, search/replace, diffs, GitHub & GitLab integration.
- **Termux Shell & Linux Desktop** — Full PTY/tmux terminal, extra keys, optional Ubuntu chroot, and X11 desktop support (Termux:X11).
- **Built-in Browser** — Multi-tab WebView with Eruda DevTools, Node.js extension host, background media, and CDP automation (`127.0.0.1:9222`).
- **Teams** — Multi-agent rooms with custom member roles, memories, tasks, routines, and approvals.
- **Private Space** — Local encrypted vault (`AES-256-GCM` + `Argon2id` + biometrics + `FLAG_SECURE` + TOTP) isolated from AI agents.
- **Mini Apps & Network Tools** — Installable sandboxed `.agapp` mini apps, `netcap` traffic inspector/API client, invisible virtual display for automation, and on-device Kotlin/Flutter/React Native tooling.
- **44 Themes & Language Packs** — Light/dark themes, blur/glass controls, custom wallpapers, fonts, and dynamic localization.

---

## Optional Add-On Skills

Two optional video-editing skill archives live separately in [`optional_skills/`](optional_skills/) and are **not bundled inside the APK**:

- `optional_skills/ai-video-editor.zip`
- `optional_skills/ROBLOX_VIDEO_AUTOMATION_SKILL.zip`

After first-time Linux setup completes, MAS shows a popup asking whether you want to download either or both directly from GitHub. You can safely skip them during onboarding and grab them manually anytime.

---

## Repository Layout

```text
MAS/
├── app/                              # Android UI, services, overlays, MCP host, onboarding
├── agy_ide_bridge/                   # Go 1.26 local router & agent process supervisor
├── netcap/                           # Go 1.26 VPN/root traffic interceptor & API client
├── chat-models/ & chat-engine/       # Shared message DTOs, parsers & caching
├── pet-engine/                       # Vector animation engine & 8 floating characters
├── wire-proto/                       # Protobuf/gRPC bindings for Antigravity & Voice
├── i18n-core/                        # Fast table-driven localization runtime
├── termux-terminal-emulator-build/   # NDK PTY backend (libtermux.so)
├── termux-am-build/                  # Standalone am.apk tied to ai.mas.app
├── docs/mas_media/                   # MAS branding, showcase art & in-app previews
└── optional_skills/                  # Separately hosted optional skill ZIPs
```

---

## Privacy & Android Security Notes

- **Local-only by default** — zero hidden backend servers and zero built-in telemetry; network calls happen only to AI providers, repos, or optional downloads you choose.
- **Signature-guarded IPC** — `TermuxService` and Termux API receivers enforce `protectionLevel="signature"` permissions.
- **Locked down storage & intents** — `allowBackup="false"`, scoped `FileProvider`, signed deep links, and an empty `<uses-policies />` device admin declaration used only as an optional uninstall guard.

---

## Build From Source

**Prerequisites:** JDK `21`, Android SDK (`37.0` / `37.2`, Build-Tools `36.0.0` / `37.0.0`), NDK `27.1.12297006`, Go `1.26.12+`, and `xz`.

```bash
git clone https://github.com/manojm642009-c/MAS.git
cd MAS
git submodule update --init --depth 1 termux-am termux-terminal-emulator

# Point Gradle at your local Android SDK
echo "sdk.dir=/path/to/android-sdk" > local.properties

# Assemble the ARM64 debug APK with Go bridge, chroot bridge, netcap & am.apk
./gradlew :app:assembleDebug \
  -PappId=ai.mas.app \
  -PappName="MAS" \
  -Pnetcap=bundle \
  -Pchroot=true
```

Build artifact: `app/build/outputs/apk/debug/MAS-chroot-debug.apk`

> **Important:** Termux binary path relocation replaces `com.termux` byte-for-byte, so any custom `-PappId` must be **exactly 10 ASCII characters** including dots (such as `ai.mas.app`).

---

## Credits & License

MAS is customized and extended from the open-source [antigem/antigem](https://github.com/antigem/antigem) project (Copyright © 2026 Santosh Kurmi), with UI component inspiration referenced from [Mangi-11/Eta](https://github.com/Mangi-11/Eta).

Distributed under the **[GNU General Public License v3.0](LICENSE)** (GPLv3).
