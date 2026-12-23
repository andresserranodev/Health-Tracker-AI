# POC: Blood Pressure Capture with Gemini Nano 3

> Spec for Claude Code. Single-screen Android POC (Kotlin + Jetpack Compose) that reads SYS, DIA and PPM from a photo of a blood pressure monitor using on-device Gemini Nano 3, then lets the user confirm and save the result.

---

## 1. Goal

Let the user photograph or pick an image of a blood pressure monitor. The app extracts **SYS**, **DIA** and **PPM** on-device with Gemini Nano 3, shows them in a form for confirmation, and on save displays them as the **latest record** at the top of the screen.

Scope is a **POC**: one screen, latest record only, no history list, no network calls for extraction.

---

## 2. User Story

**Title:** Capture blood pressure and pulse from a photo

**As** a user tracking my vital signs,
**I want** to take or select a photo of my blood pressure monitor reading,
**so that** the app extracts SYS, DIA and pulse automatically and shows my latest record at the top of the screen.

### Screen layout

1. **Latest record section (top):** date and time in `hh:mm : DD:MM:YY` format, plus SYS, DIA and PPM with labels.
2. **Add record section (bottom):** a box with a camera-icon button.

### Acceptance Criteria

**Latest record section**
- Given a saved reading exists, when the screen opens, then the top section shows its date and time in `hh:mm : DD:MM:YY` format and the SYS, DIA and PPM values with labels.
- Given no reading exists, when the screen opens, then the top section shows an empty state (e.g., "No records yet") with no values.

**Add record button**
- Given the screen is open, when I tap the camera button, then I see two options: "Take photo" and "Choose from gallery".
- Given I choose "Take photo" and have not granted camera permission, when I confirm, then the app requests camera permission first.
- Given camera permission is denied, when the request completes, then the app shows a message and does not open the camera.
- Given I cancel the camera or gallery picker, when I return to the screen, then the latest record is unchanged.

**Extraction with Gemini Nano 3**
- Given I have captured or selected a photo, when it is submitted, then a loading indicator appears and the camera button is disabled until processing finishes.
- Given Gemini Nano extracts SYS, DIA and PPM successfully, when processing completes, then a form opens pre-filled with the extracted values.
- Given I tap Save in the form, when the save completes, then the top section updates with the values and the current date and time.
- Given I cancel the form, when I return to the screen, then the latest record is unchanged.
- Given the image is unreadable, the JSON is invalid, or any of the three values is missing, when processing completes, then I see an error message and the previous latest record is not overwritten.
- Given the device does not support Gemini Nano, when I try to add a photo, then I see a message that on-device extraction is unavailable.

---

## 3. Flow

```mermaid
flowchart TD
    Start((Start)) --> Tap[Tap camera button]
    Tap --> Source{Source?}
    Source -->|Take photo| Perm{Camera permission granted?}
    Perm -->|No| PermReq[Request camera permission]
    PermReq --> Perm2{Permission granted?}
    Perm2 -->|No| PermMsg[Show permission message]
    PermMsg --> FinalEnd((End))
    Perm2 -->|Yes| Open[Open Camera]
    Perm -->|Yes| Open
    Source -->|Choose from gallery| Gallery[Open Gallery picker]

    subgraph Phase1 [Phase 1: Capture]
        Start
        Tap
        Source
        Perm
        PermReq
        Perm2
        PermMsg
        Open
        Gallery
        Captured{Photo taken or selected?}
        Base64[Process Photo to Base64]
        Loading[Show loading indicator]
        Gemini[Call on-device Gemini Nano 3 with prompt and Base64]
    end

    Open --> Captured
    Gallery --> Captured
    Captured -->|Cancelled| FinalEnd
    Captured -->|Yes| Base64
    Base64 --> Loading
    Loading --> Gemini

    subgraph Phase2 [Phase 2: Response]
        Valid{Response valid and SYS, DIA, PPM present?}
        Error[Show error, keep last record]
        JSON[Process JSON Response]
        Form[Show extracted data in a Form]
        Cancel[Cancel form]
        Save[Save Data on Button Tap]
        Update[Update latest record section with date and time]
        FinalEnd
    end

    Gemini --> Valid
    Valid -->|No| Error
    Error --> FinalEnd
    Valid -->|Yes| JSON
    JSON --> Form
    Form -->|Cancel| Cancel
    Cancel --> FinalEnd
    Form --> Save
    Save --> Update
    Update --> FinalEnd
```

