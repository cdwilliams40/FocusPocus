# Focus Pocus design

How the app is put together as of 2.0, and why. This replaces the earlier
plan documents (`ROADMAP.md`, `PROGRESSION_PLAN.md`, `PACTS_FIRST_UI_PLAN.md`,
`MANA_WELL_PLAN.md`, `SIMPLIFICATION_PLAN.md`); git history has them.

## Names

The screens use plain words. The code, stored data and the rest of this
document keep the original names, because renaming stored keys would need a
migration for no gain. String resource names follow the code.

| In code and here | On screen |
|---|---|
| Mana Well, Well | Time bank |
| Well tab / Well app | Home / Limited app |
| Pact; end a pact | "Open, 9 min left"; Close |
| Channel or pour mana | Add time |
| Substitute | Replacement app |
| Mana / trial | Points / challenge |
| Spellbook | "Your setup" on the Focus tab |
| Enchantment, blocker | Block list |
| Banish / shield | Block these apps / Allow only these apps |
| Ritual | Schedule |
| Talisman | NFC tag |
| Cast / dispel | Start focusing / End session |
| Warden Mode | Strict mode |
| Protection Health | Permissions |

## Look

- Dark unless the user picks otherwise, launch window included.
- Three color themes (`ColorTheme` in `Color.kt`), each with a dark and a
  light version: slate and sand (the default), olive and gold, navy and sky.
  The roles do the same job in each: primary for things to tap and time left,
  tertiary for points and things that are waiting, error for what needs
  attention. Flat surfaces; no gradients, glows or decorative fonts.
- The pieces are in `ui/components/AppComponents.kt`: `AppCard`, `NavRow`,
  `SwitchRow`, `RadioRow`, `RingGauge`, `IconBadge`, `SectionHeader`. Use
  them before writing a new row.
- One top bar per screen. A page inside a tab gets its title and back arrow
  from `FocusPocusApp`, not a bar of its own.
- Rows must survive French at a large font size: let text wrap, and never
  put two long buttons in a fixed `Row`.

## The three parts

The app does three things, and each has one mechanism.

1. **The Mana Well** is the only always-on limit. One list of Well apps
   draws minutes from one pool that refills slowly on its own.
2. **Focus sessions** block enchantments (app lists) for a while. A session
   starts by hand, from a ritual, or from a talisman tap.
3. **Mana** is the one currency. It is earned by focusing and spent on Well
   minutes and extra breaks, by rules published in the app.

Warden Mode, Protection Health, backup and Insights sit around those three.

## The Mana Well

- A Well app is closed by default. Opening it offers a **pact**: 2, 5, 10, 15
  or 30 minutes (`WellApps.PACT_CHOICES`), trimmed to what the Well holds,
  behind a three-second pause.
- All Well apps share the pool, so hopping between them spends the same
  time. That is the reason the Well replaced per-app allowances.
- A pact that ends, by running out or early, rests the app for as long as it
  was used (`PactManager.cooldownUntil`). There are no fixed seals or friction
  levels: they punished a two-minute check as hard as a long session, and this
  rest grows with the use instead.
- **Well groups** (`WellGroups`) rest together and share a rate, 25 to 200% of
  a pact's length. The rate a pact was paid at is stored with it, so an early
  end refunds at that rate. A higher rate, or joining a group that costs at
  least 100%, applies now; anything looser waits 24 hours. Rests stay on the
  phone; groups travel in a backup, held to the same rule.
- **End pact** refunds the unused part (`WellMath.refundableMillis`).
- Commitments only loosen slowly. Taking an app off the Well, raising the
  capacity or speeding the refill all wait 24 hours and can be called off.
  Adding apps and tightening are instant. A backup restore follows the same
  rule.
- The Well's `enabled` flag is still stored but is always true; migrations
  and restores set it.

Enforcement lives in `MyAccessibilityService.checkWellAndBlock`: a Well app
with no running pact is closed and the pact screen (`OverlayActivity`) is
shown. A one-shot wakeup closes the app the moment its pact ends; the minute
tick is the backstop. Warden Mode greys out Well apps with no running pact.

### The movement goal

The refill gate (`WellRefillGate`) carries a `MovementGoal` next to quiet
hours and morning focus. Time on a day that hasn't met it counts for half in
`WellMath.effectiveRefillElapsedMillis`, or for nothing when strict.

