# Health Tracker

A single-screen Android proof of concept that reads blood pressure values from a photo. Take a picture of a blood pressure monitor (or pick one from the gallery) and **Gemini Nano** extracts **SYS**, **DIA** and **PPM** on the device. You confirm the values in a form, and the latest record appears at the top of the screen.

Extraction runs entirely on-device through the ML Kit GenAI Prompt API. No cloud API is called and the photo never leaves the phone.

> This is a POC, not a medical device. It does not interpret the values.

## Demo

![Health Tracker reading a blood pressure monitor photo](docs/demo.gif)

The GIF shows the full flow: pick a photo, wait while the app reads it, confirm the values in the form, and see the latest record at the top of the screen.

## Features

- Take a photo or choose one from the gallery.
- On-device extraction of SYS, DIA and PPM with Gemini Nano (Structured Output).
- A reading-method selector (Auto, Nano, Gemma, OCR), a live timer while it reads, and a log of recent runs with the time each took. "Run again on last photo" tries another method on the same photo, so results and speed can be compared.
- Optional offline Gemma 4 E2B model (about 2.5 GB, downloaded from the app on request) for phones without Gemini Nano, run with LiteRT-LM like Google AI Edge Gallery.
- OCR fallback (ML Kit Text Recognition) on devices without Gemini Nano, so the app also works on phones like the Galaxy S24 and on emulators.
- Confirmation form, pre-filled and validated, that you can edit or cancel.
- Latest-record card with timestamp (`HH:mm : dd:MM:yy`), or an empty state.
- Clear errors for a denied camera permission, an unreadable image, or missing values. A failure never overwrites the previous record.

## Requirements

- Android Studio with a recent AGP 9 setup, and JDK 11 or newer.
- A device or emulator on **API 26+**. Gemini Nano (through AICore) is used when the device supports it; otherwise the app falls back to on-device OCR.

## Getting started

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:installDebug
```

`local.properties` holds your machine's SDK path. Android Studio creates it, and it is git-ignored.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

```bash
./gradlew :app:connectedDebugAndroidTest
```

- Unit tests cover the ViewModel (with a fake extraction pipeline), the validation and formatting helpers, the extractors' parsers and the seven-segment decoder.
- Component tests (`ui/components`, `BloodPressureContent`) are Compose tests that also run on the JVM through Robolectric, so `./gradlew :app:testDebugUnitTest` runs them with no device. They check each state, taps, disabled states and the largest font size.
- Instrumented tests (Compose UI tests for the screen, and the OCR extractor on a real photo) need a device or emulator.
- Real Gemini Nano extraction is not covered by any test; it needs a supported device.

## How it works

```mermaid
flowchart TD
    A([Take or pick a photo]) --> B[Prepare the image]
    B --> C{Reading method}
    C -->|Auto| D[Gemini Nano]
    C -->|Pinned| E[The method you chose]
    D -->|Not supported| F[Gemma 4]
    F -->|Not available or failed| G[OCR]
    D --> H{Values read?}
    F --> H
    G --> H
    E --> H
    H -->|Yes| I[Confirmation form]
    H -->|No| J[Error message]
    I -->|Save| K[Latest record updated]
    I -->|Cancel| L[Record unchanged]
    J --> L
