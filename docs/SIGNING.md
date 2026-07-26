# Signing for the Play Store

CI already produces a signed release APK and an AAB. Until you provide your own
signing key it uses a throwaway key generated during the build — fine for
installing on your own phone, but **not** for the Play Store: store updates must
always be signed with the same key. Here's how to switch to your own key.

## 1. Create your upload keystore (do this once, keep it forever)

On any machine with the JDK installed:

```
keytool -genkeypair -v \
  -keystore keystore.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass 'CHOOSE_A_STRONG_PASSWORD' \
  -keypass 'CHOOSE_A_STRONG_PASSWORD' \
  -dname "CN=Your Name, O=KeyStore, C=PH"
```

Keep `keystore.jks` and the passwords somewhere safe (a password manager, an
encrypted backup). **If you lose this key you can never update the app on the
Play Store again.** Never commit it to the repo.

## 2. Add it to the repo as secrets

Turn the keystore into base64:

```
base64 -w0 keystore.jks     # Linux
base64 keystore.jks         # macOS
```

Then in GitHub: **Settings → Secrets and variables → Actions → New repository
secret**, and add four secrets:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | the base64 string from above |
| `KEYSTORE_PASSWORD` | your store password |
| `KEY_ALIAS` | `upload` (or whatever alias you chose) |
| `KEY_PASSWORD` | your key password |

The next push to `main` will sign the release APK and AAB with your key, and
attach them to the GitHub Release.

## 3. Upload to the Play Store

Google Play now takes an **AAB** (`.aab`), not an APK, for new apps. Grab the
`KeyStore-release-aab` artifact (or the `.aab` on the GitHub Release) and upload
it in the Play Console. With Play App Signing, your uploaded key is the "upload
key" and Google manages the final app-signing key.

## Building signed locally instead

```
KEYSTORE_FILE=/path/to/keystore.jks \
KEYSTORE_PASSWORD='...' KEY_ALIAS=upload KEY_PASSWORD='...' \
./gradlew bundleRelease   # or assembleRelease for an APK
```

Output lands in `app/build/outputs/bundle/release/` (AAB) and
`app/build/outputs/apk/release/` (APK).
