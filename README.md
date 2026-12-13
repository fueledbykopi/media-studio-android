# Media Studio Android v4.0

**made with love by Viee. instagram:@codingmom.ai**

Native Android Jetpack Compose companion app for **Media Studio ULTIMATE**, featuring a clean, uncluttered **Apple iOS-inspired UI** with full **Light & Dark Mode** support and all **15 Modules** from the CLI edition.

## Features
- **Apple iOS Design (Light / Dark / System):** Crisp grouped cards, squircle icon badges, segmented controls, floating translucent bottom navigation bar, and zero visual clutter.
- **All 15 Modules On-Device (FFmpegKit 16KB):**
  - **Phase 1 (M1–M5):** Trim/Cut, Merge, Crop/Resize (`9:16`, `16:9`, `1:1`, `4:5` with `blur_bg`/`crop`/`pad`), Pitch-Corrected Speed, Rotate/Flip, Extract Audio (MP3/WAV/AAC), Mute, Volume/Fade, BGM Mixer, Image Watermark, Subtitle Burn-In, Color/Blur Filters, Auto Thumbnail, Format Converter (MP4/MKV/WebM/2-Pass GIF), Smart 2-Pass Compression.
  - **Phase 2 (M6–M10):** Auto-Silence Cut, Whisper AI Captions (Groq/OpenAI), Scene Auto-Split, Smart Reframe, Xfade Transitions, Split Screen, PiP, 3D `.cube` LUT, Chroma Key, 2-Pass Vidstab Stabilization, Ken Burns, `-14 LUFS` Loudnorm, FFT Denoise, Auto-Duck BGM, Audio Visualizer, Metadata/Chapters, Strip EXIF/GPS, Reverse, Boomerang, HLS/DASH Streaming, Raw FFmpeg.
  - **Phase 3 (M11–M15):** Multi-Track NLE & Keyframes + Proxy + Undo/Redo, Frame Scrubber & Audio Waveform Inspector, Kinetic Subtitles, Procedural Overlays, AI Viral Clipper, Safe-Zone Guide, Multi-Ratio Export Matrix, Segment Cache, Background Job Queue, SSH Offload Script Generator.
- **18 Presets:** Includes **Vox Media**, **Johnny Harris**, **NYT Visual**, **Bloomberg Data**, **Kurzgesagt Cosmic**, **Apple Keynote**, **Netflix Docu**, **Creator Pro**, plus Shorts, Reels, TikTok, WhatsApp, YouTube, etc.
- **Remotion v4 Cloud Render:** Trigger GitHub Actions `render.yml` directly from the **Presets & Cloud** tab across 13 themes & 4 compositions (`EditorialExplainer`, `StudioFrame`, `PromoCard`, `ThumbnailCard`).
- **Downloads Visibility:** All rendered files are automatically published to `Download/MediaStudio/`.

## GitHub Actions APK Build
Push to `main` (or trigger **Build Android APK** manually in Actions) to compile:
- `MediaStudio-Android-debug.apk`
- `MediaStudio-Android-release.apk`
