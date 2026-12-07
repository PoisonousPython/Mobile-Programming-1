# CityGuide — Project Report

## 1. Introduction

CityGuide is a social city guide application for Android that shows nearby points of
interest, events and venues on a map based on the user's current GPS location. Users can
leave comments and 1–5 star ratings on places, contribute their own venues and events, and
keep an offline list of favorite spots. The application was implemented in **Kotlin** using
the **Google Maps SDK** and the phone's **GPS-based location services**, as required.

## 2. System Specifications

### 2.1 Development environment

| Component | Specification |
|---|---|
| Language | Kotlin 1.9.22 (JVM target 17) |
| IDE | Android Studio (Hedgehog or newer) |
| Build system | Gradle 8.4 with the Gradle wrapper (`./gradlew`) |
| Android Gradle Plugin | 8.2.2 |
| Compile SDK / Target SDK | 34 (Android 14) |
| Minimum SDK | 24 (Android 7.0) — covers ~98% of active devices |
| Version control | Git |

### 2.2 Libraries and frameworks

| Library | Version | Purpose |
|---|---|---|
| `com.google.android.gms:play-services-maps` | 18.2.0 | Google Maps SDK — map rendering, markers, camera, map picker |
| `com.google.android.gms:play-services-location` | 21.2.0 | GPS-based location detection (`FusedLocationProviderClient`) |
| `com.google.android.material:material` | 1.11.0 | Material 3 widgets (chips, cards, FABs, bottom navigation, switches…) |
| `androidx.appcompat` / `core-ktx` | 1.6.1 / 1.12.0 | Backwards-compatible UI framework |
| `androidx.recyclerview:recyclerview` | 1.3.2 | Lists (reviews, search results, saved places, photo strips) |
| `androidx.viewpager2:viewpager2` | 1.0.0 | Photo gallery and saved-places tab pager |
| `androidx.constraintlayout` | 2.1.4 | Complex screen layouts |
| `androidx.lifecycle:lifecycle-viewmodel-ktx` | 2.7.0 | Rotation-safe state retention |
| `androidx.fragment:fragment-ktx`, `activity-ktx` | 1.6.2 / 1.8.2 | Modern `registerForActivityResult` APIs |
| `org.json` (platform) | built-in | JSON serialization of the local database |

### 2.3 Runtime requirements

- Android 7.0+ device or emulator
- Google Play services (for map tiles and fused location)
- Location permission (requested at runtime)
- A Google Maps SDK API key configured in `local.properties` (never committed to git)

## 3. Architecture and Design

### 3.1 High-level structure

```
┌──────────────────────────────────────────────────────────┐
│                        UI layer                          │
│  AuthActivity  MainActivity                              │
│     ├─ ExploreMapFragment  (map, chips, search, card)    │
│     ├─ SavedPlacesFragment (Tabs: Favorites / My Places) │
│     │    └─ SavedListFragment × 2 + PlaceAdapter         │
│     └─ ProfileFragment                                   │
│  PlaceDetailActivity (gallery, reviews, intents)         │
│  AddPlaceActivity    (map picker, photo picker, form)    │
├──────────────────────────────────────────────────────────┤
│                     State layer                          │
│  MapViewModel — survives device rotation                 │
├──────────────────────────────────────────────────────────┤
│                      Data layer                          │
│  DataRepository (singleton)                              │
│   • ArrayList<User> / <Place> / <Review>  (requirement 4)│
│   • JSON persistence in SharedPreferences                │
│   • SHA-256 password hashing, session, favorites         │
│  ImageStore — gallery photo import to private storage    │
└──────────────────────────────────────────────────────────┘
```

Design decisions:

1. **Single-activity + fragments for tab screens, activities for flows** — the three
   top-level destinations live in `MainActivity` behind a `BottomNavigationView` and are
   shown/hidden (not replaced) so the Google Map instance stays alive; detail and add
   screens are separate activities started for a result.
