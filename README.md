# LentBook

**Know who owes what, until it's all settled.**

LentBook is an Android app for keeping track of money you lend and borrow. Record a debt in a few taps, add paybacks as they happen, and see what's left with each person. Your debts are stored on your phone: no sign-up, no ads, and the app has no internet access.

| Home | Insights | Add a debt | One person |
|---|---|---|---|
| ![Home screen with the overall balance and a list of people](docs/home.png) | ![Monthly chart and largest balances](docs/insights.png) | ![Choosing a person and an amount](docs/add.png) | ![One person's debts with progress and history](docs/person.png) |

| Expenses | Record a payback | Settings | Dark mode |
|---|---|---|---|
| ![Total spent, categories, and recent expenses](docs/expenses.png) | ![Payback form](docs/payback.png) | ![Currency, downloads, and backup](docs/settings.png) | ![Home screen in dark mode](docs/dark.png) |

## Features

- Record money you lent or borrowed, with an optional due date and note
- Record full or partial paybacks; the amount left is worked out for you
- Record one payback for all of a person's debts; it pays off the oldest first
- See your overall balance, what each person owes, and overdue debts
- Open a person to see each debt, how much is paid back, and its history
- See what was lent, borrowed, and paid back each month, for the last six months or any year, for everyone or one person
- See who owes the most
- Keep expenses nobody pays back, such as a fridge or home repairs, in their own tab with totals by category and month
- Filter by open, settled, or all
- Rename a person in one place
- Keep an optional phone number and email for each person, and tap to call or write
- Download a PDF statement ([example](docs/statement.png)) or a CSV file, for one person or everyone; expenses download as a CSV file
- Save a backup to a file and open it again, either adding to what you have or replacing it
- Works with Android's own backup, so a copy can be kept in your Google account if you have that turned on
- Shows amounts in rupees (₹) by default; seven other currencies are in Settings (changing it does not convert amounts)

Requires Android 8 or newer.

## Build

You need JDK 21 and the Android SDK with platform 37.2. Set `ANDROID_HOME`, or put `sdk.dir=<path to the SDK>` in `local.properties`, then run:

```
./gradlew testDebugUnitTest   # run the tests
./gradlew assembleRelease     # build app/build/outputs/apk/release/app-release.apk
```

The release build is signed with your local Android debug key, which is fine for installing on your own phone but not for the Play Store. An update only installs over an existing copy if it is signed with the same key.

To build a private copy that starts with your own data, put a LentBook backup named `starter.json` in a folder outside this project and add `-PstarterData=<folder>` to the build command. It is used once, when the app is first opened with nothing in it. Anyone with that APK can read the data, so do not share it.

## Code

Written in Kotlin with Jetpack Compose; data is stored in SQLite. The source is in `app/src/main/java/app/debttracker`:

- `Model.kt`: debts, balances, and input checks
- `Store.kt`: the database
- `Backup.kt`: the backup file format
- `Export.kt`, `ExportMenu.kt`: PDF and CSV downloads
- `AppModel.kt`: app state and actions
- `Tabs.kt`: the main tabs
- `HomeScreen.kt`, `Insights.kt`, `SettingsScreen.kt`, `PersonScreen.kt`, `DebtForm.kt`: the screens
- `Expenses.kt`: the expenses tab and form
- `MoneyEntry.kt`: choosing a person and an amount
- `Theme.kt`: colours and the initials circles
