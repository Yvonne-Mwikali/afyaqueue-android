# AfyaQueue: Project Handover Report (Native Android, Kotlin)

Audit date: 2026-12-20 · Active repo: `~/projects/afyaqueue-android` (branch `main`) · Reference spec: `~/projects/afyaqueue` (React Native, read-only)
This was an audit only. No files were modified, nothing was committed, pushed or deployed. The facts below come from the current working tree, including uncommitted changes.

---

## 1. Executive summary

AfyaQueue is a hospital **appointment booking and live-queue** Android app. It is written in Kotlin with Jetpack Compose and uses Firebase Authentication and Cloud Firestore. It has no server code: all integrity (slot conflicts, queue numbering, role permissions, notification authenticity) comes from **atomic Firestore batches and transactions** that are **validated by Firestore Security Rules**.

- One account can be a **Patient** at any open hospital. It can also be **Staff, Doctor or Admin** at hospitals where it holds an active membership. The user switches between these "workspaces".
- It is multi-hospital (multi-tenant). Every operational record carries `hospitalId`, and the rules isolate hospitals.
- It is a native port of an earlier React Native app, built to functional parity. It connects to the **same Firebase project, schema and security rules**, and those rules live in the RN repo.
- Size: 94 main Kotlin files (16,801 lines; about 11,900 non-blank, non-comment, non-import lines) and 12 test files (1,576 lines, **112 unit tests**).
- Status: tests pass (112/112), debug build succeeds, lint has 0 errors and 18 warnings. **Most recent work is uncommitted**: 61 modified files (+6,909/−2,327 lines) plus 19 untracked files or folders. The repo has only 2 commits.

---

## 2. Technology stack

| Item | Value |
|---|---|
| App name | AfyaQueue (`@string/app_name`) |
| Package / applicationId / namespace | `com.afyaqueue.app` |
| Platform | Android (phone), single Activity (`MainActivity`) |
| minSdk / targetSdk / compileSdk | 26 (Android 8.0) / 36 / 36 |
| versionCode / versionName | 1 / 0.1.0 |
| Language | Kotlin 2.2.0, JVM target 17 |
| Build | AGP 8.11.1, Gradle wrapper (8.14.3 per README), Kotlin DSL, version catalog `gradle/libs.versions.toml` |
| UI | Jetpack Compose (BOM 2025.07.00), Material 3, material-icons-extended, custom generated MDI icon set |
| Navigation | androidx.navigation-compose 2.9.3 |
| State | AndroidX ViewModel + Kotlin `StateFlow`/`Flow`, lifecycle-runtime-compose 2.9.2 |
| Async | kotlinx-coroutines 1.10.2 (+ play-services `await()`) |
| Local storage | DataStore Preferences 1.1.7 (last workspace, patient hospital, recent hospitals, theme, alert toggles, scheduled reminders) |
| Splash | androidx.core-splashscreen 1.0.1 |
| Logging | Timber 5.0.1; `AfyaLog` debug-only diagnostics; `CrashlyticsTree` for release |
| DI | Manual composition root (`AppContainer`), no Hilt/Koin |
| Tests | JUnit 4.13.2 (plain JVM unit tests; no instrumented/UI tests) |
| Fonts | Nunito Sans (regular/medium/semibold/bold), bundled in `res/font` |

**Firebase services used**

- **Firebase Authentication** (email/password, email verification, password reset)
- **Cloud Firestore** (all data, live listeners, batches, transactions, a collection-group query for audit)
- **Firebase Crashlytics** (SDK always on. The Gradle plugin and R8 mapping upload apply only when `app/google-services.json` is present.)
- **Not used:** Cloud Functions, FCM push, Storage, Analytics. There is no server-side code.

Firebase config comes from `app/google-services.json` (git-ignored) or, as a fallback, from public client values in `local.properties` (`afyaqueue.firebase.*` → `BuildConfig`). Both are git-ignored. Without them, the app shows a "Firebase isn't configured" gate.

Android permissions: `INTERNET`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`. The dialer uses `ACTION_DIAL`, which needs no CALL_PHONE permission. `allowBackup=false`.

---

## 3. Architecture

Layered (clean-architecture style): **Compose screen → ViewModel (StateFlow) → repository interface → Firebase implementation**, with pure-Kotlin domain rules that have no Android or Firebase types.

```
app/src/main/java/com/afyaqueue/app/
  AfyaQueueApp.kt, AppContainer.kt   Application + composition root (manual DI; the only place that knows Firebase impls)
  MainActivity.kt                    Splash, theme, AfyaRoot
  AfyaLog.kt                         Debug-only diagnostics (marked TEMPORARY)
  logging/CrashlyticsTree.kt         Release logging → Crashlytics
  data/
    repository/Repositories.kt       Interfaces: Auth, Profile, Hospital, Schedule, Catalog, Appointment,
                                     StaffQueue, Notification, Admin (+ input DTOs)
    firebase/                        Implementations: FirestoreAccountRepositories.kt (Auth, Profile, Hospital,
                                     Catalog, Notification), FirestoreAppointmentRepository.kt,
                                     FirestoreStaffQueueRepository.kt, FirestoreAdminRepository.kt,
                                     FirestoreScheduleRepository.kt, Firestore.kt (collection names, Flow adapters,
                                     error mapping), Parsers.kt (manual document → model), FirebaseSetup.kt, WriteDiag.kt
    prefs/DevicePreferences.kt       DataStore
  domain/
    model/                           Appointment, Catalog (Service, Doctor, ScheduleWindow, DoctorAbsence),
                                     Hospital (Hospital, Membership, Member, Invite, UserProfile), Notification, Queue
    usecase/                         Pure business rules: Booking, Availability, SlotLocks, QueueRules, Roster,
                                     TeamRules, AdminRules, Workspace, Notifications, Reminders, TimeOff, Weekdays,
                                     HospitalRegistration, AuthValidation, AppointmentGroups, CallPatient, Dates, Errors
  session/AppSession.kt              Who is signed in + which workspace; memberships, invites, hospital registration
  notifications/                     NotificationCenter (inbox, scoping, badge, queue alerts, reminders),
                                     PhoneAlerts (channels, AlarmManager), ReminderReceiver/BootReceiver
  navigation/                        AfyaRoot (one area at a time), AreaNavs (per-role NavHosts + tabs),
                                     BottomBar (custom "cradle" tab bar, toTab/finishFlow policy), CradleMetrics,
                                     Transitions (screen motion)
  ui/
    auth/        AuthScreens.kt, AuthViewModel.kt   Welcome, Sign in, Register, Forgot password
    root/        Gates.kt                           Account gate, invite gate, workspace picker, hospital picker
    patient/     PatientGraph, HomeAndServices, BookingScreens, AppointmentScreens, ContactScreen,
                 ProfileScreens, PatientParts, PatientViewModels
    staff/       StaffGraph, StaffScreens, QueueUi, QueueBoardViewModel, AccountSection
    doctor/      DoctorGraph, DoctorScreens, DoctorScheduleViewModel
    admin/       AdminGraph, AdminHomeScreen, TeamScreen, AdminDoctorsScreens, AdminServicesScreens,
                 HospitalSettingsScreen, AuditScreen, AdminViewModel
    shared/      NotificationsScreen, RegisterHospitalScreen
    common/      AreaViewModelScope (area-scoped ViewModels), Intents (dial/email/maps), AreaChrome
    components/  Buttons, Cards, Chrome (top bar, sheets, dialogs, bell), Inputs, Layout, States, Modifiers, Previews
    theme/       Color (light/dark), Type (AfyaType scale), Tokens (Spacing, Radius, Shapes, Sizes, Motion),
                 Mdi (icons generated from MaterialCommunityIcons font), Theme
