# Media Studio Android — CapCut & Instagram Edits Edition

**made with love by Viee. instagram:@codingmom.ai**

Full-featured, non-destructive mobile video editor built with **Jetpack Compose + Media3 ExoPlayer + FFmpegKit (16KB)** in a clean, uncluttered **Apple iOS Light & Dark Mode** interface.

## Workflow (Just Like CapCut & Instagram Edits)
1. **Projects Hub (`+ New Project`):** Pick a video to launch straight into the interactive multi-track timeline, or resume any saved project.
2. **Ideas & Teleprompter:** Save hooks and video scripts as sticky notes and read them with the built-in auto-scrolling **Teleprompter**.
3. **Interactive Multi-Track Timeline Editor:**
   - **Live Media3 ExoPlayer Preview** with real-time WYSIWYG Text, Vox Yellow Highlighter, Progress Bar, Countdown, and TikTok/Reels/Shorts **Safe-Zone** overlay.
   - **5 Dedicated Tracks:** Video (with `◇` xfade transitions & `+` append), Text/Auto-Captions, Overlay/PiP/Green Screen Cutout, Audio/Voiceover, and FX/Color.
   - **Bottom Tool Dock:** `Edit` (Split at playhead, Speed 0.25x–4x + Pitch Lock, Rotate/Mirror, Reverse, Boomerang, Transitions), `Audio` (BGM, In-App Mic Voiceover Recorder, Voice Effects Deep/High/Robot/Radio, Auto-Duck, `-14 LUFS` Loudnorm, Denoise), `Text` (Pop Captions, Vox Yellow Highlighter, Lower-Third, Whisper AI Auto-Captions), `Overlay` (PiP, Green Screen Chroma Cutout, Spring Keyframes), `Effects` (35mm Grain, Retro VHS, Chromatic Glitch, Glow), `Filters` (18 Looks including Vox Media, Johnny Harris, NYT Visual, Bloomberg, Kurzgesagt, Apple Keynote, Netflix Docu, Creator Pro + `.cube` LUT + HSL), `Format` (`9:16`, `16:9`, `1:1`, `4:5`, `21:9`), `AI Pro` (Auto-Silence Jump-Cut, Strip EXIF/GPS).
4. **Export Sheet:** 720p/1080p/2K/4K, 24/30/60fps, MP4/HEVC/WebM/GIF/MP3, Multi-Ratio Matrix (`9:16 + 16:9 + 1:1`), live FFmpeg Dry-Run inspection, auto-published to `Download/MediaStudio/`.

## GitHub Actions (Release APK Only)
Workflow `.github/workflows/build-apk.yml` runs JVM unit tests and compiles **Release APK only** (`MediaStudio-Android-release`).