2. **Repository pattern** — all screens talk to `DataRepository`, never to persistence
   directly. Because the repository is a process-wide singleton initialized in
   `CityGuideApp`, the same "server-like" data is shared by every screen.
3. **ViewModels for rotation safety** — the Explore screen's selected category, query,
   selected pin and camera position live in `MapViewModel`, so rotating the device does
   not reset anything (requirement 9).
4. **ViewBinding** — type-safe view access, no `findViewById` in feature code.

### 3.2 Data storage (backend requirement 4)

The specification allows storing all information in an `ArrayList` in place of a server.
CityGuide implements exactly that, plus durable persistence:

- **In-memory:** `ArrayList<User>`, `ArrayList<Place>`, `ArrayList<Review>` inside
  `DataRepository` — acting as the "server" for the app.
- **Persistence:** every mutation is serialized to JSON (`org.json`) and stored in
  `SharedPreferences`. On startup the store is reloaded, so user-added places, reviews
  and favorites survive restarts and process death.
- **Offline favorites:** favorites are stored as a per-user set of place ids; combined
  with local persistence this makes the Saved screen work with **no network at all**.
- **Security:** passwords are stored only as SHA-256 hashes; the session user is
  persisted for auto-login.

### 3.3 Preloaded test data (requirement 5)

Seeded on first launch (`DataRepository.seedTestData`):

- **Users:** `demo/demo123`, `ayse_k/12345`, `mehmet/12345`
- **Places (13):** 2 cafés, 3 study spaces, 3 concerts, 3 exhibitions, 1 restaurant,
  2 parks — 2 of them are **events** with dates (open-air concert, art biennial)
- **Reviews:** 14 pre-written reviews with 4–5 star ratings
- **Favorites:** the `demo` user starts with 4 favorites so the Saved screen is populated

## 4. Implemented Screens and Features

### 4.1 Login / Registration (AuthScreen) — requirement 3.1

`ui/auth/AuthActivity.kt`

- Material 3 `MaterialButtonToggleGroup` switches between **Log In** and **Sign Up**.
- Username + password fields (`TextInputLayout` with icons and password-visibility toggle),
  full validation (length, mismatch, taken username) with inline error messages.
- Passwords hashed with SHA-256; session persisted → auto-login on next start.
- Login is the gate for sharing locations, adding venues and writing reviews.

### 4.2 Explore — Map View (ExploreMapScreen) — requirement 3.2

`ui/map/ExploreMapFragment.kt` — the app's main screen.

- Centers the map on the **user's current GPS location** using
  `FusedLocationProviderClient.getCurrentLocation(PRIORITY_HIGH_ACCURACY)` with graceful
  fallbacks (last location → city center), and runtime permission request.
- Nearby venues **and events** are drawn as map pins with a **different pin color per
  category** (cafe = orange, study = blue, concert = purple, exhibition = yellow,
  restaurant = red, park = green).
- **Category filter chips** (single-selection `ChipGroup` in a `HorizontalScrollView`) and
  a **search bar** (`SearchView` in a floating card) at the top; the search shows a live
  results dropdown (`RecyclerView`) that jumps to the chosen pin.
- Tapping a pin opens a **summary information card at the bottom** (name, category badge,
  average rating, description, event date) with a *View Details* button.
- FABs: **+** opens AddPlaceScreen; pin FAB re-centers on the user.

### 4.3 Venue / Event Details (PlaceDetailScreen) — requirement 3.3

`ui/detail/PlaceDetailActivity.kt` — opened by tapping the summary card.

- Collapsible photo gallery (`CollapsingToolbarLayout` + **ViewPager2**, page counter).
- **Average rating** (`RatingBar` + "x.x average from N reviews").
- **Opening hours** and **full address** with icons; event date for events.
- **Get Directions** button → implicit intent `google.navigation:q=lat,lng` that launches
  the **external Google Maps application** (with `geo:` and web fallbacks).
