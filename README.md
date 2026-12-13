# MedPlanner

**English** · [Română](README.ro.md)

An Android app for managing medication for a whole family: people, treatments, alarms, dose confirmation and history.

The project is judged by one thing above all: **the alarm must ring**. An app with nice screens that misses one dose a week is worse than useless, because it gives a false sense of safety. Every architectural decision is subordinate to that.

> The app's interface is in Romanian, and so is the source code (class and function names). See the [glossary](#glossary) below.

## What it does

- **People** — one caregiver manages treatments for several people, each with a short medical card (allergies, diagnosis, doctor with a call button).
- **Treatments** — fixed times (every day, on certain weekdays or every N days), every N hours, or "as needed" (no alarm, with a minimum-interval and daily-maximum guard). Relation to meals, duration and pill stock are tracked.
- **Alarms** — full-screen with sound, even on a locked phone, with the photo of the medicine box so you pick the right one at 3 a.m. Snooze for 15 or 30 minutes.
- **Today** — overdue doses first, then the day's timeline; confirm, skip, or mark as taken retroactively. Unconfirmed doses never expire on their own.
- **History** — adherence statistics written as sentences, filtered by person, and a **PDF report for the doctor**.
- **Backup** — the whole database (photos included) to a `.zip` file you choose, and restore from it.
- **Several phones** — each person's alarms ring on their own phone; if a dose isn't confirmed within N minutes, the caregiver's phone is alerted.

## Why the alarm is the hard part

Android does a lot to keep apps from waking the phone. MedPlanner uses five layers of defence:

1. **`setAlarmClock`** — the only kind of alarm Android treats as a user-visible clock, so it fires even in Doze.
2. **System receivers** — re-arm after reboot, app update, time change and time-zone change.
3. **A watchdog** (`WorkManager`) that periodically checks the next alarm is armed and repairs it if not.
4. **Guided permission setup** — exact alarms, full-screen intent, battery optimisation, plus per-manufacturer instructions for auto-start (Samsung, Xiaomi, Huawei and others).
5. **Self-test and an "alarm health" screen** — a log of every arming and firing, with its delay.

A central invariant — *the next due dose always has an alarm armed* — is checked after every change to the data.

Unit tests prove the logic is right; they can't prove the system lets it run. That's what [real-device testing](docs/rezultate-testare-dispozitive.md) is for: forced Doze, reboot, time-zone change, daylight saving, a real night on battery.

## Status

| Phase | What | State |
|---|---|---|
| 1 | Reliable core: domain, persistence, alarm engine, Today screen, people, treatment wizard, permission setup, self-test | done |
| 2 | Memory: history, adherence, backup and restore | done |
| 3A | Replication between phones — merge logic, outbox, sync window | done, tested without network |
| 3B | Alarm routing per phone and escalation to the caregiver | done |
| 3C | Network transport (Firebase Firestore) | **not started** — sync is not active in the app yet |
| 4 | Medicine box photos, PDF report for the doctor | done |

About 590 tests, all on the JVM (JUnit, Truth, Robolectric) — no emulator needed.

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Room · Coroutines + Flow · AlarmManager · WorkManager · Hilt · kotlinx.serialization

minSdk 26 (Android 8.0) · targetSdk 36 · JDK 17

A single Gradle module with layered packages:

```
com.medplanner
├── domain/      pure Kotlin: entities, dosing rules, occurrence generation, merge, routing
│                (no android.* imports — enforced by a test)
├── data/        Room, DAOs, migrations, repositories, backup, sync, photos
├── alarm/       scheduling, receivers, foreground service, watchdog, escalation
├── aplicatie/   application services
└── ui/          Compose screens and ViewModels
```

## Build and run

```bash
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # all tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On first launch the app walks you through the permissions. Don't skip the auto-start step — on many phones it's the difference between an alarm that rings and one that doesn't.

There is no Google Play release. The app is meant to be installed as a signed APK. Signing keys and `google-services.json` are not part of this repository.

## Documentation

All in Romanian.

- [Design](docs/superpowers/specs/2026-08-23-medplanner-design.md) — the full specification: data model, dosing rules, alarm engine, UI, sync.
- [Implementation plans](docs/superpowers/plans/) — one per phase.
- [Real-device testing](docs/rezultate-testare-dispozitive.md) — the manual test matrix, the bugs it found, and why no automated test could have found them.

## Glossary

| Romanian | English |
|---|---|
| doză | dose |
| tratament | treatment |
| persoană | person |
| gospodărie | household |
| îngrijitor | caregiver |
| alarmă / veghe | alarm / watch (escalation alarm) |
| pază, câine de pază | watchdog |
| la nevoie | as needed |
| restanță | overdue dose |
| stoc | pill stock |
| dispozitiv | device |
| sincronizare | sync |
| istoric | history |
| ecran / model | screen / ViewModel |

## Disclaimer

MedPlanner is a record-keeping and reminder tool, not a medical device. It gives no medical advice and does not check drug interactions — on purpose. Always follow your doctor's and pharmacist's instructions.

## License

Copyright (C) 2026 Danicode Solutions

MedPlanner is free software: you can redistribute it and/or modify it under the terms of the [GNU General Public License version 3](LICENSE) or, at your option, any later version. In short: you may use, study, change and share it, but any app you distribute that is built on this code must also be released under the GPL, with its source code.

It is distributed in the hope that it will be useful, but **without any warranty**, without even the implied warranty of merchantability or fitness for a particular purpose. See the [LICENSE](LICENSE) for details.

MedPlanner is published under the GPLv3 or later, with an additional permission that allows combining it with the Google Play Billing library, used for donations (in Romanian: „MedPlanner e publicat sub GPLv3 sau ulterioară, cu o permisiune suplimentară care permite combinarea cu biblioteca de plăți Google Play, folosită pentru donații.”). The same text is in the [NOTICE](NOTICE) file:

```
Additional permission under GNU GPL version 3 section 7

If you modify this Program, or any covered work, by linking or combining it
with the Google Play Billing Library and the libraries it depends on (or
modified versions of those libraries), containing parts covered by the terms
of the Android Software Development Kit License Agreement, the licensors of
this Program grant you additional permission to convey the resulting work.
```

Contributions are accepted under the same license, including this additional permission.
