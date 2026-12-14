<p align="center"><img src="docs/screenshots/icon.png" width="96" alt="Taka Koi icon"></p>

<h1 align="center">Taka Koi</h1>

<p align="center"><i>"Taka koi?" is Bangla for "where's the money?"</i></p>

Taka Koi is an Android app that tracks your money from the SMS your bank sends. You don't type anything in. Each bank SMS becomes an income, expense or transfer entry, and the app shows where your money went.

Everything runs on your phone. The app has no server, no account and no internet permission.

<p align="center">
  <img src="docs/screenshots/home.png" width="260" alt="Home: net worth, this month's spending and income, accounts">
  <img src="docs/screenshots/activity.png" width="260" alt="Activity: every transaction by day, with filters and search">
  <img src="docs/screenshots/card.png" width="260" alt="Card: what you owe, the latest bill, bills by month">
</p>
<p align="center"><sub>Screenshots use made-up demo data.</sub></p>

## What it does

- **Reads bank SMS.** City Bank, Standard Chartered, EBL credit card, Islami Bank and bKash. The app reads only these senders. SMS from phone numbers are always ignored.
- **Shows your net worth.** It adds up your bank and wallet balances. Credit card debt is shown separately.
- **Tracks spending and income** by month and by category, such as food, groceries, transport and bills.
- **Finds transfers between your own accounts.** Moving money from your bank to your bKash is not counted as spending.
- **Gives credit cards their own screen.** It shows what you owe, how much of your limit you have used, the latest bill and its due date, a table of bills by month, and where you use the card.
- **Catches fake SMS.** A message whose balance doesn't fit the real SMS around it is marked as fake and left out of your totals.
- **Lets you fix things.** You can rename an entry, change its category, leave it out of your totals, or link two entries as one transfer.

## Install

Download the APK and open it on your phone.

Android blocks SMS access for apps installed from a file. If it says "App was denied access to SMS":

1. Open **Settings → Apps → Taka Koi**.
2. Tap **⋮** at the top right, then **Allow restricted settings**.
3. Open Taka Koi and tap **Allow SMS access**.

## Build

You need Android Studio or the Android SDK, and JDK 17 or newer.

```sh
./gradlew assembleDebug        # debug build
./gradlew testDebugUnitTest    # unit tests
```

A release build needs your own signing key. Add these lines to `local.properties`, which git ignores:

```properties
RELEASE_STORE_FILE=../your-key.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

Then run `./gradlew assembleRelease`.

Built with Kotlin, Jetpack Compose (Material 3 Expressive) and Room. It runs on Android 8.0 and newer.
