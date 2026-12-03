# ATLAS LION — Multi-Platform Client Distribution & Hardware Architecture
**Official Brand:** ATLAS LION  
**Package Identifier:** `com.aistudio.atlaslion.app`  
**Current Production Version:** 1.0.0 (Build 1)  
**Target Environments:** Android Smartphones & Tablets, Android TV, TV Boxes, Progressive Web App (iOS, Windows, macOS, Linux)

---

## 1. Architectural Overview

ATLAS LION is engineered as a unified, dual-target distribution platform:
1. **Universal Native Android APK:** Runs identically on handheld touchscreen devices and 10-foot television screens via remote controls, without requiring two separate APKs.
2. **Progressive Web App (PWA):** Zero-install streaming platform for Apple iOS (Safari), desktop computers (Chrome, Edge), and Smart TV web browsers (Samsung Tizen, LG webOS).
3. **Automated CI/CD Pipeline:** Fully automated testing, compilation, release signing, and artifact generation via GitHub Actions (`.github/workflows/build-deploy.yml`).

---

## 2. Android Manifest & TV Compatibility Configuration

The native Android app declares non-mandatory hardware dependencies to ensure complete universal installation:

```xml
<!-- Manifest Declarations (app/src/main/AndroidManifest.xml) -->
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

<!-- Essential for Google Play and Android TV compatibility -->
<uses-feature android:name="android.hardware.touchscreen" android:required="false" />
<uses-feature android:name="android.software.leanback" android:required="false" />

<application
    android:banner="@drawable/tv_banner"
    android:icon="@mipmap/ic_launcher"
    android:label="@string/app_name">
    <activity
        android:name=".MainActivity"
        android:banner="@drawable/tv_banner"
        android:exported="true">
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
            <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
        </intent-filter>
    </activity>
</application>
```

### 16:9 Android TV Banner
- Configured in `@drawable/tv_banner`.
- Rendered with official ATLAS LION brand colors (Deep Black `#08080B`, Dark Surface `#13121A`, Gold border `#D4AF37`, and the golden Lion emblem).

---

## 3. Remote Control & D-Pad Navigation Design

On television displays and Android TV boxes, users navigate exclusively with an IR or Bluetooth remote control. The ATLAS LION interface is designed with 100% remote-first interaction:

1. **Directional Arrow Navigation:** Up, Down, Left, and Right moves focus sequentially across category tabs, live channel cards, movie posters, and player controls.
2. **D-Pad Center / OK Button:** Triggers channel playback, detail dialogs, or action execution.
3. **Back Button (`KEYCODE_BACK`):** Safely dismisses dialog overlays, exits fullscreen video players, or navigates to the previous screen. Handled via Jetpack Compose `BackHandler`.
4. **Visible Focus Highlights:**
   - Active card scales smoothly by **1.05x**.
   - Border illuminates with official **ATLAS LION Gold (`#D4AF37`)** at 2.0 dp width.
   - High contrast against the `#08080B` deep black canvas ensures effortless viewing from 3+ meters away.
5. **No Touchscreen Dependency:** Every button, tab, text field, and card is explicitly declared as `.focusable()` with `MutableInteractionSource`.

---

## 4. Hardware Specifications & TV Box Compatibility

| Specification | Minimum Requirement | Recommended Specification |
| :--- | :--- | :--- |
| **Android OS** | Android 7.0 (API 24 Nougat) | Android 10, 11, 12, 13, 14, 15 |
| **RAM** | 1.5 GB RAM (low memory profile) | 2 GB to 4 GB RAM |
| **Processor / SoC** | Quad-Core ARM Cortex-A53 | Amlogic S905X3 / S905X4, Rockchip RK3328 / RK3399 |
| **GPU Decoder** | Mali-450 / Mali-G31 MP2 | Mali-G52 / Mali-G57 |
| **Video Codecs** | H.264 (AVC) Baseline/Main/High | HEVC / H.265 Main 10 (4K @ 60fps), VP9, AV1 |
| **Network** | 10 Mbps Wi-Fi (2.4 GHz) | 50+ Mbps Dual-band Wi-Fi (5 GHz) or 100M Ethernet |
| **Storage** | 100 MB free internal storage | 1 GB free internal storage |

### TV Box Optimization Notes
- **Low-Memory Boxes (1GB RAM):** In low-memory environments, the app avoids aggressive memory caching of decoded image posters.
- **Hardware Acceleration:** Native ExoPlayer uses `MediaCodecSelector` to favor device hardware decoders over software emulation, minimizing CPU heating on fanless TV boxes.

---

## 5. End-User Installation Workflows

### Method 1: Android TV & Box TV via Downloader App (Recommended)
1. Install **Downloader by AFTVnews** from Google Play, Amazon Appstore, or your box's application store.
2. In the Downloader browser address bar, enter the direct download link or assigned shortcode.
3. Downloader retrieves `atlas-lion-v1.0.0.apk`.
4. When prompted, permit Downloader to install unknown applications.
5. Click **Install**. The ATLAS LION banner appears in your TV launcher.

### Method 2: USB Flash Drive Sideload (Offline Installation)
1. Download `atlas-lion-v1.0.0.apk` onto a PC or Mac.
2. Copy the `.apk` file to a USB flash drive formatted as FAT32 or exFAT.
3. Plug the USB flash drive into the TV Box.
4. Launch the pre-installed File Manager or **ApkInstaller** app on the TV Box.
5. Locate the USB directory, select `atlas-lion-v1.0.0.apk`, and confirm installation.

