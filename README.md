# FitStore AI

Workouts, running, food tracking and a fitness store in one Android app, so you don't need a separate app for each.

**[Download the latest APK](https://github.com/JanardhanPavan/FitStore_ai/releases)** · Android 8 or newer · Early version

<p align="center"><img src="docs/screenshots/liquid-glass.gif" alt="The Set workout button pours open into the whole week and flows back" width="280"></p>

<table>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home screen" width="200"></td>
    <td><img src="docs/screenshots/train.png" alt="Workouts with the week plan" width="200"></td>
    <td><img src="docs/screenshots/week.png" alt="The whole week, opened from Set workout" width="200"></td>
    <td><img src="docs/screenshots/session.png" alt="Workout with sets and rest timer" width="200"></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/form-coach.png" alt="Camera form coach" width="200"></td>
    <td><img src="docs/screenshots/body.png" alt="Body figure with trained muscles" width="200"></td>
    <td><img src="docs/screenshots/plan-run.png" alt="Planning a run with stops" width="200"></td>
    <td><img src="docs/screenshots/live-run.png" alt="Paused run on the map" width="200"></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/food.png" alt="Food log" width="200"></td>
    <td><img src="docs/screenshots/watch.png" alt="Watch and health data" width="200"></td>
    <td><img src="docs/screenshots/store.png" alt="Store" width="200"></td>
    <td><img src="docs/screenshots/order-tracking.png" alt="Order tracking" width="200"></td>
  </tr>
</table>

The screenshots use example data.

## Features

- **Train:** a week plan by muscle group, workouts with set tracking and rest timers, and a camera form coach that counts reps and checks form
- **My body:** a figure made from your height and weight that gets more muscular as you train
- **Run:** real map with your live location, plans with a start, up to 8 stops you can drag into any order, a destination, time and distance. Runs, walks and rides are measured with GPS, and you can share a picture of your route
- **Food:** food and water log with daily calorie and protein targets
- **Watch and health:** live heart rate from Bluetooth watches, bands and straps, and steps, sleep and workouts through Health Connect
- **Store:** product browsing, cart, checkout and order tracking
- **Weekly report:** the week in charts, with product suggestions based on your own numbers
- **Profile:** goal, diet, weight, height (feet and inches or cm) and training days
- **Updates:** the app finds new versions from this repo's releases and installs them when you agree
- **Liquid glass:** buttons and blocks pour open like drops of glass and flow back when you close them. Pause splits into Resume and Finish. Dark and light themes, and a simpler look for older phones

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
