# FitStore for Android

Shop, workouts, camera form coach, food log, shared runs and a weekly report in one app.
Kotlin, Jetpack Compose and Material 3. Works on Android 8 (API 26) and newer.

## Run it

1. Open the `android-app` folder in Android Studio.
2. Let Gradle sync, pick a phone or emulator, and press Run.

From a terminal: `gradlew.bat assembleDebug` on Windows, `./gradlew assembleDebug` elsewhere.
Tests: `gradlew.bat testDebugUnitTest`. They sign up, then use every main part of the app.
Add `-Pscreens` to also save a picture of each screen to `app/build/screens`.

The first sync downloads the Android 37.2 SDK and the libraries, so it takes a few minutes.

## What is real and what is sample

| Part | Now |
| --- | --- |
| Form coach | Real. Reads the camera on the phone, counts reps and checks form. It only tracks once a real person is in view, not a hand or a chair. A demo mode works without a camera. |
| Body figure | Made from height, weight and target weight. It is always in good shape and builds up with finished sets. It is a goal, not a measurement. |
| Workout, food, cart and report logic | Real. Workouts, the week plan and food are saved on the phone, and food starts fresh each day. The cart resets when the app is closed. |
| Products, orders, courier, payments | Sample data. Nothing is charged. |
| Runs and map | Real. OpenStreetMap streets with your live location. Plan a run by searching or tapping the start and destination, with a walking route, time and distance, and add up to 8 stops on the way and drag them into another order. The live run shows the next stop. Runs are measured with GPS, also with the screen off, and saved on the phone. Friends on runs are examples. |
| Live heart rate | Real. Reads any watch, band or chest strap that follows the Bluetooth heart rate standard, while the app is open. |
| Steps, sleep, heart rate and watch workouts | Real. Steps start again at 0 each day. Read from Health Connect, where watch apps such as Samsung Health, Garmin Connect, Mi Fitness and Zepp can put them. Nothing is uploaded. |
| Meal photo scan | Simulated. |
| Updates | Real. Finds new versions in this project's GitHub releases, downloads them and hands them to Android to install. |
| Sign up and sign in | Accepts any details. They stay on the phone. |

## How it is put together

- `core/designsystem`: colors, type, glass, charts, map, figures
- `core/model`, `core/domain`: data types and rules, such as rep counting and the weekly report
- `core/data`: one interface per kind of data, with sample versions behind them
- `feature/*`: one folder per part of the app
- `navigation`: routes and the tab bar

To connect the backend, write a class for the interface in `Repositories.kt` and change its line in `DataModule.kt`. Screens stay as they are.

## Glass

Android 13 and newer bend light at the edges, Android 12 blurs, and older or low-memory phones get plain panels. People can change this in Settings.

What opens grows out of the control that was tapped and goes back into it:

- `Liquid.kt` draws up to three drops of glass that stretch, part and melt together. It is a shader on Android 13 and newer, and separate rounded panels below that.
- `GlassSheet` in `Scaffold.kt` is every sheet in the app. The close button and an optional main action drip off it.
- `Unfold.kt` does the same for whole screens, and follows the back gesture.
- `SplitButton.kt` turns Pause into Resume and Finish.

Anything with `springyClick` takes part without extra code.

## Publishing a new version

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and build with `gradlew.bat assembleDebug -PphoneApk`.
2. Sign it with the same key as the last version. Phones refuse an update signed with another key.
3. Make a GitHub release with the tag `FitStore-x.y.z` and attach `FitStore-x.y.z.apk`. Pre-releases count, drafts do not.

The app looks for it when it is opened, at most every half hour. The release notes are shown in the app, without the "Install" part.

## Privacy

The update check asks GitHub for the public release list. It sends no profile or fitness data.

The map loads streets from OpenFreeMap. Place search goes to Photon (komoot) and walking routes to the OSRM server of FOSSGIS, all free OpenStreetMap services. They see the area on screen, the words searched and the two ends of a route, but no account details. Your GPS track stays on the phone.

Camera pictures are read on the phone and are never saved or uploaded. People are found by a small network inside the app (EfficientDet-Lite0 on LiteRT). The pose library is Google ML Kit, which can send Google usage statistics such as speed and errors, but not pictures.

## Next

1. Connect the store, orders and accounts to `fitstore-core`.
2. Meal photo recognition on the server.
3. Friends and shared runs through the backend.