app/src/test/java/com/afyaqueue/app/   domain/, data/firebase/, navigation/, session/
```

Key design points:

- **Repository boundary:** screens and ViewModels depend only on interfaces in `data/repository`. Firebase types do not leak into the UI or domain.
- **ViewModels:** `QueueBoardViewModel` (staff and doctor queue board, shared by an area's tabs), `PatientViewModel` (appointments, queue, catalogs), `BookingViewModel` (booking and reschedule), `DoctorScheduleViewModel`, `AdminViewModel` (one per hospital, shared by all admin screens), `AuthViewModel`. `AreaViewModelScope` keeps one set of live queries per area and clears them when the area is left.
- **Session:** `AppSession` exposes `SessionState` (user, profile, active memberships, workspace, patient hospital, invites). It computes a `Destination` (Loading, Gate, ChooseWorkspace, ChooseHospital, PatientArea, StaffArea, DoctorArea).
- **Navigation:** `AfyaRoot` shows exactly one surface at a time: Auth, Invites, Gate, Workspace picker, Hospital picker, Patient, Staff (also Admin) or Doctor. The areas cross-fade. Each area has its own `NavHost` with a floating custom bottom bar. Admin screens are pushed over the Staff area. `toTab()` returns to a tab's root or restores a saved tab stack, except stacks holding a transient flow route (book, reschedule, confirmed, check-in, register-hospital). Success screens leave through `finishFlow()`, so they are never restored.
- **Error model:** `AppException` subtypes (`AuthenticationException`, `PermissionException`, `NetworkException`, `BookingConflictException`) with feature-specific wording. A "slot taken" message is shown only after the app re-reads the slot locks and finds them held by another appointment.
- **Design system:** RN-matched tokens (`ui/theme/Tokens.kt`, `Type.kt`, `Color.kt`), light/dark/system theme, Nunito Sans, generated MDI icons, a custom cradle tab bar, accessibility semantics on key rows.

---

## 4. Functional modules

| Module | Main files | Purpose |
|---|---|---|
| Authentication | `ui/auth/*`, `FirebaseAuthRepository`, `AuthValidation` | Welcome, sign in, register (full name, phone, email, password ≥ 8), forgot password, email verification (needed to claim invites) |
| Session & workspaces | `session/AppSession.kt`, `domain/usecase/Workspace.kt`, `ui/root/Gates.kt` | Patient mode plus one workspace per active membership; saved choice restored; picker otherwise |
| Hospital selection / registration | `ProfileScreens.HospitalPickerScreen`, `RegisterHospitalScreen`, `HospitalRegistration.kt` | Patients pick or join an open hospital (with recents); anyone can register a new hospital and become its first admin |
| Catalog | `CatalogRepository`, `HomeAndServices.kt` | Active services, active doctors and their service links |
| Booking & availability | `BookingScreens.kt`, `BookingViewModel`, `Availability.kt`, `Booking.kt`, `SlotLocks.kt` | 14-day date strip, 30-min start grid, slot locks |
| Appointments | `AppointmentScreens.kt`, `AppointmentGroups.kt` | List (tabs), detail, reschedule, cancel, check-in |
| Live queue (patient) | `LiveQueueScreen`, `watchPatientQueue` | Queue number, now serving, people ahead, estimated wait, status message |
| Staff queue operations | `StaffScreens.kt`, `QueueUi.kt`, `QueueBoardViewModel`, `FirestoreStaffQueueRepository`, `QueueRules.kt`, `Roster.kt` | Overview, roster, per-service queue, all queue actions, phone call |
| Doctor workspace | `DoctorScreens.kt`, `DoctorScheduleViewModel` | Today, My Queue, Schedule and time off, Profile |
| Hospital admin | `ui/admin/*`, `FirestoreAdminRepository`, `TeamRules.kt`, `AdminRules.kt` | Setup checklist, Open to patients, team, doctors, services, schedules, absences, hospital details, audit |
| Notifications | `NotificationCenter`, `NotificationsScreen`, `PhoneAlerts`, `Reminders.kt`, `Notifications.kt` | Firestore inbox scoped per workspace, unread badge, mark read, tap-through, queue alerts, local reminders |
| Contact | `ContactScreen.kt`, `common/Intents.kt` | Call hospital / support / emergency, email, map directions |

---

## 5. Role capabilities

Roles: **Patient** is implicit (any signed-in account). **Staff, Doctor and Admin** come from `hospitalMembers/{hospitalId}_{uid}` with `active == true`. Admins use the Staff workspace and also get the "Hospital Admin" section. Doctors get their own workspace.

### PATIENT
- **Screens (bottom bar):** Home · Appointments · **Contact** (raised centre tab) · Queue · Profile. Also: Services list, Service detail (doctor choice), Book, Reschedule, Booking confirmed, Appointment detail, Check-in, Hospital picker, Register hospital, Notification center.
- **Actions:** choose or switch hospital (joins it), browse services, pick a specific doctor or Any Available Doctor, pick date and time, book, reschedule, cancel, check in (same day), watch the live queue, read notifications, edit name and phone, toggle appointment reminders and queue alerts, choose appearance (theme), switch workspace, register a hospital, call/email/get directions to the hospital, log out.
- **Business rules:** can book only at a hospital they have joined (`hospitalPatients` link) that is open (`active`); only active services; only an active doctor actively linked to the service; only times in the future and on the 15-min grid; no overlapping appointments of their own; can cancel or reschedule only while `booked`; check-in only on the appointment's day while `booked`.
- **Restrictions:** cannot change queue status, order or numbers; cannot read other patients' data; cannot read the doctor/staff side; cannot see inactive services or doctors.
- **Hospital scoping:** booking, services and the live queue follow the selected patient hospital. My Appointments and patient notifications span **all** the patient's hospitals.

### STAFF
- **Screens (bottom bar):** Overview · Patients · **Queue** (centre) · Services · Settings. Also: Visit detail, Service detail, Notification center.
- **Actions:** see today's counts per service; today's roster (filters All / Waiting / Called / Held / In Service / Completed, plus name search); visit detail; per-service queue with **Call Next** and row actions (Call, Call Again, Put on Hold with reason, Resume, Start Service, Undo Start ≤ 2 min, Complete, No Show); **Call patient** (opens the dialer, logs `callLogs`); switch workspace; sign out.
- **Business rules:** only the transitions in `QueueRules` (§9). Call Next takes waiting patients in operational order. Each action writes an audit event and, where applicable, a patient notification.
- **Restrictions:** no admin configuration; cannot read patient profiles (`users/*`). The patient name and phone are copied onto appointments and queue entries.
- **Hospital scoping:** everything is limited to the membership's hospital, in queries (`hospitalId ==`) and in the rules (`isStaffAt`).

### DOCTOR
- **Screens (bottom bar):** Today · Schedule · **My Queue** (centre) · Profile. Also: Notification center.
- **Actions:** see today's appointments assigned to their doctor record; My Queue with **Call Next (mine)** across services and the same row actions as staff; Call patient; view weekly hours (read-only, set by the hospital); add whole-day time off (Leave / Unavailable / Temporary absence) from tomorrow up to 21 days ahead; remove time off that has not started; see the profile (doctor record); switch workspace; sign out.
- **Business rules:** sees and operates only entries and appointments whose `doctorId` equals the membership's `doctorId`. Adding time off notifies affected booked patients.
- **Restrictions:** cannot see **Any Available Doctor** entries (`doctorId == null`); these are staff-only. Cannot edit weekly hours. Without a linked doctor record, the workspace shows "This account isn't linked to a doctor record yet."
- **Hospital scoping:** one doctor record per hospital membership (`isDoctorFor(hospitalId, doctorId)`).

### ADMIN
- **Everything Staff has**, plus **Hospital Admin** (from Overview or Settings): setup checklist and **Open to patients**; today at a glance (appointments / waiting / in service); Team; Doctors; Services; Schedules (through each doctor's page); Hospital details; Audit.
- **Actions:** invite members by email (Staff / Doctor / Admin; Doctor requires a doctor record); re-issue or cancel pending invitations; edit a member's role and status in place; activate or deactivate; create doctors (services, weekly hours, optional login invite); edit doctor name, specialty, facility and active flag; link a staff login to a doctor record, or unlink a login; toggle doctor↔service links; edit the weekly schedule (templates: Mon–Fri 08–12 + 13–16, Mon–Fri 08–12, or later); add or remove any doctor's time off (up to 30 days ahead); create and edit services (name, description, category, icon, provider title, duration 5–45 min, visit modes, active, sort order); edit hospital name, short name, location, time zone, phone, support phone, emergency phone and email; view the audit log (Today / last 7 days; filter by action, actor, service).
- **Restrictions:** cannot change their own membership (so a hospital always keeps an admin); cannot invite someone who is already a member (use Edit); can only open a hospital (false → true). Closing is "done by support". Cannot delete services, doctors or members (deactivate instead).
- **Hospital scoping:** every admin write is checked with `isAdminWrite()`: the same hospital, and `hospitalId` cannot move.

---

## 6. Main workflows (from code)

### Patient
- **Sign up:** full name (≥ 2 words), phone (9–15 digits), email, password (≥ 8) + confirm → Firebase Auth user + `displayName` → `users/{uid}` with `role: "patient"`. On sign-in, a missing profile is repaired (best effort).
- **Sign in:** email/password. Errors are mapped to auth wording (wrong credentials, disabled account, too many attempts, no connection). Password reset never reveals whether an account exists.
- **After sign-in:** the session loads open hospitals plus active memberships (live). It restores the saved workspace, or picks Patient when there are no memberships, or shows the picker. Pending invites for the user's email are shown first (InviteGate).
- **Browse services:** Home → Services (active services of the selected hospital, by `sortOrder`) → Service detail shows **Any available doctor** (first-class option, "Shortest wait time") and each active doctor linked to that service.
- **Any Available Doctor:** route `p/book/{serviceId}/any`; `doctorId = null`. Availability is the union of every linked doctor's windows, minus each doctor's absences. **No doctor slot locks** are checked or written.
- **Specific doctor:** availability is that doctor's weekly windows minus absences minus taken 15-min doctor blocks (`doctorSlots`) over the 14-day range.
- **Date/time:** 14 days starting today (in device time zone). Starts every 30 min inside a window, and the whole visit must fit in the window. Nothing within the next 60 min. Times overlapping the patient's own open appointments are disabled. When rescheduling, the current time is disabled.
- **Booking (one batch):** `appointments/{auto}` (status `booked`; `patientName`/`patientPhone` copied from the profile; `visitId = {uid}_{date}`; `date`; `durationMinutes` = the service's; `visitType` = `in-clinic`) + `patientSlots/{uid}_{startMs}` + (specific doctor only) `doctorSlots/{doctorId}_{blockMs}` per started 15-min block + notification `{apptId}_booked`. 15-s timeout. If refused, the app re-reads the locks from the server and reports "That time was just booked" or "You already have an appointment at this time" only if a lock really is held. Success goes to the Confirmed screen, and Done → `finishFlow`.
- **Rescheduling (one transaction):** the same document. Allowed only while `booked`, and the stored time must still equal the time the screen loaded. Updates `scheduledAt/date/visitId`, `rescheduleCount+1`, `rescheduledAt`. Moves the patient lock; releases or acquires only the changed doctor blocks; writes the audit event `appointments/{id}/events/{n}` (byRole `patient`) and notification `{id}_rescheduled_{n}`. Hospital, service, doctor and duration never change. If the doctor is no longer bookable, the patient is told to cancel and rebook.
- **Cancellation (batch):** `status: cancelled`, `cancelledAt`, plus deletion of the patient lock and all doctor locks (rules require the release in the same write). Confirmation dialog first.
- **Check-in (transaction):** only own, `booked`, on the same local day. Reads or creates `queues/{serviceId}_{date}` and takes `lastNumber + 1` as the queue number. Creates `queueEntries/{appointmentId}` (`waiting`, `scheduledPriority = now ≤ scheduledAt`). The appointment becomes `checked-in`. If the doctor record is readable and linked, it notifies the assigned doctor (`{apptId}_checkin`).
- **Live queue:** the patient's entries, joined live with their queue documents. Shows the most relevant entry (Called > Next > In service > Held > Waiting …), queue number, now serving, people ahead (`queueNumber − nowServing − 1`), estimated wait (people ahead × service minutes) and a status message (for example "Called 2 times").
- **Notifications:** Firestore inbox (latest 50) grouped Today / Earlier, unread badge (9+), mark one or all read, tap-through (queue alert → Queue tab; appointment notice → appointment detail). Queue alerts appear as phone notifications only for items that arrive while the app runs. Local reminders fire 24 h and 1 h before each `booked` appointment (AlarmManager, re-armed after reboot, replaced on reschedule, removed on cancel or sign-out or when turned off).
- **Profile:** name, phone and email (email read-only); edit details; reminder and queue-alert toggles; appearance; hospital; workspace switch; register a hospital; log out.
- **Contact:** live hospital details. Call hospital (dialer), support and emergency numbers if set, email (mailto), location (maps). Empty fields are hidden. Shows a generic emergency note.

### Staff
- **Patients:** today's appointments (cancelled excluded), each joined to its queue entry (entry id = appointment id). "Not checked in yet" rows have no queue status. Filters and search are available. Visit detail offers "Open Queue" and "Call patient".
- **Services:** per-service counts for today (waiting / called / in service / completed / now serving) and linked doctors. Detail shows "Currently serving", "Up next" and "Open Queue".
- **Queue:** per-service filter and **Call Next** (first `waiting` entry in operational order: on-time patients by scheduled time, late arrivals by check-in time, ties by number). The transaction re-checks that the entry is still `waiting` and tries the next candidate if not.
- **Call:** `waiting → called`; `callCount+1`, `lastCalledAt/By`; queue `nowServing` = number, `currentEntryId`, `callVersion+1`; patient notified "It's your turn".
- **Call again:** `called → called`; `callCount+1`; patient notified "You're being called again".
- **Hold:** `called → held` with an optional reason (Not present / Stepped out / Other), after a confirmation; patient notified "Your place is being held".
- **Resume:** `held → waiting`; patient notified "You're back in the queue".
- **Start:** `called → in-service`; `serviceStartedAt/By`.
- **Undo start:** `in-service → called`, offered and accepted only within 2 minutes of start (checked in the transaction).
- **Complete:** `in-service → completed`; the appointment becomes `completed` in the same transaction.
- **No show:** `called → no-show`; the appointment becomes `no-show` in the same transaction.
- Every action: one transaction updates the entry (`status`, `eventCount+1`, `updatedAt/By`, stamps), writes `queueEntries/{id}/events/{n}` (action, from, to, at, by, byRole, hospitalId, queueId, queueNumber, patientName) and, for Call / Call Again / Hold / Resume, writes the patient notification `{entryId}_{n}`. If a stale write is refused, it retries once.
- **Phone call action:** validates the number (7–15 digits), opens `ACTION_DIAL` and records `callLogs` (actor, role, patient, appointment, queue number, time). It **never changes queue status**, and a log means only that the dialer opened.

### Doctor
- **Today:** this doctor's appointments today plus their queue states and counts.
- **My Queue:** live entries with `doctorId == mine` checked in today. **Call Next** calls the next of *my* waiting patients across services. The row actions are the same as staff (the rules allow the assigned doctor).
- **Schedule:** weekly hours (read-only, "managed by the hospital") and upcoming time off. Add time off: pick a day (tomorrow to +21) and a kind → one whole-day `doctorAbsences` record (local midnight to midnight). Then, best effort, every patient booked with this doctor in that range gets an `appointment-affected` notification (`{apptId}_affected_{absenceId}`). The appointment itself is **not** moved or cancelled. Doctors can remove only absences that have not started.

### Admin
- **Hospital onboarding:** Profile → "Register a Hospital / Clinic" (or the account gate when no hospitals exist). The form takes name (3–80), short name, facility type, location, main phone, email and IANA time zone. A permanent id is generated (`slug-xxxx`). One batch creates `hospitals/{id}` (`active: false`, `createdBy`) and the founder membership (`admin`). The app then switches to that Admin workspace. The setup checklist shows: Hospital created → Add first service → Add first doctor → Set weekly hours → Invite team → Open to patients.
- **Open to Patients:** enabled only when "bookable", meaning an active service actively linked to an active doctor who has weekly hours. After a confirmation, it sets `active: true` (one-way).
- **Team:** list with filters (All / Staff / Doctors / Admins / Inactive), search, and pending invitations.
- **Invite member:** an email plus role. The app first refuses if the email already belongs to a member ("Use Edit…"). It writes `hospitalInvites/{hospitalId}_{email}` (`pending`). The recipient signs in with that **verified** email and accepts. One batch: invite → `accepted`, membership created, and for Doctor, `doctors/{id}.userId` = their uid.
- **Edit role/status:** `TeamRules.planEdit` builds a list of writes. One in-place update of `hospitalMembers/{id}` (role, active, doctorId); for Doctor, either link an existing unlinked record (revoking pending invites for it first) or create a new linked record; leaving Doctor unlinks the old record (optionally "stop bookings" = record inactive). It never creates a second membership or an invitation. If the member changed meanwhile, the change is refused. An admin cannot edit themselves.
- **Activate / deactivate:** flips `active` and keeps the role and doctor record. A deactivated user immediately loses the workspace (the live membership query filters `active == true`) and every rules check (`hasMembership` requires `active == true`).
- **Doctor management:** list (Active / Inactive tabs), new doctor (name, specialty, facility, services, weekly hours template or custom, optional login email), detail (edit, active, account status "Not invited / Invite pending / Linked", invite / cancel invite / link staff login / unlink login).
- **Doctor-service assignment:** toggles write `doctorServices/{doctorId}_{serviceId}` with `active` true or false (never deleted). Available from both the doctor page and the service form.
- **Weekly scheduling:** pick working days (Mon-first), then one or more `HH:MM–HH:MM` windows per day. Validation: valid day 0–6, 24-h times, end after start, no overlaps within a day. Save replaces the full set: upsert `doctorSchedules/{doctorId}_{day}_{HHMM}` and delete removed windows. `dayOfWeek` 0 = Sunday … 6 = Saturday, the same as JavaScript `getDay()`.
- **Absence management:** the same as the doctor's time off, for any doctor, up to 30 days ahead; admins may remove any absence.
- **Services:** list and form (validated: duration 5–45, at least one mode). Never deleted; deactivate instead.
- **Hospital details:** contact fields validated with the same patterns as the rules. Empty fields are hidden from patients.
- **Audit:** live merge of the `events` collection group (queue actions + patient reschedules) and `callLogs` for this hospital, Today or the last 7 days, newest first, filterable by action, actor and service.

---

## 7. Firestore data model

All operational documents carry `hospitalId`. Timestamps use `serverTimestamp()` and the rules require them to equal `request.time`.

| Collection (doc id) | Purpose | Key fields | Relationships |
|---|---|---|---|
| `users/{uid}` | Person profile | fullName, phone, email, role (always `"patient"`, not used for access), createdAt, updatedAt | 1:1 with an Auth user |
| `hospitals/{hospitalId}` | Tenant (hospital or clinic) | name, shortName, facilityType, location, timeZone, phone, supportPhone, emergencyPhone, email, **active** (= open to patients), createdBy | Parent of everything else via `hospitalId` |
| `hospitalMembers/{hospitalId}_{uid}` | Staff, doctor or admin access | hospitalId, userId, **role** (`staff`/`doctor`/`admin`), **active**, doctorId (doctor only), displayName, email, updatedBy | user ↔ hospital; doctor role ↔ `doctors/{doctorId}` |
| `hospitalInvites/{hospitalId}_{email}` | Invitation | hospitalId, email (lowercase), role, doctorId, doctorName, **status** (`pending`/`accepted`/`revoked`), createdBy, acceptedAt, acceptedBy | Claimed → creates the membership |
| `hospitalPatients/{hospitalId}_{uid}` | Patient joined a hospital (needed to read its catalog and book) | hospitalId, userId, createdAt | user ↔ hospital (patient side) |
| `services/{id}` | Bookable service | hospitalId, name, description, category (`primary`/`specialty`/`diagnostic`), icon, providerTitle, durationMinutes (5–45), modes (`in-clinic`/`online`), active, sortOrder | ↔ doctors via doctorServices |
| `doctors/{id}` | Doctor record (bookable resource) | hospitalId, name, specialty, `hospital` (facility label), active, sortOrder, **userId** (linked login or null), rating/reviewCount (read, never written) | ← membership.doctorId; ← doctorServices, doctorSchedules, doctorAbsences, appointments.doctorId |
| `doctorServices/{doctorId}_{serviceId}` | Many-to-many doctor↔service | hospitalId, doctorId, serviceId, active | |
| `doctorSchedules/{doctorId}_{day}_{HHMM}` | Recurring weekly window | hospitalId, doctorId, dayOfWeek (0 = Sun..6), startTime, endTime ("HH:MM"), active | doctor |
| `doctorAbsences/{auto}` | Time off (no free-text reason) | hospitalId, doctorId, startAt, endAt, kind (`leave`/`unavailable`/`temporary`), createdBy, createdAt | doctor |
| `appointments/{auto}` | A reservation (**not** a queue entry) | hospitalId, patientId, patientName, patientPhone, visitId (`{uid}_{date}`), serviceId, **doctorId (null = Any Available Doctor)**, scheduledAt, date, durationMinutes, visitType, **status** (`booked`, `checked-in`, `waiting`, `delayed`, `completed`, `cancelled`, `no-show`), rescheduleCount, rescheduledAt, cancelledAt, checkedInAt, scheduledPriority, completedAt, noShowAt | patient, service, doctor; 1:1 queue entry after check-in |
| `appointments/{id}/events/{n}` | Reschedule history (audit) | action `appointment-rescheduled`, at, by, byRole `patient`, hospitalId, patientName, serviceId, doctorId, fromScheduledAt, toScheduledAt | |
| `doctorSlots/{doctorId}_{blockStartMs}` | **Slot lock**: one per 15-min block of a specific-doctor appointment | hospitalId, doctorId, startAt, appointmentId | appointment |
| `patientSlots/{uid}_{startMs}` | **Slot lock**: patient can't hold two appointments at the same start | hospitalId, patientId, startAt, appointmentId | appointment |
| `queues/{serviceId}_{YYYY-MM-DD}` | One queue per service per day | hospitalId, serviceId, date, **lastNumber** (number issuer), lastEntryId, **nowServing**, currentEntryId, callVersion, status `open`, estimatedServiceMinutes | ← entries |
| `queueEntries/{appointmentId}` | **Queue entry** (created at check-in; id = appointment id) | hospitalId, queueId, appointmentId, visitId, patientId, patientName, patientPhone, doctorId, queueNumber, **status** (`waiting`, `called`, `in-service`, `held`, `completed`, `no-show`; enum also has `next`, `on-hold`, `delayed`, which are never written), scheduledPriority, checkedInAt, callCount, lastCalledAt/By, heldAt/By, holdReason, resumedAt/By, serviceStartedAt/By, startUndoneAt/By, completedAt/By, noShowAt/By, eventCount, updatedAt/By | appointment, queue |
| `queueEntries/{id}/events/{n}` | **Audit record** per queue action | action, from, to, at, by, byRole, hospitalId, queueId, queueNumber, patientName | |
| `notifications/{eventKey}` | One user's in-app inbox | userId, hospitalId, type, title (≤ 120), body (≤ 300), read, createdAt, relatedAppointmentId, relatedQueueEntryId, relatedHospitalId | Deterministic ids: `{appt}_booked`, `{appt}_rescheduled_{n}`, `{entry}_{n}`, `{appt}_checkin`, `{appt}_affected_{absenceId}` |
| `callLogs/{auto}` | Audit of "Call patient" attempts | hospitalId, appointmentId, queueEntryId, patientId, patientName, queueNumber, actorId, actorRole, at | appointment |
| `visits/{visitId}` | Reserved; rules allow read only, no client writes. Not used by the Kotlin app. | | |

Notification types: `appointment-booked`, `appointment-rescheduled`, `appointment-affected`, `queue-called`, `queue-called-again`, `queue-held`, `queue-resumed` (audience Patient), and `patient-checked-in` (audience Doctor). There are no Staff-audience types yet.

---

## 8. Security model (Firestore rules)

Rules file: `~/projects/afyaqueue/firestore.rules` (1,175 lines) in the **RN repo**, deployed to Firebase project `afyaqueue-6c149`. The Kotlin repo has **no copy**. The RN copy is **modified and uncommitted** in that repo, and the deployed ruleset came from that working tree (it includes a 2026-11-16 `blockCount` fix). Default rule: everything not matched is denied.

- **Membership helpers:** `hasMembership(h, roles)` requires that `hospitalMembers/{h}_{uid}` **exists, has `active == true`** and has a role in `roles`. `isStaffAt` = staff or admin; `isAdminAt` = admin; `isDoctorFor(h, doctorId)` = an active doctor membership whose `doctorId` matches; `canOperate(data)` = staff/admin of that hospital **or** the assigned doctor (Any-Doctor items are staff-only).
- **Patient privacy:** `users/{uid}` is readable and writable only by that user; the role is fixed to `patient` at create and cannot be changed. Appointments and queue entries are readable by the owner, the hospital's staff/admins, and the assigned doctor only. Patients can update their appointment only to cancel, reschedule or check in, with exact field sets. Queue-entry events are hidden from patients. Notifications are readable only by `userId` and updatable only to set `read = true`. `patientSlots` are readable only by the owner. `doctorSlots` hold no patient details.
- **Phone-number privacy:** staff never read `users`. The callback number is copied onto the appointment/entry at booking or check-in, and the rules require it to equal the patient's own profile phone (so it can't be forged). It is visible only to those who can read the appointment (owner, staff of that hospital, assigned doctor). `callLogs` are readable by admins only.
- **Hospital isolation:** every read requires a membership of that hospital or (for patients) a `hospitalPatients` link to an **open** hospital. Queries must filter by `hospitalId`. `isAdminWrite()` forbids writing to another hospital or moving a record's `hospitalId`.
- **Staff permissions:** read their hospital's appointments, queues, entries and events; perform only valid queue transitions (`isOperatorEntryUpdate`, `step(from, to, fields)`) with exactly one matching audit event (`by` = self, `byRole` = their real role); close appointments only together with the entry; update queue `nowServing` only through a call; log call attempts.
- **Doctor permissions:** the same operations, limited to entries and appointments with their `doctorId`. Doctors create and delete their **own future** absences; schedules are read-only.
- **Admin permissions:** create and update services, doctors, links, schedules (and delete schedules), absences (any), invites; update hospital contact fields; open the hospital (`active` false → true only); update other members' `role/active/doctorId` (**never their own**; a doctor role must point to a same-hospital record linked to that user, checked with `getAfter`); read the audit collection group and `callLogs`. No deletes of services, doctors, members, appointments or notifications.
- **Active membership checks:** every privileged rule goes through `hasMembership(... active == true)`, so deactivation takes effect on the server at once, independent of the client.
- **Invitation security:** only that hospital's admins create invites, with a normalised email and id `{hospitalId}_{email}`. A doctor invite must name an **unlinked** doctor record of the same hospital. Recipients can read their own invite, but claiming requires `email_verified == true` and the token email to match. The claim must create exactly the membership the invite describes (role and doctorId from the invite) in the same write. Admins can revoke or re-issue until accepted; accepted invites are immutable.
- **Hospital registration:** a new id only (`!exists`). The creator's founder membership must be `admin`, self, and in the same batch. The hospital starts closed.
- **Booking integrity:** the appointment must be for self, at a joined hospital, for an active service, with matching duration and mode, and with a bookable doctor (active, same hospital, active link) or null. It must be in the future and on the 15-min grid. Locks are **create-only**, so a taken slot fails the whole batch. The lock count must equal `ceil(duration / 15)` (`(minutes + 14) / 15`).
- **Notification authenticity:** each type is tied to its causing write (e.g. `{entryId}_{n}` requires that the entry's `eventCount == n` and that the event `by == caller`). Notifications are create-only with deterministic ids, so they can't be forged or duplicated.

---

## 9. Business rules (as implemented)

- **Appointment vs check-in vs queue entry:** an *appointment* is a reservation (`booked`). *Check-in* is a patient action on the appointment's day that turns it `checked-in` and creates exactly one *queue entry* (`queueEntries/{appointmentId}`) in `queues/{serviceId}_{date}` with the next number. Patients join a queue only at check-in (rule 9). Queues are **per service per day**, not per doctor. Queue numbers are per queue per day (rule 17).
- **Scheduled priority:** checked in at or before the scheduled time → `scheduledPriority = true`, ordered by scheduled time. Late arrivals are ordered by check-in time on the same timeline. Ties are broken by number (rules 10–11). The rules recompute this from server time.
- **Specific doctor vs Any Available Doctor:** specific → `doctorId` set, doctor must be bookable, doctor slot locks taken, visible in that doctor's My Queue and Today, and the doctor is notified at check-in. Any → `doctorId = null`, availability is the union of linked doctors' hours, **no doctor locks**, staff-only in operations, no doctor notification. The doctor is **never assigned later**: the open question "when is a doctor attached" is unresolved.
- **Doctor schedule generation:** recurring weekly windows (day 0 = Sun..6 = Sat). For each calendar day in the next 14 days, the date's weekday selects the windows. Starts are on a 30-min grid aligned up from the window start, and `start + duration ≤ end`. Starts within 60 min of now are dropped. Times are computed in the **device's time zone** (the hospital `timeZone` field is stored but not used in slot generation).
- **Doctor absence:** whole days, local midnight to midnight. An absence hides any start whose visit overlaps it. Adding one notifies booked patients ("may need a new time … will contact you"). Existing bookings are not changed automatically.
- **Slot conflict prevention:** client checks (own overlaps, taken blocks) are a courtesy. The guarantee is create-only locks in the same atomic write: `patientSlots/{uid}_{startMs}` (same patient, same start; rule 7) and `doctorSlots/{doctorId}_{blockMs}` for every 15-min block (rule 8). Cancel releases all locks; reschedule releases only blocks the new time doesn't cover. Because the patient lock key is the **start time**, a patient overlap at a different start is blocked by the app only (from the device's list), not by the rules.
- **Rescheduling:** the same appointment id; only while `booked`; a new future grid time different from the current one; hospital, service, doctor and duration are kept; reschedule count and audit event are written; an optimistic check that the stored time hasn't changed.
- **Cancellation:** only while `booked`, by the patient; releases locks. A cancelled appointment never has a queue entry, because cancellation is impossible after check-in (rule 18).
- **Queue status transitions:** Call `waiting→called`; Call Again `called→called`; Hold `called→held`; Resume `held→waiting`; Start `called→in-service`; Undo Start `in-service→called` (≤ 2 min); Complete `in-service→completed`; No Show `called→no-show`. Completed and No-show are terminal, and both also close the appointment.
- **Hospital access:** patients use only open hospitals they've joined. Members use their membership's hospital regardless of open state. The workspace area is rebuilt on switch, so no data carries across.
- **Active/inactive role:** only `active == true` memberships produce workspaces (`TeamRules.membershipOf`, `watchMemberships` query) and pass rules. A saved workspace whose role changed reopens with the new role at the same hospital (`WorkspaceRules.resolve`). Phone alerts for check-ins stop once the doctor membership is inactive or re-roled.
- **Notification scoping:** all of a user's notifications are loaded once, then filtered by the open workspace. Patient: patient types from every hospital. Doctor: doctor types for this hospital only. Staff/Admin: staff types for this hospital (none exist, so the inbox is empty). This is a **view filter**; security is `userId == auth.uid`. Phone queue alerts follow the whole account.
- **Doctor login/profile linking:** a doctor record exists without a login. A login is linked by (a) accepting a Doctor invite that names the record, or (b) an admin editing an existing member to Doctor and choosing an unlinked record or creating a new one. `doctors.userId` and `hospitalMembers.doctorId` must agree (rules check both directions). Unlinking returns the member to Staff, and the record keeps its history.
- **Team membership editing:** one membership per person per hospital, edited in place. Invites are only for new people. No self-edits. The change is planned and applied atomically (invite revocations first, then one batch). A concurrent edit makes the change fail rather than overwrite.

---

## 10. Testing

Commands run on 2026-12-20, serially:

| Command | Result |
|---|---|
| `./gradlew testDebugUnitTest` | BUILD SUCCESSFUL. The first run was UP-TO-DATE (cached from 2026-11-16), so it was re-run with `--rerun`: **112 tests, 0 failures, 0 errors, 0 skipped** (16 s). |
| `./gradlew lintDebug` | BUILD SUCCESSFUL (9 min 9 s). **0 errors, 18 warnings**: 11 GradleDependency + 4 NewerVersionAvailable + 2 AndroidGradlePluginVersion (newer library versions available), and 1 LogNotTimber (`AfyaLog.kt:16` uses `android.util.Log`). Report: `app/build/reports/lint-results-debug.html`. Gradle prints a notice that deprecated features make the build incompatible with Gradle 9.0. |
| `./gradlew assembleDebug` | BUILD SUCCESSFUL (all tasks up to date, 1 min 45 s). Output: `app/build/outputs/apk/debug/app-debug.apk`, signed with the local debug keystore. A previously built `app-release-unsigned.apk` also exists, and it is unsigned. |

**112 unit tests in 12 files**, all JVM, all passing, 0 skipped:

| File | Tests | Covers |
|---|---|---|
| `domain/ParityRulesTest.kt` | 43 | Booking validation (sign-in, hospital, service, time, visit type, clash across hospitals), reschedule keeps hospital/service/doctor/duration and refuses same time, checked-in or unlinked doctor; Any-doctor reschedule; slot lock ids and grid; reschedule block changes; availability (absence vs Any doctor, locked blocks, own appointments, 1-h lead, time parsing); every queue transition, Undo Start window, terminal states, late-arrival ordering, notices only for call/call-again/hold/resume; queue ids; workspaces and destinations; invite ids; doctor account status; hospital id, registration and contact validation; setup checklist and "bookable"; schedule overlap; notification targets, grouping, badge, alertable; reminders (24 h/1 h, booked only, replaced on reschedule); dial numbers; roster joins, filters and call target; service status; time-off ranges and removal rights; appointment groups; queue-entry wording; auth validators |
| `domain/TeamManagementTest.kt` | 15 | Role/status edits in place, staff↔doctor link/unlink/create, never a second membership, existing members not re-invited, inactive member has no workspace, reactivation, pending-invite revocation, refused edits (self, linked elsewhere), no-op saves |
| `domain/WeeklyScheduleTest.kt` | 13 | Weekday mapping = JS `getDay()`, Sunday handling, invalid 7, Monday hours only on Mondays (incl. today), multiple windows, visit must fit, past times today, Nairobi wall-clock, other doctors ignored |
| `domain/DomainRulesTest.kt` | 8 | Slot blocks, Any doctor keeps null, booking rejections, reschedule same appointment, transitions, priority, half-hour starts, workspace restore |
| `domain/AppointmentTabsTest.kt` | 8 | Upcoming/Active/History grouping, statuses, unknown statuses, tab restore |
| `domain/InboxScopeTest.kt` | 6 | Notification scoping per workspace and switching |
| `data/firebase/ErrorDomainTest.kt` | 6 | Error mapping: auth errors stay auth errors, only a held lock is a booking conflict |
| `navigation/CradleGeometryTest.kt` | 5 | Tab bar geometry |
| `domain/SlotLockContractTest.kt` | 2 | Lock count matches the rules' `blockCount` for every duration (20 min = 2 blocks) |
| `navigation/TransientRoutesTest.kt` | 2 | Flow/success routes are transient; tabs never are |
| `session/LoginNeverBooksTest.kt` | 2 | Session/sign-in code never calls booking writes (source scan) |
| `data/firebase/WriteDiagTest.kt` | 2 | Any-doctor writes `doctorId: null`; personal text never logged |

**Not covered by automated tests:** UI (no Compose/instrumented tests), repositories against Firestore, and the security rules. Per project notes, rules were verified separately with a Firestore-emulator harness kept outside this repo (99/99 checks on 2026-11-10). That harness is not part of the submission.

---

## 11. LOC and code-quality findings

Totals: main 16,801 lines in 94 files; test 1,576 lines in 12 files.

**25 largest Kotlin files**

| # | Lines | File (under `app/src/...`) | Responsibility |
|---|---|---|---|
| 1 | 996 | `main/.../ui/patient/AppointmentScreens.kt` | Appointments list, detail, check-in, live queue |
| 2 | 836 | `main/.../ui/patient/HomeAndServices.kt` | Patient home, services, service detail/doctor choice |
| 3 | 721 | `main/.../navigation/BottomBar.kt` | Custom cradle tab bar + toTab/finishFlow policy |
| 4 | 621 | `main/.../ui/staff/StaffScreens.kt` | Staff overview, patients, visit, queue, services, settings |
| 5 | 585 | `main/.../ui/admin/AdminDoctorsScreens.kt` | Doctors list, new doctor, detail, schedule editor, time off |
| 6 | 530 | `test/.../domain/ParityRulesTest.kt` | Main rules test suite |
| 7 | 444 | `main/.../ui/components/Inputs.kt` | Form fields, search box |
| 8 | 441 | `main/.../ui/patient/BookingScreens.kt` | Book/reschedule screen, confirmation |
| 9 | 432 | `main/.../ui/root/Gates.kt` | Account gate, invites, workspace/hospital pickers |
| 10 | 430 | `main/.../ui/auth/AuthScreens.kt` | Welcome, sign in, register, forgot password |
| 11 | 415 | `main/.../ui/admin/AdminHomeScreen.kt` | Admin home, setup checklist, admin UI kit |
| 12 | 392 | `main/.../ui/staff/QueueUi.kt` | Queue rows, action controls, call-patient |
| 13 | 364 | `main/.../ui/theme/Mdi.kt` | Generated icon vectors (generated code) |
| 14 | 348 | `main/.../data/firebase/FirestoreAppointmentRepository.kt` | Book, reschedule, cancel, check-in, patient queue |
| 15 | 340 | `main/.../data/firebase/FirestoreAdminRepository.kt` | All admin writes, team plan executor, audit |
| 16 | 313 | `test/.../domain/TeamManagementTest.kt` | Team tests |
| 17 | 312 | `main/.../ui/admin/TeamScreen.kt` | Team list, invite, edit sheets |
| 18 | 305 | `main/.../data/firebase/FirestoreAccountRepositories.kt` | Auth, profile, hospital, catalog, notification repos |
| 19 | 298 | `main/.../ui/patient/ProfileScreens.kt` | Profile, hospital picker, notification permission |
| 20 | 296 | `main/.../ui/components/States.kt` | Empty/loading states, badges, halo |
| 21 | 282 | `main/.../ui/components/Chrome.kt` | Top bar, sheets, dialogs, bell |
| 22 | 282 | `main/.../session/AppSession.kt` | Session and workspace state |
| 23 | 274 | `main/.../ui/doctor/DoctorScreens.kt` | Doctor Today, Queue, Schedule, Profile |
| 24 | 256 | `main/.../ui/patient/PatientViewModels.kt` | Patient and Booking ViewModels |
| 25 | 243 | `main/.../ui/shared/RegisterHospitalScreen.kt` | Hospital registration form |

**Flags (no refactoring done)**
- **Oversized screen files:** `AppointmentScreens.kt` (996, four screens), `HomeAndServices.kt` (836), `StaffScreens.kt` (621, six screens plus helpers), `AdminDoctorsScreens.kt` (585, four screens). These are candidates to split one screen per file.
- **Oversized navigation component:** `BottomBar.kt` (721) mixes drawing (custom path geometry) with navigation policy (`toTab`, `finishFlow`, `TransientRoutes`).
- **ViewModels:** none are oversized (largest `PatientViewModels.kt` 256 with two classes; `QueueBoardViewModel` 184; `AdminViewModel` 126). `BookingViewModel.load()` is long (about 50 lines of orchestration).
- **Repositories:** `FirestoreAccountRepositories.kt` holds five repository classes in one file. `FirestoreAdminRepository` (340) covers services, doctors, schedules, team, invites, hospital and audit.
- **Suspiciously large functions (approx. lines):** `FormField` 130, `BookScreen` 126, `CheckInScreen` 117, `rememberQueueControls` 106, `PatientProfileScreen` 103, `AppointmentDetailScreen` 102, `LiveQueueScreen` 98, `PatientHomeScreen` 93, `DoctorScheduleScreen` 89, `BarSurface` 90. (`Mdi.byName` 117 is a generated lookup table.)
- **Duplicate logic:**
  - Doctor-schedule document writes duplicated in `FirestoreAdminRepository.saveSchedule` and `createDoctor`.
  - `doctorServices` link writes duplicated in `createDoctor` and `applyMemberChange` (CreateDoctor) and `setLink`.
  - Record-id generators: `FirestoreAdminRepository.newId` vs `HospitalRules.newHospitalId`.
  - The email regex appears in `AuthValidation`, `HospitalRules` and `FirestoreAdminRepository.writeInvite`.
  - Time-overlap checks exist in both `Availability.days` and `BookingRules.overlaps`.
  - Doctor-record creation appears in both `createDoctor` and TeamWrite.CreateDoctor.
- **TODO/FIXME/HACK:** none. Two **"TEMPORARY" diagnostics** remain: `AfyaLog.kt` (debug-only logcat for login/session/booking) and the per-destination nav logger in `navigation/AreaNavs.kt:113`.
- **Dead or unused (obvious):** `QueueStatus.Next`, `OnHold`, `Delayed` and `AppointmentStatus.Waiting`, `Delayed` are parsed and labelled but never written by the app (rule 12/13 "delay" handling is not implemented). `NotificationAudience.Staff` has no types. `Doctor.rating/reviewCount` are read but never written or set. `ServiceMode.Online` is configurable, but booking always uses `in-clinic`. The `visits` collection is unused. `ServiceIcons.kt` (11 lines) and `Previews.kt` are small helpers worth checking for use.

---

## 12. README findings (`README.md`, 470 lines)

**Already present**
- Project description (one paragraph: Kotlin/Compose rebuild of AfyaQueue, same Firebase/rules as the RN app)
- Package, SDK targets, tech stack line
- Detailed Linux setup (Git, JDK 17, Android Studio/SDK, KVM, udev)
- Clone instructions
- Firebase configuration (`google-services.json` preferred, `local.properties` fallback; git-ignored files)
- Build, install, test and lint commands (Android Studio and Gradle CLI); APK output path
- Extensive ADB reference (wireless debugging, install/launch, logcat, permissions, emulator)
- Architecture tree and pattern; Firestore write shapes; "What's in the App" per role; rules/indexes ownership and deploy command
- Contributing checklist and Linux troubleshooting

**Inaccurate or stale**
- It says "51 domain rule & use-case tests". There are now **112**.
- It doesn't mention the newer uncommitted features (Team edit-in-place, weekday fix, Crashlytics).
- The deploy command embeds the Firebase project id (not secret, but worth noting).

**Missing for university submission**
- Group members / student names and IDs, course, institution, supervisor
- Problem statement (hospital waiting times, walk-in queues)
- Aims and objectives
- Feature overview written for non-developers (current list is dense)
- Screenshots (none in the repo)
- APK download link / release asset
- Demo accounts (patient, staff, doctor, admin at a demo hospital). These should be provided in the submission form rather than committed, if appropriate.
- Known limitations section
- Academic context (RN prototype → native Kotlin, why serverless rules, methodology, testing approach)
- Use-case / ER / architecture diagrams
- License / attribution (fonts and MDI icon licences)

---

## 13. Known limitations (implemented behaviour)

1. **No server code.** Everything relies on client batches and security rules. There are no Cloud Functions, so there is no remote push when the app is closed (only local reminders plus in-app alerts while running).
2. **Any Available Doctor has no capacity control.** There are no doctor locks, so any number of patients can book the same Any-doctor time. A doctor is never assigned afterwards, these patients never appear in a doctor's My Queue, and only staff can operate them.
3. **Queues are per service per day**, not per doctor. The doctor's view is a filter over these queues.
4. **Time zone:** slot generation, "today" and date keys use the **device** time zone, not `hospitals.timeZone`.
5. **Patient overlap** is enforced by the rules only for an identical start time. Partial overlaps are checked only on the device.
6. **Absences** don't move or cancel affected bookings. Patients are only notified, and the hospital must follow up.
7. **Delays** (rules 12–13: hospital-caused delay, "held" between services) are not implemented. The `delayed`/`on-hold`/`next` statuses exist only as labels.
8. **Visit type** is always in-clinic. Online is configurable but not bookable.
9. **Estimated wait** is approximate (`queueNumber − nowServing − 1` × service minutes); it ignores priority ordering and holds.
10. **Staff inbox** is always empty (no staff-addressed notification types). Queue alerts show only while the app is running.
11. **Opening a hospital is one-way** in the app; closing needs support or console access. Records are never deleted, only deactivated.
12. **No walk-ins.** A queue entry requires a prior appointment and patient self check-in.
13. **No automated UI or rules tests in this repo.** The security rules and indexes live in the RN repo.
14. **Release build is unsigned** (no `signingConfig`). Only the debug APK is installable as-is.
15. Doctor ratings and review counts are displayed from data but there is no way to rate.

---

## 14. Git status (2026-12-20, read-only)

**`git log --oneline -15`**
```
fe05359 docs: update README.md for improved clarity and structure
b38dc1b feat: build native Kotlin AfyaQueue application
```
Only 2 commits. Branch `main`, up to date with `origin/main`.

**`git status`:** 61 modified tracked files and 19 untracked paths; nothing staged.
- Modified: `app/build.gradle.kts`, `app/proguard-rules.pro`, `build.gradle.kts`, `gradle/libs.versions.toml`, plus nearly every source file across data, domain, navigation, notifications, session and ui (all areas), and 2 test files (`DomainRulesTest.kt`, `ParityRulesTest.kt`).
- Untracked (new): `AfyaLog.kt`, `data/firebase/WriteDiag.kt`, `domain/usecase/Errors.kt`, `TeamRules.kt`, `Weekdays.kt`, `logging/`, `navigation/CradleMetrics.kt`, `navigation/Transitions.kt`, `ui/components/Modifiers.kt`, `ui/theme/Mdi.kt`, `ui/theme/Tokens.kt`, and tests `data/`, `AppointmentTabsTest.kt`, `InboxScopeTest.kt`, `SlotLockContractTest.kt`, `TeamManagementTest.kt`, `WeeklyScheduleTest.kt`, `navigation/`, `session/`.

**`git diff --stat` (summary line):** `61 files changed, 6909 insertions(+), 2327 deletions(-)`

**Secrets/config check:** `app/google-services.json` exists locally and is git-ignored. `local.properties` is git-ignored (it currently holds only `sdk.dir`). `.gitignore` also excludes `*service-account*.json` and `*-firebase-adminsdk-*.json`. A scan of tracked files found no API keys or private keys.

**Reference RN repo:** also has uncommitted changes, including `firestore.rules` and `docs/firebase-data-model.md`. The deployed rules correspond to that uncommitted working tree.

---

## 15. Submission risks

### A. Must fix before submission
1. **Commit the work.** About 9,000 changed lines (Team edit-in-place, weekly-schedule weekday fix, notification scoping, navigation back-stack policy, design system, error domains, 7 new test files) exist only in the working tree. If the repository is the submission, the graded code is currently the 2-commit version.
2. **Security rules are not in the submitted repo.** `firestore.rules` and `firestore.indexes.json` are only in the RN repo, and that copy is uncommitted. Add a copy, or document it clearly, so examiners can see the security model.
3. **A signed, installable APK.** The release variant is unsigned. Either submit the debug APK (`app/build/outputs/apk/debug/app-debug.apk`), stating that it is a debug build, or add a release signing config with a local, uncommitted keystore and build a signed release.
4. **README is stale (51 vs 112 tests) and lacks the academic sections** (members, problem statement, objectives, screenshots, APK link, limitations).
5. **Demo data and accounts.** Examiners need an open hospital with services, linked doctors and weekly hours, plus accounts for each role. Without "bookable" data, booking shows no times.

### B. Should fix
1. **Specific-doctor booking:** works and is lock-protected; the 20-min (2-block) rules fix was deployed 2026-11-16. Re-verify on device: book, reschedule and cancel with a 20- or 30-min service.
2. **Weekly doctor scheduling:** the weekday mapping was fixed (`Weekdays`, 13 tests). Re-verify end to end: admin sets Monday hours, a patient sees them only on Mondays, including today.
3. **Inactive-role enforcement:** done in client and rules. Demonstrate that deactivating a member removes their workspace live.
4. **Role editing:** new and uncommitted; covered by 15 unit tests. Verify staff→doctor→staff and the doctor link/unlink on device.
5. **Notification scoping:** a view filter only (correct by design). Explain in the docs that the staff/admin inbox is intentionally empty.
6. **Any Available Doctor capacity:** unlimited overbooking (limitation 2). Either document it or restrict it.
7. **Navigation back stack:** the policy is in place (`toTab`/`finishFlow`/`TransientRoutes`, 2 tests). Manually test: book → confirmed → Done → Appointments tab → back; tab re-select; system back from detail screens.
8. **Remove the TEMPORARY diagnostics** (`AfyaLog`, nav destination logger). They are debug-only, but are flagged as temporary in code.
9. **Device time zone vs hospital time zone:** document it, or use `hospital.timeZone`.

### C. Optional polish
1. **Animations:** root cross-fade, tab fade-through (90/210 ms), push slide 1/10 width (320 ms), animated cradle tab bar and halos. Check on a low-end device for jank. No reduced-motion handling was seen beyond fixed tweens.
2. Split the largest screen files and de-duplicate the schedule/link write code.
3. Add a few Compose UI tests or screenshots for documentation.
4. Remove or implement unused statuses (`next`, `on-hold`, `delayed`) and `Online` mode.
5. Add attribution for Nunito Sans (OFL) and Material Design Icons.

---

## 16. Recommended final submission package

1. **Source repository**: all current work committed (suggested commits: design system/navigation; domain rules + error domains; team management; weekly schedule fix; notifications scoping; tests; README). No `google-services.json`, `local.properties` or keystores.
2. **`firestore.rules` + `firestore.indexes.json`** copied into the repo (for example under `firebase/`), with a note that they are deployed to the shared project.
3. **APK**: a signed release, or the debug APK clearly labelled, attached as a release asset or link, with min Android 8.0.
4. **Updated README** with: title, group members, course; problem statement; objectives; feature overview by role; screenshots (patient booking, live queue, staff queue, doctor queue, admin team and schedule); architecture diagram; data model summary; security summary; setup and build; test results (112 passing); APK link; demo accounts (given privately); known limitations; future work.
5. **Project report/documentation** (generated from this handover): introduction, problem, objectives, requirements, design (architecture, ERD/data model, use cases per role, sequence diagrams for booking, check-in and queue call), security, implementation, testing, limitations, conclusion.
6. **Demo hospital seed state** plus a short demo script (patient books → checks in → staff calls → starts → completes; admin edits team and schedule; doctor adds time off).
7. **Optional:** a short screen recording of the main flows.
