# KeyStore

A private, offline vault for Android. It holds passwords, PINs, recovery codes,
and authenticator (2FA) secrets. Everything is encrypted and stays on the phone —
no account, no server, no sync to anyone else's cloud.

Written in Kotlin with Jetpack Compose. minSdk 26.

## What it does

- Store logins, passwords, PINs, recovery keys, notes, cards and wifi, grouped by
  category.
- Acts as an authenticator: scan a QR code or pick a service, and it generates the
  6-digit TOTP codes. Tapping a 2FA entry pops the current code up with a
  countdown.
- Locks with a PIN or password, plus fingerprint/face if you turn it on.
- Export the whole vault to a single encrypted file you can keep anywhere (Drive,
  email, a USB stick). You need your master backup password to open it again.
- Point it at a backup folder once (Google Drive, Dropbox, local — anything that
  shows up in the file picker) and it writes an encrypted backup there after each
  change. There's a manual "back up now" too, and a separate on-device encrypted
  copy split into chunks only the app can read.
- First run walks you through it: start fresh or restore from a backup, set your
  lock, turn on biometrics, and optionally connect a backup folder.
- Service logos show as colored initials offline; you can turn on online fetching
  if you'd rather have the real favicons.

## How the encryption works

The vault is encrypted with AES-256-GCM. The key that actually encrypts it (the
DEK) is random and never written to disk in the clear. It's wrapped by:

- a key derived from your PIN/password (PBKDF2-HMAC-SHA512, 210k iterations,
  random salt per vault), **and** a non-exportable Android Keystore key
  (StrongBox/TEE when available). The hardware layer means a stolen `security.json`
  + `vault.bin` can't be brute-forced off the device.
- optionally a second hardware Keystore key tied to your biometrics, for
  fingerprint/face unlock.

Changing your PIN doesn't re-encrypt everything, and the decrypted vault only
exists in memory while the app is open. Backups and exports use a separate master
password so you can restore them on a different phone.

## What keeps it locked down

- **Offline by design.** No vault data ever goes over the network. The only
  network calls are two things you opt into: fetching 2FA logos, and — if you
  turn it on and supply your own Telegram bot token — sending crash stack traces
  to that bot (stack frames only, no message, no vault data; no bot token is ever
  bundled in the app). Crashes are always saved locally on the device regardless.
  HTTPS only, and only system CAs are trusted, so a proxy with a user-installed
  certificate can't read even that traffic.
- **Device gate.** In release builds the vault refuses to open while Developer
  Options, USB debugging, root, or a debugger are detected. You can turn this off
  in Settings.
- Screenshots and the recent-apps preview are blocked, secrets copied to the
  clipboard are cleared after a while, and you can have the vault wipe itself
  after too many wrong attempts.
- Minimal permissions: the only runtime permission is Camera, used solely for
  scanning QR codes. No storage, location, contacts, wifi or phone permissions —
  backups go through the system file picker.

None of this makes it unhackable — nothing running on a rooted or unlocked device
in an attacker's hands ever is. It raises the cost and makes sure there's little
worth stealing.

## Getting it

Every push to `main` builds the app and publishes a versioned GitHub Release
(`v1.0.<build>`) with the signed release APK and an AAB. Grab the APK from the
latest release to sideload, or the AAB for the Play Store.

Until you add your own signing key the build is signed with a throwaway key —
fine for sideloading, not for store updates. See [docs/SIGNING.md](docs/SIGNING.md)
to create your key, add it as repo secrets, and get store-ready builds.

## Building locally

Needs JDK 17 and the Android SDK.

```
./gradlew assembleDebug            # debug APK
./gradlew testDebugUnitTest        # unit tests
./gradlew assembleRelease          # release APK
./gradlew bundleRelease            # AAB for the Play Store
```

Pass `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (env vars or
`gradle.properties`) to sign a release with your own key.

## Heads up

This is a personal project, not a security-audited product. It builds, the crypto
has unit tests, and it's been through a couple of static review passes — but nobody
has hammered on it on a real phone yet. Try it with throwaway data first, and run
the export → uninstall → reinstall → restore path end to end, before you trust it
with anything you can't afford to lose. Keep a second copy of important secrets
somewhere else until you're confident.

## Where things live

```
app/src/main/java/com/keystore/app/
  crypto/     encryption, TOTP, otpauth parsing, password generator/strength, keystore keys
  data/       models, storage, export/import, backups, settings
  logo/       brand list and favicon fetching
  report/     crash reporter
  security/   VaultManager (holds the key), biometric prompt, device gate
  ui/         the Compose screens
```

## License

KeyStore is **open source** under the [MIT License](LICENSE). You're free to use,
study, modify, and redistribute it — for personal or commercial purposes — as long
as the copyright notice and licence text are kept. See [LICENSE](LICENSE) for the
full terms.

© 2026 Norell Mantilla
