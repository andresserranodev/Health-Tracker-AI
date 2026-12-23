# Extraction methods: Gemini Nano, Gemma 4 and OCR

Health Tracker reads SYS, DIA and PPM from a photo of a blood pressure monitor with one of three extractors. All three run on the device, and none sends the photo over the network. They differ in how they read the image, what they need, and how reliable they are.

| | Gemini Nano | Gemma 4 E2B | OCR |
|---|---|---|---|
| **What it is** | Multimodal language model built into Android | Open multimodal language model, run by the app | Text recognition plus a seven-segment digit decoder |
| **Code** | `extraction/nano/GeminiNanoVitalsExtractor` | `extraction/gemma/GemmaVitalsExtractor` | `extraction/ocr/OcrVitalsExtractor` |
| **Runtime** | ML Kit GenAI Prompt API (AICore) | LiteRT-LM (the runtime behind Google AI Edge Gallery) | ML Kit Text Recognition (bundled Latin model) plus pure Kotlin |
| **Setup** | None. The system manages the model, and the app downloads it through AICore if needed | The user downloads a ~2.5 GB file from the card on the screen. It is never downloaded automatically | None. The model ships inside the APK |
| **Device support** | Only devices that support Gemini Nano. Otherwise the result is `Unsupported` | Any device with the file downloaded and enough memory | Any device |
| **Output** | Typed `ExtractedVitals` through Structured Output | Free text that `GemmaVitalsParser` reads | Digits decoded from the image |
| **Speed** | Not measured in the app yet; check "Recent runs" on a supported device | Slowest in the sample runs. The engine is loaded for every photo and closed after | Fast. No model to load |
| **Tag in results** | `GeminiNano` | `Gemma` | `Ocr` |

## Gemini Nano

Gemini Nano is Google's on-device model, managed by the system through AICore. The app sends the image as an `ImagePart` and asks for an `ExtractedVitals` object. `ExtractedVitals` is a `@Generable` class, and `@Guide` gives each field a description and a range (SYS 60–260, DIA 30–150, PPM 30–220). Structured Output means the model returns values that fit the type, so the app does no text parsing.

On every call the extractor checks `checkStatus()` and downloads the model if needed, and it checks that `Feature.STRUCTURED_OUTPUT` is available. If the device does not support Gemini Nano, the extractor answers `Unsupported` and the next method in the chain takes over. If Nano runs and fails to read the photo (`Failed`), the app does not retry it.

- **Strengths:** no setup for the user, typed output with no text parsing.
- **Limits:** only some devices support it. It is the only extractor that needs a device with AICore. The Prompt API classes are experimental (`@OptIn(ExperimentalGenAiApi::class)`), and no automated test covers real Nano extraction because it needs a supported device.

## Gemma 4 E2B

Gemma 4 E2B is an open model that the app runs itself through LiteRT-LM. It is the same kind of runtime that Google AI Edge Gallery uses. It works on devices that Gemini Nano does not support.

The model file (`gemma-4-E2B-it.litertlm`, about 2.5 GB) comes from the public `litert-community/gemma-4-E2B-it-litert-lm` repository on Hugging Face. `GemmaModelStore` downloads it into `filesDir/models`, and the download can resume. It only starts when the user taps the download button on the model card. Until then the extractor answers `Unsupported`.

For each photo the extractor creates an engine (trying the GPU for the image part first, then the CPU), sends the image with a prompt that asks for JSON, and closes the engine. Decoding is deterministic (`topK = 1`, `temperature = 0`). The reply is plain text, and models often wrap JSON in code fences or use other key names. `GemmaVitalsParser` therefore looks for `key: number` pairs (`sys`, `dia`, `ppm`, `pulse`, `bpm` and others) instead of parsing JSON. It returns null if a value is outside its range or SYS is not above DIA.

- **Strengths:** works without Gemini Nano, and it does not depend on the fixed digit layout that the OCR decoder expects.
- **Limits:** a 2.5 GB download, higher memory use, and likely the slowest of the three because the model loads for every photo. The reply can still be wrong, so the user confirms the values in the form before saving.

## OCR

OCR is the fallback that works everywhere. It uses no language model.

Plain text recognition misreads the seven-segment digits found on blood pressure monitors, so the extractor uses ML Kit Text Recognition only to find the SYS, DIA and PULSE label boxes. `SevenSegmentDecoder` (pure Kotlin, tested on the JVM) then reads the lit digits to the left of each label by matching segment patterns. The three rows share one digit geometry, and the decoder returns null when a match is weak or ambiguous.

If that does not work, the extractor tries these steps in order:

1. **Label-free decoding.** `decodeUnlabeled` finds three stacked digit rows without the labels. It uses a global brightness threshold, three bands of similar height, and the last tall unbroken group of lit columns in each band as the end of the digits. Label boxes and icons are skipped.
2. **Text parsing.** `VitalsOcrParser` reads the OCR text, either by label (`SYS 120`) or by position (the first three plausible numbers from top to bottom, SYS > DIA).

- **Strengths:** no setup, works on every device, fast, and the decoder is covered by unit tests.
- **Limits:** it expects a specific layout, which is labels on the right of the digits and the rows stacked as SYS, DIA, PULSE. Other monitors, glare or a skewed photo can make it fail.

## How they work together

The user picks a strategy with the selector on the screen (`ExtractionStrategy`).

| Strategy | What runs |
|---|---|
| **Auto** (default) | Gemini Nano → (`Unsupported`) → Gemma → (`Unsupported` or `Failed`) → OCR |
| **GeminiNano** | Only Gemini Nano |
| **Gemma** | Only Gemma 4 |
| **Ocr** | Only OCR |

In Auto, `Failed` from Gemini Nano is not retried with another method, but `Failed` from Gemma falls through to OCR. `StrategyVitalsExtractor` and `FallbackVitalsExtractor` set this order.

Every successful result carries the extractor that produced it, so Auto shows as "Auto → Gemma" and so on. The app times each run and keeps the last six in "Recent runs" (strategy, source, time, outcome and values). "Run again" processes the same photo with another strategy, which is how the methods can be compared on the same image. The time includes image loading for a new photo and, for Gemma, the model load.

## Which one to use

- **Default:** leave it on Auto.
- **The device supports Gemini Nano:** it needs nothing from the user and returns typed values.
- **The device does not support Gemini Nano and photos are hard to read:** download Gemma 4.
- **A standard monitor layout, no download wanted:** OCR is enough.

In every case the user checks the values in the form before they are saved, and the app only saves values inside the plausible ranges.
