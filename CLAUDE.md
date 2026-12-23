# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

Single-module Android app ("Health Tracker", package `com.puzzlebench.healthtracker`). Kotlin + Jetpack Compose (Material 3), built with AGP 9.5.3 and Kotlin 2.2.10. It is currently a single-screen POC (`docs/requirement.md`): photograph or pick a blood pressure monitor image, Gemini Nano extracts SYS/DIA/PPM on-device, the user confirms in a form, and the latest record is shown at the top. The record is in memory only; there is no history, no navigation library, and no network call for extraction.

Settings: `minSdk 26` (required by ML Kit GenAI Prompt API), `targetSdk 37`, `compileSdk release(37)`, Java 11 source/target. KSP is used for the `@Generable` Structured Output class.

## Commands

Run from the repo root with the Gradle wrapper (`./gradlew`):

- Build debug APK: `./gradlew :app:assembleDebug`
- Install on a connected device/emulator: `./gradlew :app:installDebug`
- Local (JVM) unit tests: `./gradlew :app:testDebugUnitTest`
- Single unit test class: `./gradlew :app:testDebugUnitTest --tests "com.puzzlebench.healthtracker.ui.BloodPressureViewModelTest"`
- Single unit test method: `./gradlew :app:testDebugUnitTest --tests "com.puzzlebench.healthtracker.ui.BloodPressureViewModelTest.save_replacesLatestRecordWithCurrentTimestampAndCloses"`
- Instrumented tests (needs a device/emulator): `./gradlew :app:connectedDebugAndroidTest`
- Lint: `./gradlew :app:lint` (stock AGP lint; no custom lint config in the repo)

Gradle is configured with the configuration cache and build cache enabled (`gradle.properties`).

## Build and configuration notes

- Dependency versions live only in `gradle/libs.versions.toml`; add new libraries there and reference them via `libs.*` aliases in `app/build.gradle.kts`.
- Compose dependencies are pinned through the Compose BOM (`androidx.compose.bom`); declare Compose artifacts without versions.
- Release builds enable R8 optimization (`buildTypes.release.optimization`) with `packageScope` limited to `androidx.**`, `kotlin.**`, `kotlinx.**`. Keep rules go in `app/src/main/keepRules/rules.keep`; `ExtractedVitals` must stay kept for Structured Output parsing.
- ML Kit GenAI packages: `com.google.mlkit.genai.prompt` (Generation, GenerativeModel, ImagePart, TextPart), `com.google.mlkit.genai.common` (FeatureStatus, DownloadStatus, GenAiException, ExperimentalGenAiApi), `com.google.mlkit.genai.schema.annotations` (@Generable, @Guide). The Prompt API classes are experimental and need `@OptIn(ExperimentalGenAiApi::class)`.
- `local.properties` holds the machine-specific SDK path and is git-ignored; do not commit it.

## Architecture

One module, under `app/src/main/java/com/puzzlebench/healthtracker/`, split by responsibility:

- `domain/`: plain models and rules (`BloodPressureRecord`, `ExtractedVitals`, `ExtractionResult`, `ExtractionStrategy`, `RunInfo`, `VitalValidation`, the `VitalsExtractor` interface). No I/O.
- `imaging/`: `ImageProcessor` (decode, rotate, scale, capture URIs).
- `download/`: `GemmaModelStore` and `ModelState` (model file and resumable download).
- `extraction/`: the extractors. `StrategyVitalsExtractor` and `FallbackVitalsExtractor` choose the order; `nano/`, `gemma/` and `ocr/` hold one extractor each; `ocr/segments/` is the pure-Kotlin seven-segment decoder.
- `ui/`: screen, ViewModel, factory, `UiState`, theme.

Dependencies point down: `ui` -> `extraction`/`imaging`/`download` -> `domain`. Tests mirror the packages. The pieces that need reading across files:

