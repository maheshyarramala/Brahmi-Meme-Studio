# Brahmi Meme Studio — Google Play Release & QA Kit

**Release Candidate:** `v1.0.0-rc1` (`versionCode = 2`, `versionName = "1.0.0-rc1"`)  
**Application ID:** `com.aistudio.memestudio.k8m2qx`  
**Namespace:** `com.example`  
**SDK Targets:** `minSdk = 24` | `compileSdk = 37` | `targetSdk = 37`  
**Architecture:** Offline-first Android (Kotlin, Jetpack Compose, Material 3, Room `meme_studio_offline.db`, DataStore `meme_studio_preferences`, Media3)

---

## 1. Google Play Store Listing Metadata

- **App Name (18 / 30 chars):** `Brahmi Meme Studio`
- **Short Description (76 / 80 chars):** `Offline meme, poster, photo & multi-track video editor. Zero watermarks.`
- **Primary Category:** `Photography` *(secondary option: `Video Players & Editors`)*
- **Content Rating Target:** `Everyone` / `PEGI 3` (user-generated creative tool with no network, ads, chat, or account system; declare accurately in IARC questionnaire).
- **Pricing / Monetization:** Free, no ads, no subscriptions, no in-app purchases, no watermarks.

### Full Description

> Create expressive memes, posters, collages, and multi-track videos completely offline — with zero watermarks, zero mandatory accounts, and zero cloud uploads.
>
> **Image & Typography Studio**
> - Multilingual typography tuned for Telugu, Hindi, and English with bundled fonts, size, bold/italic/underline, letter & line spacing, alignment, stroke, border, padding, background, gradients, shadows, outer glow, 3D extrusion, perspective, and curved text.
> - Non-destructive layer editing with drag/resize/rotate gestures, multi-select, layer grouping, undo/redo, and automatic local project saving.
> - Creative photo tools including Duotone, RGB Tone Curves (Master/R/G/B), Clone Stamp brush, and custom offline transparent PNG/WebP sticker libraries.
> - Export crisp PNG, JPEG, WebP, or animated meme outputs with zero watermarks.
>
> **Multi-Track Video Editor**
> - Multi-track video, audio, overlay/Picture-in-Picture, and caption timeline editing.
> - Speed adjustment with pitch preservation across slow-motion and fast-motion presets.
> - Offline Reverse Video encoding with bounded memory usage, safe resolution scaling, cooperative cancellation, and independent audio options (Mute or Reversed Audio).
> - Optional microphone voice-over recording stored solely on your device.
> - SRT subtitle import and export.
>
> **Privacy & Offline-First Design**
> - Works fully offline without the `INTERNET` permission.
> - No login, no analytics SDKs, no advertising SDKs, and no external servers.
> - Zero broad media permissions — uses the Android system Photo Picker for selecting photos and videos.

---

## 2. Manifest & Permissions Audit

Verified against `app/src/main/AndroidManifest.xml`:

| Entry | Status | Justification |
|---|---|---|
| `android.permission.RECORD_AUDIO` | Runtime (dangerous) | Optional voice-over recording inside the Video Editor. Requested only when the user taps Record. |
| `android.permission.INTERNET` | **Not declared** | App is 100% offline-first. |
| `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` | **Not declared** | Uses zero-permission Android Photo Picker (`PickVisualMedia`). |
| `android.hardware.camera` (`required="false"`) | Optional feature | Does not restrict device compatibility on Play Store. |
| `android.hardware.microphone` (`required="false"`) | Optional feature | Devices without a microphone can still install and use all other features. |
| `android:allowBackup="true"` | Enabled | Uses `@xml/data_extraction_rules` and `@xml/backup_rules` for Android OS Auto Backup. |
| `androidx.core.content.FileProvider` | `exported="false"` | Shares exported memes/videos safely via temporary URI permissions. |

---

## 3. Data Safety Declaration (Google Play Console)