```

For the full flow with class and state names, see [docs/technical-details.md](docs/technical-details.md).

1. `BloodPressureViewModel` receives the photo URI and runs the extraction pipeline.
2. The image is decoded, rotated by its EXIF data, scaled to 1024 px on the long side, and the camera capture file is deleted.
3. `GeminiNanoVitalsExtractor` checks model status (downloading it if needed) and sends the image with a typed request for `ExtractedVitals`.
4. If the device does not support Gemini Nano, `FallbackVitalsExtractor` first tries Gemma 4 E2B when it has been downloaded (card at the bottom of the screen), then reads the image with ML Kit Text Recognition instead. Plain OCR misreads seven-segment digits, so OCR only locates the `SYS`, `DIA` and `PULSE` labels and `SevenSegmentDecoder` reads the lit segments next to them. If the labels are not found (or that read fails), `SevenSegmentDecoder.decodeUnlabeled` looks for three stacked rows of lit digits directly in the picture. If that finds nothing, `VitalsOcrParser` reads the OCR text instead. This path is less proven than Gemini Nano, so check the pre-filled form before saving.
5. The result opens the confirmation form. Saving validates the values and replaces the latest record. Cancelling or any failure leaves it untouched.

Validation ranges (inclusive): SYS 60–260, DIA 30–150, PPM 30–220.

## Project structure

```
app/src/main/java/com/puzzlebench/healthtracker/
├── MainActivity.kt                    # Hosts the screen in HealthTrackerTheme
├── domain/                            # What the app is about: plain models and rules, no I/O
│   ├── BloodPressureRecord.kt         # Record model and timestamp format
│   ├── ExtractedVitals.kt             # @Generable Structured Output class
│   ├── ExtractionResult.kt            # Success / Unsupported / Failed / ImageUnreadable
│   ├── ExtractionStrategy.kt          # Auto, GeminiNano, Gemma, Ocr
│   ├── RunInfo.kt                     # One run in the comparison log, formatElapsed
│   ├── VitalValidation.kt             # Range validation (parseVital)
│   └── VitalsExtractor.kt             # The extractor interface
├── imaging/
│   └── ImageProcessor.kt              # Decode, rotate, scale, capture URIs
├── download/                          # Getting the Gemma model onto the device
│   ├── GemmaModelStore.kt             # Model file and resumable download
│   └── ModelState.kt                  # NotDownloaded / Downloading / Ready / Failed
├── extraction/                        # Turning a photo into SYS/DIA/PPM
│   ├── StrategyVitalsExtractor.kt     # Auto chain or one pinned extractor
│   ├── FallbackVitalsExtractor.kt     # "Try the next one" rule
│   ├── nano/                          # Gemini Nano (ML Kit GenAI Prompt API)
│   │   └── GeminiNanoVitalsExtractor.kt
│   ├── gemma/                         # Gemma 4 E2B through LiteRT-LM
│   │   ├── GemmaVitalsExtractor.kt    # Engine setup and the prompt
│   │   └── GemmaVitalsParser.kt       # Model reply -> SYS/DIA/PPM
│   └── ocr/                           # ML Kit text recognition and the digit decoder
│       ├── OcrVitalsExtractor.kt
│       ├── VitalsOcrParser.kt         # OCR text -> SYS/DIA/PPM (printed digits)
│       └── segments/                  # Pure Kotlin, no Android types
│           ├── GrayImage.kt
│           └── SevenSegmentDecoder.kt # Lit seven-segment digits -> number
└── ui/
    ├── BloodPressureScreen.kt         # Stateful: ViewModel, camera/gallery launchers, dialogs
    ├── BloodPressureContent.kt        # Stateless page: the cards in a scrolling column
    ├── BloodPressureViewModel.kt      # State: latestRecord and uiState
    ├── BloodPressureViewModelFactory.kt  # Wires the pipeline
    ├── UiState.kt                     # UiState, RecordDraft, ErrorReason
    ├── ErrorMessages.kt               # ErrorReason -> snackbar text
    ├── components/                    # Reusable composables, each with previews
    │   ├── LatestRecordCard.kt        # Newest reading (and VitalValue)
    │   ├── AddRecordCard.kt           # Camera button with spinner and elapsed time
    │   ├── ExtractionCard.kt          # Method selector, rerun and the run log
    │   ├── ModelCard.kt               # Gemma model download states
    │   ├── SourceDialog.kt            # Camera or gallery
    │   ├── RecordFormDialog.kt        # Confirm or fix the values (and VitalInput)
    │   ├── StrategyLabels.kt          # Labels and run-log text
    │   └── ElapsedTimer.kt            # rememberElapsedMillis
    ├── preview/                       # Preview annotations and sample data
    └── theme/                         # Compose Material 3 theme
```

Tests mirror these packages under `app/src/test` and `app/src/androidTest`.

### Previews

Every component has `@Preview` functions in its own file. `ui/preview/Previews.kt` defines the multi-preview annotations: `@LightDarkPreviews`, `@FontScalePreviews` (85, 100, 130, 200 %), `@DensityPreviews` (mdpi, xhdpi, xxxhdpi and a narrow 320 dp phone) and `@AllConfigurationPreviews` for all of them together. Open a component file in Android Studio and use the Compose preview pane; the preview groups are named Theme, Font size and Density.


Further documentation:

- [docs/requirement.md](docs/requirement.md): the original spec, user story, flow and open questions.
- [docs/technical-details.md](docs/technical-details.md): the full flow with class and state names.
- [docs/extraction-methods.md](docs/extraction-methods.md): how Gemini Nano, Gemma 4 and OCR differ.
- [CLAUDE.md](CLAUDE.md): architecture and build notes for Claude Code.

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.2.10, Java 11 source/target |
| UI | Jetpack Compose with Material 3 (Compose BOM 2026.02.01), Activity Compose, Lifecycle ViewModel and runtime for Compose |
| Async and state | Kotlin coroutines and `StateFlow` |
| On-device AI: Gemini Nano | ML Kit GenAI Prompt API 1.0.0 (AICore), Structured Output with a `@Generable` schema compiled by KSP 2.3.6 |
| On-device AI: Gemma 4 E2B | LiteRT-LM (`litertlm-android` 0.21.0), model downloaded on request from Hugging Face |
| OCR fallback | ML Kit Text Recognition 16.0.1 (bundled Latin model) and a pure Kotlin seven-segment decoder |
| Imaging | `BitmapFactory`, AndroidX ExifInterface 1.3.7, FileProvider for camera capture |
| Testing | JUnit, Compose UI tests, Robolectric 4.18.1 (Compose tests on the JVM), kotlinx-coroutines-test, Espresso |
| Build | Android Gradle Plugin 9.5.3, Gradle 9.6.0, R8 optimization in release, `minSdk 26`, `targetSdk 37`, `compileSdk 37` |

Dependency versions live in `gradle/libs.versions.toml`.

## Current limitations

- The latest record is kept in memory only, so it is lost when the app restarts.
- There is no history list, editing or deletion.
- Gemini Nano with image input is only available on supported devices; elsewhere OCR is used, which can misread unusual displays.
