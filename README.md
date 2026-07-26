# KeyStore 🔐

A private, offline-first Android vault for **passwords, PINs, recovery keys, and 2FA/authenticator secrets**. You hold the keys — nothing is stored on anyone else's server.

Built with Kotlin, Jetpack Compose (Material 3), and hardware-backed Android cryptography.

---

## Features

- **Categorized entries** — Account, Password, 2FA/Authenticator, Recovery Keys, Secure Note, Card/PIN, Wi-Fi, and more. Each entry has flexible, typed fields (username, email, password, PIN, URL, TOTP secret, notes…).
- **Built-in authenticator** — store 2FA secrets and generate live TOTP codes (RFC 6238). Scan a QR code or pick from a searchable service list. Tap an entry to pop out the current code with a countdown ring.
- **Service logos** — on-brand monogram avatars offline; optional (opt-in) online favicon download for exact logos, cached for offline use.
- **First-run setup** — choose **Start new** or **Restore data**, set a PIN or password, enable fingerprint/face unlock, and optionally connect a backup folder.
- **App lock** — PIN or password, plus optional biometric (fingerprint/face) unlock backed by the Android Keystore.
- **Encrypted export / import** — export the whole vault to one encrypted file you can keep anywhere (Google Drive, email, USB). Protected by your **master backup password**.
- **Auto-backup to your own folder** — pick a Google Drive / Dropbox / local folder once; KeyStore writes an encrypted backup automatically after each change, plus a manual **Force backup**.
- **On-device chunked backup** — an encrypted, app-private safety copy split into random-named chunks; to anyone without your key it's just noise.
- **Hardening** — screenshot/recents blocking, auto-lock on background, clipboard auto-clear for secrets, and optional wipe-after-too-many-wrong-attempts.

---

## Security architecture

| Concern | Design |
| --- | --- |
| Vault encryption | AES-256-GCM (authenticated encryption) |
| Key hierarchy | A random 256-bit **Data Encryption Key (DEK)** encrypts the vault. The DEK is *wrapped* by your PIN/password and (optionally) a hardware key — so unlocking never re-encrypts the vault, and changing your PIN doesn't touch your data. |
| PIN/password → key | PBKDF2-HMAC-SHA512, 210k iterations, random per-vault salt |
| Biometric unlock | Android Keystore AES key, `setUserAuthenticationRequired(true)`, StrongBox when available, invalidated on new biometric enrollment |
| Backups/exports | Encrypted with a key derived from your **master backup password** (PBKDF2), independent of the device so they restore on a fresh install |
| At rest | All files live in app-private storage; auto-backup is disabled at the OS level; no plaintext secret is ever written to disk |
| Network | Used **only** for optional 2FA logo downloads, gated by a setting that is **off by default**. Vault data is never transmitted. |
| Memory | The decrypted vault exists only while unlocked; locking drops the DEK reference |

> **Master backup password:** exports and folder backups are encrypted with it. It is never stored in plaintext (it's wrapped in the hardware keystore so auto-backup can run unattended) and **cannot be recovered if you forget it** — that's the point.

---

## Building

### From CI (easiest)
Every push runs [`.github/workflows/android.yml`](.github/workflows/android.yml), which runs the unit tests and builds both a **debug** and a **signed release** APK. Download them from the workflow run's **Artifacts** section.

By default the release APK is signed with an ephemeral key generated in CI. To sign with your own key, add these repository secrets: `KEYSTORE_BASE64` (base64 of your `.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

### Locally
Requires JDK 17+ and the Android SDK (via Android Studio or command-line tools).

```bash
./gradlew assembleDebug        # debug APK → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # run unit tests
./gradlew assembleRelease      # release APK (debug-signed unless a keystore is provided)
```

To sign a local release build, pass a keystore via env vars or `gradle.properties`:
`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

---

## Tech

- Kotlin 2.1, Jetpack Compose + Material 3, single-activity + Navigation Compose
- `androidx.biometric`, `androidx.security` primitives via `javax.crypto` + Android Keystore
- `kotlinx.serialization`, DataStore, DocumentFile (SAF), ZXing (QR scanning)
- `minSdk 26`, `targetSdk 35`

## Project layout

```
app/src/main/java/com/keystore/app/
├── crypto/     Crypto primitives, TOTP, otpauth, password gen/strength, keystore keys
├── data/       Models, storage, export/import, auto-backup, cloud backup, settings
├── logo/       Brand catalog + favicon repository
├── security/   VaultManager (the DEK owner), biometric auth
└── ui/         Compose screens: setup, lock, vault, transfer, settings
```

---

_This is a personal security tool. Review the code and build it yourself — never trust a secrets vault you can't inspect._
