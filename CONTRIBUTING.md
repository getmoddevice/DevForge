# Contributing to DevForge

Thank you for contributing to **DevForge** — an offline-first, zero-telemetry Android engineering workbench maintained by **GETMODDEVICE** (**Md Jubair**).

## Architectural Principles (Strict Enforcement)
1. **100% Offline-First & Zero Telemetry:** No external tracking, analytics SDKs, or mandatory cloud dependencies.
2. **Thread Discipline:** All I/O, socket operations, cryptographic routines, and AST parsing must execute on `Dispatchers.IO` or `Dispatchers.Default`. Never block the main UI thread.
3. **Unix-Style Tool Piping:** Every new engine must accept and emit `PipePayload(data: String, mimeType: String, sourceTool: String)` via `ToolPipeEngine`.
4. **Hardware-Backed Security:** Sensitive secrets must exclusively utilize Android Keystore (`AES-256-GCM`).
5. **Diagnostic Coverage:** Every new engine must register a deterministic self-check inside `DevForgeSelfTestRunner`.

## Pull Request Checklist
- [ ] Code follows official Kotlin coding conventions and MVVM + Clean Architecture boundaries.
- [ ] Added unit tests and registered a self-test check in `DevForgeSelfTestRunner`.
- [ ] Verified zero hardcoded credentials or cleartext leaks.
- [ ] Passed `./gradlew testDebugUnitTest` cleanly.
