<table>
  <tr>
    <td width="136" align="center" valign="middle">
      <img src="app/src/main/res/drawable/ic_launcher_art.png" width="120" height="120" alt="Son Note App Icon" />
    </td>
    <td valign="middle">
      <h1>Son Note</h1>
      <p>
        <strong>Private, 100% Offline Notes &amp; Tick-List App for Android</strong><br />
        <sub>Crafted by <strong>Vilson Sonkar</strong> &bull; Version <code>1.0</code> &bull; Android 10+ (SDK 29 &ndash; 36)</sub>
      </p>
    </td>
  </tr>
</table>

<p align="left">
  <!-- Release & Beta Build Icons -->
  <a href="../../releases">
    <img src="https://img.shields.io/badge/Release_Build-v1.0_APK-2EA44F?style=for-the-badge&logo=android&logoColor=white" alt="Release Build" />
  </a>
  <a href="../../actions/workflows/build-apk.yml">
    <img src="https://img.shields.io/badge/Beta_Build-Pre--Release-F59E0B?style=for-the-badge&logo=githubactions&logoColor=white" alt="Beta Build" />
  </a>
  <!-- App Languages Icons -->
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Gradle-Kotlin_DSL-02303A?style=for-the-badge&logo=gradle&logoColor=white" alt="Gradle Kotlin DSL" />
  <img src="https://img.shields.io/badge/App_Language-English-0EA5E9?style=for-the-badge&logo=googletranslate&logoColor=white" alt="App Language: English" />
  <img src="https://img.shields.io/badge/Offline-100%25_Private-334155?style=for-the-badge&logo=shield&logoColor=white" alt="100% Offline" />
</p>

---

## App Details (Category-Wise)

### 1. Notes & Tick Lists (Editor)
- **Dual Note Modes**: Create rich **Text Notes** or interactive **Tick Lists** (checklists), and convert between them anytime from the editor top bar.
- **Distraction-Free Writing**: Clean editorial canvas with **Newsreader** serif headings and **Plus Jakarta Sans** body typography, plus configurable heading sizes (*Standard*, *Large*, *Extra Large*).
- **Paper Color Tints**: Personalize notes and editor backgrounds with warm paper tints (*Ivory*, *Warm Cream*, *Sage*, *Sky Mist*, *Blush*, *Lavender*).
- **Labels & Pinning**: Organize notes with color-coded custom labels and pin important items to the top.
- **Checklist Controls**: Check off items with optional strikethrough styling for completed tasks.
- **Automatic Saving**: Edits, menu changes, and notes save automatically on navigation, pause, or app exit.

### 2. Home Screen & Batch Actions
- **Adaptive Views**: Toggle seamlessly between **List View** and **Grid View** from the home top bar.
- **Quick Theme Switcher**: Cycle between **Auto** (System), **Light**, and **Dark** theme icons directly from the top bar.
- **Flexible Sorting**: Sort notes by *Pinned & Updated*, *Newest First*, *Oldest First*, or *Title (A–Z)*.
- **Long-Press Multi-Selection**: Long-press any note card to enter selection mode with **Select All**, **Batch Share**, and **Batch Delete** actions.
- **Card Quick Menu**: Each note card features a 3-dot menu for **Share**, **Save**, and **Delete**.

### 3. Sharing, Exporting & Auto-Backup
- **3 Export Formats**: Share or save notes cleanly as **PDF**, **Image**, or **Text** (`.txt`) from a unified selection dialog.
- **Auto-Save to Downloads**: Notes are automatically saved into `Download/Son Note` on device storage (via Android `MediaStore`) or any custom folder selected via the Storage Access Framework (SAF).
- **Backup & Restore**: Full JSON backup (`son_note_backup.json`) supporting one-tap **Backup Now**, automatic backup on save/exit, and **Restore** from folder or picked file.