Because Brahmi Meme Studio declares **no `INTERNET` permission**, no cloud SDKs, no ads, and no analytics:

- **Does the app collect or share any required user data types?** **No.**
- **Data collected off-device:** None. All projects (`meme_studio_offline.db`), preferences (`meme_studio_preferences`), imported custom stickers, voice-over clips, and exported files stay on the user's device.
- **Data shared with third parties:** None.
- **Data encrypted in transit:** Not applicable (no network transmission).
- **Deletion mechanism:** Users can delete projects, custom stickers, and cached exports directly inside the app, or clear app storage / uninstall at any time.
- **Backup disclosure:** `android:allowBackup="true"` is enabled; users with Google Android Backup turned on in system settings may have app data backed up by the Android operating system under Google's OS backup rules.

---

## 4. Privacy Policy Draft (Host Publicly Before Submission)

> **Privacy Policy for Brahmi Meme Studio**  
> **Effective Date:** [Insert Launch Date]  
> **Developer / Contact:** yarramalamaheshbabu@gmail.com
>
> Brahmi Meme Studio ("the App") is an offline-first image and video editing application.
>
> 1. **No Account or Data Collection:** The App does not require sign-in and does not collect, transmit, sell, or share personal data with the developer or any third party. It does not request the `INTERNET` permission and contains no ads, trackers, or cloud analytics SDKs.
> 2. **Media Selection:** Photos, videos, and stickers you select are imported via the Android system picker and processed locally on your device.
> 3. **Optional Microphone Permission:** The App requests microphone access (`RECORD_AUDIO`) only if you choose to record a voice-over inside the Video Editor. Recordings remain strictly on your device until you choose to export or share them.
> 4. **Local Storage & Backup:** Projects, custom stickers, and preferences are stored locally in app-private storage (`meme_studio_offline.db` and `meme_studio_preferences`). Standard Android Auto Backup (`allowBackup="true"`) may back up app data via your device's operating system settings.
> 5. **Exporting & Sharing:** Files you export are saved locally and shared only when you explicitly invoke the Android Share Sheet.
> 6. **Children's Privacy:** The App does not knowingly collect personal information from anyone, including children.
> 7. **Contact:** For questions about this policy, email yarramalamaheshbabu@gmail.com.

*(Host this text at a stable public HTTPS URL such as GitHub Pages before completing the Play Console App Content form.)*

---

## 5. Production Release Signing Setup (GitHub Actions)

The single canonical workflow (`.github/workflows/android-release.yml`) builds **both** a signed release APK (`Brahmi-Meme-Studio-release.apk`) and a signed Google Play App Bundle (`Brahmi-Meme-Studio-release.aab`) only when all three repository secrets exist.

### Generate Upload Keystore (run locally on a trusted machine — NEVER commit the `.jks`)

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

> Note: `app/build.gradle.kts` expects `keyAlias = "upload"` in `signingConfigs.release`. Keep the keystore file and passwords backed up offline.

### Configure GitHub Repository Secrets

Under **GitHub → Settings → Secrets and variables → Actions**, add:

1. `ANDROID_KEYSTORE_BASE64`: single-line Base64 output of `my-upload-key.jks` (`base64 -w 0 my-upload-key.jks` on Linux, or `base64 -i my-upload-key.jks | tr -d '\n'` on macOS).
2. `ANDROID_STORE_PASSWORD`: keystore password.
3. `ANDROID_KEY_PASSWORD`: key password for alias `upload`.

When those secrets are absent, CI honestly publishes a **DEBUG TESTING APK ONLY** (prerelease) and does **not** claim production readiness or produce an AAB.

---

## 6. Store Assets Checklist (Required Before Play Console Review)