- `movement/MovementSync` asks Garmin's Personal API for today's steps (the
  statistics and the day's summary, whichever is higher), then
  for recorded workouts if the steps aren't enough. It runs from the minute
  tick (every 15 minutes at most), when a Well app is blocked, and from the
  Home and Goals tabs.
- **Unmet until proven.** Offline, a refused key or no key all leave the goal
  unmet, so none of them is a way round it. Once met, it stays met for the day.
- `ManaWell.onMovementGoalMet` settles the level first, so the hours before
  keep their slower refill.
- Terms follow the 24-hour rule one by one: more steps apply now even while
  fewer workout minutes wait. Terms travel in a backup; the met date and rest
  days don't.
- The key and token live in their own preferences file, encrypted under an
  Android keystore key, so `BackupCodec` can't reach them. Exceptions from the
  client carry only a `GarminFailure`, never a request, so crash reports can't
  quote the key.
- `MovementLog` keeps up to 400 days of figures next to the key, so they stay
  out of backups and go when the key does. `runLog` reads the last 28 days from
  Garmin on a new day, every six hours in use, or when asked. A past day is
  judged by the goal it had; days from before the goal, by the current one.
- `BuildConfig.GARMIN_GOAL` is always on in debug builds; `garminGoal` in
  `gradle.properties` decides for release builds (currently on).

### The learning goal

`LearningGoal` sits in the same gate. Either goal unmet halves the refill (not
twice), either strict one stops it, and rest days cover both.

- `Learning.measure` adds up today's foreground time in the chosen packages
  every five minutes, every minute while one of them is in front, and when a
  Well app is blocked. No usage access means unmet, like no Garmin key.
- Adding an app makes the goal easier, so it waits 24 hours; so does a full
  swap, or there would be a moment with no app that counts.

### The devotional

A habit the user reports, so it never touches the Well: a gate that opens by
typing would only teach typing. `DevotionalStore` keeps one entry per day in
its own preferences file, unpruned, and out of diagnostics. Backups carry it
in `journal`; a restore fills in missing days and never replaces an entry.

`DevotionalFirst` optionally holds limited apps back from 04:00 to noon until
the day's entry exists. It is checked wherever a pact can start (the block
screen and Home) but leaves running pacts alone. Both say why and when before any
time is picked, and show it apart from an empty Well. Any entry satisfies it, so
unlike the Well's terms it turns off at once: the 24-hour wait would protect
nothing.

### Reminders, the weekly review and the widget

`GoalReminders` keeps one time per `GoalPage` and the day each was last
handled. They share the one enforcement alarm; `takeDue` marks a reminder
before anything slow happens, so it can't come twice, and the service's minute
tick catches an alarm Android held back. A reminder missed while the phone was
off comes the same day or not at all. It is only posted if the goal is still
open after fresh figures were read; Garmin gets eight seconds.

`WeeklyReviews` looks at the Monday-to-Sunday week that ended last, so the
page doesn't change under the user between Sundays. Plans are stored under
that Sunday and merged, not replaced, by a restore.

`TodayWidget` uses plain `RemoteViews`, tinted from the app's color theme when
drawn. The minute tick, the screen turning on and changes in the app redraw
it; Android's own half-hourly update is the fallback.

`TodayWidgetViews` repeats Home's ring for the time left and gives each goal a
small ring of its own, filled in with a tick once the goal is met. The rings
are bitmaps, because no `RemoteViews` drawable has round ends. `WidgetSize`
lists the designs with the least room each needs; larger fonts need more, so
they get a simpler design rather than cut-off names. From Android 12 the
launcher gets all of them and picks by itself; before that `WidgetSize.best`
picks when the widget is drawn or resized. With no limited app the ring counts
the goals done, and with no goals the refill takes their place.

`drawable*/widget_preview.webp`, shown in the widget picker, is a picture of
the LARGE design with sample figures. Replace it when the design changes.

## Focus sessions

- `SessionManager.startSession` / `stopSession` is the one path. Every
  session is recorded (`SessionRecorder`) with its **source** (manual,
  ritual, talisman) and its planned length.
- A **ritual** may name a talisman as its key; then only that tag ends it.
- A **talisman** carries a setup (enchantments, length or open-ended,
  breaks, "only this talisman ends it"). A tap is, in order: the key for the
  running ritual, the end of the session this talisman started, or the start
  of its own. A tap never replaces a session something else started
  (`TriggerHandler.handleNfcTag`).
