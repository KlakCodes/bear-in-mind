# Bear In Mind

Shared reminders for Android. You and your friends add each other with a friend code. When you create
a reminder, you can share it with any of them. If you set "Book an eye test, tomorrow 09:00" and share
it with your girlfriend, both phones go off at 9. If either of you ticks it off, it's done on both phones.

Stack: Kotlin · Jetpack Compose (Material 3) · Firebase Auth + Firestore + Cloud Messaging · WorkManager ·
AlarmManager · a Cloudflare Worker (TypeScript). **Running cost: £0** (Firebase Spark plan + Cloudflare
Workers Free).

## How it works

```
 Your phone                         Firebase (free)                 Her phone
 ──────────                         ───────────────                 ─────────
 1. Save reminder ───────────────►  Firestore: reminders/{id}
 2. "I changed {id}" ──► Cloudflare Worker
                         checks you're a member, then
                         sends a silent "sync" push via FCM ──────► 3. Fetches reminders and
                                                                       sets an alarm for 09:00
 4. 09:00 alarm → notification                                      4. 09:00 alarm → notification
```

- **Every phone sets its own alarms** (`AlarmManager` exact alarms). The reminder fires at 9 even with
  no signal at 9.
- **The push only says "something changed"**. No reminder text goes through Google's push service.
- **Safety net:** WorkManager syncs every ~15 minutes, and again after a reboot. If the Worker isn't set
  up or a push gets lost, changes still reach the other phone within about 15 minutes.
- **Firestore security rules** make sure you can only read reminders you're in, and only share reminders
  with people who've accepted your friend request.

## Setup

You need Android Studio, a Google account and a free Cloudflare account. Allow about 30 minutes.

### 1. Create the Firebase project (no card needed)