- [ ] App Icon: `512 × 512 px` 32-bit PNG (no transparency, matches adaptive launcher icon).
- [ ] Feature Graphic: `1024 × 500 px` PNG or JPEG.
- [ ] Phone Screenshots: Minimum 2 (recommended 4–8), 16:9 or 9:16, showing:
  - Home dashboard
  - Image editor with Telugu/Hindi/English typography
  - RGB Curves / Duotone / Clone Stamp editing
  - Custom stickers library
  - Multi-track video editor with speed & reverse controls
  - Export center (PNG/JPEG/WebP & MP4)
- [ ] Tablet Screenshots (7-inch / 10-inch) if targeting large-screen featured placement.
- [ ] Public HTTPS Privacy Policy URL entered in Play Console.

---

## 7. Physical Android Device QA Matrix (`DEVICE TEST REQUIRED`)

Automated unit/Robolectric tests run on JVM and **cannot** validate real hardware codecs, touch latency, memory pressure, thermals, or OEM gallery apps. Execute this matrix on at least one low/mid-range Android 10–12 device and one modern Android 14–16 device before production rollout:

### Image Editor
- [ ] Drag, resize, rotate, and multi-select group gestures stay smooth with zero jumps or crashes.
- [ ] Telugu, Hindi, and English complex scripts render accurately (matras, conjuncts, curved text, extrusion, shadow, glow).
- [ ] Export PNG, JPEG, and WebP at full resolution; confirm non-zero files appear in Gallery with zero watermarks.
- [ ] Clone Stamp brush paints accurately with reticle aligned under finger; undo/redo restores cleanly.
- [ ] RGB Curves (Master/R/G/B) adjust smoothly and persist after closing and reopening project.
- [ ] Layer grouping/ungrouping persists in `meme_studio_offline.db` across app force-stop/relaunch.
- [ ] Custom transparent PNG/WebP sticker imports via Photo Picker, supports search/favorites/collections, and works in both Image and Video Editors.

### Video Editor & Codecs
- [ ] Speed adjustment (`0.5x`, `1x`, `1.5x`, `2x`, custom): exported MP4 duration and audio pitch match preview.
- [ ] Reverse Video (Mute mode): playable MP4, frames strictly reversed, temp files cleaned up from cache.
- [ ] Reverse Video (Reverse Audio mode): playable MP4 with reversed audio, no static/noise on Android 12–16 devices outputting non-16-bit PCM (safely falls back to muted reverse if decoder emits float PCM).
- [ ] Reverse Video cancellation mid-encode leaves no corrupted MP4 or orphaned temp `.pcm` files.
- [ ] Multi-track video + audio + Picture-in-Picture overlay renders in correct Z-order and sync.
- [ ] Voice-over recording handles permission grant and permanent denial gracefully.
- [ ] SRT subtitle import and export round-trip cleanly including Telugu/Hindi UTF-8 text.

### Stability, Performance, Memory & Battery
- [ ] Cold start time acceptable and splash/home scroll stays jank-free.
- [ ] Repeated large image/video exports (5+ in a row) show no growing heap / `OutOfMemoryError`.
- [ ] `Clear Export Cache` removes `reverse_*`, `chromakey_*`, and stale temp exports.
- [ ] Device battery/temperature remain reasonable during a 30–60s reverse encode and multi-track MP4 export.
- [ ] No crashes on screen rotation, background/resume mid-edit, or low-storage error handling.

---

## 8. Release Rollout Path

1. Confirm all 3 GitHub signing secrets are configured and push tag `v1.0.0-rc1` (or dispatch workflow manually).
2. Download `Brahmi-Meme-Studio-release.aab`, `Brahmi-Meme-Studio-release.apk`, and `SHA256SUMS.txt` from the GitHub Release; verify checksums (`sha256sum -c SHA256SUMS.txt`).
3. Install `Brahmi-Meme-Studio-release.apk` on physical test devices and complete Section 7 QA matrix.
4. Upload `Brahmi-Meme-Studio-release.aab` to **Google Play Console → Internal Testing**, then Closed Testing, before promoting to Production rollout.