---

## 4. Technical Notes

### Stack
- Kotlin, Jetpack Compose, single Activity, one screen with a ViewModel.
- Camera: `ActivityResultContracts.TakePicture` (or CameraX if a preview is needed later).
- Gallery: `ActivityResultContracts.PickVisualMedia`.
- Permission: `ActivityResultContracts.RequestPermission` for `CAMERA`.
- Image handling: decode with `BitmapFactory` or `ImageDecoder`, scale down (e.g., max 1024 px on the long side) before encoding to Base64 to limit memory and latency.
- Persistence: Room for the saved record, or in-memory `StateFlow` if the POC does not need to survive restarts (confirm, see Open Questions).

### Gemini Nano 3 integration
- Send the prompt and the Base64 image to the on-device model. Do **not** call the cloud Gemini API for this POC.
- Availability depends on device, AICore and the ML Kit GenAI setup. Check availability at startup and before each request.
- Prompt must require **JSON only**, with a fixed schema, for example:

```json
{ "sys": 120, "dia": 80, "ppm": 72 }
```

- Parse the response with `kotlinx.serialization` or Moshi. Treat any non-JSON output, missing key, or non-integer value as an extraction failure.
- Do not persist the image after extraction unless the Open Questions say otherwise.

### Validation
- Accept only integers. Suggested plausible ranges for the POC (adjust if needed): SYS 60–260, DIA 30–150, PPM 30–220.
- Values outside the range are shown in the form with an inline error and block Save.

### Data model

```kotlin
data class BloodPressureRecord(
    val timestamp: LocalDateTime,   // see Open Questions: capture time vs photo EXIF time
    val sys: Int,
    val dia: Int,
    val ppm: Int
)
```

### State (ViewModel)
- `latestRecord: BloodPressureRecord?`
- `uiState`: `Idle | PickingSource | Loading | FormReady(draft) | Error(message)`
- Extraction result is held as a draft until Save. Save replaces `latestRecord`.

### Date format
- Display: `hh:mm : dd:MM:yy` as specified, e.g., `14:15 : 22:12:26`. Use `DateTimeFormatter.ofPattern("HH:mm : dd:MM:yy")`. Note that the requirement writes `DD:MM:YY` in uppercase; `DD` in Java patterns means day-of-year, so use lowercase `dd` and `yy`.

### Error handling
- Extraction errors, permission denial, and unsupported device all keep the previous `latestRecord` unchanged.
- Show errors as snackbars or inline messages, not crashes.

### Out of scope for the POC
- History list or charts.
- Editing or deleting past records.
- Cloud sync or backend.
- Multiple users.
- Medical interpretation of the values.

---

## 5. Open Questions

1. **Timestamp source:** capture time (now), or time from the photo's EXIF? Affects the logic and the form.
2. **Persistence:** should the latest record survive app restarts (Room), or is in-memory enough for the POC?
3. **Image retention:** keep the photo after extraction or discard it?
4. **Validation ranges:** confirm the ranges in section 4, or provide clinical ranges to use.
5. **Target devices:** confirm which devices support on-device Gemini Nano 3 with image input.
6. **Model name:** confirm "Gemini Nano 3" is the exact model and API surface to use.
7. **Form role:** the flow requires a confirmation form before save. If the user should see the result directly in the top section, remove the form step.

---

## 6. Acceptance Checklist for Claude Code

- [ ] Single screen with a top latest-record section and a bottom add-record section.
- [ ] Top section shows date/time (`hh:mm : dd:MM:yy`), SYS, DIA, PPM, or an empty state.
- [ ] Camera button offers "Take photo" and "Choose from gallery".
- [ ] Camera permission is requested and denial is handled.
- [ ] Image is scaled and Base64-encoded before the model call.
- [ ] Gemini Nano 3 is called on-device with a prompt that requires JSON output.
- [ ] JSON is parsed; invalid output or missing values show an error and keep the last record.
- [ ] Form is pre-filled, validated, and cancellable.
- [ ] Save updates the top section with the values and timestamp.
- [ ] Cancel at any step leaves the latest record unchanged.
- [ ] Unsupported device shows a clear message.
- [ ] No cloud API call for extraction.