1. Go to [console.firebase.google.com](https://console.firebase.google.com) → **Create a project**. Call it
   anything (e.g. `bear-in-mind`). You can turn Google Analytics off. Stay on the free **Spark** plan.
2. **Build → Authentication → Get started → Sign-in method → Google → Enable**. Pick a support email
   and save.
3. **Build → Firestore Database → Create database**. Choose a location near you (`europe-west2` is
   London) and **production mode**.
4. Open the **Rules** tab. Replace everything with the contents of [`firebase/firestore.rules`](firebase/firestore.rules)
   and click **Publish**.

### 2. Register the Android app

1. Find your debug key's SHA-1 fingerprint. In Android Studio's terminal, from this folder:
   ```
   ./gradlew signingReport
   ```
   (Before `google-services.json` exists this fails. Use this instead:
   `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`.
   On Windows, the keystore is in `%USERPROFILE%\.android\`.)
2. In Firebase: **Project settings (⚙) → General → Your apps → Add app → Android**.
   - Package name: `com.example.bearinmind`
   - Debug signing certificate SHA-1: the fingerprint from step 1. **Google sign-in won't work without it.**
3. Download `google-services.json` and put it in the `app/` folder.

> Enable Google sign-in (step 1.2) **before** you download `google-services.json`. If you did it in the
> other order, download the file again. It needs the web client ID that Google sign-in adds.

### 3. Build and install on both phones

1. Open the `BearInMind` folder in Android Studio and let Gradle sync. Studio may offer to upgrade AGP,
   Kotlin or library versions. Accepting is fine.
2. Connect a phone with USB debugging on and press **Run**. Do the same for the second phone, or
   share the APK (**Build → Build App Bundle(s)/APK(s) → Build APK(s)**) and install it on the other phone.
   Build both installs from the same computer, so they're signed with the same debug key.
3. On each phone: sign in, allow notifications, then go to **Friends**. One of you shares their code and
   the other adds it. Accept the request.

The app now works fully. Changes reach the other phone within about 15 minutes. The Worker makes that
instant.

### 4. Deploy the Cloudflare Worker (instant syncing)

1. In Firebase: **Project settings → Service accounts → Generate new private key**. This downloads a JSON
   file. **Treat it like a password.** It gives full access to your Firebase project. Save it as
   `worker/service-account.json` for the next steps (git ignores it).
2. In `worker/wrangler.jsonc`, set `FIREBASE_PROJECT_ID` to your project ID (it's in the JSON file as
   `project_id`).
3. From the `worker/` folder:
   ```
   npm install
   npx wrangler login
   npx wrangler deploy
   node -e "process.stdout.write(require('./service-account.json').client_email)" | npx wrangler secret put FIREBASE_CLIENT_EMAIL
   node -e "process.stdout.write(require('./service-account.json').private_key)"  | npx wrangler secret put FIREBASE_PRIVATE_KEY
   ```
   `deploy` prints your Worker's address, like `https://bear-in-mind-notify.<you>.workers.dev`.
4. Delete `service-account.json` now that the secrets are stored in Cloudflare.
5. Put the Worker address in `gradle.properties`:
   ```
   bearinmind.notifyUrl=https://bear-in-mind-notify.<you>.workers.dev
   ```
   Then rebuild and reinstall on both phones.

**Test it:** create a reminder for two minutes from now and share it. The other phone should show it in
the list within a few seconds, and both phones should go off on time. You can watch requests live with
`npx wrangler tail`.

## Free tier usage

| Service | Free allowance | What two people use |
|---|---|---|
| Firestore | 50K reads, 20K writes a day, 1 GiB storage | A few hundred reads a day |
| Firebase Auth | 50K monthly users | 2 |
| Cloud Messaging | Free, no limit | A few pushes a day |
| Cloudflare Workers | 100K requests a day, 10 ms CPU each | A few requests a day |

Neither service has your card details, so neither can charge you. If you somehow went over, requests
would just fail until the next day.

## Troubleshooting

- **Sign-in fails ("developer console is not set up correctly", or nothing happens):** the SHA-1 in
  Firebase doesn't match the key the app was built with, or `google-services.json` was downloaded before
  Google sign-in was enabled.
- **Reminders arrive late on Samsung, Xiaomi, OnePlus etc.:** these phones restrict background apps.
  Go to **Settings → Apps → Bear In Mind → Battery** and choose **Unrestricted**.
- **The other phone only updates every 15 minutes:** check `bearinmind.notifyUrl` is set and rebuild. Then
  watch `npx wrangler tail` while saving a reminder. A `401` means the project ID in `wrangler.jsonc` is
  wrong. A `500` usually means the secrets weren't set.
- **Exact alarms:** Android 13+ grants them to reminder apps automatically. If you've turned them off in
  settings, reminders still fire but may be a few minutes late.

## Project layout

```
app/src/main/java/com/example/bearinmind/
├── BearInMindApp.kt           Application + hand-rolled dependency container (Graph)
├── MainActivity.kt
├── data/
│   ├── Models.kt              Reminder, Profile, Friend
│   └── BearInMindRepository.kt  All Firestore/Auth/FCM code + calls to the Worker
├── alarms/
│   ├── ReminderScheduler.kt   Keeps this phone's alarms in line with Firestore
│   ├── Notifications.kt       Notification channel + reminder notification with a "Done" button
│   └── Receivers.kt           Alarm fired / "Done" tapped
├── sync/Sync.kt               WorkManager sync, FCM service, boot receiver
└── ui/                        Compose screens + MainViewModel
firebase/firestore.rules       Security rules
worker/src/index.ts            Cloudflare Worker
```

### Firestore data

| Collection | Fields | Who can read |
|---|---|---|
| `users/{uid}` | name, email, friendCode, devices {installId: FCM token} | Only that user |
| `friendCodes/{code}` | uid, name | Anyone signed in (one at a time) |
| `friendships/{uidA_uidB}` | members, requestedBy, status, names | The two people |
| `reminders/{id}` | title, dueAt, createdBy, createdByName, members, done, deleted | Its members |

### Design notes

- **Why the Worker and not Firebase Cloud Functions?** Cloud Functions need the paid Blaze plan.
  The Worker does the same job for free.
- **Why does deleting only set `deleted: true`?** The Worker reads the reminder to find out whose phones to
  push to. If the document were gone, it couldn't tell them to cancel the alarm.
- **Why are members fixed after creation?** If you removed someone, they'd lose access to the reminder
  before their phone heard about it, and their alarm would still go off.
- **Missed reminders:** if a phone hears about a reminder up to an hour late (it was off, or offline),
  it notifies straight away. Anything older is skipped.

## Ideas for next steps

- Repeating reminders (daily, weekly, yearly birthdays).
- Snooze button on the notification.
- A "Sam shared a reminder with you" notification when a new one arrives.
- Location reminders ("when I get to Tesco").
- Clean up old done reminders automatically.
