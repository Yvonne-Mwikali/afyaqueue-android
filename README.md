# AfyaQueue (native Android)

Kotlin + Jetpack Compose rebuild of AfyaQueue, a healthcare appointment and live-queue app. It uses the **same Firebase project, Firestore schema and security rules** as the React Native app (`~/projects/afyaqueue`, which is the reference implementation and the owner of `firestore.rules` / `firestore.indexes.json`).

Package: `com.afyaqueue.app` · minSdk 26 · target/compile 36.

## Stack

Kotlin 2.2 · Jetpack Compose (BOM 2025.07) · Material 3 · Navigation Compose · ViewModel + StateFlow · Coroutines · Firebase Auth + Cloud Firestore (Firebase BOM 34) · DataStore (device preferences) · AGP 8.11 · Gradle 8.14 · JDK 17.

## Architecture

```
com.afyaqueue.app
  AfyaQueueApp, AppContainer      composition root (manual DI)
  MainActivity                    splash + theme + AfyaRoot
  data/
    firebase/                     Firestore/Auth implementations, parsers, Flow adapters
    repository/                   interfaces the UI depends on (no Firebase types)
    prefs/                        DataStore: last workspace, patient hospital, theme
  domain/
    model/                        Hospital, Membership, Service, Doctor, Appointment, QueueEntry…
    usecase/                      pure rules: booking/reschedule checks, slot locks,
                                  availability, queue transitions & order, workspace routing
  session/AppSession              who is signed in + which workspace (Patient / Staff / Doctor / Admin),
                                  recent hospitals, hospital self-registration
  notifications/                  inbox + unread badge, queue alerts, 24 h / 1 h reminders (AlarmManager,
                                  re-armed after reboot), notification channels
  navigation/                     AfyaRoot (one area at a time), area NavHosts, bottom bar
  ui/
    theme/                        AfyaQueue colors (light/dark), Nunito Sans, shapes, spacing
    components/                   AfyaScreen, PrimaryButton, cards, pills, form fields, states
    auth/ root/ patient/ staff/ doctor/ admin/ shared/ (notification center, register hospital)
```

One pattern throughout: **Compose screen → ViewModel (StateFlow) → repository interface → Firebase implementation**. Business rules live in `domain/usecase` as plain Kotlin with unit tests (`app/src/test`).

Every write mirrors the reference app's write shapes exactly, because `firestore.rules` validates them:
booking batch (appointment + patient lock + doctor 15-minute block locks + notification), reschedule transaction (same appointment, locks moved, audit event, notification), cancellation (locks released), check-in transaction (queue counter + entry), and staff/doctor queue transitions (entry + audit event + patient notification).

## Firebase setup (required to run)

The app connects to the existing project `afyaqueue-6c149`. Pick **one**:

### A. google-services.json (recommended)

1. Firebase Console → project **afyaqueue-6c149** → Project settings → *Your apps* → **Add app → Android**.
2. Package name: `com.afyaqueue.app`. (Add your debug SHA-1 later only if you enable Google sign-in; email/password doesn't need it.)
3. Download **google-services.json** and place it at:

   ```
   app/google-services.json
   ```

   It is git-ignored. The Gradle build applies the Google Services plugin automatically when this file exists.

### B. Without registering an Android app (quick local runs)

Add the project's **public** client values to `local.properties` (git-ignored):

```
afyaqueue.firebase.apiKey=...
afyaqueue.firebase.appId=...
afyaqueue.firebase.projectId=afyaqueue-6c149
afyaqueue.firebase.storageBucket=...
afyaqueue.firebase.messagingSenderId=...
```

These are the same `EXPO_PUBLIC_FIREBASE_*` values the React Native app uses. Prefer option A for anything you distribute.

**Never** put `firebase/service-account.json` or any Admin SDK key in this project. Security comes from Firestore rules, which this app does not change.

Rules and indexes are deployed from the React Native repo. The Android app uses the same queries, so no new indexes are needed.
The rules must include rescheduling, hospital registration and "Open to patients" (RN working tree, deployed 2026-11-10). To redeploy from the RN repo:

```bash
cd ~/projects/afyaqueue && npx firebase-tools deploy --only firestore:rules --project afyaqueue-6c149
```

## What's in the app

- **Patient:** Home (next appointment, live queue, services, today's visit + directions), hospital switching with Recent, Services → doctor (or Any Available Doctor) → time → booking, My Appointments (all hospitals, hospital filter, Upcoming / Active / History), detail, reschedule (same appointment), cancel, same-day check-in, Live Queue (current hospital only, "also queued at…" switch), Contact (live hospital details, dialer, email, maps), notification center, Profile (edit name/phone, reminder and queue-alert toggles, appearance, workspace, register a hospital).
- **Staff / admin:** Overview, Patients (today's roster + visit detail), Queue (Call Next, Call, Call Again, Hold, Resume, Start, Undo Start ≤ 2 min, Complete, No Show), Services (+ detail), Settings, **Call patient** (ACTION_DIAL + callLogs; never changes the queue).
- **Doctor:** Today, My Queue (own patients only), Schedule with time off (patients told when affected), Profile.
- **Hospital Admin:** setup checklist + Open to patients, Team (invites, roles, (de)activate), Doctors (add without login, services, weekly hours, time off, invite / link / unlink login), Services, Hospital details, Audit (Today / 7 days, filters, phone calls, reschedules).
- **Notifications:** Firestore inbox (Today / Earlier, unread badge, mark read / all read, tap-through), queue alerts while the app runs, local reminders 24 h and 1 h before booked appointments (replaced on reschedule, removed on cancel / sign-out). Remote push (app closed) needs FCM + server code and is not included.

## Build

```bash
# Android SDK: local.properties → sdk.dir=/home/<you>/Android/Sdk
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # domain rule tests (51)
./gradlew lintDebug
```

On machines with little free memory, `gradle.properties` already caps the heap and runs Kotlin in-process.

## What's implemented

See the final report in the PR/commit description; in short: auth (sign in, register, forgot password, session restore), workspace/hospital/invite gates, patient, staff, doctor and admin MVP flows.

## Not yet migrated

Push notifications (the in-app inbox works), local appointment reminders, hospital self-registration/onboarding, admin audit history, doctor time-off editing, call-patient logging, Contact tab.
