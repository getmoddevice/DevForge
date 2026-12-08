# DevForge

**Offline-First Android Engineering Workbench • 26 Local Developer Tools • Unix ToolPipe Bus • Hardware Keystore Vault**

**Project:** DevForge (`v1.1.0`)  
**Brand & Lead Developer:** **GETMODDEVICE — Md Jubair**  
**Official Repository:** https://github.com/getmoddevice/DevForge  
**Contact:** `getmoddeviceofficial@gmail.com`

---

## Overview

DevForge turns an Android device into a self-contained, zero-telemetry developer workbench built with **Kotlin**, **Jetpack Compose (Material 3 AMOLED `#000000`)**, **Hilt**, **Room**, **AndroidKeyStore AES-256-GCM**, and **MediaPipe GenAI**. Every core utility runs locally on-device—from HTTP/WebSocket debugging, AST code generation, and RSA/JWT cryptography to sandboxed community plugins and on-device LLM inference.

For full system internals, trust boundaries, and ADRs, see [`ARCHITECTURE.md`](./ARCHITECTURE.md).

---

## Visual Preview

| Dashboard & Pipe Bus | Cross-Tool Pipeline & Macros | System Diagnostics (29 Checks) |
|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![ToolPipe](docs/screenshots/toolpipe.png) | ![Self-Test](docs/screenshots/selftest.png) |

> *Screenshot slots are tracked in `docs/screenshots/` for release captures.*

---

## 30-Second Quick Start

1. **Explore the Dashboard:** Inspect live header status indicators for your device's **Hardware Keystore** (`STRONGBOX` / `TEE VAULT` / `KEYSTORE`) and **System Diagnostics** (`29 CHECKS`).
2. **Try Cross-Tool Piping in One Tap:** Tap **`Sample Pipe`** inside the **UNIX PIPE BUS** card to execute the built-in **Sample Pipeline Preset** (`Raw JSON -> Pretty JSON -> Typed Kotlin @Serializable Model`) and inspect or route the generated output.
3. **Test Tools Instantly Without Typing:** REST & WebSocket, JSON/YAML Formatter, Regex Tester, Code Diff Checker, JWT Debugger, and Cron Simulator each include a one-tap **`Sample`** button to load realistic payloads immediately.
4. **Verify Every Engine On-Device:** Tap **`29 CHECKS`** in the Dashboard header (or open **About & Legal -> System Diagnostics**) and tap **`RUN ALL ENGINE TESTS (29)`** to run non-destructive self-checks across every engine.

---

## Concrete Multi-Tool Workflows

1. **API Response -> Formatted JSON -> Kotlin/TypeScript Models**
   - Send a request in **REST & WebSocket** (or tap **`Sample`**) -> tap **`Pipe`** -> route `application/json` to **JSON/YAML Formatter** -> pipe formatted output into **JSON to Code** to generate Kotlin, TypeScript, Dart, or Rust data structures.
2. **Shareable Deep-Link Automation (`devforge://pipe`)**
   - Open **Macros & QS Tile** -> record or compose a chain -> tap **Share** to generate a compressed `devforge://pipe?recipe=...` deep link or QR-ready JSON -> tapping the link on any Android device launches `MainActivity` and imports the workflow automatically.
3. **PC-to-Phone LAN Transfer + Secret Audit**
   - Toggle **PC Web-Bridge (`:9090`)** -> enter the randomized 6-character session PIN in your desktop browser -> push a config snippet from PC -> route directly into **Secret Leak Scan** or **Crypto & Hash Lab** without touching any cloud server.

---

## Complete Tool & Engine Inventory

### Module 1 — Networking & API Lab (`M1`)
| # | Tool | Capabilities |
|---|---|---|
| 1 | **REST & WebSocket** | `GET`/`POST`/`PUT`/`PATCH`/`DELETE`, dynamic headers, cURL import/export, 1-tap `Sample`, live WebSocket frame log |
| 2 | **Local Mock Server** | Embedded `ServerSocket` HTTP stub on `localhost:8080` with custom status, headers, body, and loopback probe |
| 3 | **DNS, RDAP & SSL** | DNS record lookup, RDAP metadata inspection, and live TLS certificate chain dump |
| 4 | **Subnet & Port Scan** | Asynchronous LAN host discovery and TCP port reachability scanner |
| 5 | **URL Query Builder** | Bidirectional decomposition of scheme, host, port, path, fragment, and percent-encoded parameters |
| 6 | **Latency Monitor** | Real-time TCP/HTTP RTT canvas telemetry with min, avg, max, jitter, and loss counters |

### Module 2 — Data, Parsing & Code Engines (`M2`)
| # | Tool | Capabilities |
|---|---|---|
| 7 | **JSON/YAML Formatter** | Validation, 2/4-space pretty print, minification, key sorting, JSON <-> YAML conversion, 1-tap `Sample` |
| 8 | **JSON to Code** | AST-driven model generation for Kotlin, TypeScript, Dart, and Rust |
| 9 | **Regex Tester** | Live pattern evaluation, named/indexed capture group extraction, presets, flags (`i`/`m`/`s`), 1-tap `Sample` |
| 10 | **Code Diff Checker** | Background `Dispatchers.Default` LCS diffing with line numbers and unified patch export, 1-tap `Sample` |
| 11 | **Encoder / Decoder** | UTF-8 Base64, URL encoding, HTML entities, Hex, and Binary transforms |
| 12 | **SQLite Inspector** | SAF `.db`/`.sqlite` table browser with read-only `SELECT` query execution |