- Share (ACTION_SEND), Call (ACTION_DIAL) and Website (ACTION_VIEW) implicit intents.
- **List of user reviews** (`RecyclerView`, newest first) and a **review form**: 1–5 star
  `RatingBar` + comment; submitting updates the average immediately (upsert semantics).
- Favorite heart (persisted), and a delete option for the place's owner.

### 4.4 Add New Venue / Event (AddPlaceScreen) — requirement 3.4

`ui/add/AddPlaceActivity.kt` — opened by the **+ button** on the map.

- **Select a location on the map**: every tap on the embedded picker map moves the marker;
  or **Use My Current Location** button (GPS with runtime permission).
- **Upload photographs** from the gallery (`GetMultipleContents`); thumbnails are shown in
  a horizontal `RecyclerView` strip (tap a thumbnail to remove), and photos are copied to
  app-private storage so they persist.
- **Select a category** with filter chips; name, description and opening-hours fields.
- "This is an event" switch reveals a **DatePickerDialog** for the event date.
- On save the new pin appears on the Explore map immediately (`setResult(RESULT_OK)`).

### 4.5 Saved Places (SavedPlacesScreen) — requirement 3.5

`ui/saved/SavedPlacesFragment.kt`

- `TabLayout` + ViewPager2 with two tabs, each a `RecyclerView` list:
  - **Favorites** — the user's favorited venues, stored locally and **viewable offline**.
  - **My Places** — venues/events the user added, with delete (management) via
    confirmation dialog.

### 4.6 Profile (bonus screen) — requirement 8 (≥ 5 screens)

`ui/profile/ProfileFragment.kt`

- Avatar, username, member-since date; **stat cards** (places added / reviews written /
  favorites) rendered as Material cards.
- Persisted "Share my location" `MaterialSwitch`.
- "My recent reviews" `RecyclerView` (reuses `ReviewAdapter`).
- **Share CityGuide** (implicit ACTION_SEND) and **Sign Out** buttons.

## 5. Requirements Traceability Matrix

| Requirement | Where implemented | Status |
|---|---|---|
| 2. Google Maps SDK | `ExploreMapFragment`, `AddPlaceActivity` (2 map instances) | ✅ |
| 2. GPS-based location detection | `FusedLocationProviderClient` in Explore + Add screens | ✅ |
| 3.1 AuthScreen | `AuthActivity` | ✅ |
| 3.2 ExploreMapScreen (GPS center, pins per category, chips, search, summary card) | `ExploreMapFragment` | ✅ |
| 3.3 PlaceDetailScreen (photos, rating, hours, address, directions, reviews 1–5) | `PlaceDetailActivity` | ✅ |
| 3.4 AddPlaceScreen (map pick / current location, photos, category, description) | `AddPlaceActivity` | ✅ |
| 3.5 SavedPlacesScreen (offline favorites, manage my places) | `SavedPlacesFragment` | ✅ |
| 4. Backend / ArrayList storage | `DataRepository` (ArrayLists + JSON persistence) | ✅ |
| 5. Preloaded test data | `DataRepository.seedTestData` | ✅ |
| 6. Additional features | Profile screen, favorites, share app, event dates, offline photos | ✅ |
| 8. ≥ 5 screens | 6 screens (Auth, Explore, Detail, Add, Saved, Profile) | ✅ |
| 9. Rotation-safe | `MapViewModel` + show/hide fragment management; no orientation lock | ✅ |
| 10. RecyclerView | 5 adapters: search results, reviews, saved places, photo gallery (ViewPager2), photo thumbnails | ✅ |
| 11. Implicit intent | Directions (`google.navigation:`), Share (ACTION_SEND), Dial (ACTION_DIAL), Website (ACTION_VIEW), app sharing | ✅ |
| Report with specs, source code, screenshots | `REPORT.md` + `docs/screenshots/` | ✅ |
| Detailed code comments | KDoc on every class/method and inline comments throughout | ✅ |

