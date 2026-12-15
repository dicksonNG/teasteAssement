# 食乜好？ — AI Dining Assistant for Metro Vancouver 🍜

A **Kotlin Multiplatform + Compose Multiplatform** app (Android & iOS, one shared codebase) that
recommends real Metro Vancouver restaurants in warm, natural **Hong Kong Cantonese (廣東話)**,
verifies them on a map, reads menus from a photo, and helps you book a table.

| Chat with verified cards | Restaurant detail + map | Menu scanner |
|---|---|---|
| ![Chat](docs/screenshots/1_chat_verified_cards.png) | ![Detail](docs/screenshots/7_detail_google_map.png) | ![Menu](docs/screenshots/18_menu_scanner_sheet.png) |

## Features

- **AI chat (Gemini, structured output).** Ask 「Coquitlam 有咩高質日本嘢？」 and get a Cantonese reply
  plus restaurant cards parsed from a JSON `responseSchema`, personalised by your taste profile
  and your approximate location. Prices in CAD.
- **Verified restaurant cards.** Every suggested address is checked (Google Places API (New) →
  platform geocoder fallback). Only street-level matches are marked 「✓ 已核實」.
- **Restaurant detail.** Native map (Google Maps on Android, Apple MapKit on iOS), photos,
  Google rating and reviews, opening hours with an 營業中／休息中 badge, distance and travel time.
- **Booking.** Official website or an OpenTable search (never a dead link), call-to-book via the
  native dialer, and an optional **AI voice booking agent** (Vapi) that phones the restaurant.
  Confirmed bookings are saved and can be added to the phone's calendar.
- **📷 Menu scanner.** Photograph a menu; Gemini Vision recommends dishes for your taste,
  warns about allergies, and the app calculates the BC bill (5% GST + 15–18% tip) in Kotlin.
  One tap copies a bilingual order list to show the server.
- **Taste profile.** Dietary restrictions, cuisines, spice level, budget and custom tags,
  auto-saved with DataStore.
- **Resilience.** Retry with backoff on 503/429, a fallback model on overload or timeout, and clear
  Cantonese error messages with a 「再試一次」 retry action.

## Architecture

Feature-first **Clean Architecture** with strict inward dependencies
(`presentation → domain ← data`), all inside `shared/src/commonMain`:

```
shared/src/commonMain/kotlin/com/example/teasteassement/
├── core/            network (Ktor), database (Room), datastore, location, media,
│                    platform launchers, design system, DI qualifiers
├── feature/
│   ├── chat/        AI chat, restaurant cards, detail screen, enrichment (Places/geocoder)
│   ├── profile/     taste profile (DataStore)
│   ├── booking/     website/phone booking, Vapi voice agent, history (Room), calendar
│   └── menu/        menu scanner (Gemini Vision) and bill estimate
│       ├── domain/        pure Kotlin: models, repository interfaces, use cases
│       ├── data/          DTOs, Room entities, mappers (toDomain()/toEntity()), repositories
│       └── presentation/  ViewModel + Contract (UiState / UiEvent / UiEffect) + Composables
├── navigation/      type-safe Navigation Compose routes (@Serializable destinations)
└── di/              Koin modules
```

- **Domain is 100% pure Kotlin.** No Compose, Ktor, Room or platform imports. Business rules
  such as bill maths, date parsing, distance and booking options live here and are unit-tested.
- **MVI / unidirectional data flow.** Each screen has one immutable `StateFlow<UiState>`,
  `onEvent(UiEvent)`, and one-off `UiEffect`s through a `Channel` (open maps, dial, snackbar).
  Composables are stateless and preview-friendly; ViewModels are never passed down.
- **Dependency injection** with Koin. `CoroutineDispatcher`s are injected, never hard-coded.

### Native integrations (`expect` / `actual`)