- **Pipeline (photo → reading):** the UI passes a photo URI string to `BloodPressureViewModel.onPhotoSelected`. The VM runs an `ExtractionPipeline` lambda (built in `ui/BloodPressureViewModelFactory.kt`), which does `ImageProcessor.load` (decode, EXIF rotate, scale to 1024 px long side), deletes the camera capture file, then `VitalsExtractor.extract`. The result (`ExtractionResult`) maps to `UiState.FormReady` or `UiState.Error(ErrorReason)`.
- **Extraction:** `extraction/nano/GeminiNanoVitalsExtractor` calls the on-device model with an `ImagePart` and a typed request for `ExtractedVitals` (the `@Generable` class in `domain/ExtractedVitals.kt`, with ranges in `@Guide`). It checks `checkStatus()` (downloading the model if needed) and `Feature.STRUCTURED_OUTPUT` on every call. No cloud API is used. If Gemini Nano is unsupported on the device (`ExtractionResult.Unsupported`), `extraction/FallbackVitalsExtractor` runs `extraction/ocr/OcrVitalsExtractor` instead: ML Kit Text Recognition (bundled Latin model, on-device). Plain OCR misreads seven-segment digits, so it is only used to find the SYS/DIA/PULSE label boxes; `extraction/ocr/segments/SevenSegmentDecoder` (pure Kotlin, JVM-tested) then reads the lit digits left of each label by matching segment patterns, with one digit geometry shared across the three rows, and returns null when the match is weak or ambiguous. If the labels are not found or that read fails, `SevenSegmentDecoder.decodeUnlabeled` finds the three stacked digit rows without them (global bright threshold, three bands of similar height, and the last tall unbroken piece of lit columns in each band as the end of the digits, so label boxes and icons are skipped), and still returns null on weak or ambiguous matches. If that fails too, `extraction/ocr/VitalsOcrParser` reads the OCR text instead (by label like `SYS 120`, or by position: first three plausible numbers top to bottom, SYS > DIA). The decoder expects labels on the right of the digits, stacked SYS, DIA, PULSE; the label-free path needs the same stacked three-row layout. Between Gemini Nano and OCR sits `extraction/gemma/GemmaVitalsExtractor` (Gemma 4 E2B through LiteRT-LM, the runtime behind Google AI Edge Gallery): it only runs when the user has downloaded the ~2.5 GB model from the card on the screen (`download/GemmaModelStore`: resumable download from the public `litert-community/gemma-4-E2B-it-litert-lm` Hugging Face repo into `filesDir/models`, never automatic), otherwise it answers `Unsupported`. The chain is `extraction/StrategyVitalsExtractor` (built in `ui/BloodPressureViewModelFactory.kt`): in `Auto` it is Gemini Nano -> (Unsupported) -> Gemma -> (Unsupported or Failed) -> OCR; `Failed` from Gemini Nano is not retried. The user can pin a single extractor (`ExtractionStrategy`: Auto, GeminiNano, Gemma, Ocr) with the selector on the screen; the VM forwards the choice through `onStrategyChanged`. Every extractor tags its `ExtractionResult.Success.source`. The VM times each pipeline run with `nanoTime` and keeps the last `MAX_RUNS_KEPT` runs (`RunInfo`: strategy, source, elapsed ms, outcome, values) in `runs`, shown as "Recent runs"; the factory keeps the last decoded bitmap so `onRerunClicked` can process the same photo with another strategy (`RERUN_LAST_PHOTO`). The time includes image loading for a new photo, and Gemma's per-photo model load. `extraction/gemma/GemmaVitalsParser` reads the model's JSON-ish reply. The engine is created per photo and closed after. `litertlm-android` is built with Kotlin 2.4 metadata, so `app/build.gradle.kts` passes `-Xskip-metadata-version-check`. Not Base64 and not hand-parsed JSON: the spec's prompt-JSON approach was replaced by Structured Output.
- **State:** `BloodPressureViewModel` holds `latestRecord: StateFlow<BloodPressureRecord?>` and `uiState: StateFlow<UiState>` (`Idle | PickingSource | Loading | FormReady(RecordDraft) | Error(ErrorReason)`). The form holds text drafts; `onFormSaved` validates them with `parseVital` (`domain/VitalValidation.kt`, plausible ranges SYS 60–260, DIA 30–150, PPM 30–220, inclusive) and only then replaces `latestRecord`. Any failure, cancel, or denied permission leaves `latestRecord` untouched.
- **UI:** `ui/BloodPressureScreen.kt` is the stateful screen: it owns the `TakePicture`, `RequestPermission(CAMERA)` and `PickVisualMedia` launchers, the snackbar and the two dialogs, and passes plain state and callbacks to `ui/BloodPressureContent.kt` (the stateless scrolling page). The cards and dialogs are reusable composables in `ui/components/` (`LatestRecordCard`, `AddRecordCard`, `ExtractionCard`, `ModelCard`, `SourceDialog`, `RecordFormDialog`); they take state and lambdas only, never a ViewModel. Each has previews using the annotations in `ui/preview/Previews.kt` (`@LightDarkPreviews`, `@FontScalePreviews`, `@DensityPreviews`, `@AllConfigurationPreviews`) and `ui/preview/SampleData`; add previews the same way for new components. `MainActivity` just wraps it in `HealthTrackerTheme`.
- **Timestamps:** the record timestamp is `LocalDateTime.now()` at save; display uses `HH:mm : dd:MM:yy` (`domain/BloodPressureRecord.kt`). Use lowercase `dd`/`yy`.
- **Camera capture:** `imaging/ImageProcessor.newCaptureUri()` writes into `cacheDir/captures/` via the `${applicationId}.fileprovider` FileProvider (`res/xml/file_paths.xml`).
- `ui/theme/` holds the Compose theme. `HealthTrackerTheme` is the wrapper every screen and preview should use.
- Tests: `app/src/test` has unit tests for the VM (fake `ExtractionPipeline`, no Android types) and the validation/format helpers. `app/src/test/.../ui` also has Compose component tests run on the JVM with Robolectric (`robolectric.properties` pins `sdk=36`; `isIncludeAndroidResources = true` in `app/build.gradle.kts`); use `createAndroidComposeRule<ComponentActivity>()` and `performScrollTo()` for anything below the fold. `app/src/androidTest` has Compose UI tests for the screen and the OCR extractor on a real photo. Real Gemini Nano extraction is not covered by any test; it needs a supported device.