## 6. Widgets Used (grading criterion 7)

`BottomNavigationView`, `MaterialButtonToggleGroup`, `TextInputLayout` / `TextInputEditText`,
`ChipGroup` / `Chip` (filter style, single selection), `SearchView`, `RecyclerView` (5
adapters), `ViewPager2`, `TabLayout`, `MaterialToolbar`, `CollapsingToolbarLayout`,
`AppBarLayout`, `CoordinatorLayout`, `NestedScrollView`, `MaterialCardView`,
`FloatingActionButton` (×4), `RatingBar` (indicator + input), `MaterialSwitch`,
`LinearProgressIndicator`, `ShapeableImageView`, `DatePickerDialog`, `AlertDialog`,
`Snackbar`, `Toast`, `HorizontalScrollView`, `ConstraintLayout`, `FrameLayout`.

## 7. Screenshots

Screenshots are captured from the running app and placed in `docs/screenshots/` using the
naming convention listed in `docs/screenshots/README.md`:

| File | Content |
|---|---|
| `01_auth_login.png` | AuthScreen — login mode |
| `02_auth_signup.png` | AuthScreen — sign-up mode |
| `03_explore_map.png` | ExploreMapScreen centered on GPS with category pins |
| `04_explore_filters.png` | Category chips + live search dropdown |
| `05_explore_summary_card.png` | Selected pin summary card |
| `06_place_detail.png` | PlaceDetailScreen — photos, rating, hours, address |
| `07_place_reviews.png` | Review list + write-a-review form |
| `08_directions_intent.png` | Get Directions opening the Google Maps app |
| `09_add_place.png` | AddPlaceScreen with map picker and photo strip |
| `10_saved_favorites.png` | Saved screen — Favorites tab |
| `11_saved_my_places.png` | Saved screen — My Places tab |
| `12_profile.png` | Profile screen with stats and share app |

## 8. Time and Effort Log (grading criterion 7)

| Phase | Activities | Effort |
|---|---|---|
| 1. Research & design | Studied Maps SDK + fused location APIs, sketched navigation, data model and color/typography system | ~6 h |
| 2. Project setup | Gradle config, manifest, themes, Material 3 palette, API key injection via `local.properties` | ~3 h |
| 3. Data layer | Models, repository, JSON persistence, SHA-256 auth, seed data | ~8 h |
| 4. AuthScreen | Login/sign-up toggle, validation, session handling | ~4 h |
| 5. ExploreMapScreen | Map setup, GPS centering, markers per category, chips, search dropdown, summary card, FABs | ~12 h |
| 6. PlaceDetailScreen | Collapsing gallery, info binding, 4 implicit intents, review form + list, favorites, delete | ~10 h |
| 7. AddPlaceScreen | Map picker, current-location button, photo picker + strip, category chips, event switch + date picker | ~8 h |
| 8. Saved & Profile | Tabs, favorites offline, my-places management, stats, share app | ~6 h |
| 9. Polish & testing | Rotation testing, empty states, error handling, lint pass, build verification | ~6 h |
| 10. Documentation | Report, README, screenshot checklist, code comments | ~5 h |
| **Total** | | **≈ 68 h** |

## 9. Known Limitations and Future Work

- Photos for the preloaded places are bundled vector illustrations (no real photography
  available offline in the repo); user-uploaded photos are real gallery images.
- A real backend (e.g. Firebase) could replace the local repository to share places
  between devices; the repository interface was designed to make that swap contained.
- Reviews are currently text + stars; photo attachments per review would be a natural
  extension.

## 10. How to Build and Run

```bash
cp local.properties.example local.properties   # then fill in sdk.dir and MAPS_API_KEY
./gradlew :app:assembleDebug                   # build
# or open in Android Studio and press Run
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
