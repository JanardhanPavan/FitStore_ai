# FitStore AI

Workouts, running, food tracking and a fitness store in one Android app, so you don't need a separate app for each.

**[Download the latest APK](https://github.com/JanardhanPavan/FitStore_ai/releases)** · Android 8 or newer · Early version

<table>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home screen" width="200"></td>
    <td><img src="docs/screenshots/train.png" alt="Workouts screen" width="200"></td>
    <td><img src="docs/screenshots/form-coach.png" alt="Camera form coach" width="200"></td>
    <td><img src="docs/screenshots/live-run.png" alt="Live run screen" width="200"></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/food.png" alt="Food log" width="200"></td>
    <td><img src="docs/screenshots/store.png" alt="Store" width="200"></td>
    <td><img src="docs/screenshots/order-tracking.png" alt="Order tracking" width="200"></td>
    <td><img src="docs/screenshots/profile.png" alt="Profile and body settings" width="200"></td>
  </tr>
</table>

## Features

- **Train:** workouts with set tracking and rest timers, plus a camera form coach that counts reps and checks form
- **Run:** real map with your live location, plans with a start, up to 8 stops, a destination, time and distance, and GPS-measured runs, walks and rides
- **Food:** food and water log with daily calorie and protein targets
- **Store:** product browsing, cart, checkout and order tracking
- **Weekly report:** the week in charts, with product suggestions based on your own numbers
- **Profile:** goal, diet, weight, height (feet and inches or cm) and training days
- **Updates:** the app finds new versions from this repo's releases and installs them when you agree
- **Design:** glass look with dark and light themes, and a simpler version for older phones

## Project status

The app's screens are built. The app and the backend are not connected yet.

| Part | Status |
| --- | --- |
| Android app screens | Built |
| Form coach | Built. Reads the camera on the phone and has a demo mode. Still needs testing on real phones |
| Workout, food and report logic | Works. Saved on the phone, and the daily numbers start fresh each day |
| Cart | Works, but resets when the app is closed |
| Products, orders and payments in the app | Sample data. No money is taken |
| Runs and maps | Built: OpenStreetMap map, place search, routes with stops and GPS runs. Friends on runs are still examples |
| Watch, band and chest strap data | Built: live heart rate over Bluetooth, daily data through Health Connect. Still needs testing with real watches |
| Meal photo scan | Simulated |
| Backend | Started: product list and user registration |

## What's in this repo

| Folder | What it is |
| --- | --- |
| [`android-app`](android-app) | The Android app. See its [README](android-app/README.md) for how the code is organised |
| [`fitstore-core`](fitstore-core) | The backend API |
| [`docs`](docs) | [Product vision](docs/vision.md), [competitor notes](docs/competitors.md) and the design preview |

## Built with

- **App:** Kotlin, Jetpack Compose, Material 3, Hilt, CameraX, ML Kit pose detection
- **Backend:** Java 21, Spring Boot 3.5, PostgreSQL 16, Flyway, Docker Compose

## Run the app

**On a phone:** download the APK from [Releases](https://github.com/JanardhanPavan/FitStore_ai/releases), open it and allow the install.

**From the code:** open the `android-app` folder in Android Studio, wait for Gradle to sync and press Run. Or, from a terminal on Windows:

```
cd android-app
gradlew.bat assembleDebug
```

Run the tests with `gradlew.bat testDebugUnitTest`. On Mac or Linux, use `./gradlew` instead of `gradlew.bat`.

## Run the backend

You need Java 21 and Docker.

```
cd fitstore-core
docker compose up -d
mvnw.cmd spring-boot:run
```

On Mac or Linux, use `./mvnw` instead of `mvnw.cmd`. The API starts at `http://localhost:8080`:

| Request | What it does |
| --- | --- |
| `GET /api/products` | Lists all products |
| `GET /api/products/{id}` | Gets one product |
| `POST /api/users/register` | Creates a user from `email`, `password` (8 characters or more) and `fullName` |

The database password in this repo is for local development only.

## Privacy

The form coach reads camera pictures on the phone. They are never saved or uploaded. Heart rate, steps, sleep and workouts from your watch are shown on the phone and never uploaded. To look for updates, the app asks GitHub for this repo's public release list. The map, place search and walking routes use free OpenStreetMap services (OpenFreeMap, Photon, OSRM). Your GPS track stays on the phone.

## Next

1. Connect the app to the backend: accounts, products and orders
2. Meal photo recognition
3. Friends and shared runs through the backend

## Versions

Each version has its own tag and release, named `FitStore-x.y.z`. The first is [FitStore-0.1.0](https://github.com/JanardhanPavan/FitStore_ai/releases/tag/FitStore-0.1.0).

## Author

[Janardhan Pavan](https://github.com/JanardhanPavan)