### Core Principles

- **DRY**: Extract common logic into reusable components.
- **YAGNI**: Implement only what is required. Avoid speculative features.
- **SOLID**: Keep components focused and modular.

All tests should adhere to the following principles:

1.  **The Golden Rule**: Test your components' behavior, not their implementation details. The more your tests resemble the way your software is used, the more confidence they can give you.
2.  **A.A.A. (Arrange, Act, Assert)**: Structure your tests clearly.
    *   **Arrange**: Set up the test conditions, including rendering the component with the necessary props and mocks.
    *   **Act**: Interact with the component (e.g., press a button, type in a field).
    *   **Assert**: Verify that the expected outcome has occurred.
3.  **F.I.R.S.T**:
    *   **Fast**: Tests should run quickly.
    *   **Independent**: Tests should not depend on each other.
    *   **Repeatable**: Tests should produce the same results every time.
    *   **Self-Validating**: Tests should have a clear pass or fail outcome.
    *   **Timely**: Tests should be written alongside the feature code.
    
## Other notes

- `.agents/skills/` contains a set of Android skill definitions (Compose, Navigation 3, Credential Manager, ML Kit GenAI, Wear, Glance, and others). Consult the relevant skill before implementing one of those areas.
- `.idea/` is Android Studio project state. Only `runConfigurations.xml`, `gradle.xml`, and `misc.xml` are meaningful.
