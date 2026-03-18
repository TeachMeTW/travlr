# Travlr

Travlr is an Android app that automatically tracks your location in the background, organizing GPS points into sessions based on motion detection. It visualizes trips on an interactive map with speed-colored polylines, lets you step through routes point-by-point, and provides a "Wrapped"-style year-in-review with stats like total distance, top speed, favorite spots, and farthest point from home.

## Android & Jetpack Compose Features

- Jetpack Compose with Material 3 for all UI
- `NavigationSuiteScaffold` with `NavHost`/`NavController` for tab navigation
- `ViewModel` + `AndroidViewModel` with `ViewModelProvider.Factory` for state management
- Room database for persistent storage (sessions, location points, migrations)
- DataStore Preferences for unit system persistence (metric/imperial)
- `CompositionLocalProvider` for threading unit preferences across all screens
- Foreground Service (`LifecycleService`) with notification for background GPS tracking
- `SensorManager` accelerometer listener for motion detection (idle/active transitions)
- `LocationManager` with multiple providers (GPS, Network, Fused, Passive)
- `HorizontalPager` for the Wrapped swipeable pages
- `AndroidView` interop for embedding osmdroid `MapView` in Compose
- `LazyColumn` with pagination for large point lists
- `Canvas` composable for custom line charts (elevation/speed)
- `FileProvider` + `Intent.ACTION_SEND` for GPX file export

## 3rd Party Libraries

- **osmdroid** - OpenStreetMap map rendering (no API key needed)
- **Google Play Services Location** - `FusedLocationProviderClient` for manual point capture

## Device/SDK Requirements

- Min SDK 24 (Android 7.0)
- Target SDK 36
- Requires: GPS, accelerometer, location permissions (fine + background), notification permission (Android 13+)
- Works best with cellular/WiFi for map tile loading; GPS needs sky visibility for accurate fixes

## Above and Beyond

- Motion detection system using dual signals (accelerometer variance + GPS displacement) to auto-split trips and conserve battery when idle
- Speed-colored polylines using HSV color interpolation across each trip's speed range
- Pre-processing accuracy filter (rejects fixes > 25m) to handle inaccurate WiFi/cell positions
- Step-through route replay with camera offset to keep the current point visible above UI controls
- Reverse geocoding for favorite spots and farthest-from-home locations in Wrapped
- In-app logging system for on-device debugging (toggleable, circular buffer with color-coded levels)
