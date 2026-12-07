# CityGuide — Social City Guide Android App

A location-based social city guide built in **Kotlin** with the **Google Maps SDK** and
**Fused GPS location services**. Users explore nearby venues and events on a map, read and
write reviews with 1–5 star ratings, add their own places, and manage favorites offline.

## Quick start

1. Open the project in **Android Studio** (Hedgehog or newer, AGP 8.2 / Gradle 8.4 / JDK 17).
2. Create a Google Maps SDK API key (see below) and put it in `local.properties`.
3. Run the `app` configuration on an emulator or device (minSdk 24, targetSdk 34).

**Demo account (preloaded):** username `demo` · password `demo123`

### Google Maps API key

The key is injected at build time and never committed:

```bash
cp local.properties.example local.properties
# edit local.properties:
#   sdk.dir=/path/to/Android/Sdk
#   MAPS_API_KEY=YOUR_GOOGLE_MAPS_SDK_API_KEY_HERE
```

The key must have the *Maps SDK for Android* enabled in Google Cloud Console.

## Screens

| # | Screen | File |
|---|--------|------|
| 1 | Login / Registration (AuthScreen) | `ui/auth/AuthActivity.kt` |
| 2 | Explore — Map View (ExploreMapScreen) | `ui/map/ExploreMapFragment.kt` |
| 3 | Venue / Event Details (PlaceDetailScreen) | `ui/detail/PlaceDetailActivity.kt` |
| 4 | Add New Venue / Event (AddPlaceScreen) | `ui/add/AddPlaceActivity.kt` |
| 5 | Saved Places (Favorites + My Places) | `ui/saved/SavedPlacesFragment.kt` |
| 6 | Profile (bonus) | `ui/profile/ProfileFragment.kt` |

## Feature highlights

- GPS centering via `FusedLocationProviderClient` with runtime permission handling
- Category-colored map pins (cafes, study spaces, concerts, exhibitions, restaurants, parks)
- Category filter chips + live search bar with a results dropdown (RecyclerView)
- Summary card at the bottom for the selected pin
- Photo gallery (ViewPager2), average rating, opening hours, address
- **Get Directions** launches the Google Maps app (implicit intent), plus share / call / website intents
- 1–5 star reviews with upsert semantics; RecyclerView review lists
- Add Place: tap-to-pick map, "Use My Current Location", photo picker, category chips, event date picker
- Favorites persisted in SharedPreferences → fully offline Saved screen
- Rotation-safe: state lives in ViewModels; the FragmentManager preserves fragments
- Preloaded test data: 3 users, 13 venues/events around Istanbul, 14 reviews

## Documentation

- **[REPORT.md](REPORT.md)** — full project report (system specs, architecture, feature matrix, effort log)
- `docs/screenshots/README.md` — the screenshot checklist for the report

## Tech stack

Kotlin · Google Maps SDK (`play-services-maps`) · `play-services-location` ·
AndroidX (AppCompat, RecyclerView, ViewPager2, ConstraintLayout, Lifecycle ViewModels) ·
Material Components 1.11 (Material 3) · ViewBinding · SharedPreferences (JSON persistence)
