# MedPlanner

Aplicație Android pentru gestionarea tratamentelor medicamentoase într-o familie: persoane, tratamente, alarme, confirmarea dozelor, istoric.

Criteriul de succes al proiectului nu este numărul de funcționalități, ci **fiabilitatea alarmei**. O aplicație cu ecrane frumoase care ratează o doză pe săptămână este mai rea decât inutilă, pentru că creează o falsă senzație de siguranță.

## Stare

**Faza 1A livrată** — domeniu, reguli de dozare și persistență.

**Faza 1B livrată** — motorul de alarme complet: programare pe `setAlarmClock`, declanșare, receptoare de sistem, câine de pază, serviciu de sunare pe ecran plin, acțiuni din notificare, configurare de permisiuni cu ghid per producător, auto-test și ecran de sănătate.

**Faza 1C livrată** — interfața: ecranul Azi cu restanțe și filtrare, confirmarea cu bifare retroactivă, secțiunea „la nevoie", persoanele cu fișă medicală, asistentul de tratament în cinci pași cu previzualizarea următoarelor doze.

**Cu asta faza 1 e completă.** **271 de teste**, toate pe JVM, fără emulator.

Rămâne [testarea pe dispozitive reale](docs/rezultate-testare-dispozitive.md) — Doze forțat, repornire, schimbare de fus, o noapte reală, și reglajele de pornire automată. Nu poate fi automatizată.

Urmează faza 2 — istoric, aderență, backup.

## Documentație

- [Design — 2026-08-23](docs/superpowers/specs/2026-08-23-medplanner-design.md) — specificația completă: model de date, reguli de dozare, motorul de alarme, interfață, sincronizare.
- [Plan Faza 1A — fundație și domeniu](docs/superpowers/plans/2026-08-23-faza-1a-fundatie-si-domeniu.md) — 15 task-uri, de la scheletul Gradle până la regeneratorul de doze. **Livrat**, 89 de teste.
- [Plan Faza 1B — motorul de alarme](docs/superpowers/plans/2026-08-23-faza-1b-motorul-de-alarme.md) — 14 task-uri, cele cinci straturi de fiabilitate. **Task-urile 1–13 livrate**, 166 de teste.
- [Plan Faza 1C — interfața](docs/superpowers/plans/2026-08-23-faza-1c-interfata.md) — 12 task-uri: ecranul Azi, confirmarea, persoanele, asistentul de tratament în cinci pași. **Livrat**, 271 de teste.
- [Testare pe dispozitive reale](docs/rezultate-testare-dispozitive.md) — matricea manuală, de completat per telefon.

## Stack

Kotlin · Jetpack Compose · Room · WorkManager · AlarmManager · Hilt
minSdk 26 · targetSdk 36

Faza de sincronizare (ulterioară): Firebase Firestore, Auth, FCM.

## Faze

1. **Nucleul fiabil** — domeniu, persistență, motorul de alarme complet, ecranul Azi, persoane, asistent de tratament, configurare de permisiuni, auto-test.
2. **Memorie** — istoric, aderență, backup și restaurare.
3. **Sincronizare** — între telefoanele familiei, cu escaladare către îngrijitor.
4. **Suplimentare** — poze la cutii, raport PDF pentru medic.

## Distribuție

APK semnat, instalat direct. Fără Google Play.

## Limitări asumate

Aplicația nu oferă consiliere medicală și nu verifică interacțiuni medicamentoase. Este un instrument de evidență și memorie.
