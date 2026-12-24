# Contributing to MONETA

Thanks for your interest in improving MONETA.

## Getting started

1. Fork the repository and clone your fork.
2. Open the project in Android Studio, or build from the command line with JDK 17, Android SDK 34, and Gradle 8.7:

   ```bash
   gradle assembleDebug
   ```

3. Create a feature branch, make your changes, and run the checks:

   ```bash
   gradle testDebugUnitTest
   gradle lintDebug
   ```

4. Open a pull request describing what changed and why.

## Guidelines

- Keep financial calculations in `FinanceLogic.kt` as pure, testable functions, and add unit tests for new logic.
- Route all colors through the centralized theme definitions in `Theme.kt` so every theme stays consistent.
- Never change the storage keys or JSON format for existing transactions without a migration — user data must survive upgrades.
- Keep the app dependency-light and permission-free.
