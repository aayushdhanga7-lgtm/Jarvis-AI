# Anu AI — Cute Chill Female Voice Assistant

An Android AI voice assistant built with Kotlin, Jetpack Compose, Gemini Live API (WebSockets via OkHttp), Vosk offline wake-word detection (`Hey Anu` / `OK Anu` / `Anu`), on-device **Owner Voice Lock**, mood-adaptive **3D liquid-glass companion orb** with live colors & emojis, **Auto-Fix Coding + Smart Ideas + Real `.zip` Export**, Android Keystore AES-256-GCM encrypted preferences, Room database, and user-authorized phone controls.

## What's Inside (`com.jarvis.assistant`)
- **Cute Chill Female Personality (`Anu`)**: Default female voice **`Aoede`** (`Leda`, `Kore`, `Zephyr` also highlighted) speaking natural Hindi, English, and Hinglish.
- **Mood-Adaptive 3D Companion Orb (`ui/orb/OrbMood.kt`, `AuraCompanionRenderer.kt`, `FibonacciOrb.kt`)**:
  - Smoothly morphing liquid-glass 3D sphere (plus Arc Sphere, Quantum Torus, Orbital Helix) with 700 orbiting Fibonacci stardust particles.
  - Dynamically shifts aurora colors, blush/smiles/sparkles, and emoji badge across **8 moods** (`Calm`, `Happy`, `Listening`, `Thinking`, `Excited`, `Caring`, `Focus`, `Sleepy`) automatically from conversation mood & voice state, or manually from the **Home Mood Emoji Strip**.
  - Edge-snapping floating mini bubble (`MiniSideCompanion`) with live mood border & emoji badge.
- **Owner Voice Lock (`audio/OwnerVoiceLock.kt`)**:
  - Records 3 short clips locally (`16kHz` PCM) → averages an L2-normalized 19-dim spectral/pitch/ZCR voiceprint → encrypts it in Android Keystore AES-256-GCM.
  - Verifies incoming speaker via cosine similarity (`Relaxed` / `Balanced` / `Strict`) before launching live voice sessions.
  - *Honesty note:* Lightweight on-device acoustic convenience gate — not bank-grade biometric authentication.
- **Master Auto-Fix Coding + Ideas + AI-Builder Prompt + Real `.zip` Export (`coding/CodingEngine.kt`)**:
  - **Autopilot** mode generates multi-file projects, runs an automatic **second Gemini self-audit & auto-fix pass**, suggests **3 bonus feature ideas**, and writes a copy-ready **`AI_BUILDER_PROMPT.md`** so another AI assistant can build the project effortlessly.
  - **Export ZIP** uses Android's zero-permission document picker (`ZipOutputStream`) with path-traversal sanitization and optional `.github/workflows/build-apk.yml` for Android/Kotlin projects.
  - Always labeled `GENERATED — NOT EXECUTED` (never auto-executes code).
- **Offline Wake Word (`wake/VoskWakeWordManager.kt`)**: Listens on-device for `Hey Anu`, `OK Anu`, `Anu` (plus legacy `Jarvis` fallback) with path-safe SAF model import.
- **Encrypted Memory, Prompt Studio & Phone Control**: Separate long-term memory, confirmation-gated verified history deletion, 14 structured prompt categories, and native Android controls with banking/wallet/authenticator/password app blocking.

## Setup Instructions
1. **Gemini API Key** (no Firebase, no hardcoded keys):
   - Launch **Anu** → **Settings** → **1. API Key & Gemini Models**.
   - Enter your Gemini API key (encrypted at rest via Android Keystore AES-256-GCM).
2. **Voice Selection**:
   - Default cute female voice is **`Aoede`**; tap **PREVIEW** to hear `Aoede`, `Leda`, `Kore`, `Zephyr`, or others live.
3. **Owner Voice Lock (Optional)**:
   - Open **Settings → 3B. Owner Voice Lock → ENROLL MY VOICE (0/3)** and record 3 short phrases.
4. **Offline Wake Word (Vosk, Optional)**:
   - Download `vosk-model-small-en-us-0.15.zip`, import it via **Settings → 3. Offline Wake Word → IMPORT MODEL ZIP**, enable the toggle, and grant mic/notification permissions.

## Build APK
```bash
./gradlew :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk` (also auto-built via `.github/workflows/build-apk.yml`).

*Note: Hardware microphone/AEC, Owner Voice Lock tuning, torch, Vosk screen-off wake word, and AccessibilityService flows should be tested on a physical Android device.*
