[![Get it on Obtainium](https://shields.io)](https://imdevrt.com) [![GitHub Release](https://shields.io)](https://github.com) [![License: MIT](https://shields.io)](LICENSE)

# DevForge

**Offline-First Android Engineering Workbench (25 Local Tools • Unix ToolPipe Bus • Hardware Keystore Vault)**

Published by **GETMODDEVICE** • Lead Developer: **Md Jubair** • Contact: `getmoddeviceofficial@gmail.com`

---

## Architecture Overview

DevForge is engineered as a 100% offline-first, zero-telemetry Android application written in Kotlin with Jetpack Compose (Material 3 AMOLED `#000000` surface palette), Hilt dependency injection, Room persistence, and hardware-backed AndroidKeyStore cryptography.

```text
+-----------------------------------------------------------------------------------+
|                              Jetpack Compose UI Layer                             |
|  DashboardScreen  |  25 Tool Screens  |  SelfTestScreen  |  AboutBrandScreen      |
|  DevCodeEditor (syntax highlight) • Tabular Numerals (tnum) • Haptic Feedback     |
+-----------------------------------------+-----------------------------------------+
                                          | StateFlow + collectAsStateWithLifecycle
+-----------------------------------------v-----------------------------------------+
|                            MVVM ViewModels (Hilt DI)                              |
+--------------------+--------------------+--------------------+--------------------+
                     |                    |                    |
     +---------------v-------+   +--------v--------+   +-------v----------------+
     |    ToolPipeEngine     |   |   MacroEngine   |   |  LocalWebBridgeServer  |
     | Reactive MIME Payload |   | Multi-Step Pipe |   | LAN Companion (:9090)  |
     | Bus & Macro Recorder  |   | Batch Executor  |   | Session PIN Auth Gate  |
     +---------------+-------+   +--------+--------+   +-------+----------------+
                     |                    |                    |
+--------------------v--------------------v--------------------v--------------------+
|                         Core Persistence, Crypto & Diagnostics                    |
|  DevForgeDatabase (Room)  |  KeystoreCryptoManager (AES-256-GCM StrongBox/TEE)    |
|  BiometricVaultManager    |  DevForgeSelfTestRunner (27-Check Diagnostics Suite)  |
|  MediaPipe LlmInference   |  OkHttp + Java NIO ServerSocket / Sockets             |
+-----------------------------------------------------------------------------------+
```

---

## Module & Engine Inventory (25 Tools + Core)

### Module 1 — Networking & API Lab
1. **REST & WebSocket Client**: HTTP methods (`GET`/`POST`/`PUT`/`PATCH`/`DELETE`), header pairs, cURL import/export, formatted JSON preview, live WebSocket frames.
2. **Local Mock HTTP Server**: Embedded `ServerSocket` responder on `localhost:8080` with customizable route, status code, headers, payload, and loopback probe.
3. **DNS, RDAP & SSL Inspector**: DNS record resolution, RDAP domain metadata, and live TLS certificate chain inspection.
4. **Subnet & TCP Port Scanner**: Asynchronous local subnet host discovery and TCP port reachability probe.
5. **URL Query Parser & Builder**: Authority, port, path, and bidirectional percent-encoded query parameter editor.
6. **Ping & Latency Monitor**: Real-time TCP/HTTP RTT canvas telemetry with min, avg, max, jitter, and packet-loss counters.

### Module 2 — Data, Parsing & Code Engines
7. **JSON / YAML Formatter**: AST validation, pretty-print, minification, key sorting, and YAML projection.
8. **JSON to Code Generator**: Typed model generation for Kotlin, TypeScript, Dart, and Rust.
9. **Regex Tester**: Live regular expression matching, named/indexed capture groups, and syntax reference.
10. **Code Diff Checker**: LCS line-by-line diff view with unified patch export.
11. **Universal Encoder / Decoder**: UTF-8 Base64, URL encoding, HTML entities, Hex, and Binary transforms.
12. **SQLite Inspector**: Storage Access Framework `.db`/`.sqlite` browser with parameterized read-only `SELECT` execution.

### Module 3 — Security, Crypto & Auth Vault
13. **JWT Debugger**: Header/claims decoding, expiration checks, and HS256/HS512 signing and constant-time verification.
14. **Crypto & Hash Lab**: MD5, SHA-1/256/512, HMAC signatures, and AES-256-GCM encryption/decryption.
15. **SSH / RSA Keypair Generator**: Local 2048/4096-bit RSA keypair and X.509 PEM export.
16. **Dev 2FA (TOTP)**: Hardware-encrypted RFC-6238 6-digit authenticator tokens gated by `BiometricPrompt`.
17. **UUID / ULID / CSPRNG Passwords**: Bulk UUID v4, Crockford Base32 ULIDs, and `SecureRandom` password generation.
18. **Secret Leak Scanner**: Pattern audit for AWS access keys, GitHub PATs, PEM private keys, and Bearer tokens.

### Module 4 — Android System, Git, UI & Local AI
19. **APK & App Analyzer**: Installed package inspection (`PackageManager` permissions, SDK levels, signing SHA-256).
20. **Hardware, Sensors & TEE Profiler**: CPU cores, RAM metrics, hardware sensor streams, and Keystore security level (`STRONGBOX` / `TEE_HARDWARE`).
21. **Cron Schedule Simulator**: 5-field Cron parser, plain-English summary, and next 10 run timestamps.
22. **Color & WCAG 2.1 Calculator**: HEX/RGB/HSL/CMYK conversions with AA/AAA contrast ratios.
23. **Markdown Studio**: Live Markdown renderer with GFM tables and fenced code blocks.
24. **GitHub Gist Sync**: Encrypted PAT storage via AndroidKeyStore for optional private Gist backup.
25. **Local AI Co-Pilot**: On-device `.task`/`.bin`/`.litertlm` LLM inference via MediaPipe GenAI with zero cloud calls.

---

## Security & Threat Model

- **Zero Telemetry & Zero Backup Leakage**: `android:allowBackup="false"`, no analytics SDKs, and explicit `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` / `USE_BIOMETRIC` least-privilege permissions.
- **Hardware-Backed Encryption**: Secrets (TOTP seeds, GitHub PATs, sensitive snippets) are encrypted using AES-256-GCM keys generated inside `AndroidKeyStore` (preferring StrongBox when present, falling back to TEE).
- **Biometric Gate**: Vault views require hardware `BiometricPrompt` verification (`BIOMETRIC_STRONG` CryptoObject or device credential).
- **LAN Companion Isolation**: `LocalWebBridgeServer` (`0.0.0.0:9090`) enforces a randomized 6-character session PIN header (`X-DevForge-Pin` / `?pin=`) by default and never exposes encrypted vault secrets.
- **On-Device Diagnostics**: `DevForgeSelfTestRunner` executes 27 non-destructive verification checks across every tool engine, `ToolPipeEngine`, and cryptographic primitives directly inside the app (`System Diagnostics`).

---

## Build, Verification & CI/CD

### Local Build & Unit Tests
```bash
# Run Robolectric + unit test suite (including 27-engine self-test verification)
gradle :app:testDebugUnitTest

# Assemble debug APK
gradle :app:assembleDebug
```

### GitHub Actions Release Signing
`.github/workflows/build_apk.yml` runs unit tests, Android Lint, and builds `DevForge-debug.apk` on every push. To also publish signed `DevForge-release.apk` artifacts, configure these repository secrets in GitHub:

| Secret Name | Description |
|---|---|
| `SIGNING_KEY_BASE64` | Base64-encoded `.jks` release keystore |
| `KEYSTORE_PASSWORD` | Keystore store password |
| `KEY_ALIAS` | Key alias inside the keystore |
| `KEY_PASSWORD` | Key entry password |

---

## Legal & Attribution

- **Brand Owner:** GETMODDEVICE
- **Lead Developer:** Md Jubair
- **Contact:** `getmoddeviceofficial@gmail.com`
- See [`PRIVACY_POLICY.md`](./PRIVACY_POLICY.md) and [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) for complete privacy and licensing details.