### Method 3: ADB Command-Line Installation (Network / USB)
For installers and bulk deployments:
```bash
# Enable ADB debugging on the Android TV Box in Developer Options
adb connect <TV_BOX_IP_ADDRESS>:5555
adb install -r atlas-lion-v1.0.0.apk
```

### Method 4: Android Smartphone & Tablet Direct APK
1. Download `atlas-lion-v1.0.0.apk` using Google Chrome or mobile browser.
2. In Android Settings: **Security > Install Unknown Apps > Allow Chrome**.
3. Tap the download notification and press **Install**.

---

## 6. Progressive Web App (PWA) Distribution

For non-Android platforms (iPhones, iPads, Macs, Windows laptops, Linux, Smart TV web browsers):

### iOS (iPhone & iPad Safari)
1. Navigate to the ATLAS LION URL in Safari.
2. Tap the iOS **Share** button (rectangle with arrow pointing upward).
3. Select **Add to Home Screen**.
4. Confirm name: **ATLAS LION**.
5. Launches as a full-screen application with no URL bar (`apple-mobile-web-app-capable: yes`).

### Desktop (Google Chrome & Microsoft Edge)
1. Open the web application.
2. An **Install ATLAS LION** icon appears in the address bar.
3. Click **Install** to add ATLAS LION to your desktop, Start Menu, or macOS Applications dock.

### Service Worker Caching Architecture (`web/public/sw.js`)
- **Cached in Offline Shell:** `index.html`, `manifest.json`, bundled CSS, bundled JavaScript, brand icons.
- **Strictly Excluded (Network-Only):**
  - Live video streams (`.m3u8`, `.ts`, `.mpd`, `.mp4`).
  - Authentication tokens and API requests (`firestore.googleapis.com`, `identitytoolkit.googleapis.com`, `/api/`).
  - Sensitive credentials are never stored in browser CacheStorage or IndexedDB.

---

---

## 7. Android Release Signing Security & GitHub Secrets Setup

To generate official, installable, and updatable production APKs without exposing private keys in git, ATLAS LION uses GitHub Actions Secrets.

### Step 1: Generate Your Production Keystore (Run on your personal computer)
Open your terminal (macOS, Linux, or Windows with JDK installed) and run:

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storetype JKS
```

You will be prompted to:
- Enter a keystore password (e.g. `STORE_PASSWORD`).
- Enter your organizational details (Name: ATLAS LION, Org: ATLAS LION Streaming).
- Enter a key alias password (e.g. `KEY_PASSWORD`, or hit return if same as keystore password).

> [!CRITICAL] **KEY PRESERVATION & APPLICATION UPDATES**
> Android enforces cryptographic signature identity. Once a subscriber installs ATLAS LION on their Android phone or TV Box, the operating system will **REFUSE** to install any future update if it is signed with a different key.
> **Store `my-upload-key.jks` and its passwords in a secure password vault or encrypted backup.** Never lose this file, and **NEVER commit it to a git repository.**

---

### Step 2: Convert Keystore to Base64
Convert your binary keystore file into a single Base64 string for GitHub Secrets:

- **macOS:**
  ```bash
  base64 -i my-upload-key.jks | pbcopy
  # (The Base64 string is now in your clipboard)
  ```
- **Linux:**
  ```bash
  base64 -w 0 my-upload-key.jks
  # (Copy the printed output)
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Clipboard
  ```

---

### Step 3: Configure GitHub Repository Secrets
1. Navigate to your GitHub repository on https://github.com.
2. Go to **Settings > Secrets and variables > Actions**.
3. Under **Repository secrets**, click **New repository secret** and add these 4 secrets:

| Secret Name | Secret Value |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | The complete Base64 string generated in Step 2 |
| `STORE_PASSWORD` | The keystore password you chose |
| `KEY_ALIAS` | `upload` (must match the alias in `app/build.gradle.kts`) |
| `KEY_PASSWORD` | The key alias password you chose |

---

## 8. Automatic GitHub Release Publication Procedure

Once the 4 GitHub Secrets above are configured, publishing a signed release is fully automated:

1. Update version code and name in `app/build.gradle.kts` if needed:
   - `versionCode = 1`
   - `versionName = "1.0.0"`
2. Commit and tag the release:
   ```bash
   git add .
   git commit -m "chore(release): prepare v1.0.0 distribution"
   git tag v1.0.0
   git push origin main
   git push origin v1.0.0
   ```
3. GitHub Actions triggers `.github/workflows/build-deploy.yml`:
   - Runs backend security tests (12 tests) and Android JVM tests (10 tests).
   - Validates that required secrets exist (fails safely if missing).
   - Decodes `my-upload-key.jks` into memory.
   - Compiles `gradle assembleRelease`.
   - Renames output to `atlas-lion-v1.0.0.apk`.
   - Verifies signature with `apksigner verify`.
   - Computes SHA-256 checksums.
   - Deletes the local keystore file immediately.
   - Publishes the GitHub Release via `softprops/action-gh-release@v2` with `atlas-lion-v1.0.0.apk` and `checksums.txt` attached.
4. The Web distribution portal (`web/src/pages/DistributionPage.tsx`) queries `https://api.github.com/repos/{owner}/{repo}/releases/latest` and instantly provides subscribers with the active direct download link, published date, and verified file size.

---

## 9. Package Integrity & Signature Verification

To independently verify the downloaded APK prior to distribution or installation on TV Boxes:

```bash
# 1. Verify SHA-256 hash against checksums.txt
sha256sum atlas-lion-v1.0.0.apk

# 2. Verify APK signature (requires Android SDK build-tools)
apksigner verify --verbose --print-certs atlas-lion-v1.0.0.apk
```
Expected output:
- `Verifies: true`
- `Signer #1 certificate DN: CN=ATLAS LION, ...`

