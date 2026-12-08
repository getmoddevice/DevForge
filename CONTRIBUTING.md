# Contributing to DevForge

**Project:** DevForge  
**Maintainer:** GETMODDEVICE — Md Jubair (`getmoddeviceofficial@gmail.com`)  
**Official Repository:** https://github.com/getmoddevice/DevForge

Thank you for helping improve DevForge. Please follow these engineering and attribution standards when submitting pull requests or maintaining forks.

## Engineering Standards
1. **100% Offline-First & Zero Telemetry:** Never introduce analytics SDKs, crash trackers, ads, or unrequested outbound network calls. External requests must only happen on explicit user action.
2. **Unidirectional State & Coroutine Discipline:** Expose screen state via immutable `StateFlow` collected with `collectAsStateWithLifecycle()`. Dispatch heavy CPU transforms (diffing, regex, JSON AST, cron loops, crypto) on `Dispatchers.Default` and socket/disk/network I/O on `Dispatchers.IO`.
3. **ToolPipe & Macro Compatibility:** New engines must define typed MIME inputs/outputs in `DevToolId`, accept staged payloads via `ToolPipeEngine`, and expose a copyable/pipeable output card.
4. **Diagnostics Verification:** Register a non-destructive self-test check in `DevForgeSelfTestRunner` for every tool or core subsystem you add, and keep Robolectric unit tests (`@Config(sdk = [34])`) green:
   ```bash
   gradle :app:testDebugUnitTest
   gradle :app:lintDebug
   ```
5. **Security Boundaries:** Never log or expose decrypted AndroidKeyStore secrets over `LocalWebBridgeServer` (`:9090`), keep `android:allowBackup="false"`, and avoid dynamic bytecode/binary loading (all plugins run inside `CommunityPluginEngine`'s declarative JSON sandbox).

## Attribution Policy
All forks, patches, and derivative distributions must retain prominent credit to **GETMODDEVICE — Md Jubair** and link back to `https://github.com/getmoddevice/DevForge` per [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) and [`LICENSE`](./LICENSE).