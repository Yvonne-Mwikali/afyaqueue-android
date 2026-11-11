# AfyaQueue (Native Android)

Kotlin + Jetpack Compose rebuild of **AfyaQueue**, a healthcare appointment and live-queue application. It connects to the **same Firebase project, Firestore schema, and security rules** as the React Native reference implementation (`~/projects/afyaqueue`, which owns `firestore.rules` and `firestore.indexes.json`).

- **Application ID / Package:** `com.afyaqueue.app`
- **SDK Targets:** `minSdk = 26` (Android 8.0) · `targetSdk = 36` · `compileSdk = 36`
- **Tech Stack:** Kotlin 2.2 · Jetpack Compose (BOM 2025.07) · Material 3 · Navigation Compose · ViewModel + StateFlow · Coroutines · Firebase Auth + Cloud Firestore (BOM 34) · DataStore Preferences · AGP 8.11.1 · Gradle 8.14.3 · JDK 17

---

## Table of Contents

1. [System Requirements (Linux)](#1-system-requirements-linux)
2. [Software Requirements & Linux Installation](#2-software-requirements--linux-installation)
3. [Clone the Repository](#3-clone-the-repository)
4. [Required Uncommitted Files (`local.properties` & `google-services.json`)](#4-required-uncommitted-files-localproperties--google-servicesjson)
5. [Building, Running & Testing the App](#5-building-running--testing-the-app)
6. [ADB (Android Debug Bridge) Command Reference](#6-adb-android-debug-bridge-command-reference)
7. [Architecture & Codebase Overview](#7-architecture--codebase-overview)
8. [Contributing Workflow & Troubleshooting](#8-contributing-workflow--troubleshooting)

---

## 1. System Requirements (Linux)

To build and run AfyaQueue comfortably on a Linux machine:

| Requirement | Minimum | Recommended |
| :--- | :--- | :--- |
| **OS** | 64-bit Linux distribution (Ubuntu 20.04+, Debian 11+, Fedora 38+, Arch) | Ubuntu 22.04 / 24.04 LTS or Fedora 40+ |
| **RAM** | 8 GB (Gradle heap is capped at 2 GB in `gradle.properties`) | 16 GB+ (especially when running an Android Emulator alongside Android Studio) |
| **Disk Space** | 10 GB free (SDK + Gradle caches + build outputs) | 25 GB+ SSD (for multiple Android Emulator system images) |
| **CPU / Virtualization** | x86_64 CPU | Hardware virtualization (`VT-x` / `AMD-V`) enabled in BIOS with KVM (`/dev/kvm`) for emulator acceleration |

---

## 2. Software Requirements & Linux Installation

### 2.1. Git & Base Packages

```bash
# Ubuntu / Debian
sudo apt update && sudo apt install -y git curl unzip lib32z1

# Fedora
sudo dnf install -y git curl unzip zlib.i686

# Arch Linux
sudo pacman -S --needed git curl unzip
```

### 2.2. JDK 17 (Required)

This project compiles against **Java 17** (`JvmTarget.JVM_17`). Using an older JDK will fail the build, and newer unsupported JDKs may cause Gradle compatibility issues.

```bash
# Ubuntu / Debian
sudo apt install -y openjdk-17-jdk

# Fedora
sudo dnf install -y java-17-openjdk-devel

# Arch Linux
sudo pacman -S --needed jdk17-openjdk
```

Verify your active Java version:

```bash
java -version
javac -version
# Both should report version 17.x.x
```

If you have multiple JDKs installed, select JDK 17 or export `JAVA_HOME` in your `~/.bashrc` or `~/.zshrc`:

```bash
# Ubuntu / Debian interactive selector:
sudo update-alternatives --config java

# Or set JAVA_HOME explicitly in ~/.bashrc or ~/.zshrc:
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
```

*(Note: If you install Android Studio, you can also use its bundled JetBrains Runtime JBR 17+ located at `<android-studio-dir>/jbr`.)*

### 2.3. Android Studio & Android SDK

1. **Install Android Studio** (Ladybug / Meerkat or newer recommended to support AGP `8.11.1` and `compileSdk 36`):
   - Download from [developer.android.com/studio](https://developer.android.com/studio), extract to `/opt/android-studio` (or `~/android-studio`), and run `bin/studio.sh`, **or** install via Snap / Flatpak / JetBrains Toolbox:
     ```bash
     # Ubuntu Snap option:
     sudo snap install android-studio --classic
     ```
2. **Install Required SDK Components:**
   Open Android Studio → **More Actions** → **SDK Manager** (`Settings` → `Languages & Frameworks` → `Android SDK`):
   - **SDK Platforms tab:** Check **Android API 36** (`compileSdk = 36`, `targetSdk = 36`).
   - **SDK Tools tab:** Ensure the following are checked and installed:
     - **Android SDK Build-Tools** (36.0.0 or latest)
     - **Android SDK Command-line Tools (latest)**
     - **Android SDK Platform-Tools** (provides `adb` and `fastboot`)
     - **Android Emulator**
3. **Configure Environment Variables (`~/.bashrc` or `~/.zshrc`):**
   By default on Linux, the Android SDK is installed at `$HOME/Android/Sdk`. Add these lines to your shell profile:

   ```bash
   export ANDROID_HOME="$HOME/Android/Sdk"
   export ANDROID_SDK_ROOT="$ANDROID_HOME"
   export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
   ```

   Reload your shell config:
   ```bash
   source ~/.bashrc   # or: source ~/.zshrc
   ```

### 2.4. Linux KVM Setup (For Android Emulator)

To run the Android Emulator smoothly on Linux, ensure hardware virtualization (KVM) is accessible to your user:

```bash
# Ubuntu / Debian
sudo apt install -y qemu-kvm
sudo usermod -aG kvm "$USER"

# Verify /dev/kvm access (log out and back in after usermod if needed)
ls -l /dev/kvm
```

### 2.5. Linux USB Debugging (`udev` Rules for Physical Devices)

If you test on a physical Android phone over USB on Linux, add `udev` rules so `adb` can talk to the device without root permissions:

```bash
# Ubuntu / Debian
sudo apt install -y android-sdk-platform-tools-common
sudo usermod -aG plugdev "$USER"
sudo udevadm control --reload-rules && sudo udevadm trigger
```

---

## 3. Clone the Repository

```bash
git clone <repository-url> afyaqueue-android
cd afyaqueue-android
```

---

## 4. Required Uncommitted Files (`local.properties` & `google-services.json`)

For security and machine-portability reasons, local environment paths and Firebase credentials are **git-ignored** (see `.gitignore`). **You must create these files locally before building or running the app.**

### Summary of Uncommitted Files

| File Path (relative to repo root) | Status | Purpose |
| :--- | :--- | :--- |
| `local.properties` | **Required for CLI builds** | Tells Gradle where your Linux Android SDK is located (`sdk.dir`), and optionally supplies fallback Firebase client config keys. |
| `app/google-services.json` | **Required (Preferred)** | Official Firebase Android configuration file for package `com.afyaqueue.app` in project `afyaqueue-6c149`. |

> **Security Warning:** **Never** commit `local.properties`, `app/google-services.json`, or any Firebase Admin SDK key (`*service-account*.json`, `*-firebase-adminsdk-*.json`) to Git. Admin keys never belong in the mobile client; security is enforced by Firestore Security Rules.

---

### 4.1. Creating `local.properties` (Project Root)

Create a file at the root of the repository named `local.properties` (`/path/to/afyaqueue-android/local.properties`).

*(If you open the project in Android Studio first, Android Studio will automatically generate `local.properties` with `sdk.dir` set.)*

```properties
# Path to your Android SDK on Linux (replace <your-linux-username>)
sdk.dir=/home/<your-linux-username>/Android/Sdk
```

Quick one-liner to create `local.properties` on Linux:

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
```

---

### 4.2. Configuring Firebase (`app/google-services.json` vs `local.properties`)

The app connects to the existing Firebase project **`afyaqueue-6c149`**. The build script (`app/build.gradle.kts`) and runtime initializer (`FirebaseSetup.kt`) support **two ways** to configure Firebase. Pick **Option A (recommended)** or **Option B**:

#### Option A: `app/google-services.json` (Recommended)

When `app/google-services.json` exists, `app/build.gradle.kts` automatically applies the `com.google.gms.google-services` plugin and sets `BuildConfig.HAS_GOOGLE_SERVICES = true`.

1. Open the [Firebase Console](https://console.firebase.google.com/) and select project **`afyaqueue-6c149`** (or request the file from a project maintainer).
2. Go to **Project settings** (gear icon) → **General** → **Your apps**.
3. Select the Android app for **`com.afyaqueue.app`** (or click **Add app → Android** and register `com.afyaqueue.app`).
   *(Note: Adding your debug SHA-1 fingerprint is only needed if Google Sign-In is enabled; Email/Password Auth and Firestore work without it.)*
4. Download **`google-services.json`** and place it inside the `app/` module directory:

   ```text
   afyaqueue-android/
   ├── app/
   │   ├── google-services.json   <-- Place the file here!
   │   ├── build.gradle.kts
   │   └── src/
   ├── local.properties           <-- Placed in the root directory!
   ├── build.gradle.kts
   └── settings.gradle.kts
   ```

#### Option B: Fallback Properties in `local.properties` (Without `google-services.json`)

If you do not have `app/google-services.json` yet, you can still run the app locally by adding the project's public client keys to your root `local.properties` file. These match the `EXPO_PUBLIC_FIREBASE_*` keys used in the React Native repository:

```properties
sdk.dir=/home/<your-linux-username>/Android/Sdk

# Fallback Firebase client config (used when app/google-services.json is absent)
afyaqueue.firebase.apiKey=AIzaSy...
afyaqueue.firebase.appId=1:...:android:...
afyaqueue.firebase.projectId=afyaqueue-6c149
afyaqueue.firebase.storageBucket=afyaqueue-6c149.firebasestorage.app
afyaqueue.firebase.messagingSenderId=...
```

> **Note:** If neither `app/google-services.json` nor `afyaqueue.firebase.apiKey` / `afyaqueue.firebase.projectId` in `local.properties` is provided, the app will compile, but `FirebaseSetup.init()` will return `false` and the UI will show a Firebase configuration required screen at startup.

---

## 5. Building, Running & Testing the App

### Option 1: Using Android Studio

1. Launch Android Studio and select **Open** → choose the `afyaqueue-android` folder.
2. Wait for **Gradle Sync** to finish (it will download Gradle `8.14.3` and all dependencies automatically).
3. Ensure `app/google-services.json` (or `local.properties` Firebase keys) is in place.
4. Select a running **Android Emulator** (API 26+) or a connected **physical Android device** in the top device dropdown.
5. Click the green **Run (`▶`)** button (or press `Shift + F10`).

### Option 2: Using the Linux Terminal (Gradle Wrapper)

Always use the repository's `./gradlew` wrapper rather than a system-installed `gradle` binary.

```bash
# Make gradlew executable (if not already)
chmod +x ./gradlew

# 1. Build the debug APK
./gradlew assembleDebug
# Output APK: app/build/outputs/apk/debug/app-debug.apk

# 2. Build and install the debug APK directly onto a connected device/emulator
./gradlew installDebug

# 3. Run all unit tests (51 domain rule & use-case tests)
./gradlew testDebugUnitTest

# 4. Run Android Lint checks
./gradlew lintDebug

# 5. Clean build directory
./gradlew clean
```

*(Note: `gradle.properties` is pre-configured with `-Xmx2g -XX:MaxMetaspaceSize=768m`, `org.gradle.daemon=false`, and `kotlin.compiler.execution.strategy=in-process` so builds succeed reliably even on Linux laptops with limited free RAM.)*

---

## 6. ADB (Android Debug Bridge) Command Reference

Below are the essential `adb` commands for installing, launching, debugging, and inspecting AfyaQueue from your Linux terminal.

### 6.1. Device Connection & Verification

```bash
# List connected devices and emulators
adb devices -l

# Restart the ADB server if a device shows as "no permissions" or "offline"
adb kill-server && adb start-server
```

### 6.2. Wireless Debugging (Android 11+)

If you prefer not to keep a USB cable plugged in:

```bash
# 1. On your phone: Developer options → Wireless debugging → Pair device with pairing code
adb pair <PHONE_IP>:<PAIRING_PORT>

# 2. Connect to the IP & port shown on the main "Wireless debugging" screen
adb connect <PHONE_IP>:<CONNECTION_PORT>
```

### 6.3. Installing, Launching & Stopping AfyaQueue

```bash
# Install (or reinstall, keeping app data) the built debug APK
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Launch AfyaQueue's MainActivity from the terminal
adb shell am start -n com.afyaqueue.app/.MainActivity

# Force-stop the app
adb shell am force-stop com.afyaqueue.app

# Clear all local app data & DataStore preferences (resets session to fresh install state)
adb shell pm clear com.afyaqueue.app

# Uninstall the app completely
adb uninstall com.afyaqueue.app
```

### 6.4. Target Device Selection (When Multiple Devices/Emulators Are Connected)

If both an emulator and a physical phone are connected, pass `-s <serial>` (from `adb devices`):

```bash
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n com.afyaqueue.app/.MainActivity
```

### 6.5. Viewing Logs (`logcat`)

```bash
# Stream logs ONLY for the running AfyaQueue process
adb logcat --pid=$(adb shell pidof -s com.afyaqueue.app)

# Filter for crashes and AndroidRuntime errors across the device
adb logcat AndroidRuntime:E *:S

# Filter for Firebase / Firestore logs
adb logcat -s Firestore FirebaseAuth

# Clear existing logcat buffer before reproducing a bug
adb logcat -c
```

### 6.6. Permissions & Notification Testing via ADB

AfyaQueue uses `POST_NOTIFICATIONS` for queue alerts and appointment reminders:

```bash
# Grant notification permission via CLI (Android 13+ / API 33+)
adb shell pm grant com.afyaqueue.app android.permission.POST_NOTIFICATIONS

# Revoke notification permission to test the ungranted state
adb shell pm revoke com.afyaqueue.app android.permission.POST_NOTIFICATIONS

# Inspect scheduled AlarmManager reminders for AfyaQueue
adb shell dumpsys alarm | grep -A 10 com.afyaqueue.app
```

### 6.7. Starting an Emulator from the Terminal (Without Opening Android Studio)

```bash
# List available Android Virtual Devices (AVDs)
emulator -list-avds

# Launch an AVD in the background
emulator -avd <avd_name> &
```

---

## 7. Architecture & Codebase Overview

```text
com.afyaqueue.app
  AfyaQueueApp, AppContainer      Composition root (manual DI)
  MainActivity                    Splash + theme + AfyaRoot
  data/
    firebase/                     Firestore/Auth implementations, parsers, Flow adapters
    repository/                   Interfaces the UI depends on (no Firebase types)
    prefs/                        DataStore: last workspace, patient hospital, theme
  domain/
    model/                        Hospital, Membership, Service, Doctor, Appointment, QueueEntry…
    usecase/                      Pure rules: booking/reschedule checks, slot locks,
                                  availability, queue transitions & order, workspace routing
  session/AppSession              Who is signed in + which workspace (Patient / Staff / Doctor / Admin),
                                  recent hospitals, hospital self-registration
  notifications/                  Inbox + unread badge, queue alerts, 24 h / 1 h reminders (AlarmManager,
                                  re-armed after reboot), notification channels
  navigation/                     AfyaRoot (one area at a time), area NavHosts, bottom bar
  ui/
    theme/                        AfyaQueue colors (light/dark), Nunito Sans, shapes, spacing
    components/                   AfyaScreen, PrimaryButton, cards, pills, form fields, states
    auth/ root/ patient/ staff/ doctor/ admin/ shared/ (notification center, register hospital)
```

- **Pattern:** `Compose screen → ViewModel (StateFlow) → repository interface → Firebase implementation`.
- **Domain layer:** Business rules live in `domain/usecase` as pure Kotlin with unit tests in `app/src/test`.
- **Firestore write shapes:** Every write mirrors the React Native reference app's write shapes because `firestore.rules` validates them:
  - Booking batch (appointment + patient lock + doctor 15-minute block locks + notification)
  - Reschedule transaction (same appointment, locks moved, audit event, notification)
  - Cancellation (locks released)
  - Check-in transaction (queue counter + entry)
  - Staff/doctor queue transitions (entry + audit event + patient notification)

### What's in the App

- **Patient:** Home (next appointment, live queue, services, today's visit + directions), hospital switching with Recent, Services → doctor (or Any Available Doctor) → time → booking, My Appointments (all hospitals, hospital filter, Upcoming / Active / History), detail, reschedule (same appointment), cancel, same-day check-in, Live Queue (current hospital only, "also queued at…" switch), Contact (live hospital details, dialer, email, maps), notification center, Profile (edit name/phone, reminder and queue-alert toggles, appearance, workspace, register a hospital).
- **Staff / Admin:** Overview, Patients (today's roster + visit detail), Queue (Call Next, Call, Call Again, Hold, Resume, Start, Undo Start ≤ 2 min, Complete, No Show), Services (+ detail), Settings, **Call patient** (`ACTION_DIAL` + `callLogs`; never changes the queue).
- **Doctor:** Today, My Queue (own patients only), Schedule with time off (patients told when affected), Profile.
- **Hospital Admin:** Setup checklist + Open to patients, Team (invites, roles, (de)activate), Doctors (add without login, services, weekly hours, time off, invite / link / unlink login), Services, Hospital details, Audit (Today / 7 days, filters, phone calls, reschedules).
- **Notifications:** Firestore inbox (Today / Earlier, unread badge, mark read / all read, tap-through), queue alerts while the app runs, local reminders 24 h and 1 h before booked appointments (replaced on reschedule, removed on cancel / sign-out). Remote push (app closed) needs FCM + server code and is not included.

### Firestore Rules & Indexes

Rules and indexes are owned and deployed from the React Native repository (`~/projects/afyaqueue`). The Android app uses the same queries and requires no additional indexes. To redeploy rules from the React Native repo if needed:

```bash
cd ~/projects/afyaqueue && npx firebase-tools deploy --only firestore:rules --project afyaqueue-6c149
```

---

## 8. Contributing Workflow & Troubleshooting

### Before Opening a Pull Request

1. Ensure unit tests pass:
   ```bash
   ./gradlew testDebugUnitTest
   ```
2. Ensure the debug APK compiles cleanly and passes Lint:
   ```bash
   ./gradlew assembleDebug lintDebug
   ```
3. Verify `git status` does not include any sensitive or local files (`local.properties`, `app/google-services.json`).

### Common Troubleshooting on Linux

- **`SDK location not found. Define a valid SDK location with an ANDROID_HOME environment variable or by setting the sdk.dir path in your project's local properties file`**
  Create `local.properties` in the project root with `sdk.dir=/home/<your-username>/Android/Sdk`.
- **`Unsupported class file major version` or `JvmTarget` mismatch during Gradle build**
  Your terminal is using a different Java version (e.g., JDK 11 or JDK 21/24). Run `java -version` and point `JAVA_HOME` to **JDK 17**.
- **`adb devices` shows `no permissions (user in plugdev group; are your udev rules wrong?)`**
  Install `android-sdk-platform-tools-common`, ensure your user is in the `plugdev` group (`sudo usermod -aG plugdev $USER`), unplug and reconnect the USB cable, and accept the RSA debugging prompt on the phone screen.
- **App launches to a "Firebase Not Configured" screen**
  Ensure `app/google-services.json` is placed inside `app/` (not the root folder), or that all `afyaqueue.firebase.*` keys are present in `local.properties`, then rebuild (`./gradlew assembleDebug`).
