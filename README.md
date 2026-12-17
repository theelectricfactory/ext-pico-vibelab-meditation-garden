# Meditation Garden

## Overview

Meditation Garden is a guided meditation for PICO headsets. The user sits in a 3D garden under a changing sky,
picks a 3, 5 or 10 minute session, and follows a spoken script with guided breathing through three phases:
Grounding, Syncing and Awakening. The app is available in English and Simplified Chinese.

Meditation Garden is made to be published on **PICO VibeLab**.

### Features

- **Three session lengths**: 3, 5 or 10 minutes. The longer sessions add lines to the same script.
- **A spoken script**: every line is read by a recorded voice, in English or Chinese, and shown on a floating card
  that follows the user's gaze slowly, round and up and down.
- **Guided breathing**: a 4 / 2 / 6 / 2 second pattern (breathe in, hold, breathe out, rest), with spoken cues, that the balls of
  light around the user swell and shrink with.
- **Three skies, one per phase**: each fades into the next, with its own clouds, mountains, moons and twinkling
  stars in front of it, and the garden's light changes tone with it.
- **A living garden**: swaying cattails and flowers, flickering candles, petals that rise into the air, butterflies
  that wake and fly around the user, and little gold lights that rise in the last phase.
- **Sound**: background music, a gong at the start of each new phase, and soft chimes.
- **Language picker**: English or 中文, chosen on the start card. The first launch follows the device language,
  and the choice is remembered.
- **Exit button** under every screen: it pauses the session and asks before closing the app.

## Tech Stack

### Platform

PICO OS 6. A full-space app: one Stage (the default container, `StageStyle.Full`) that opens at launch, with one
SpatialUI panel (`AttachmentPanel`) for the cards and the script, and the 3D scene around the user. The app asks
for no permissions.

### Language and SDK

- **Kotlin** 2.0.0, with **Jetpack Compose** through PICO SpatialUI.
- **PICO Spatial SDK**, BOM `com.pico.spatial:bom:6.2.8`:

  | Module | Used for |
  |---|---|
  | `com.pico.spatial.core:core` | The 3D scene (ECS): entities, models, materials, textures, lights, skeletal animation. |
  | `com.pico.spatial.ui:platform` | The launch activity, Stage navigation and container lifecycle. |
  | `com.pico.spatial.ui:foundation` | The Stage DSL, `SpatialView` with its panel attachment, hover effects and controller haptics. |
  | `com.pico.spatial.ui:design` | `PicoTheme`, typography and text. |
  | `com.pico.spatial.tracking:tracking` | The head pose (`HMDTrackingProvider`), to place the panel and the scene around the user. |

### Build

| | |
|---|---|
| Gradle | 8.13 (wrapper included) |
| Android Gradle Plugin | 8.13.2 |
| Java | 11 (source and target) |
| compileSdk / minSdk / targetSdk | 35 / 35 / 35 |
| ABI | `arm64-v8a` |

### Content creation tools

- ElevenLabs
- Tripo AI
- Figma Make
- Weavy
- Blender
- OpenAI

## AI Model

Claude Opus 5.5 (Anthropic).

## Requirements and Setup

- PICO Spatial SDK 6.2. It is downloaded by Gradle from the Volcengine Maven repository declared in
  `settings.gradle.kts`.
- JDK 17 or newer, needed to run Android Gradle Plugin 8.13. The code itself targets Java 11.
- Android SDK with API level 35.
- A PICO headset running PICO OS 6, or the PICO emulator.
- Recommended: the PICO CLI (`npm install -g @picoxr/pico-cli`), to run the PICO emulator and install the app on a
  headset or emulator.

Create `local.properties` in the project root with the path to your Android SDK:

```properties
sdk.dir=/path/to/Android/sdk
```

## Build

For testing, build the debug APK:

```bash
./gradlew :app:assembleDebug
```

It is written to `app/build/outputs/apk/debug/app-debug.apk`, signed with the local debug key, ready to install on a
headset or the emulator.

For release, build the release APK:

```bash
./gradlew assembleRelease
```

It is written to `app/build/outputs/apk/release/app-release-unsigned.apk`. No release signing is configured: the
APK is unsigned, and PICO signs it when the app is published.

## Project Structure

```
app/src/main/
├── java/com/pico/theelectricfactory/vibelab/
│   ├── Main.kt        # the default Stage
│   ├── platform/      # Application and launch activity
│   ├── meditation/    # pure Kotlin: script, timeline, breathing, flow, layouts and timings
│   ├── content/       # Spatial SDK and Compose: scene, skies, garden, effects, sound, panel UI
│   └── theme/         # typography and theme
├── assets/            # 3D models, sky panoramas and layers, font licenses
└── res/               # audio (voice, music, effects), fonts, icons, strings
```
