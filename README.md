<p align="center">
  <img src="docs/icon.png" alt="Bear In Mind icon" width="128">
</p>

<h1 align="center">Bear In Mind</h1>

<p align="center">Shared reminders for Android. Set a reminder once, and you and your friends all get notified.</p>

---

You and your friends add each other with a friend code. When you create a reminder, you can share it with
any of them. If you set "Book an eye test, tomorrow 09:00" and share it with your partner, both phones get
a notification at 9. If either of you ticks it off, it's done on both phones.

## Install

Download the latest APK from [Releases](https://github.com/KlakCodes/bear-in-mind/releases) on your phone
and open it (Android 8.0 or newer). New versions install over the old one, and you stay signed in.

The current version is **0.3.0 (alpha)**, which brings the Material 3 Expressive redesign.

## Features

- **Google sign-in**: no passwords to set up.
- **Friends by code**: everyone gets a 6-character code to share. Requests must be accepted.
- **Shared reminders**: share with up to 4 friends. Anyone it's shared with can edit it, tick it off or
  delete it, and everyone sees the change.
- **On-time notifications**: each phone schedules its own notification, so it still appears at 9 with no
  signal at 9. Tap **Done** on the notification to tick it off for everyone.
- **Works offline**: changes made without a connection sync when you're back online.
- **Free to run**: Firebase Spark plan + Cloudflare Workers Free. No card needed for either.

### The app

- **Reminders**: a "Next up" card for your next reminder (tick it off right there), then Overdue, Today
  and Coming up sections.
- **New reminder**: quick picks (In 1 hour, Tonight 19:00, Tomorrow 09:00, Sat 10:00), big date and time
  cards, and friend tiles to choose who to share with.
- **Friends**: your code with Share and Copy, add a friend by their code, accept or decline requests, and
  see how many reminders you share with each friend.
- **Settings**: the Bear In Mind colours (brown, honey and green, from the icon) or your wallpaper colours
  on Android 12+, and light, dark or system appearance.

Built with Kotlin · Jetpack Compose (Material 3 Expressive, Roboto Flex) · Firebase Auth, Firestore and
Cloud Messaging · WorkManager · AlarmManager · DataStore · a Cloudflare Worker (TypeScript).

## How it works

```
 Your phone                         Firebase (free)                 Friend's phone
 ──────────                         ───────────────                 ──────────────
 1. Save reminder ───────────────►  Firestore: reminders/{id}
 2. "I changed {id}" ──► Cloudflare Worker
                         checks you're a member, then
                         sends a silent "sync" push via FCM ──────► 3. Fetches reminders and
                                                                       schedules a notification
 4. 09:00 → notification                                            4. 09:00 → notification
```

- **Each phone schedules its own notification** using Android's exact timers (`AlarmManager`). Nothing
  needs to arrive from a server at 9:00. These are normal notifications with your usual sound and
  vibration, not a ringing alarm.
- **The push only says "something changed"**. No reminder text goes through Google's push service.
- **Safety net:** the app also syncs every ~15 minutes and after a reboot. If the Worker isn't set up or
  a push gets lost, changes still reach other phones within about 15 minutes.
- **Firestore security rules** make sure you can only read reminders you're in, and can only share with
  people who've accepted your friend request.

## Setting up your own copy

Bear In Mind needs its own Firebase project, so if you clone this repo you'll set up your own (free).
Allow about 30 minutes. You need Android Studio, a Google account and, for instant syncing, a free
Cloudflare account.

### 1. Open the project

1. Clone the repo, then in Android Studio choose **File → Open** and pick the `bear-in-mind` folder.
2. The project uses Gradle 9.6 and Android Gradle Plugin 9.4. Android Studio's bundled JDK works, so
   keep the default if it asks which **Gradle JVM** to use.
3. If you're publishing your own version, change `applicationId` in `app/build.gradle.kts` to your own
   (e.g. `com.yourname.bearinmind`). Leave `namespace` as it is, because it has to match the code's package.

### 2. Get your SHA-1 fingerprint

Google sign-in only works if Firebase knows the key your app is signed with. In Android Studio's
**Terminal**:

**Windows (PowerShell):**
```powershell
keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
```
If `keytool` isn't recognised, use the copy that comes with Android Studio:
```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
```

**macOS / Linux:**
```bash
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android
```

Copy the value on the line starting `SHA1:`. Each computer has its own debug key, so add a fingerprint
for every computer you build on.

### 3. Create the Firebase project (no card needed)

1. Go to [console.firebase.google.com](https://console.firebase.google.com) → **Create a project**.
   You can turn Google Analytics off. Stay on the free **Spark** plan.
2. **Authentication:** open **Authentication** from the sidebar. If you can't find it, replace the end
   of the console's address with `/authentication`. Click **Get started → Sign-in method → Google →
   Enable**. Set the public-facing name to **Bear In Mind**, pick a support email, and save.
3. **Firestore:** open **Firestore Database** (or go to `/firestore`) → **Create database**. Choose a
   location near you (`europe-west2` is London) and **production mode**.
4. **Rules:** in Firestore's **Rules** tab, replace everything with the contents of
   [`firebase/firestore.rules`](firebase/firestore.rules) and click **Publish**.

### 4. Register the Android app

1. **⚙ Project settings → General → Your apps → Add app → Android.**
   - Package name: your `applicationId` (`com.klakcodes.bearinmind` in this repo).
   - Debug signing certificate SHA-1: the fingerprint from step 2.
2. Download **`google-services.json`** and put it in the `app/` folder. It's in `.gitignore`, so it won't
   be committed.

> **Order matters.** Enable Google sign-in and add the SHA-1 **before** downloading
> `google-services.json`. If you change either afterwards, download the file again. A correct file has
> an `oauth_client` entry with `"client_type": 1` and your certificate hash.

### 5. Build and install

1. Let Gradle sync, connect your phone with USB debugging on, and press **Run ▶**.
2. For a second phone, run it from the same computer, or share the APK
   (**Build → Build App Bundle(s)/APK(s) → Build APK(s)**).
3. On each phone: sign in, allow notifications, then open **Friends**. One person shares their code,
   the other adds it, and the first accepts.

At this point the app works fully. Changes reach other phones within about 15 minutes. The Worker makes
that instant.

### 6. Deploy the Cloudflare Worker (optional: instant syncing)

1. In Firebase: **Project settings → Service accounts → Generate new private key**. This downloads a JSON
   file. **Treat it like a password and never commit it.** It gives full access to your Firebase project.
   Save it as `worker/service-account.json`, which `.gitignore` excludes.
2. In `worker/wrangler.jsonc`, set `FIREBASE_PROJECT_ID` to your project ID (`project_id` in the JSON).
3. From the `worker/` folder:
   ```bash
   npm install
   npx wrangler login
   npx wrangler deploy
   node -e "process.stdout.write(require('./service-account.json').client_email)" | npx wrangler secret put FIREBASE_CLIENT_EMAIL
   node -e "process.stdout.write(require('./service-account.json').private_key)"  | npx wrangler secret put FIREBASE_PRIVATE_KEY
   ```
   `deploy` prints your Worker's address, e.g. `https://bear-in-mind-notify.<you>.workers.dev`.
4. Delete `service-account.json` now that the secrets are stored in Cloudflare.
5. Put the address in `gradle.properties`:
   ```
   bearinmind.notifyUrl=https://bear-in-mind-notify.<you>.workers.dev
   ```
   Then rebuild and reinstall on every phone.

**Test it:** create a reminder for two minutes from now and share it. It should appear on the other
phone within seconds. Watch requests live with `npx wrangler tail`.

## Troubleshooting

| Problem | Fix |
|---|---|
| **You pick a Google account and nothing happens** | Firebase doesn't have your SHA-1. Add it under **Project settings → Your apps → Add fingerprint**, download `google-services.json` again, and rebuild. |
| **"Developer console is not set up correctly"** | Same as above, or `google-services.json` was downloaded before Google sign-in was enabled. |
| **"No matching client found for package name"** | `applicationId` in `app/build.gradle.kts` doesn't match the package registered in Firebase. |
| **Reminders arrive late on Samsung, Xiaomi, OnePlus etc.** | These phones restrict background apps. **Settings → Apps → Bear In Mind → Battery → Unrestricted**. |
| **The other phone only updates every ~15 minutes** | The Worker isn't set up yet, or `bearinmind.notifyUrl` is empty. Run `npx wrangler tail` while saving a reminder: a `401` means the project ID in `wrangler.jsonc` is wrong, and a `500` usually means the secrets weren't set. |

## Free tier usage

| Service | Free allowance | What two people use |
|---|---|---|
| Firestore | 50K reads and 20K writes a day, 1 GiB storage | A few hundred reads a day |
| Firebase Auth | 50K monthly users | 2 |
| Cloud Messaging | Free | A few pushes a day |
| Cloudflare Workers | 100K requests a day | A few requests a day |

Neither service has card details, so neither can charge you. Going over a limit just makes requests
fail until the next day.

## Project layout

```
app/src/main/java/com/example/bearinmind/
├── BearInMindApp.kt             Application + hand-rolled dependency container (Graph)
├── MainActivity.kt
├── data/
│   ├── Models.kt                Reminder, Profile, Friend, FriendsState
│   ├── BearInMindRepository.kt  All Firestore/Auth/FCM code + calls to the Worker
│   └── SettingsRepository.kt    Colours and Appearance settings (DataStore)
├── alarms/
│   ├── ReminderScheduler.kt     Keeps this phone's scheduled notifications in line with Firestore
│   ├── Notifications.kt         Notification channel + reminder notification with a "Done" button
│   └── Receivers.kt             Reminder due / "Done" tapped
├── sync/Sync.kt                 WorkManager sync, FCM service, boot receiver
└── ui/                          Compose screens (Reminders, Editor, Friends, Settings) + MainViewModel
    ├── Components.kt            Shared Expressive pieces: polygon shapes, avatars, tonal buttons
    └── theme/                   Colours, Roboto Flex type, shapes, MaterialExpressiveTheme
firebase/firestore.rules         Security rules
worker/src/index.ts              Cloudflare Worker
```

### Firestore data

| Collection | Fields | Who can read |
|---|---|---|
| `users/{uid}` | name, email, friendCode, devices {installId: FCM token} | Only that user |
| `friendCodes/{code}` | uid, name | Anyone signed in (one code at a time) |
| `friendships/{uidA_uidB}` | members, requestedBy, status, names | The two people |
| `reminders/{id}` | title, dueAt, createdBy, createdByName, members, done, deleted | Its members |

### Design notes

- **Why a Cloudflare Worker and not Firebase Cloud Functions?** Cloud Functions need the paid Blaze plan.
  The Worker does the same job for free.
- **Why does deleting only set `deleted: true`?** The Worker reads the reminder to find out whose phones
  to push to. If the document were gone, it couldn't tell them to cancel the notification.
- **Why can't you change who a reminder is shared with?** If you removed someone, they'd lose access to
  the reminder before their phone heard about it, and they'd still be notified.
- **Missed reminders:** if a phone hears about a reminder up to an hour late (it was off or offline), it
  notifies straight away. Anything older is skipped.

## Roadmap

- [ ] Repeating reminders (daily, weekly, yearly birthdays)
- [ ] Snooze button on the notification
- [ ] A "Sam shared a reminder with you" notification when a new one arrives
- [ ] Location reminders ("when I get to Tesco")
- [ ] Clean up old done reminders automatically

## License

[MIT](LICENSE) © 2026 KlakCodes
