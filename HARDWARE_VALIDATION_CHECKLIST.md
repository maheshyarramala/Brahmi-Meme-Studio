# Brahmi Meme Studio — Hardware Validation Checklist (Batch G)

> **Environment Note:** This project is built and tested in a cloud container without an attached Android Emulator or physical Android device (`adb` is unavailable). Physical-device hardware encoding, GPU OpenGL compositing, and real-time audio/video sync **cannot** be claimed as verified here and must be run on target devices before production release.

---

## Status Legend

- **Verified in automated tests** — Covered by unit or Robolectric JVM tests that ran and passed.
- **Verified using emulator** — Tested on an Android Emulator (none available in this environment).
- **Verified using physical device** — Tested on real Android hardware (none available in this environment).
- **Not yet verified** — Implementation is complete and compiles, but runtime/hardware execution is still required.

---

## Validation Matrix

| Category | Check Item | Status | Notes / Verification Target |
| --- | --- | --- | --- |
| **Container & Codecs** | MP4 container muxing | Not yet verified | Verify output opens in Android Gallery, Google Photos, VLC, and WhatsApp. |
| | H.264 (`video/avc`) hardware encoding | Not yet verified | Verify Media3 `Transformer` selects hardware AVC encoder without fallback crash on Qualcomm, MediaTek, and Exynos SoCs. |
| | AAC (`audio/mp4a-latm`) encoding | Not yet verified | Verify 48 kHz / 44.1 kHz stereo audio plays cleanly without drift or crackling. |
| **Resolution & Frame Rate** | 720p (1280×720 / 720×1280) export | Not yet verified | Validate aspect preservation, sharpness, and bitrate across 16:9, 9:16, 1:1 presets. |
| | 1080p (1920×1080 / 1080×1920) export | Not yet verified | Monitor encoder memory ceiling and thermal throttling on mid-range (4–6 GB RAM) devices. |
| | FPS stability (24 / 30 / 60 fps) | Not yet verified | Confirm no dropped frame spikes or variable-frame-rate audio desync. |
| **Multi-Track Video Compositing** | Multi-clip main sequence concatenation | Not yet verified | Verify seamless cuts and accurate duration across 3+ mixed-resolution clips. |
| | Additional video tracks & PiP overlays | Not yet verified | Confirm `VideoCompositorBuilder` NDC anchors, scale, rotation, flip, and opacity match preview frame-for-frame. |
| | Image overlays on video | Not yet verified | Verify PNG transparency, z-order stacking, and clip start/end visibility windows. |
| | Compositor math (size, clipping window, NDC, alpha) | Verified in automated tests | Covered by JVM tests on `VideoCompositorBuilder`. |
| **Audio Mixing** | Main video audio + multiple BGM + SFX tracks | Not yet verified | Confirm Media3 `withAudioFrom` mixes concurrent sources cleanly on device. |
| | Volume, mute, trim, offset, fade-in/out | Not yet verified | Verify audible smooth fade ramps and mute isolation during hardware playback. |
| | Soft-clipping limiter & envelope math | Verified in automated tests | Covered by JVM tests on `AudioMixingMath`. |
| | Audio/video synchronization over 60s+ | Not yet verified | Check lip-sync and SFX transient alignment at start, midpoint, and end of long exports. |
| **Animated Text Export** | Pop, Fade, Slide Up, Bounce, Typewriter, Zoom Pulse | Not yet verified | Inspect exported frames to verify smooth motion matching editor preview. |
| | Custom keyframe interpolation | Not yet verified | Verify multi-keyframe position/scale/rotation/opacity paths render accurately. |
| | English, Telugu, Hindi/Devanagari glyph shaping | Not yet verified | Inspect complex ligatures (e.g., Telugu conjuncts, Devanagari matras) in exported MP4 frames. |
| | Overlay empty/window/release lifecycle | Verified in automated tests | Covered by JVM/Robolectric tests on `AnimatedTextOverlayRenderer`. |
| **Stability & Resource Safety** | Export cancellation mid-flight | Not yet verified | Confirm `Transformer.cancel()` releases codecs immediately and leaves no corrupt `.mp4` in MediaStore. |
| | Insufficient storage handling (`StatFs`) | Not yet verified | Test with low free space to confirm graceful error dialog before export starts. |
| | Large file / long clip (3–5 min) export | Not yet verified | Monitor heap usage, GC pressure, and completion without OOM. |
| | Temporary file cleanup on success/cancel/error | Not yet verified | Confirm cache directory has zero leaked temp files after repeated exports. |
| | External app playback compatibility | Not yet verified | Test exported `brahmi_*.mp4` in Google Photos, Files, Instagram Reels, YouTube Shorts, and WhatsApp. |
| **Rebranding & Data Safety** | App name, splash, settings, `brahmi_` prefix | Verified in automated tests | Verified by Robolectric/unit resource and manager checks. |
| | Room DB / DataStore preservation (`meme_studio_offline.db`, `meme_studio_preferences`) | Verified in automated tests | Schema and database name preserved; upgrade migration test recommended on a device with prior v1 data. |
| | 64 templates, 72 stickers, 12 bundled fonts | Verified in automated tests | Catalog counts and bundled assets validated via JVM/Robolectric tests. |

---

## Manual Physical-Device Test Procedure

1. Install a v1 build (if testing upgrade path), create an image meme, a video meme, favorite a template, and save a custom font.
2. Install the Batch G **Brahmi Meme Studio** APK over it (same `applicationId`: `com.aistudio.memestudio.k8m2qx`).
3. Verify splash screen, launcher icon, home header, and About card show **Brahmi Meme Studio**, and all prior projects/preferences remain intact.
4. Create a 1080p video project with:
   - 2+ trimmed main video clips
   - 1 PiP overlay video clip with rotation and 70% opacity
   - 1 PNG sticker/image overlay
   - 1 Telugu or Hindi animated caption (`TYPEWRITER` or `BOUNCE`) + 1 English `POP_IN` caption
   - Main audio at 80%, 1 looping BGM track at 35% with 1.5s fade-in/out, and 1 SFX hit at +3.0s
5. Export to MP4, inspect `Movies/BrahmiMemeStudio/brahmi_*.mp4` in Files/Photos/VLC, and verify codec info (`avc1`, `mp4a`), resolution, FPS, sync, audio levels, and text animation timing.
6. Start a second export and tap **Cancel** at ~40%; verify immediate stop, clean cache, and no partial entry in Gallery.
7. Repeat on at least one low/mid-range Android 10–12 device and one recent Android 14–16 device.