- Breaks, auto-breaks, the emergency stop and the talisman lock work for
  every kind of session.
- A ritual ended before its window closes (its talisman, the stop button,
  the emergency stop) stays ended for the rest of that window:
  `SessionManager.stopSession` notes it, and the two paths that catch up on a
  missed start — the service reconnecting and the alarm backstop — skip it
  (`findRitualToResume`).
- `BlockerRepository.sessionBlockerFor` is the one definition of what a
  running session blocks. The service enforces it; the Well tab uses it to
  refuse a pact for an app the session would block anyway.
- Countdowns show whole seconds rounded up (`DisplayTicks.countdownSeconds`),
  so 0 means the end has passed. Ending sessions and parking the countdown
  for a break both rely on that.

## Mana

`ManaRules.kt` holds every number, and the Mana page's "How mana works" is
drawn from it.

| Earn | |
|---|---|
| Timed session | 1 per minute, up to 240 a day |
| Open-ended session (ritual, or a talisman with no length) | 30 once a day, after 60 minutes |
| Productive apps and Well apps' substitutes | 2 per minute, up to 120 a day |
| Opening the substitute from a block or pact screen | 10, the first 3 times a day |
| Daily trials / weekly trial | 40–60 / 150–200 |

| Spend | |
|---|---|
| Pour 5 minutes into the Well | 75, doubling with each pour that day |
| Extra break | 50 |

Why these shapes:

- **Open-ended sessions pay flat.** A daily ritual of several hours used to
  mint hundreds of mana with no effort, which made mana meaningless.
- **The pour price doubles but has no cap.** Saved-up mana can still buy a
  hard day's extra time; it just gets expensive fast.
- **Substitutes pay for time, not taps.** Time in a Well app's substitute
  counts as productive time and pays double a timed session's rate, so the
  swap is worth making. The tap on "Open X instead" pays only the day's first
  3 times: an uncapped tap reward could be farmed by bouncing between the
  two apps. Every tap still counts towards substitute trials.
- **Trials count timed sessions only**, for the same reason as the flat
  ritual payment. Retired trial types stay in the enum so old records load.

All mana changes go through `Progression` (one synchronized monitor), which
also writes the per-day `ManaHistory`.

## History and Insights

- `DailyHistory` keeps 60 days of `WellDay` (net minutes drawn, refunds,
  draws, pours, dry opens, minutes per app) and `ManaDay` (earned by source,
  spent by use).
- `OpenReflexTracker` keeps 30 days of app opens.
- `InsightsReport.build` turns those, the session list and block events into
  every figure on the Insights screen, for today, 7 days or 30 days. It has
  no Android dependencies and is unit-tested.
- Charts (`ui/screens/insights/InsightsCharts.kt`) are thin bars with a
  tap-to-read caption. Stacked series use rose, blue and gold in that
  order (`seriesColors`), with a legend that carries values.

## Stored data and migrations

Everything lives in one SharedPreferences file. `Migrations` advances a
stored `schemaVersion`; steps never get reordered, and each is safe to run
twice:

1. Boons, sigils, streak milestones and the wrap-up removed.
2. Pacts and pact-circle members became Well apps; wards, seals, circles,
   guard hours and Group Seal removed; the Well switched on.
3. Quick Spells became talisman setups; a running tag-only session became a
   recorded talisman session.
4. Conditional-unlock rules became productive apps; unfinished trials
   dropped so the new list is drawn.
5. Reflex opens removed; unfinished `NO_REFLEX_OPENS` trials dropped.
6. The Focus tab's remembered setup (duration, breaks, enchantments) copied
   from the running-session keys into its own `LAST_MANUAL_*` keys.

Removed keys are named only in `Migrations.LegacyKeys`.

`BackupCodec` exports an explicit key list (format 4). Older files restore
through the same migration steps. Every prefs key is classified as exported
or device-local, and `BackupCodecTest` fails on an unclassified one.

## Diagnostics

`Diagnostics` builds a text report the user reads and then shares by hand
(Settings > Permissions). It prints an explicit list of settings keys, so a
new key stays out until it is added there. It never reads the Garmin key and
replaces NFC tag ids. Crashlytics is the only thing that reports on its own,
and only with consent; there is no usage analytics.

## Working on it

- Build and test: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Feature work goes on a branch and lands by pull request, each with a
  `Bump to X (versionCode N)` commit.
- New prefs keys need a backup classification; new stored shapes need a
  migration step and a test.
