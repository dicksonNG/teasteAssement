# Project Overview
A cross-platform (Android & iOS) AI dining assistant built with Kotlin Multiplatform (KMP) and Compose Multiplatform (Material 3).
- **Market:** Metro Vancouver restaurants, prices in CAD, BC bill rules (5% GST + 15–18% tip).
- **Language:** natural, warm Hong Kong Cantonese (廣東話) for all AI prompts and user-facing copy.
- All business logic, storage, networking and UI live in `shared/src/commonMain`; use `expect`/`actual` only when a platform API is strictly required.

# Project Map
- **Modules:** `:shared` (KMP library, all shared code) and `:androidApp` (thin shell: `MainActivity`, `TasteApplication`, manifest). There is no `composeApp` module. iOS: `iosApp/` (SwiftUI shell calling `KoinIosKt.startKoinIos()` and `MainViewController()`).
- **Root package:** `shared/src/commonMain/kotlin/com/example/teasteassement/`
    - `feature/{booking,chat,menu,profile}/{domain,data,presentation,di}` — each feature owns its Koin module in `di/`.
    - `core/` — `common`, `config`, `database`, `datastore`, `deeplink`, `designsystem`, `di`, `location`, `media`, `network`, `platform`, `presentation`.
    - `navigation/` — type-safe Navigation: `@Serializable` destinations in `AppDestinations.kt`, graph in `AppNavHost.kt`. Screens read args with `toRoute<T>()` and pass runtime IDs to ViewModels via `koinViewModel { parametersOf(...) }`.
    - `di/` — `initKoin(appConfig)`, `appModule`, `expect val platformModule` (actuals in `androidMain`/`iosMain` `di/PlatformModule.*.kt`).

# Architecture Rules
- **3 layers per feature, dependencies point inward** (`presentation -> domain <- data`):
    - `domain`: pure Kotlin only (no Compose, Ktor, Room, DataStore or platform imports) — models, repository interfaces, single-purpose use cases with `operator fun invoke`.
    - `data`: implements domain interfaces; owns Room entities, DataStore keys and Ktor DTOs; maps with explicit `toDomain()` / `toEntity()`. Data types never reach `presentation`.
    - `presentation`: talks to domain only through use cases (or a repository interface for a simple read stream) and maps domain models to immutable UI models.
- **UDF:** one `StateFlow<UiState>` per ViewModel (`stateIn(..., SharingStarted.WhileSubscribed(5_000), ...)`), user actions as a sealed `UiEvent` passed to `onEvent(event)`, one-off actions (navigation, snackbars, opening other apps) as a sealed `UiEffect` sent through a `Channel`.
- **State hoisting:** `XxxRoute` gets the ViewModel and collects state/effects; `XxxScreen(state, onEvent)` and everything below it is stateless with a `@Preview`. Never pass a ViewModel to leaf Composables.
- Every screen's UiState represents loading (inline typing indicator), content and error with retry explicitly.

# Tech Stack (KMP-compatible libraries only in `commonMain`)
- Koin for DI (not Dagger/Hilt) · kotlinx.coroutines & Flow · kotlinx.serialization · Ktor Client (OkHttp engine on Android, Darwin on iOS) · Coil 3 · Google Maps Compose (Android) / MapKit (iOS).
- Gemini REST `generateContent` with **Structured Outputs** (`responseMimeType: "application/json"` + `responseSchema`) so replies are parseable restaurant data plus Cantonese text.

# Storage
- Room KMP (bundled SQLite) in `core/database/AppDatabase` (v3): chat messages, booking records, friend profiles. Schemas are exported to `shared/schemas`. Any table change needs a version bump AND a `Migration` (the destructive fallback is a dev safety net only). JSON payload columns use `@Serializable` classes whose new fields have defaults, so old rows still decode.
- DataStore Preferences for the user's own `TasteProfile`.

# Conventions
- One `XxxContract.kt` per screen (UiState / UiEvent / UiEffect); collect effects with `ObserveAsEffects` (`core/presentation`).
- Wrap suspend calls with `suspendRunCatching` (`core/common`, rethrows `CancellationException`), not `runCatching`.
- Repositories and use cases get dispatchers injected with `named(AppDispatcher.IO)`; in commonMain, `Dispatchers.*` appears only in `di/AppModule.kt`. Platform actuals may use `Dispatchers.Main` where the OS API requires the main thread.
- Networking reuses the shared client from `core/network` (`createHttpClient`, `AppJson`); API keys go in headers, never in URLs or logs.
- Repositories map library exceptions to domain errors (e.g. `ChatError`) that carry a Cantonese `userMessage`; presentation never sees library exceptions.
- Off-topic requests are filtered by `feature/chat/domain/guard/DiningQueryGuard` before calling Gemini.

# UI & Copy
- No emojis in UI labels, buttons, badges or headers: use Material Icons (`Icons.Rounded` / `Icons.Outlined`) from `core/designsystem/AppIcons` (add new ones there), paired with text via `IconText` / `ButtonIconLabel`.
- AI prompts must tell Gemini to reply in Cantonese without emojis.

# Secrets & Platform
- Keys live in `local.properties` and reach code via BuildKonfig: `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL`, `MAPS_API_KEY` (Android Maps SDK + Places API), optional `PLACES_API_KEY`, `VAPI_API_KEY`, `VAPI_PHONE_NUMBER_ID`. Never commit, log or print them; every feature must degrade gracefully when a key is blank.
- Debug-only fallbacks via `AppConfig` (sample AI replies when Gemini is down, OpenStreetMap geocoding without a platform geocoder) must never be enabled in release.
- JVM target 17. Android features needing Google Play services (Maps, Geocoder) show a fallback when it is missing. iOS URL schemes used with `canOpenURL` go in `iosApp/iosApp/Info.plist` (`LSApplicationQueriesSchemes`).

# Tests
- `shared/src/commonTest` runs on JVM and iOS. Reuse the fakes in `fakes/`. For Ktor use `testMockEngine { }` (`fakes/TestHttp.kt`) — a plain `MockEngine` makes timeouts fire instantly under `runTest`. Use `TestTime` for clocks.
- Every bug fix gets a regression test; test files open with a short teaching note.

# Build & Verify
- Android (commonMain + androidMain): `./gradlew :androidApp:assembleDebug` — run after every change.
- iOS (iosMain is not checked by the Android build): `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` — run when commonMain or iosMain changed.
- Unit tests: `./gradlew :shared:testAndroidHostTest` (JVM) and `./gradlew :shared:iosSimulatorArm64Test` (iOS).
