# CLAUDE.md

Guidance for Claude Code when working in this repository.

## What this is

**Bear In Mind**: shared reminders for Android. Friends add each other with a 6-character friend code.
A reminder can be shared with up to 4 friends. Every member's phone shows a notification at the due time,
and ticking one off or deleting it updates it for everyone. It's used daily by the owner and his partner,
so don't break sync, alarms or sign-in.

Running cost is £0: Firebase Spark plan plus Cloudflare Workers Free. Never add anything that needs a
paid plan, such as Firebase Cloud Functions, which needs Blaze.

## Commands

The owner is on Windows (PowerShell in Android Studio's terminal), so use `.\gradlew` there and `./gradlew` elsewhere.

```bash
./gradlew assembleDebug      # debug build: run after every change
./gradlew assembleRelease    # release APK, signed with the debug key: app/build/outputs/apk/release/app-release.apk
./gradlew lint
./gradlew test
```

The build needs `app/google-services.json`, which is git-ignored and never committed. If it's missing, the
build fails at the google-services task: ask the owner rather than creating a fake one.

Worker (`worker/`, TypeScript): `npm install`, `npx tsc --noEmit`, `npx wrangler deploy`, and `npx wrangler tail` for live logs.

## Stack

- Kotlin 2.2.10, built into AGP 9.4.1 (no `org.jetbrains.kotlin.android` plugin, no `kotlinOptions`). Gradle 9.6.0.
- compileSdk 37 (`compileSdk { version = release(37) }`), targetSdk 35, minSdk 26.
- Jetpack Compose BOM 2026.02.01 and **material3 1.5.0-beta02**, for Material 3 Expressive (`MaterialExpressiveTheme`, `MaterialShapes`, `ToggleButton`, `ButtonGroupDefaults`).
- Firebase BOM 33.7.0: Auth (Google sign-in through Credential Manager), Firestore and Cloud Messaging. google-services plugin 4.4.4.
- WorkManager, AlarmManager, and DataStore Preferences (for settings).
- Dependencies are declared inline in `app/build.gradle.kts`; there's no version catalog yet.
- Versions match the owner's RecipeBox app (github.com/KlakCodes/RecipeBox), which builds on the same PC. When in doubt, copy what RecipeBox does.

## Identity: don't change these

- `applicationId = "com.klakcodes.bearinmind"`. Firebase and installed phones depend on it.
- `namespace = "com.example.bearinmind"` must match the Kotlin package. Leave it alone unless asked to rename the package.
- The release build is signed with the **debug key** on purpose: its SHA-1 is registered in Firebase, so Google sign-in works for APKs shared through GitHub Releases. Don't add a new signing config without the owner adding that key's SHA-1 in Firebase.
- Bump `versionCode` and `versionName` for every APK that gets released (currently 2 / `0.2.0-alpha`).

## Architecture

```
app/src/main/java/com/example/bearinmind/
├── BearInMindApp.kt         Application + Graph (hand-rolled DI: repository, scheduler, settingsRepository)
├── MainActivity.kt          Reads settings (null until loaded, so the theme never flashes), applies BearInMindTheme
├── data/
│   ├── Models.kt            Reminder, Profile, Friend, FriendsState
│   ├── BearInMindRepository.kt   All Firestore/Auth/FCM code + POSTs to the Cloudflare Worker
│   └── SettingsRepository.kt     DataStore: ColourSource (Bear | Wallpaper), ThemeMode (System | Light | Dark)
├── alarms/                  ReminderScheduler (AlarmManager exact alarms), Notifications, receivers
├── sync/Sync.kt             SyncWorker (every 15 min + on boot), FCM service, boot receiver
└── ui/                      Compose screens + MainViewModel; ui/theme/ holds Color, Type, Shape, Theme
firebase/firestore.rules     Security rules. They're pasted into the Firebase console by hand, so tell the owner when they change.
worker/src/index.ts          Cloudflare Worker: POST /notify
```

Navigation is state-based in `HomeScreen.kt`, with three tabs (Reminders, Friends, Settings) and the editor shown
in place of the tabs. There's no Navigation Compose yet; add it only if a stage needs it.

### Sync and notifications (how it works; keep it working)

- **Each phone schedules its own notification** with AlarmManager exact alarms (`ReminderScheduler.sync()`
  is idempotent: always pass it the full list). They're normal notifications, **not ringing alarms**. The owner
  confirmed that's what he wants.
- Changes reach other phones in three ways: a live Firestore listener while the app is open; a **silent FCM
  "sync" push** sent by the Worker after each write; and WorkManager every ~15 minutes as a safety net.
- Worker flow: the app POSTs `/notify {reminderId}` with a Firebase ID token. The Worker verifies the token, reads
  the reminder with a service account, checks the caller is a member, and pushes `{type: "sync"}` to every
  member's devices (`users/{uid}.devices`).
- Deleting is a **soft delete** (`deleted: true`), so the Worker can still see the members. A reminder's
  **members can't change after it's created** (the Firestore rules enforce this).

### Firestore

| Collection | Fields | Readable by |
|---|---|---|
| `users/{uid}` | name, email, friendCode, devices {installId: fcmToken} | that user |
| `friendCodes/{code}` | uid, name | any signed-in user (get only) |
| `friendships/{uidA_uidB}` | members (sorted), requestedBy, status pending/accepted, names | the two people |
| `reminders/{id}` | title, dueAt, createdBy, createdByName, members, done, deleted | its members |

## UI conventions (Material 3 Expressive, like RecipeBox)

- Wrap everything in `BearInMindTheme`, including `@Preview`s. **Never hardcode colours in screens.** Use
  `MaterialTheme.colorScheme` roles only, so the Wallpaper (Material You) option and dark mode work everywhere.
- The default "Bear In Mind" palette, from the icon, is in `ui/theme/Color.kt`: bear-brown primary (#7B4A2A),
  honey secondary (secondaryContainer #FFE08B for hero cards), forest-green tertiary (for anything shared or
  friend-related). Wallpaper colours need Android 12+ (`supportsDynamicColor`).
- Typography (`Type.kt`, copied from RecipeBox): headings use the bundled **Roboto Flex** (`res/font/roboto_flex.ttf`,
  width 112, weights up to 900); body text uses the system font. `displayMedium` (40/900) is for screen titles,
  `headlineMedium` for hero card titles, `headlineSmall` for section headings, `titleMedium` for row titles,
  `titleSmall` for times on rows, and `labelMedium` for metadata.
- Shapes (`Shape.kt`): `BearShapes.Row` (24dp) for list rows, `Card` (28dp), `Hero` (36dp), `Squircle` (14dp) for icon
  tiles. Use `AvatarPolygons` (`MaterialShapes`: Cookie9Sided, Clover4Leaf, Sunny…) for friend avatars and decoration.
- Touch targets are at least 48dp. Give icon-only buttons a `contentDescription`. Selectable cards use `selectable(role = Role.RadioButton)`.

## Redesign (complete)

The mockup is at https://claude.ai/artifact/LXAU9sp4q3WVEF18i7FDXH (Reminders, New reminder, Friends and Settings, in light and dark).

- **Stage 1 (done):** the theme (colours, Roboto Flex, shapes, expressive motion), saved Colours and Appearance settings, the Settings tab, and a 3-tab bottom bar.
- **Stage 2 (done): Reminders and New reminder.** Shared Expressive pieces (`DecorShape`, `TonalIconButton`, `PolygonAvatar`) live in `ui/Components.kt`. The Next up reminder isn't repeated in the sections (its card has a tick button), and sharing is capped at 4 friends in the editor.
  - *Reminders:* a greeting ("Good morning, <name>") above the big "Bear In Mind" title, with the bear (`R.drawable.ic_bear`) in a `MaterialShapes.Sunny` badge. Then a summary line ("2 today · 1 overdue"). Then a honey **"Next up" hero card** for the next reminder: a time-until label, the title, the day and time, and a "With Alex" chip if it's shared. Then Overdue (in error colour), Today and Coming up sections. Rows are `surfaceContainerLow` with a 24dp radius: a checkbox, the title, a subtitle (day, plus "From X" or "Shared with X"), and the time in primary on the right. "Show done (n)" sits at the bottom. The large brown "New reminder" FAB stays. Drop the top app bar.
  - *New reminder:* a back button in a tonal circle and the title. A big filled text field ("Remind me to…"). Quick-pick chips: "In 1 hour", "Tonight 19:00", "Tomorrow 09:00", "Sat 10:00", which set the date and time. Two big tappable cards: the date (tertiaryContainer) and the time (primaryContainer, large tabular figures), which open the existing date and time pickers. "Share with": friend tiles with polygon avatars that toggle sharing, only when creating a reminder, since members can't change afterwards. A full-width "Save reminder" pill at the bottom. Keep the existing behaviour: one friend is preselected by default, past times are blocked, and editing an existing reminder resets `done`.
- **Stage 3 (done): Friends.** Sent requests are listed under "Your friends" as "Request sent · waiting"; each row's ⋮ menu removes the friend or cancels the request. The shared count is the friend's reminders that aren't done. The friend code in a primaryContainer hero card with Share and Copy, an add-by-code field with a square add button, a Requests card (tertiaryContainer) with Accept and Decline, and "Your friends" rows with polygon avatars and a count of shared reminders.

Build each stage, run `assembleDebug` until it's clean, then let the owner test on his phone before committing.

## Gotchas

- Android Studio's pre-commit "Analyze code" step hangs on this machine, so commit from the terminal.
- `npm install` in `worker/` reports vulnerabilities in wrangler's dependencies. They're local tooling only, so don't run `npm audit fix --force`.
- Never commit `app/google-services.json`, `local.properties` or `worker/service-account*.json` (all are git-ignored).
- workers.dev URLs: test the Worker with `npx wrangler tail` while saving a shared reminder (expect `POST /notify` 200). A 401 means the project ID or token is wrong; a 500 means a secret or the token exchange is wrong.
