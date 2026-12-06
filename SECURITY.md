# Security Policy

## Threat Model & Architecture
**DevForge** operates under a strict **Local-First, Zero-Trust** security model:
- Zero network telemetry or background data exfiltration.
- Cryptographic keys and 2FA secrets are hardware-backed via Android Keystore (`TEE` / `StrongBox`).
- User-exported vaults are encrypted with `PBKDF2WithHmacSHA256` + `AES-256-GCM`.

## Reporting a Vulnerability
If you discover a security vulnerability in DevForge, please report it responsibly via email to **Md Jubair** at **getmoddeviceofficial@gmail.com** instead of opening a public issue. We acknowledge all valid security reports within 24 hours.
