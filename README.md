# WinPari Android

Native Android application built with **Kotlin**, **Jetpack Compose (Material Design 3)**, and a local **Jetpack Room (SQLite)** database & authentication engine replacing Supabase, preserving WinPari's sportsbook, Aviator, casino, wallet, promotions, and ticketing features.

## Features
- **Sportsbook Discovery**: Home highlights & bands, Live matches, Upcoming matches with sport/league/market/`Africa/Dar_es_Salaam` date filtering, `1UP & 2UP` market prioritization, A–Z Country/League Browser, favorite leagues, and searchable full-market dialog.
- **Betslip & Booking Codes**: Single/Multiple odds calculation, Win Bonus tiers and withholding tax breakdown (`PayoutCalculator`), `ODDS_CHANGED` price checks, atomic bet placement (`placeBet`), booking code restore/save (`loadBookingCode`, `createBookingCode`), and native Android share sheet.
- **Aviator**: Dark flight stage Canvas with animated trajectory and plane asset, two independent stake panels sharing a single active-round lock, 400ms live status polling, unfinished round recovery from Room SQLite, and labeled `DEMO` robot activity.
- **Casino, Virtuals & Promotions**: Casino grid with bundled artwork and Aviator hero feature, Virtuals status screen, active bonus wagering progress bars, bonus claiming (`claimBonus`, `releaseBonus`), and promo code redemption (`KARIBU`, `WIN100`).
- **Account, Auth & Wallet**: Local phone + 4-digit PIN authentication (salted SHA-256) with TZ network auto-detection (`Vodacom`, `Yas`, `Airtel`, `Halotel`), local wallet credit & withdrawal requests with daily limit enforcement, filterable CSV-exportable transaction statement, My Bets / Ticket Details, KYC Photo Picker persistence, Help Center, and SW/EN & Dark/Light theme persistence.

## Tech Stack
- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 + Material Icons Extended
- **Navigation**: Navigation Compose
- **Local Persistence**: Jetpack Room (SQLite via KSP) + Jetpack DataStore Preferences
- **Media**: Coil (`coil-compose`) + bundled resources + custom `Outfit` typography
- **Build**: Gradle Kotlin DSL (`.gradle.kts`), AGP `9.1.1`

## Build
```bash
./gradlew assembleDebug
```
