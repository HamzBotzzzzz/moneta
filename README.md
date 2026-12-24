# MONETA — Personal Finance & Expense Tracker App for Android

**Your Personal Money Space.**

MONETA is a modern **personal finance app**, **expense tracker**, and **budget planner** for Android, built with **native Kotlin**. Record income and expenses in Indonesian Rupiah, understand your spending habits by category, and follow your cash-flow trend with clean, theme-aware charts — all stored locally on your device, with no account and no internet permission required.

> Aplikasi catat keuangan pribadi untuk Android: catat pemasukan dan pengeluaran, pantau saldo, lihat grafik pengeluaran per kategori, dan kelola uang dalam Rupiah dengan tema yang bisa diganti.

## Features

- **Dashboard** — total balance, income, and expenses at a glance, with a personalized greeting
- **Transaction management** — add, edit, and delete income/expense transactions across 8 categories (food, transport, shopping, bills, entertainment, health, salary, and more)
- **Expense breakdown** — category totals with percentages and visual indicators
- **Financial analytics**
  - Income vs. expenses bar chart
  - Expense distribution donut chart with legend and percentages
  - Cumulative balance (cash-flow) trend line/area chart
  - Period filters: last 7 days, last 30 days, last 12 months
  - Tap any chart to see exact Rupiah values
- **First-time onboarding** — display name and occupation/status, saved on device
- **Five complete themes** — Original Purple, Pinky Bloom, Sunny Yellow, Monochrome, and Midnight Dark (dark mode), applied consistently to every screen, chart, and dialog
- **Settings** — edit profile, switch themes with preview cards, toggle animations, choose Rupiah format (`Rp` or `IDR`), reset data with confirmation
- **Privacy first** — 100% local storage, no account, no tracking, and no Android permissions at all
- **Lightweight** — native Kotlin with custom Canvas charts, no heavy dependencies, smooth on low-end Android phones

## Screenshots

Screenshots coming soon. The interface uses a clean, modern design with rounded cards, consistent typography, and stroke-style icons — elegant and friendly without looking childish.

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin (native Android) |
| UI | Programmatic Android views, centralized theme engine |
| Charts | Custom Canvas views (bar, donut, line/area) with touch tooltips |
| Storage | SharedPreferences with JSON persistence |
| Tests | JUnit unit tests for financial logic |
| Min SDK | Android 8.0 (API 26) |
| Target SDK | Android 14 (API 34) |

No AndroidX, no Compose, and no third-party runtime dependencies — the only runtime dependency is the Kotlin standard library.

## Getting started

### Requirements

- JDK 17
- Android SDK 34
- Gradle 8.7 (or Android Studio, which bundles everything)

### Build from source

Clone the repository and build the debug APK:

```bash
git clone https://github.com/HamzBotzzzzz/moneta.git
cd moneta
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Install it on a device with:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

You can also open the project directly in Android Studio and press **Run**.

### Run tests and lint

```bash
gradle testDebugUnitTest
gradle lintDebug
```

Unit tests cover balance calculation, category aggregation, 7/30-day and 12-month chart buckets, cumulative cash flow, transaction editing, onboarding validation, and Rupiah formatting.

## Project structure

```text
moneta/
├── app/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/id/zxynn/keuangancute/
│       │   │   ├── MainActivity.kt    # Splash, onboarding, dashboard, analytics, settings
│       │   │   ├── Charts.kt          # Bar, donut, and cash-flow chart views
│       │   │   ├── FinanceLogic.kt    # Pure financial calculations
│       │   │   └── Theme.kt           # Centralized theme definitions
│       │   └── res/                   # Icons, colors, strings, launcher
│       └── test/                      # JUnit unit tests
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## How it works

All financial values are calculated directly from your stored transactions — nothing is fabricated. The cash-flow trend includes an opening balance computed from transactions before the selected period, so the chart never misleads. Changing themes, editing your profile, or switching currency format never modifies your transaction data.

## Privacy

MONETA works fully offline. Your name, profile, settings, and transactions never leave your phone. The app requests **zero Android permissions**.

## Roadmap

- Monthly budget limits per category with overspending alerts
- Recurring transactions
- Export to CSV
- Home-screen balance widget
- Multi-wallet support

## Contributing

Contributions, issues, and feature requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) to get started.

## Keywords

personal finance app · expense tracker · budget planner · money manager · finance tracker · Android app · Kotlin · aplikasi keuangan · catat keuangan · pengelola keuangan · pencatat pengeluaran · dompet digital · Rupiah · IDR · cash flow chart · spending tracker
