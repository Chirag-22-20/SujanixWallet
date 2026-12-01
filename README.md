# Sujanix Agent — BBPS Bill Collection App

Android app for Sujanix field agents to collect electricity bills in cash and settle them on the
Bharat Bill Payment System (BBPS) through PaySprint. Built from the *BBPS Integration and Electricity
Bill Collection Platform* proposal (v1.0) and the agent app screen designs.

**Stack:** Kotlin · Jetpack Compose (Material 3) · Navigation Compose (type-safe routes) ·
ViewModel + StateFlow · DataStore · kotlinx.serialization · BiometricPrompt · Google code scanner.
`minSdk 26`, `targetSdk 36`.

## Status

The UI and the full workflow are complete and run against an **in-app mock backend**
(`MockPaySprintBackend`). The PaySprint / BBPS API layer will be plugged in next; the UI only
depends on the repository interfaces, so no screen changes are needed.

## Flows

| Area | Screens |
|---|---|
| Onboarding | Welcome → Step 1 details → Step 2 KYC (Aadhaar, PAN, division, address, Aadhaar photo, selfie, consent) → Step 3 OTP → Wallet ready → Set MPIN |
| Auth | MPIN login (5 attempts then 60 s lock), fingerprint login, Forgot MPIN (OTP), "Not you?", sign in on a new phone (mobile + OTP), auto-lock after 3 min in background |
| Collection | Collect bill → board + Consumer ID / barcode scan → bill fetch → dual-wallet check → cash confirmation → MPIN → BBPS processing → receipt (share) |
| Wallet | Home wallet card, Add funds (master wallet / UPI), Wallet tab, Statement (ledger with filters + share) |
| History / Profile | Search + status filters, receipts, profile & KYC, change MPIN, fingerprint toggle, remove account |

Business rules from the proposal (§7) enforced in the flow: payment blocked unless both the agent
wallet and the Sujanix BBPS wallet have enough balance; receipt only after BBPS confirmation;
duplicate bill payments blocked; failed payments reversed to the wallet; every wallet movement has
a unique reference.

## Demo data (mock backend)

* The OTP is shown on screen in demo mode (tap to fill).
* Any 7–12 digit Consumer ID returns a bill. IDs ending `000` → no dues · ending `7` → pending at
  BBPS (resolve with *Check BBPS status*) · ending `13` → declined and auto-reversed · starting `9999`
  → biller outage.
* New agents start with ₹0.00; use **Add funds** before collecting.

## Plugging in the real API

1. Implement `AuthRepository`, `WalletRepository` and `BillRepository`
   (`data/repository/Repositories.kt`) against PaySprint / BBPS.
2. Swap the implementation in `di/AppContainer.kt` and set `demoMode = false`.

## Project layout

```
app/src/main/java/com/sujanix/wallet/
  data/model         domain models
  data/repository    repository contracts (API boundary)
  data/mock          mock PaySprint + BBPS backend (persisted)
  data/local         DataStore persistence
  di                 AppContainer, SessionManager
  ui/theme           colours, Inter typography, shapes
  ui/components      design-system components (buttons, fields, PIN, keypad, cards…)
  ui/navigation      routes, NavHost, ViewModel helpers
  ui/screens/…       onboarding, auth, home, wallet, history, profile, collect
```

## Build

```bash
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest     # unit tests
```
