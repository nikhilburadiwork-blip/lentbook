# Debt Tracker

An Android app for keeping track of money you lend and borrow, and what has been paid back. Everything stays on your phone: there is no account, and the app has no internet access.

| Home | One person | Record a payback | Add a debt | Dark mode |
|---|---|---|---|---|
| ![Home screen with the overall balance and a list of people](docs/home.png) | ![One person's debts with progress and history](docs/person.png) | ![Payback form](docs/payback.png) | ![Add debt form](docs/add.png) | ![Home screen in dark mode](docs/dark.png) |

## Features

- Record money you lent or borrowed, with an optional due date and note
- Record full or partial paybacks; the amount left is worked out for you
- See your overall balance, what each person owes, and overdue debts
- Open a person to see each debt, how much is paid back, and its history
- Filter by open, settled, or all
- Keep an optional phone number and email for each person, and tap to call or write
- Download a PDF statement ([example](docs/statement.png)) or a CSV file, for one person or everyone
- Save a backup to a file and open it again, either adding to your debts or replacing them
- Shows amounts in rupees (₹) by default; seven other currencies are in the menu (changing it does not convert amounts)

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
- `Export.kt`, `ExportMenu.kt`: PDF and CSV downloads
- `AppModel.kt`: app state and actions
- `HomeScreen.kt`, `PersonScreen.kt`, `DebtForm.kt`: the screens
- `Theme.kt`: colours and the initials circles
