# Screenshot checklist

Take these screenshots from the running app (emulator: `Ctrl+S` in Android Studio, or
`adb exec-out screencap -p > <file>.png`) and save them in this folder with exactly these
names so the report table stays valid.

Recommended emulator setup: Pixel 7, API 34, with a simulated GPS location near Istanbul
(Extended controls → Location → set 41.0082, 28.9784) so the map centers on the seeded data.

| # | File name | How to capture |
|---|-----------|----------------|
| 1 | `01_auth_login.png` | Launch app, login tab visible |
| 2 | `02_auth_signup.png` | Tap "Sign Up" toggle (confirm password appears) |
| 3 | `03_explore_map.png` | Log in as `demo` / `demo123`, grant location permission |
| 4 | `04_explore_filters.png` | Type "cafe" in the search bar (dropdown appears), select the Cafes chip |
| 5 | `05_explore_summary_card.png` | Tap any map pin |
| 6 | `06_place_detail.png` | Tap "View Details" on the summary card |
| 7 | `07_place_reviews.png` | Scroll down on the detail screen, submit a 4-star review |
| 8 | `08_directions_intent.png` | Tap "Get Directions" — Google Maps app opens |
| 9 | `09_add_place.png` | "+" FAB → fill name, pick location, add a photo |
| 10 | `10_saved_favorites.png` | Bottom nav "Saved" → Favorites tab |
| 11 | `11_saved_my_places.png` | Same screen → My Places tab |
| 12 | `12_profile.png` | Bottom nav "Profile" |
