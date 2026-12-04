# Privacy Policy — DevForge

**Brand Owner:** GETMODDEVICE  
**Lead Developer:** Md Jubair  
**Official Contact:** getmoddeviceofficial@gmail.com  
**Effective Date:** December 2026

## 1. Offline-First & Zero Telemetry
DevForge is engineered as a 100% offline-first developer workbench. GETMODDEVICE and Md Jubair do not operate tracking servers, collect behavioral analytics, serve advertisements, or transmit device identifiers.

## 2. Local Data Storage
Saved HTTP requests, non-sensitive code snippets, and ToolPipe macro chains are stored locally on your device using an isolated Room SQLite database. Android automatic cloud backups are disabled (`android:allowBackup="false"`).

## 3. Sensitive Vaults & Cryptographic Protection
- 2FA TOTP secrets, SSH/RSA keypairs, and optional GitHub Personal Access Tokens are encrypted on-device using Android Keystore AES-256-GCM (hardware StrongBox/TEE when supported).
- Sensitive vault tools are additionally gated behind Android `BiometricPrompt` authentication.

## 4. User-Initiated Network Features & Local Web-Bridge
External network requests are performed only when explicitly triggered by you in the REST/WebSocket Client, DNS/SSL Inspector, Network Port Scanner, Ping Monitor, or GitHub Gist Sync.  
When you enable the Local Web-Bridge on port `9090`, traffic stays on your local Wi-Fi network, requires a per-session pairing PIN by default, and never exposes encrypted snippets or vault credentials.

## 5. On-Device AI Models
Local LLM model files (`.task`, `.bin`, `.litertlm`) imported via Android's Storage Access Framework remain strictly on-device in app-private storage and execute locally through MediaPipe.

## 6. Contact
For privacy inquiries, contact **getmoddeviceofficial@gmail.com**.
