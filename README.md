# MedPlanner

Aplicație Android pentru gestionarea tratamentelor medicamentoase într-o familie: persoane, tratamente, alarme, confirmarea dozelor, istoric.

Criteriul de succes al proiectului nu este numărul de funcționalități, ci **fiabilitatea alarmei**. O aplicație cu ecrane frumoase care ratează o doză pe săptămână este mai rea decât inutilă, pentru că creează o falsă senzație de siguranță.

## Stare

În faza de design. Nu există încă cod.

## Documentație

- [Design — 2026-08-23](docs/superpowers/specs/2026-08-23-medplanner-design.md) — specificația completă: model de date, reguli de dozare, motorul de alarme, interfață, sincronizare.
- [Plan Faza 1A — fundație și domeniu](docs/superpowers/plans/2026-08-23-faza-1a-fundatie-si-domeniu.md) — 15 task-uri, de la scheletul Gradle până la regeneratorul de doze, cu teste înainte de implementare.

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
