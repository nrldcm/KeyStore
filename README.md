# KeyStore

A private, offline vault for Android. It holds passwords, PINs, recovery codes,
and authenticator (2FA) secrets. Everything is encrypted and stays on the phone —
there's no account, no server, no sync to anyone else's cloud.

Written in Kotlin with Jetpack Compose. minSdk 26.

## What it does

- Store logins, passwords, PINs, recovery keys, notes, cards and wifi, grouped by
  category.
- Acts as an authenticator: scan a QR code (or pick a service) and it generates
  the 6-digit TOTP codes. Tapping a 2FA entry pops the current code up with a
  countdown.
- Unlock with a PIN or password, and fingerprint/face if you turn it on.
- Export the whole vault to a single encrypted file you can keep anywhere (Drive,
  email, a USB stick). You need your master password to open it again.
- Point it at a backup folder once (Google Drive, Dropbox, local storage all show
  up in the file picker) and it writes an encrypted backup there after each change.
  There's a manual "back up now" too.
- Service logos show as colored initials offline; you can turn on online fetching
  if you'd rather have the real favicons.

## How the encryption works

The vault is encrypted with AES-256-GCM. The key that actually encrypts it is
random and never written to disk in the clear. It's wrapped by:

- a key derived from your PIN/password (PBKDF2-HMAC-SHA512, 210k iterations,
  random salt per vault), and
- optionally a hardware-backed Android Keystore key tied to your biometrics.

That's why changing your PIN doesn't have to re-encrypt everything, and why the
decrypted vault only exists in memory while the app is open. Backups and exports
use a separate master password so you can restore them on a different phone.

The app is offline by default. It only reaches the network for two things you opt
into yourself: downloading 2FA logos, and sending crash stack traces to a Telegram
bot. Neither one touches your vault data.

## Building

The easiest way to get an installable build is CI. Every push runs
`.github/workflows/android.yml`, which runs the tests and uploads a debug and a
signed release APK as artifacts.

To build locally you need JDK 17 and the Android SDK:

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

The release APK is signed with a throwaway key unless you provide your own. To use
your own, set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`
(as env vars or in `gradle.properties`), or add `KEYSTORE_BASE64` and the matching
passwords as repository secrets for CI.

## Heads up

This is a personal project, not a security-audited product. It builds and the
crypto has unit tests, but nobody has hammered on it on a real phone yet. Try it
with throwaway data first — run the export, uninstall, reinstall and restore path
end to end — before you trust it with anything you can't afford to lose, and keep a
second copy of important secrets somewhere else until you're confident.

## Where things live

```
app/src/main/java/com/keystore/app/
  crypto/     encryption, TOTP, otpauth parsing, password generator/strength
  data/       models, storage, export/import, backups, settings
  logo/       brand list and favicon fetching
  report/     crash reporter
  security/   VaultManager (holds the key), biometric prompt
  ui/         the Compose screens
```
