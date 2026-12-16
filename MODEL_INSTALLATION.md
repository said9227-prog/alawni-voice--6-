# ALAWNI VOICE – العوني الصوتي

Native Android offline English voice assistant powered by **Moonshine Tiny** (`ai.moonshine:moonshine-voice:0.1.6`), Jetpack Compose, Foreground Overlay Service, Room, DataStore, and Android Accessibility.

## Moonshine Tiny Model Installation Guide

Moonshine Tiny is **not bundled inside the APK** so the app stays lightweight and opens immediately on first launch.

### Option A: In-App Download (Recommended)
1. Open **ALAWNI VOICE** → **AI MODEL MANAGER**.
2. Tap **Download Moonshine Tiny**.
3. Review the model size (~27.5 MB) and confirm.
4. Files are downloaded with HTTP `Range` resume support, verified with SHA-256 & ORT binary header checks, and mirrored to:
   `Internal Storage/Download/ALAWNI VOICE/Models/moonshine-tiny/`

### Option B: Offline Import (Download Folder / File Manager)
1. Place the Moonshine Tiny (`tiny-en` quantized) files in `Download/ALAWNI VOICE/Models/moonshine-tiny/` or any folder:
   - `encoder_model.ort`
   - `decoder_model_merged.ort`
   - `tokenizer.bin`
   - (optional) `config.json`, `manifest.json`
2. Open **AI MODEL MANAGER** → **Import Files** or **From Folder** (uses Android Storage Access Framework; no broad storage permissions requested).
3. Tap **Verify Model** to confirm runtime compatibility.

## Building APK via GitHub Actions
Push to `main` or trigger **Actions → Android APK Build & Test** to run `:app:testDebugUnitTest`, `:app:assembleDebug`, and archive APKs in GitHub Actions Artifacts.
