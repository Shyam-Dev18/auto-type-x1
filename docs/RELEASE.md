# Release Guide (`v1.2.0`)

This guide covers creating a signing keystore, building the signed `arm64-v8a`, `armeabi-v7a`, and `universal` APKs, generating SHA-256 checksums, force-pushing to `main`, and publishing the GitHub release.

## 1. Create a New `.jks` Signing Keystore (One-Time)

Run this in the project root (or store the `.jks` in a safe backup location; never commit `.jks` or `keystore.properties` to git):

```bash
keytool -genkeypair -v \
  -keystore autotypex1-release.jks \
  -alias autotypex1 \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Create `keystore.properties` from the template:

```bash
cp keystore.properties.example keystore.properties
```

Edit `keystore.properties` and replace `CHANGE_ME` with your keystore and key passwords.

## 2. Build Signed Release APKs (`arm64-v8a`, `armeabi-v7a`, `universal`)

```bash
./gradlew clean :core:test :app:testDebugUnitTest :app:assembleRelease
```

The signed APKs will be output to `app/build/outputs/apk/release/`:
- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`
- `app-universal-release.apk`

## 3. Generate SHA-256 Checksums

```bash
cd app/build/outputs/apk/release
sha256sum app-arm64-v8a-release.apk app-armeabi-v7a-release.apk app-universal-release.apk > SHA256SUMS.txt
cat SHA256SUMS.txt
cd ../../../../../
```

Verify APK signature:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-universal-release.apk
```

## 4. Initialize Git & Force-Push to `main`

```bash
git init -b main
git remote add origin https://github.com/Shyam-Dev18/auto-type-x1.git
git add .
git commit -m "Release v1.2.0"
git push -u origin main --force
```

## 5. Tag & Publish GitHub Release `v1.2.0`

```bash
git tag -a v1.2.0 -m "AutoTypeX1 v1.2.0"
git push origin v1.2.0 --force
```

If using GitHub CLI (`gh`):

```bash
gh release create v1.2.0 \
  app/build/outputs/apk/release/app-arm64-v8a-release.apk \
  app/build/outputs/apk/release/app-armeabi-v7a-release.apk \
  app/build/outputs/apk/release/app-universal-release.apk \
  app/build/outputs/apk/release/SHA256SUMS.txt \
  --title "AutoTypeX1 v1.2.0" \
  --notes-file CHANGELOG.md
```
