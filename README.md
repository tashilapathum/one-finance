# One Finance

[![Get it on Google Play](https://upload.wikimedia.org/wikipedia/commons/7/78/Google_Play_Store_badge_EN.svg)](https://play.google.com/store/apps/details?id=com.tantalum.onefinance)

**One Finance** is a personal ledger for the cash in your wallet and the money in your accounts.
Logging an entry takes two taps, your financial records stay on your phone, and the app is available in
English and Sinhala.

| Wallet | Accounts | Activity |
|---|---|---|
| <img src=".github/screenshots/wallet.png" width="240" alt="Wallet screen with balance, quick list and today’s summary"> | <img src=".github/screenshots/accounts.png" width="240" alt="Accounts screen with net worth and three accounts"> | <img src=".github/screenshots/activity.png" width="240" alt="Activity screen listing entries by day"> |
| **Investments** | **Reports** | **Dark theme** |
| <img src=".github/screenshots/investments.png" width="240" alt="Investments screen with current value and profit"> | <img src=".github/screenshots/reports.png" width="240" alt="Monthly report with spending chart and categories"> | <img src=".github/screenshots/wallet-dark.png" width="240" alt="Wallet screen in the dark theme"> |

## 💵 Wallet
The wallet is the cash you actually carry. You have one wallet, plus as many accounts as you need.

* Add an expense or an income in two taps: type the amount, tap Save
* Optional category, date, note and suggestions from what you typed before
* Quick list: log your everyday expenses (tea, bus fare) with a single tap
* Today, this week and this month: income, spending, budget left and the biggest expense
* Tap the balance to set it to what you counted; the difference is an adjustment, not spending

## 🏦 Accounts
* Bank accounts, cards and savings, each with its own history
* Deposit, pay, withdraw to the wallet, or transfer between accounts
* Net worth across everything

## 📃 Activity
* Every entry from every account, grouped by day
* Search descriptions, categories and amounts
* Filter by type, date (today, yesterday, this or last week or month) and category; sort by date or amount
* Tap to edit, swipe to delete, and undo either

## 📈 Investments
* What you put in, what it's worth now, profit and how long you've held it
* Add funds, add returns and notes, with a full timeline
* Tags and sorting (most profitable, highest value, longest held)

## 📊 Reports
* Daily, weekly and monthly, going back as far as you like
* Comparison with the previous period, budget used, spending chart and a breakdown by category

## ⚒️ Tools
* **Bills**: due and paid, monthly repeats, reminders, optionally logged as an expense when paid
* **Shopping list**: tick items as they go in the basket, then log the ticked total as one expense
* **Loans**: money you lent or borrowed, with a pay-back date
* **Calculator**: turn the result straight into an expense
* **Categories** with any colour, and the **Quick list** editor

## ⚙️ Settings
* Light, dark or system theme, optional wallpaper colours, English or සිංහල
* App lock with a PIN and fingerprint or face unlock
* Daily reminder and bill/loan reminders
* Backup and restore to a file, export to a spreadsheet (CSV)
* A home-screen widget with your balance and one-tap Expense / Income

---

## Technical details

Version 2.0 is a ground-up rewrite of the 1.x Java/XML app, which I wrote years ago while learning
Android. It keeps the data of everyone upgrading.

| | |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, custom design system (`core/designsystem`) |
| Architecture | MVVM with unidirectional data flow: `ViewModel` + `StateFlow<UiState>` |
| DI | Koin |
| Data | One Room database (`one_finance.db`), DataStore for preferences |
| Navigation | Navigation Compose with type-safe routes |
| Background | WorkManager (reminders), Glance (widget) |
| Billing | Google Play Billing 9 (one-time Pro unlock) |
| Ads | AdMob (Next-Gen SDK) with UMP consent; none for Pro users or in the first 7 days |
| Build | AGP 9.5, Kotlin 2.5, KSP, version catalog |

```
app/src/main/java/com/tantalum/onefinance/
├── core/         money (Money, parser, formatter), time, security, designsystem
├── data/         db (entities, DAOs), prefs, repository, legacy (1.x importer), backup, billing, ads
├── domain/       models and period summaries
├── feature/      one package per screen: wallet, activity, accounts, investments, tools, reports, …
├── navigation/   routes
├── notifications/, widget/, di/, app/ (shell, startup gates, undo bus)
```

**Money** is stored as `Long` minor units. Every transaction is a signed delta on one account, and
balances are derived (`SUM`). Transfers are two linked rows, and manual corrections are
`ADJUSTMENT` rows.

**Upgrading from 1.x.** 1.x stored its data in seven separate Room databases, with amounts as
locale-formatted strings and lists joined with `###`, `~~~` and `,,,`. On the first launch of 2.0,
`data/legacy/LegacyImporter` does the following:
1. Copies those files aside.
2. Maps every table and preference into the new schema.
3. Writes everything in one transaction.
4. Checks that every account balance equals the 1.x balance.
5. Only then removes the originals.

The mapping is unit-tested against data captured from a real 1.2.0 install
(`app/src/test/resources/legacy`).

### Build and test

```bash
./gradlew assembleDebug          # debug build, package com.tantalum.onefinance.debug
./gradlew testDebugUnitTest      # unit + Robolectric tests, including the 1.x import
./gradlew connectedDebugAndroidTest
./gradlew assembleQa             # release code (R8) under the debug package, for device smoke tests
```

### Releasing

Pushing a version tag runs the **Release** workflow (`.github/workflows/release.yml`). It runs the unit tests, builds and
signs the app, rolls it out to Google Play's internal testing track, then publishes a GitHub release with the APK.
Promote it to production in Play Console.

1. Raise `appVersion` in `app/build.gradle.kts` (the version code follows from it: 2.3.4 is 20304), and add the version's section to `CHANGELOG.md`.
   The section's first paragraph is Play's "What's new" text (500 characters at most); the whole section is the GitHub text.
2. Commit and push `master`, then push the tag, which must be `v` + `appVersion`:

```bash
git tag v2.0.1 && git push origin v2.0.1
```

Actions > Release > Run workflow is a dry run: it tests and builds the signed files and publishes nothing.

The workflow needs these repository secrets: `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
`RELEASE_KEY_PASSWORD`, and `PLAY_SERVICE_ACCOUNT_JSON` (a service account that may release this app to testing tracks).
