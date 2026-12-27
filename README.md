# zApps Store Android

Native Android client for [zApps Store](https://zappsstore-frontend.onrender.com).

## Project principles

- Native Kotlin + Jetpack Compose; no WebView wrapper.
- Reuse the existing zApps Store backend and its current API contracts.
- Keep backend changes additive and backward-compatible.
- Follow metadata-driven versioning and GitHub Actions release automation.
- Never commit signing credentials or keystores.

## Status

Project initialization. API integration and native feature implementation are in progress.

## Build

The project uses Gradle Kotlin DSL and JDK 17. See the GitHub Actions workflows for CI builds and release packaging.

## Release signing

Configure these repository Actions secrets before publishing signed releases:

- `ZAPPS_KEYSTORE_BASE64`
- `ZAPPS_KEYSTORE_PASSWORD`
- `ZAPPS_KEY_ALIAS`
- `ZAPPS_KEY_PASSWORD`

A release must never be published unsigned.