| Capability | Android (`androidMain`) | iOS (`iosMain`) |
|---|---|---|
| In-app map | Google Maps Compose | `MKMapView` via `UIKitView` |
| Address geocoding | `android.location.Geocoder` | `CLGeocoder` |
| GPS location | `FusedLocationProviderClient` | `CLLocationManager` |
| Location permission | Activity Result API | `requestWhenInUseAuthorization` |
| Camera / gallery | `PickVisualMedia`, `TakePicture` + `FileProvider` | `UIImagePickerController` |
| Image compression (≤1024 px, <1 MB) | `ImageDecoder` + JPEG | `UIGraphicsImageContext` + `UIImageJPEGRepresentation` |
| Add to calendar | `Intent.ACTION_INSERT` (no permission) | EventKit `EKEventStore` + 30-min alarm |
| Open URL / dial / navigate | `Intent.ACTION_VIEW` / `ACTION_DIAL` | `UIApplication.openURL` (`tel:`, Google/Apple Maps) |
| HTTP engine | Ktor OkHttp | Ktor Darwin |

### Tech stack

Kotlin 2.4 · Compose Multiplatform (Material 3) · Navigation Compose (multiplatform) ·
Koin · Ktor Client · kotlinx.serialization · Room KMP (bundled SQLite) · DataStore Preferences ·
Coil 3 · kotlinx-datetime · BuildKonfig · Google Gemini REST API · Google Places API (New) · Vapi

## Getting started

### Prerequisites
- Android Studio (recent) with the Android SDK, JDK 17
- Xcode 16+ for iOS (macOS only)

### 1. API keys
```bash
cp local.properties.example local.properties
```
Then fill in at least `GEMINI_API_KEY`. `local.properties` is git-ignored.

| Key | Needed for | Without it |
|---|---|---|
| `GEMINI_API_KEY` | Chat and menu scanner | Chat shows a "missing key" message |
| `MAPS_API_KEY` | Android map and Places data | Coordinate placeholder; geocoder still verifies addresses |
| `PLACES_API_KEY` | Optional separate Places key | Uses `MAPS_API_KEY` |
| `VAPI_API_KEY`, `VAPI_PHONE_NUMBER_ID` | AI voice booking | The voice-booking button is hidden |
| `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL` | Choosing models | Built-in defaults |

> ⚠️ Keys are compiled into the app (via BuildKonfig) and can be extracted from a release build.
> That is fine for development; for production, route Gemini, Places and Vapi calls through your
> own backend.

### 2. Run on Android
```bash
./gradlew :androidApp:installDebug
```

### 3. Run on iOS
Open `iosApp/iosApp.xcodeproj` in Xcode and run on a simulator, or build the shared framework:
```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
```

### Debug-only helpers
Debug builds (never release builds) add:
- Sample 🧪【示範模式】 replies when Gemini is unavailable, so the cards, map and detail screens can be exercised.
- An OpenStreetMap geocoder fallback for emulators without Google Play Services.
- Diagnostic logs. HTTP headers, and therefore API keys, are never logged.

## Testing

Unit tests live in `shared/src/commonTest` and run unchanged on the JVM and on iOS:

```bash
./gradlew testDebugUnitTest                     # runs :shared:testAndroidHostTest
./gradlew :shared:iosSimulatorArm64Test         # same tests on the iOS simulator
```

They cover use cases, mappers and JSON edge cases, the booking date/time parser, Haversine
distance and travel time, opening hours, the BC bill estimate, Gemini retry and fallback (Ktor
`MockEngine` plus virtual time), and ViewModels through fakes. Each test file starts with a 📘
note explaining the technique it demonstrates.

## Project layout

- `shared/` — all shared code: UI, domain, data, DI, and the `androidMain`/`iosMain` actuals.
- `androidApp/` — Android entry point (`MainActivity`, `TasteApplication`, manifest).
- `iosApp/` — iOS entry point (SwiftUI host that renders the Compose `MainViewController`).
- `docs/screenshots/` — screenshots used in this README.
