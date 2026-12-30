# Brahmi Meme Studio

**Brahmi Meme Studio** is a native Kotlin, Jetpack Compose, and Material 3 offline-first Android app for creating image memes and multi-track video memes with zero cloud dependencies, zero mandatory accounts, zero API keys, and zero forced watermarks.

---

## Core Architecture

- **UI Layer:** Jetpack Compose + Material 3 (`edge-to-edge`, adaptive spacing, dark studio workspace with light/dark theme toggle).
- **State & Navigation:** MVVM (`ViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) and Navigation Compose with type-safe routes.
- **Persistence (100% On-Device):**
  - **Room (`meme_studio_offline.db`):** Projects, recent/favorite templates, custom fonts metadata, stickers metadata, and autosave history.
  - **DataStore (`meme_studio_preferences`):** Theme, export defaults, autosave toggles, and editor preferences.
  - **App-Internal Files & MediaStore / SAF:** Project thumbnails, imported custom TTF/OTF fonts, zero-permission Photo Picker imports, and exported PNG/JPG/WebP/MP4 media saved under `Pictures/BrahmiMemeStudio` and `Movies/BrahmiMemeStudio`.
- **Media & Rendering Engines:**
  - **Image Engine (`ImageRenderEngine`):** Layered offscreen Canvas renderer supporting images, shapes, speech bubbles, stickers, outlines, shadows, gradients, letter/line spacing, rotation, opacity, filters, and PNG/JPG/WebP export.
  - **Video Engine (Media3 `1.11.1`):**
    - `ExportEngine`: Multi-asset `Composition` + `Transformer` MP4 pipeline with `StatFs` storage pre-check, cancellation, and explicit codec error reporting.
    - `VideoCompositorBuilder`: Custom `VideoCompositorSettings` supporting main video sequence plus overlay PiP video and image tracks with NDC anchor mapping, scale, rotation, flip, opacity, transitions, keyframe motion, and clip timestamp gating.
    - `AudioSequenceBuilder`: Multi-track audio mixing (`withAudioFrom`) with per-clip volume, mute, trimming, start offsets, fade-in/fade-out, and `tanh` soft-clipping limiter (`EnvelopeGainAudioProcessor`).
    - `AnimatedTextOverlayRenderer`: Frame-accurate `BitmapOverlay` rendering multilingual captions (English, Telugu, Hindi/Devanagari) with `KeyframeEngine` interpolation and preset animations (`POP_IN`, `FADE`, `SLIDE_UP`, `BOUNCE`, `TYPEWRITER`, `ZOOM_PULSE`).

---

## Features

- **Home Studio:** Quick create buttons (Image & Video), social canvas presets, recent projects, favorite templates, Font Studio shortcut.
- **71 Editable Templates & 72 Stickers:** Offline curated catalog with search and category filters (64 standard meme templates + 7 creator styles).
- **Image Meme Editor:** Unlimited editable layers (text, image, sticker, shape, speech bubble), drag/resize/rotate, top/bottom captions, gradients/outlines/shadows, crop/flip/rotate, brightness/contrast/saturation/blur/grayscale filters, undo/redo, autosave, PNG/JPG/WebP export.
- **Multi-Track Video Editor:** Main video track, additional PiP/video overlay tracks, image overlay tracks, animated captions, multiple audio tracks/SFX with fade and volume controls, playback preview, and MP4 export.
- **Font Studio:** 12 bundled Google Fonts (`res/font/*.ttf`) including **Anton**, **Bebas Neue**, **Oswald**, **Roboto**, **Open Sans**, **Lato**, **Playfair Display**, **Pacifico**, **Bangers**, **Plus Jakarta Sans**, **Noto Sans Telugu**, and **Noto Sans Devanagari**, plus local `.ttf`/`.otf` import via SAF.
- **Settings & About:** Theme controls, autosave toggle, export defaults, and Brahmi Meme Studio branding/version info.

---

## Rebranding & Data Preservation Notes (Batch G)

To guarantee zero data loss for existing installations upgrading from Meme Studio:

- `applicationId` remains **`com.aistudio.memestudio.k8m2qx`**
- `namespace` remains **`com.example`**
- Room database name remains **`meme_studio_offline.db`**
- DataStore preferences name remains **`meme_studio_preferences`**
- All existing projects, autosave snapshots, custom imported fonts, favorites, and user preferences are preserved seamlessly.
- Exported files now default to the `brahmi_` filename prefix and `BrahmiMemeStudio` gallery folders.

---

## Build & Verification Commands

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run unit + Robolectric JVM tests
./gradlew :app:testDebugUnitTest
```

See [HARDWARE_VALIDATION_CHECKLIST.md](HARDWARE_VALIDATION_CHECKLIST.md) for the physical-device MP4 export validation status and checklist.
