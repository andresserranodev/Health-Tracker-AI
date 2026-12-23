# Technical details

Implementation details for Health Tracker. For an overview, see the [README](../README.md). For how the three extractors differ, see [extraction-methods.md](extraction-methods.md).

## Photo to saved record

Class and state names are the ones used in the code under `app/src/main/java/com/puzzlebench/healthtracker/`.

```mermaid
flowchart TD
    A([User takes or picks a photo]) --> B[BloodPressureViewModel.onPhotoSelected]
    B --> C["ImageProcessor.load<br/>decode, EXIF rotate, scale to 1024 px"]
    C -->|Unreadable image| X
    C --> D[Delete camera capture file]
    D --> E{Selected strategy}

    E -->|Auto| N
    E -->|GeminiNano| N
    E -->|Gemma| G
    E -->|Ocr| O

    N["Gemini Nano<br/>@Generable ExtractedVitals"] -->|Unsupported, Auto only| G
    G["Gemma 4 E2B<br/>LiteRT-LM, model downloaded by the user"] -->|Unsupported or Failed, Auto only| O
    O["OCR fallback<br/>labels, then seven-segment decoder,<br/>then OCR text parser"]

    N -->|Success| R
    G -->|Success| R
    O -->|Success| R
    N -->|Failed, or Unsupported when pinned| X
    G -->|Failed or Unsupported, pinned| X
    O -->|Failed| X

    R[ExtractionResult.Success] --> F["UiState.FormReady<br/>confirmation form"]
    X[Failure] --> H["UiState.Error<br/>snackbar, previous record kept"]

    F --> V{User saves?}
    V -->|Yes, values valid| S[Replace latest record<br/>with the current timestamp]
    V -->|Cancel or invalid| K[Latest record unchanged]
```

## Notes on the diagram

- **Pinned strategies:** `GeminiNano`, `Gemma` and `Ocr` run only that extractor. `Unsupported` is then an error. The fallbacks marked "Auto only" apply only to the `Auto` strategy.
- **Gemini Nano `Failed`** is never retried with another method in Auto. Only `Unsupported` moves on to Gemma.
- **Gemma** runs only after the user downloads the model from the card on the screen. Until then it answers `Unsupported`.
- **OCR** locates the SYS, DIA and PULSE labels with ML Kit Text Recognition and `SevenSegmentDecoder` reads the digits next to them. If that fails, `SevenSegmentDecoder.decodeUnlabeled` looks for three stacked digit rows, and then `VitalsOcrParser` reads the OCR text.
- **Saving** validates the form text with `parseVital` (SYS 60–260, DIA 30–150, PPM 30–220, inclusive) before `latestRecord` is replaced. Any failure, cancel or denied permission leaves `latestRecord` untouched.
