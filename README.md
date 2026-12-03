<table>
  <tr>
    <td width="136" align="center" valign="middle">
      <img src="app/src/main/res/drawable/ic_launcher_art.webp" width="120" height="120" alt="Son Note App Icon" />
    </td>
    <td valign="middle">
      <h1>Son Note</h1>
    </td>
  </tr>
</table>

<p>
  <strong>Private, 100% Offline Notes &amp; Tick-List App for Android</strong><br />
  <sub>Crafted by <strong>Vilson Sonkar</strong> &bull; Version <code>1.0</code> &bull; Android 9+ (SDK 28 &ndash; 36)</sub>
</p>

<p align="left">
  <!-- Release & Workflow Badges -->
  <a href="../../releases">
    <img src="https://img.shields.io/badge/Release_Build-v1.0_APK-2EA44F?style=for-the-badge&logo=android&logoColor=white" alt="Release Build" />
  </a>
  <a href="../../actions/workflows/release-apk.yml">
    <img src="https://img.shields.io/badge/GitHub_Actions-Auto_Release-F59E0B?style=for-the-badge&logo=githubactions&logoColor=white" alt="GitHub Actions Auto Release" />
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

### Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/Screenshot_20261201-191834_fe10b79b.png" width="220" alt="Son Note Home Screen Grid View" /><br />
      <sub><strong>Home Screen (Grid View)</strong></sub>
    </td>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/Screenshot_20261201-191838_9743ca23.png" width="220" alt="Son Note Text Note Editor" /><br />
      <sub><strong>Text Note Editor</strong></sub>
    </td>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/Screenshot_20261201-191844_8b4bfef7.png" width="220" alt="Son Note Tick List Editor" /><br />
      <sub><strong>Tick List Editor</strong></sub>
    </td>
  </tr>
</table>

### 1. Notes & Tick Lists (Editor)
- **Dual Note Modes**: Create rich **Text Notes** or interactive **Tick Lists** (checklists), and convert between them anytime from the editor top bar.
- **Distraction-Free Writing**: Clean editorial canvas with **Newsreader** serif headings and **Plus Jakarta Sans** body typography, configurable text sizes (`12–40sp`, default `18sp`), and left/center/right alignment.
- **Labels & Pinning**: Organize notes with color-coded custom labels (shown as card borders on Home and label pills in Editor) and pin important items to the top.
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
- **Grid View**: Configure grid columns and rows (defaults to **2 columns × 4 rows**).
- **Select Storage**: Choose a custom storage folder for `.txt` files or use the default `Download/Son Note` folder.
- **App Info Footer**: Displays the app icon, **Son Note**, **Vilson Sonkar**, and current app version at the bottom of Settings.

### 5. Privacy & Security
- **100% Offline Architecture**: Requests **no internet permission**, runs **no background telemetry**, and uses **no cloud tracking**.
- **On-Device Storage**: All notes, checklists, tags, and preferences stay strictly on your device using **Room SQLite** and **Preferences DataStore**.

---

## Builds & Downloads

### Release & Beta Channels
| Build Type | Status Icon | Description | Naming Convention |
| :--- | :---: | :--- | :--- |
| **Release Build** | ![Release](https://img.shields.io/badge/Release-Signed_%26_Minified-2EA44F?style=flat-square&logo=android&logoColor=white) | ProGuard-minified, resource-shrunk split APKs published via GitHub Releases | `SonNote-1.0-arm64.apk`<br>`SonNote-1.0-arm.apk`<br>`SonNote-1.0-universal.apk` |
| **Manual / Tag CI** | ![CI](https://img.shields.io/badge/Workflow-Manual_%2F_Tag-F59E0B?style=flat-square&logo=githubactions&logoColor=white) | Automated APK release workflow via `push`, `release`, or `workflow_dispatch` | `SonNote-<version>-*.apk` |

### Supported Architectures (Split APKs)
- **ARM64 (`arm64-v8a`)**: `SonNote-1.0-arm64.apk` — Modern 64-bit Android devices (recommended).
- **ARMv7 (`armeabi-v7a`)**: `SonNote-1.0-arm.apk` — Legacy 32-bit ARM devices.
- **Universal**: `SonNote-1.0-universal.apk` — Compatible across all supported ABIs.

### Google Play Protect & Verification
- Every Release APK includes verified Google dependency metadata (`dependenciesInfo`), `usesCleartextTraffic="false"`, zero dangerous/internet permissions, and non-debuggable R8-minified bytecode.
- CI verifies all release APKs using `zipalign`, `apksigner` (APK Signature Schemes v1, v2, and v3), and `aapt2` checks, uploading only the three separate signed APKs to GitHub Releases.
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
| **SDK Range** | Min SDK `28` (Android 9) &ndash; Target / Compile SDK `36` |
| **Build Toolchain** | Gradle `9.3.1` (Kotlin DSL) &bull; AGP `9.1.1` &bull; JDK `21` |
| **CI/CD Workflow** | [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) |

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
