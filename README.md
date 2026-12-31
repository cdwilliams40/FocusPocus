# Focus Pocus

[![CI](https://github.com/cdwilliams40/FocusPocus/actions/workflows/ci.yml/badge.svg)](https://github.com/cdwilliams40/FocusPocus/actions/workflows/ci.yml)

A focus app for Android built on three ideas: your most distracting apps share one slowly refilling **time bank**, and you choose how many minutes to spend before one opens; **focus sessions** block whole lists of apps, started by hand, on a schedule, or with an NFC tag; and **points**, earned for focusing, buy extra time when you really need it.

## Features

### Limited Apps and the Time Bank
- Put your worst distractions on the limited list. A limited app is **closed by default**, not just during focus sessions
- Opening one asks how long you need: 2, 5, 10, 15 or 30 minutes, after a three-second pause so muscle memory can't answer for you. The minutes come out of the time bank
- Every limited app draws from **the same time bank**, so hopping to the next app when one runs out spends the same time
- The time bank holds 30 minutes by default and **refills on its own** (one minute every 20 by default); there is no midnight reset to binge against. Refill can also pause during **quiet hours** or until you have finished a focus session that day
- When the minutes run out the app simply closes; a message warns you a minute before
- **Close** ends an open app's time early and returns the unused minutes
- After you use an app it **rests for as long as you used it**: ten minutes open means ten minutes before you can open it again. Closing it early shortens the rest
- **Groups** of limited apps rest together, so switching between similar apps doesn't skip the rest. A group can also cost more or less time (25% to 200%)
- The question screen shows how often you opened the app today, and can offer a **replacement app** ("Open Kindle instead") first
- When you are out of time, the screen says when there will be enough again and offers to add time for points
- **Removing an app from the list waits 24 hours**, and loosening the time bank's size or refill does too; adding apps and tightening are instant

### Movement Goal (Garmin)
- Set a daily goal of steps **or** workout minutes (6,000 steps or 20 minutes by default). Until you meet it, the time bank refills at **half speed**, or not at all if you choose
- Read from your own Garmin account with a [personal API key](https://developer.garmin.com/gc-developer-program/personal/personal-api) you add in Settings. The key is stored encrypted on the phone and never goes into a backup. Workouts typed in by hand don't count
- Making the goal harder is instant; making it easier or turning it off waits 24 hours. Three **rest days** a month, chosen by the day before
- The Goals tab shows today's steps and workout minutes against the goal and the last seven days. The **Movement** page adds the streak, averages, charts for 7 days or 4 weeks, and your workouts
- Included in release builds through `garminGoal=true` in `gradle.properties`. Garmin's Personal API is for a person's own data, not for apps serving many users, so set it to `false` before a wide public release

### Learning Goal
- Set a number of minutes a day (15 by default) in apps you choose, such as Babbel. Until you reach it, the time bank refills at **half speed**, or not at all if you choose; with the movement goal unmet too, it is still half speed
- Counted from the phone's own usage access, so it works with any app. It measures time with the app open, not lessons finished; a limited app can't be chosen
- Separate from **Productive apps**, which earn points. If you spend time in a productive app that isn't part of the goal, or one you added is still waiting out its 24 hours, the goal's card says so
- The same 24-hour rule and rest days as the movement goal, with its own streak and charts

### Daily Devotional
- Note what you read each day, with optional notes. A day with an entry is a day done; you can fill in or change an earlier day
- A **journal** of every entry, newest first, that you can search. It is kept until you delete it, and never leaves the phone except in a backup file you make
- It has a streak but doesn't affect the time bank
- Optional **Devotional before apps**: from 4 in the morning until noon, limited apps stay closed until today's entry is written. Home and the block screen say so, with a button that opens the journal. Any entry will do and it can be turned off at once, so it's a nudge, not a lock

### Reminders
- Each goal's page can set one daily **reminder** at a time you pick. It only comes if the goal is still open, and goes away once it's met; the movement one checks Garmin first and says how many steps are left
- Tapping it opens the goal's page, or the learning app itself when the goal has just one

### Weekly Review
- Opens every Sunday: how each goal went, time in limited apps against the week before, focus time, and last week's plan
- One question, **what will you change this coming week?** The answer stays on the Goals tab all week and comes back in the next review. A Sunday reminder is optional

### Home Screen Widget
- The time left and today's goals as rings that fill up, in the app's colors. Tap a goal to open its page
- Resize it: from the ring alone, through ring and goal badges at two cells by two, to every goal with its figures

### Focus Sessions
- **Block lists** either block the apps you pick or allow only those; optionally add newly installed apps automatically
- **Timed or open-ended** sessions from the Focus tab, with breaks and optional **automatic breaks (Pomodoro)**
- **Schedules** start sessions on set days and times, with an exact-alarm backstop so they start and end on time; a schedule can require an **NFC tag** to end, and a day can be skipped with 24 hours' notice
- **NFC tags** each have their own setup (block lists, length, breaks). Scan one to start its session; scan it again to end it. By default **only that tag can end its session**
- **NFC lock**: optionally end sessions only with a tag, and block the phone's Settings during a session
- Live countdown notification, Do Not Disturb while focusing, a hidden stop button option, and a rare emergency stop

### Points
Every number lives in one place (`ManaRules.kt`) and the app shows the same rules on the Points page:

| Earn | |
|---|---|
| Timed focus session | 1 per minute, up to 240 a day |
| Scheduled session, or an NFC session with no length | 30 once a day, after an hour |
| Time in a **productive app** you choose, or in a limited app's replacement | 2 per minute, up to 120 a day |
| Opening the replacement from a block screen | 10, the first 3 times a day |
| Daily challenges (two a day) / weekly challenge | 40–60 each / 150–200 |

| Spend | |
|---|---|
| Add 5 minutes to the time bank | 75, doubling each time that day |
| One extra break in a session | 50 |

Challenges include focusing in timed sessions, starting one by hand, keeping limited apps under a number of minutes, time in productive apps, and choosing replacements.

### Insights
One switch (today, 7 days, 30 days) for every section: minutes used in limited apps, app opens, focus minutes by source (by hand, schedules, NFC tags) with blocked attempts and session history, points earned by source and spent, your streak, and screen time. Tap any bar to read its day.

### Permissions Check
- Settings → Permissions answers "am I actually protected right now?": accessibility service alive, usage access granted, notifications allowed, battery optimization exempted, each with a one-tap fix

### Backup & Restore
- Export block lists, limited apps, schedules, NFC tags, productive apps, history, the devotional journal and settings to a JSON file (not encrypted); restore on a reinstall or a new phone
- Optionally back up automatically to a folder you choose, daily or weekly
- Running sessions, open limited apps and the time bank's level stay on the device
- A restore can't be used to break a commitment: it's refused during a focus session, it can add limited apps but only queues the removal of ones it leaves out, and it can't loosen the time bank without the usual 24 hours
- Backups from older versions restore through the same migration an upgrade runs

### Strict Mode (Device Owner)
- Optionally provision Focus Pocus as the Android *device owner* for OS-level enforcement
- Blocked apps are **suspended** during focus sessions: their launcher icons gray out and the system refuses to open them, with no race against the accessibility service
- **Limited apps stay grayed out around the clock**, suspended (and absent from launcher suggestions) until you open them from Home, for exactly the minutes you chose
- Focus Pocus cannot be uninstalled while it holds device-owner status, so a moment of weakness can't undo your setup
- Fully reversible from Settings (but never mid-session), and turning it off must be **requested 24 hours in advance**

Provisioning requires a one-time `adb` command from a computer (the same steps are shown in-app under Settings → Strict mode, with a tap-to-copy command):

1. Temporarily remove **all** accounts from the phone (Settings → Passwords & accounts). Every account can be added back as soon as setup is done.
2. Enable USB debugging (Settings → Developer options) and connect the phone to a computer with `adb`.
3. Run:

   ```bash
   adb shell dpm set-device-owner com.infinicada.focuspocus/.FocusDeviceAdminReceiver
   ```

Then enable **Gray out blocked apps** in Settings → Strict mode (**Gray out limited apps** rides on the same switch and is on by default). The accessibility service stays the fallback; suspension is layered on top.

> **⚠️ Uninstall protection and Android Studio builds:** apps deployed with Android Studio's *Run* button are flagged **test-only**, and Android deliberately allows removing a test-only device owner — so FocusPocus *can* still be uninstalled in that setup, strict mode or not. For real uninstall protection, install a normal build instead: `./gradlew assembleDebug && adb install app/build/outputs/apk/debug/app-debug.apk` (or a release build). The app shows a warning in Settings → Strict mode when it detects a test-only install.

<details>
<summary><strong>Troubleshooting: "Not allowed to set the device owner because there are already some accounts on the device"</strong></summary>

Android refuses to set a device owner while *any* account is registered — including hidden ones that never appear in Settings. Apps like Instagram, WhatsApp, and Signal register accounts of their own, and OEM accounts (Samsung, Xiaomi, …) live outside the Google account list. To see what's actually left:

```bash
adb shell dumpsys account   # each "Account {name=..., type=...}" names the owning app
adb shell pm list users     # extra users and work profiles count too
```

Uninstall (or clear the storage of) each app that still owns an account, remove extra users with `adb shell pm remove-user <id>`, reboot, and run the `set-device-owner` command again. As a last resort, a factory reset with every sign-in step skipped gives a clean slate. Nothing is lost permanently: once strict mode is active, all accounts and apps can be restored — the no-accounts rule only applies at the moment of provisioning.

</details>

## Requirements

- Android 10.0 (API 29) or higher
- NFC-capable device (optional, for NFC tag features)

## Permissions

Focus Pocus requires the following permissions:

| Permission | Purpose |
|------------|---------|
| **Accessibility Service** | Detect when you open apps and redirect from blocked apps |
| **Usage Stats** | Count time in productive apps (points) and show screen time in Insights |
| **Internet** | Send crash reports if you agree to them, and read your steps and workouts from Garmin if you connect it |
| **NFC** | Read NFC tags for NFC tag features |
| **Notifications** | Show notifications for schedules and breaks, plus the live countdown while a session is active |
| **Do Not Disturb Access** | Mute notifications during focus sessions |
| **Device Owner** (optional) | Suspend blocked apps system-wide and block uninstall in strict mode |

## Installation

### From Source
1. Clone this repository
2. Open in Android Studio
3. Build and run on your device

```bash
git clone https://github.com/cdwilliams40/FocusPocus.git
cd FocusPocus
./gradlew assembleDebug
```

## Setup

On first launch, a guided setup lets you choose your first limited apps and walks you through the permissions (accessibility, Do Not Disturb access, usage access, and optional crash reports, which stay off unless you turn them on). You then land on Home. From there:

1. **Create a block list** on the Focus tab, then start a session there.
2. **Add a schedule** for sessions that should start on their own, and **add an NFC tag** if you want one to end it, or to start and end its own session.
3. **Choose productive apps** (Focus → Productive apps) so time in them earns points.

## Usage

The app has four tabs, with your points and Settings in the top bar.

### Home
- The time bank: what's left, when it's full again, minutes used today, and a button to add time for points
- Which of today's **goals** are still to do
- Your **limited apps**, each with an **Open** or **Close** button. Open ones come first, then the most opened; apps the running focus session blocks are dimmed
- **Edit** to add apps, set replacements, make groups, or remove apps (24 hours)
- Today's **challenges**

### Focus
- Pick a length, what to block, and whether breaks are allowed, then tap **Start focusing**; take or end breaks while a session runs
- While a session needs an NFC tag to end, the stop button shows **Locked**

- **Your setup**, below the session: **Block lists**, **Schedules**, **NFC tags** and **Productive apps**

### Goals
- A card for each daily goal you use (**Movement**, **Learning**, **Devotional**) with today and the last seven days; tap one for its page. Goals you don't use yet are listed below, ready to set up
- The **weekly review**, and the plan you made in it

### Insights
- See [Insights](#insights) above

### Settings
- One page each for permissions (with the blocking log and a diagnostics report you can read, then share), the time bank, the movement goal, the learning goal, the devotional, focus sessions (breaks, emergency stop, Do Not Disturb, NFC lock), points and challenges, strict mode, appearance (three color themes, dark by default), backup, and privacy

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose with Material 3 (three color themes, each dark and light, dark by default)
- **Min SDK**: 29 (Android 10)
- **Target SDK**: 37
- **Architecture**: Single activity, Compose UI with ViewModels, repository-based data layer on SharedPreferences, versioned migrations (`Migrations.kt`)
- **Libraries**: kotlinx.serialization, Firebase Crashlytics

## Project Structure

```
app/src/main/java/com/infinicada/focuspocus/
├── MainActivity.kt                    # Single activity; NFC tag reading
├── FocusPocusApplication.kt           # Initialization; runs Migrations
├── MyAccessibilityService.kt          # Enforcement: sessions, the time bank, timers, breaks
├── OverlayActivity.kt                 # The blocked, "how long?" and "out of time" screens
├── SessionManager.kt, SessionRecorder.kt  # Session state and history
├── Progression.kt, ManaRules.kt, TrialEngine.kt  # Points, their rules, and challenges
├── Learning.kt                        # Learning goal: minutes in chosen apps
├── Devotional.kt                      # Devotional journal and streak
├── GoalReminders.kt, GoalsToday.kt    # Daily reminders; which goals are still open
├── WeeklyReview.kt                    # The plan made in each Sunday's review
├── TodayWidget.kt, TodayWidgetViews.kt # Home Screen widget; how it is drawn at each size
├── ProductiveApps.kt                  # Productive apps that earn points
├── Migrations.kt                      # Stored-data schema steps
├── BackupCodec.kt                     # Backup export / import
├── DeviceOwnerManager.kt              # Strict mode
├── handler/TriggerHandler.kt          # What an NFC tap means
├── limit/                             # ManaWell, WellApps, WellGroups, PactManager, DailyHistory
├── movement/                          # Movement goal: Garmin client, key storage, sync
├── insights/InsightsReport.kt         # Every Insights figure, from stored history
├── data/, model/, navigation/, viewmodel/
└── ui/                                # Theme, components, and screens
```

The code keeps its original names (`ManaWell`, `Talisman`, …); [`docs/DESIGN.md`](docs/DESIGN.md) lists what each is called on screen, along with the design notes.

## Building

```bash
# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Run tests
./gradlew test
```

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## License

This project is licensed under the MIT License.

## Acknowledgments

- Built with [Jetpack Compose](https://developer.android.com/jetpack/compose)
- Material Design 3 components from [Material Components Android](https://github.com/material-components/material-components-android)

## Releasing

Merging a PR to `master` that raises `versionCode` in `app/build.gradle.kts` publishes a signed bundle to the Play **closed testing (alpha)** track (`.github/workflows/release.yml`), tags the commit `vX.Y.Z`, and keeps the bundle and R8 mapping as a workflow artifact. The Play "What's new" text comes from `distribution/whatsnew/whatsnew-en-US` (500 characters max). Promote a build to production from Play Console. The Actions tab's "Run workflow" button (from `master` only) publishes `master`'s current `versionCode`. Play refuses a `versionCode` it has already received, so this is for retrying a run that failed before the upload, not for republishing. To use a key alias other than `upload`, set the `UPLOAD_KEY_ALIAS` repository variable.