### Module 3 — Security, Crypto & Auth Vault (`M3`)
| # | Tool | Capabilities |
|---|---|---|
| 13 | **JWT Debugger** | Header/claims decoding, expiration status, HS256/HS512 signing, constant-time verification, 1-tap `Sample` |
| 14 | **Crypto & Hash Lab** | MD5, SHA-1/256/512, HMAC signatures, and local AES-256-GCM encryption/decryption |
| 15 | **Keypair Generator** | 2048/4096-bit RSA keypair and X.509/PKCS#8 PEM generation |
| 16 | **Dev 2FA (TOTP)** | RFC-6238 6-digit tokens encrypted in `AndroidKeyStore` and gated by `BiometricPrompt` |
| 17 | **UUID / ULID / Pass** | Bulk UUID v4, Crockford Base32 ULIDs, and `SecureRandom` passwords |
| 18 | **Secret Leak Scan** | Offline regex audit for AWS Access Keys, GitHub PATs, PEM private keys, and Bearer tokens |

### Module 4 — Android System, Git, UI, AI & Ecosystem (`M4`)
| # | Tool | Capabilities |
|---|---|---|
| 19 | **APK & App Analyzer** | Installed package audit (`PackageManager` permissions, SDK targets, signing SHA-256 digest) |
| 20 | **Hardware & Sensors** | CPU cores, RAM telemetry, live sensor feeds, and Keystore security level (`STRONGBOX` / `TEE_HARDWARE`) |
| 21 | **Cron Simulator** | 5-field Cron parser, English summary, next 10 run timestamps offloaded to `Dispatchers.Default`, 1-tap `Sample` |
| 22 | **Color & WCAG 2.1** | HEX/RGB/HSL/CMYK conversions and WCAG AA/AAA contrast ratios |
| 23 | **Markdown Studio** | Live Markdown previewer with fenced code blocks and table formatting |
| 24 | **GitHub Gist Sync** | Optional user-triggered Gist backup with Keystore-encrypted PAT storage |
| 25 | **Local AI Co-Pilot** | Offline `.task` / `.bin` / `.litertlm` LLM inference via MediaPipe GenAI (GPU/NPU with CPU fallback) |
| 26 | **Plugin Hub (Community)** | Sandboxed declarative JSON micro-plugins (Regex chains, Base58, BIP-173 Bech32, templates) + optional registry sync |

### Core Engines
- **`ToolPipeEngine`**: Reactive MIME payload bus + 16-entry ring buffer + macro chain recorder + Sample Pipeline preset.
- **`MacroEngine`**: Multi-step workflow executor on `Dispatchers.Default`.
- **`PipeRecipeCodec`**: GZIP-bounded Base64Url codec for `devforge://pipe?recipe=...` deep links and QR JSON.
- **`LocalWebBridgeServer`**: PIN-gated local Wi-Fi companion server (`0.0.0.0:9090`).
- **`KeystoreCryptoManager` & `BiometricVaultManager`**: AES-256-GCM StrongBox/TEE encryption and `BIOMETRIC_STRONG` vault gating.
- **`DevForgeSelfTestRunner`**: 29 automated non-destructive checks covering all 26 tools and core infrastructure.

---

## Local AI Co-Pilot Model Setup

1. Download any compatible MediaPipe Tasks GenAI weight file (e.g., Gemma `.task`, `.bin`, or `.litertlm`) to your Android device.
2. Open **Local AI Co-Pilot (#25)** and import the model via Android's Storage Access Framework (`Open File`).
3. Models are copied into app-private storage (`filesDir/local_models/`), run strictly offline on GPU or CPU fallback, and release native memory cleanly when cleared or exited.

---

## Build, Verification & CI/CD

### Prerequisites
- JDK 17, Android SDK 36 (`minSdk = 24`, `targetSdk = 36`)

### Local Commands
```bash
# Run Robolectric & unit test suite (29-check diagnostics + plugin/recipe codec tests)
gradle :app:testDebugUnitTest

# Run Android Lint verification
gradle :app:lintDebug

# Assemble debug APK
gradle :app:assembleDebug
```

### GitHub Actions Release Signing
`.github/workflows/build_apk.yml` verifies and builds `DevForge-debug.apk` on pushes to `main`. Configuring these repository secrets enables signed `DevForge-release.apk` artifacts:

| Secret Name | Purpose |
|---|---|
| `SIGNING_KEY_BASE64` | Base64-encoded `.jks` release keystore |
| `KEYSTORE_PASSWORD` | Release keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

---

## Legal, Privacy & Mandatory Attribution

- **Developer & Brand Owner:** **GETMODDEVICE — Md Jubair**
- **Official Repository:** https://github.com/getmoddevice/DevForge
- **Contact:** `getmoddeviceofficial@gmail.com`

> **Attribution Requirement:** Per [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) and [`LICENSE`](./LICENSE), any fork, redistribution, or modified build of DevForge **must retain prominent credit to GETMODDEVICE — Md Jubair** and link back to `https://github.com/getmoddevice/DevForge`. The **GETMODDEVICE** name and official release identity may not be used to endorse modified builds without written permission.

- [`ARCHITECTURE.md`](./ARCHITECTURE.md) — System design, threat model, and ADRs
- [`PRIVACY_POLICY.md`](./PRIVACY_POLICY.md) — Zero-telemetry & on-device data guarantees
- [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) — Attribution, brand protection, and EULA
- [`CONTRIBUTING.md`](./CONTRIBUTING.md) — Engineering guidelines
- [`LICENSE`](./LICENSE) — MIT License with GETMODDEVICE brand reservation