### 4. Settings (Folder-Organized)
All preferences live neatly inside expandable Setting Folders:
- **Backup & Storage**: Custom storage folder picker, `Download/Son Note` default, auto-backup toggle, manual Backup & Restore.
- **Appearance**: Theme mode (*Auto*, *Light*, *Dark*), Paper Card Tints, and *Material You* Dynamic Color (Android 12+).
- **Layout & Sorting**: List/Grid mode, Sort order, Tick List card previews, and Note Label visibility.
- **Editor & Saving**: Heading size, Auto-save before leaving & exit, Strike through completed ticks, and Delete confirmation prompt.
- **Privacy & About**: Offline verification badge, local note/list/label counters, developer info, and SDK details.

### 5. Privacy & Security
- **100% Offline Architecture**: Requests **no internet permission**, runs **no background telemetry**, and uses **no cloud tracking**.
- **On-Device Storage**: All notes, checklists, tags, and preferences stay strictly on your device using **Room SQLite** and **Preferences DataStore**.

---

## Builds & Downloads

### Release & Beta Channels
| Build Type | Status Icon | Description | Naming Convention |
| :--- | :---: | :--- | :--- |
| **Release Build** | ![Release](https://img.shields.io/badge/Release-Signed_%26_Minified-2EA44F?style=flat-square&logo=android&logoColor=white) | ProGuard-minified, resource-shrunk split APKs published via GitHub Releases | `SonNote-1.0-Arm64.apk`<br>`SonNote-1.0-Arm.apk`<br>`SonNote-1.0-universal.apk` |
| **Beta Build** | ![Beta](https://img.shields.io/badge/Beta-Debug_%2F_Pre--release-F59E0B?style=flat-square&logo=githubactions&logoColor=white) | Pre-release / test builds generated from CI workflow runs (`workflow_dispatch`) | `SonNote-<version>-*.apk` |

### Supported Architectures (Split APKs)
- **ARM64 (`arm64-v8a`)**: `SonNote-1.0-Arm64.apk` — Modern 64-bit Android devices (recommended).
- **ARMv7 (`armeabi-v7a`)**: `SonNote-1.0-Arm.apk` — Legacy 32-bit ARM devices.
- **Universal**: `SonNote-1.0-universal.apk` — Compatible across all supported ABIs.

### Google Play Protect & Verification
- Every Release APK includes verified Google dependency metadata (`dependenciesInfo`), `usesCleartextTraffic="false"`, zero dangerous/internet permissions, and non-debuggable R8-minified bytecode.
- CI verifies all release APKs using `zipalign`, `apksigner` (APK Signature Scheme v2), and `aapt2` checks, and publishes `SHA256SUMS.txt` alongside the signing certificate fingerprint.
- **For consistent developer identity in Google Play Protect across updates**, add `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` in your GitHub Repository Secrets. During APK installation on Android, allow **Google Play Protect** to scan the APK when prompted.

---

## Tech Stack & Specifications

| Category | Specification |
| :--- | :--- |
| **App Name / Launcher Label** | `Son Note` (`Note`) |
| **Package / Application ID** | `com.aistudio.folionotes.qrtxmn` |
| **Primary Language** | Kotlin (`2.4.21`) |
| **UI Framework** | Jetpack Compose + Material Design 3 |
| **Local Persistence** | Room (`2.7.0`) + Preferences DataStore (`1.1.7`) |
| **Supported Languages (UI)** | English (`en`) |
| **SDK Range** | Min SDK `29` (Android 10) &ndash; Target / Compile SDK `36` |
| **Build Toolchain** | Gradle `9.3.1` (Kotlin DSL) &bull; AGP `9.1.1` &bull; JDK `21` |
| **CI/CD Workflow** | [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) |

---

## Building Locally

```bash
# Build split Release APKs (ARM64, ARMv7, Universal)
gradle assembleRelease -PenableAbiSplits=true

# Build Beta / Debug APK
gradle assembleDebug

# Run local unit & Robolectric tests
gradle :app:testDebugUnitTest
```
