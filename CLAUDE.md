# Project Overview
This is a cross-platform (Android & iOS) AI-powered personalized dining & lifestyle assistant built with Kotlin Multiplatform (KMP) and Compose Multiplatform (CMP).
All business logic, data storage, networking, and UI reside in `composeApp/src/commonMain` unless platform-specific APIs (`expect`/`actual`) are strictly required.

# Architecture & Engineering Principles (Modern Android Clean Architecture)
1. Strict 3-Layer Clean Architecture (Feature-First organization inside `commonMain`):
    - Organize packages by feature (e.g., `feature/chat`, `feature/profile`) plus `core/` for shared infrastructure (`core/network`, `core/database`, `core/datastore`, `core/designsystem`, `core/model`).
    - Within each feature, strictly separate into 3 layers: `presentation`, `domain`, and `data`.
    - **Dependency Rule (Strict Inversion):** Dependencies MUST ONLY point inward (`Presentation -> Domain <- Data`).
        - `domain` layer MUST be 100% pure Kotlin: NO Compose, NO Ktor DTOs, NO Room Entities, NO platform-specific imports. It contains only Domain Models, Repository Interfaces, and single-responsibility Use Cases (`operator fun invoke`).
        - `data` layer implements Domain Repository Interfaces, owns Room Entities, DataStore preferences, and Ktor API DTOs, and maps them to/from Domain Models via explicit Mapper functions (`toDomain()`, `toEntity()`). Data models must NEVER leak into `presentation`.
        - `presentation` layer interacts with `domain` exclusively through Use Cases (or Domain Repository interfaces for simple read streams) and maps Domain Models into immutable UI Models/States.

2. Presentation Layer & Unidirectional Data Flow (UDF / MVI-MVVM):
    - ViewModels (`androidx.lifecycle.ViewModel`) manage screen state via a single immutable `StateFlow<UiState>` (using `stateIn` with `SharingStarted.WhileSubscribed(5000)` where applicable) and emit one-off side effects (e.g., open map navigation, snackbars) via `Channel` / `Flow<UiEffect>`.
    - User actions must be modeled cleanly as sealed interfaces (`UiEvent` / `UiIntent`) passed to `onEvent(event)`.
    - **State Hoisting:** Never pass `ViewModel` instances down to leaf Composables; pass immutable state and event lambdas so all UI components remain stateless and `@Preview`-friendly.

3. KMP Tech Stack & Libraries (CRITICAL - Do NOT use Android-only libraries in `commonMain`):
    - UI: Compose Multiplatform (Material 3).
    - Concurrency: `kotlinx.coroutines` & `Flow` (inject `CoroutineDispatcher`s via Koin; never hardcode `Dispatchers.IO` inside Repositories or Use Cases).
    - Dependency Injection: **Koin** (`koin-core`, `koin-compose`, `koin-compose-viewmodel`). Do NOT use Dagger/Hilt.
    - Local Storage:
        - **Room KMP** (with SQLite bundled driver `androidx.sqlite:sqlite-bundled`) for `ChatMessage` history.
        - **DataStore Preferences KMP** for single-user `TasteProfile`.
    - AI & Networking:
        - **Ktor Client** (`ktor-client-core`, `ktor-client-okhttp` for Android, `ktor-client-darwin` for iOS) calling Gemini REST API (`generateContent` endpoint) directly.
        - Enforce Gemini **Structured Outputs** (`responseMimeType: "application/json"` + `responseSchema` in JSON payload) so Gemini reliably returns parseable restaurant card data alongside conversational Hong Kong Cantonese text.
        - Serialization: `kotlinx.serialization`.
    - Platform Specifics (`expect` / `actual`):
        - External Map Navigation (Android: Google Maps `Intent`; iOS: `UIApplication.sharedApplication.openURL` with Google Maps / Apple Maps scheme).
        - API Key injection via BuildKonfig (`com.codingfeline.buildkonfig`) reading from `local.properties` so both Android and iOS can access `BuildKonfig.GEMINI_API_KEY` safely.

4. Coding & Quality Standards:
    - Modularity: Keep Composables small, reusable, and stateless.
    - Explicit State Handling: Model `Idle`, `Loading` (inline typing indicator), `Success`, and `Error` explicitly.
    - Language & Tone: AI system prompts and user-facing copy must use natural, warm Hong Kong Cantonese (廣東話).
    - Iconography: Do NOT use emojis in UI labels, buttons, badges, or headers; always use Material Icons (`Icons.Rounded` or `Icons.Outlined`) with proper spacing and theme tinting. Pick icons from `core/designsystem/AppIcons` (add new ones there) and pair them with text via `IconText` / `ButtonIconLabel`. AI prompts must also tell Gemini not to output emojis.

# Build & Verification Commands
- Compile Android debug APK to verify commonMain & androidMain: `./gradlew :composeApp:assembleDebug`
- Always run `./gradlew :composeApp:assembleDebug` after generating or refactoring files to verify compilation.