# zApps Store Android

Native Android client for [zApps Store](https://zappsstore-frontend.onrender.com).

## Project principles

- Native Kotlin + Jetpack Compose; no WebView wrapper.
- Reuse the existing zApps Store backend and its current API contracts.
- Keep backend changes additive and backward-compatible.
- Follow metadata-driven versioning and GitHub Actions release automation.
- Never commit signing credentials or keystores.

## Features

- Browse, search and filter apps and games; details, screenshots, releases, likes and reviews.
- In-app downloads with progress, then the Android installer.
- My Apps: store apps installed on the device, with an Update button for newer releases.
- Notifications for app updates and account activity: instant with Firebase, otherwise checked about every 6 hours.
- Accounts: email, Google and GitHub sign-in, two-factor, password reset, profile and settings.
- Paid apps: payment methods, checkout and purchase history.
- Developer dashboard and admin tools.

Google and GitHub sign-in need a backend that includes zAppsStore pull request 35.

Update detection matches `packageName` from an app's `metadata.json`, or the package of an APK downloaded through this app.

## Instant notifications (Firebase Cloud Messaging)

1. Create a project at https://console.firebase.google.com and add an Android app with package `com.zapps.store`.
2. Download its `google-services.json` into `app/` and commit it.
3. In Project settings, Service accounts, generate a private key. Set the whole file as `FIREBASE_SERVICE_ACCOUNT` on the backend server. Never commit this key.

Debug builds share these settings.

## Releasing

Raise the patch number of `version` in `metadata.json` (1.0.0, 1.0.1, 1.0.2) and merge to `main`. GitHub Actions builds, signs and publishes the release.

## Build

The project uses Gradle Kotlin DSL and JDK 17. See the GitHub Actions workflows for CI builds and release packaging.

## Release signing

Configure these repository Actions secrets before publishing signed releases:

- `ZAPPS_KEYSTORE_BASE64`
- `ZAPPS_KEYSTORE_PASSWORD`
- `ZAPPS_KEY_ALIAS`
- `ZAPPS_KEY_PASSWORD`

A release must never be published unsigned.
