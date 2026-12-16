# Debt Tracker

An Android app for keeping track of money you lend and borrow, and what has been paid back. Everything stays on your phone: there is no account, and the app has no internet access.

| Home | Record a payback | Add a debt | Dark mode |
|---|---|---|---|
| ![Home screen with totals and balances](docs/home.png) | ![Payback form](docs/payback.png) | ![Add debt form](docs/add.png) | ![Home screen in dark mode](docs/dark.png) |

## Features

- Record money you lent or borrowed, with an optional due date and note
- Record full or partial paybacks; the amount left is worked out for you
- See your totals, each person's balance, and overdue debts
- Filter by open, settled, or all
- Save a backup to a file and restore it, for example on a new phone
- Choose from eight currencies (this changes the symbol and does not convert amounts)

Requires Android 8 or newer.

## Build

You need JDK 21 and the Android SDK with platform 37.2. Set `ANDROID_HOME`, or put `sdk.dir=<path to the SDK>` in `local.properties`, then run:

```
./gradlew testDebugUnitTest   # run the tests
./gradlew assembleRelease     # build app/build/outputs/apk/release/app-release.apk
```

The release build is signed with your local Android debug key, which is fine for installing on your own phone but not for the Play Store. An update only installs over an existing copy if it is signed with the same key.

## Code

Written in Kotlin with Jetpack Compose; data is stored in SQLite. The source is in `app/src/main/java/app/debttracker`:

- `Model.kt`: debts, balances, and input checks
- `Store.kt`: the database
- `Backup.kt`: the backup file format
- `AppModel.kt`: app state and actions
- `HomeScreen.kt`, `DebtForm.kt`: the screens
