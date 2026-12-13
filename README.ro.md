# MedPlanner

[English](README.md) · **Română**

Aplicație Android pentru gestionarea tratamentelor medicamentoase într-o familie: persoane, tratamente, alarme, confirmarea dozelor, istoric.

Criteriul de succes al proiectului nu este numărul de funcționalități, ci **fiabilitatea alarmei**. O aplicație cu ecrane frumoase care ratează o doză pe săptămână este mai rea decât inutilă, pentru că creează o falsă senzație de siguranță. Toate deciziile de arhitectură sunt subordonate acestui criteriu.

## Ce face

- **Persoane** — un îngrijitor administrează tratamentele mai multor persoane, fiecare cu o fișă medicală scurtă (alergii, diagnostic, medic cu buton de apelare).
- **Tratamente** — ore fixe (zilnic, în anumite zile ale săptămânii sau la N zile), la fiecare N ore, sau „la nevoie" (fără alarmă, cu gardă de interval minim și maxim zilnic). Se urmăresc relația cu masa, durata și stocul de pastile.
- **Alarme** — pe ecran plin, cu sunet, și pe telefonul blocat, cu poza cutiei de medicament, ca să alegi cutia potrivită la 3 dimineața. Amânare cu 15 sau 30 de minute.
- **Azi** — întâi restanțele, apoi cronologia zilei; confirmare, sărire sau bifare retroactivă. Dozele neconfirmate nu expiră niciodată singure.
- **Istoric** — aderența spusă în propoziții, filtrată pe persoană, și **raport PDF pentru medic**.
- **Backup** — toată baza (inclusiv pozele) într-un fișier `.zip` ales de tine, și restaurare din el.
- **Mai multe telefoane** — alarmele fiecărei persoane sună pe telefonul ei; dacă doza nu e confirmată în N minute, e alertat telefonul îngrijitorului.

## De ce alarma e partea grea

Android face multe ca să împiedice aplicațiile să trezească telefonul. MedPlanner are cinci straturi de apărare:

1. **`setAlarmClock`** — singurul tip de alarmă pe care Android îl tratează ca pe un ceas vizibil utilizatorului, deci sună și în Doze.
2. **Receptoare de sistem** — re-armează după repornire, actualizarea aplicației, schimbarea orei și a fusului orar.
3. **Un câine de pază** (`WorkManager`) care verifică periodic că următoarea alarmă e armată și o repară dacă nu.
4. **Configurare ghidată a permisiunilor** — alarme exacte, ecran plin, optimizarea bateriei, plus instrucțiuni per producător pentru pornirea automată (Samsung, Xiaomi, Huawei și alții).
5. **Auto-test și ecranul „Sănătatea alarmelor"** — jurnalul fiecărei armări și declanșări, cu întârzierea ei.

Un invariant central — *următoarea doză scadentă are mereu o alarmă armată* — se verifică după fiecare modificare a datelor.

Testele unitare arată că logica e corectă; nu pot arăta că sistemul o lasă să ruleze. Pentru asta e [testarea pe dispozitive reale](docs/rezultate-testare-dispozitive.md): Doze forțat, repornire, schimbare de fus, ora de vară, o noapte reală pe baterie.

## Stare

| Faza | Ce | Stare |
|---|---|---|
| 1 | Nucleul fiabil: domeniu, persistență, motorul de alarme, ecranul Azi, persoane, asistentul de tratament, configurarea permisiunilor, auto-test | gata |
| 2 | Memorie: istoric, aderență, backup și restaurare | gata |
| 3A | Replicarea între telefoane — fuziune, outbox, fereastra de sincronizare | gata, testată fără rețea |
| 3B | Rutarea alarmelor pe telefoane și escaladarea către îngrijitor | gata |
| 3C | Transportul prin rețea (Firebase Firestore) | **neînceput** — sincronizarea nu e încă activă în aplicație |
| 4 | Poze la cutii, raport PDF pentru medic | gata |

Aproximativ 590 de teste, toate pe JVM (JUnit, Truth, Robolectric) — fără emulator.

## Stack

Kotlin · Jetpack Compose (Material 3) · Room · Coroutines + Flow · AlarmManager · WorkManager · Hilt · kotlinx.serialization

minSdk 26 (Android 8.0) · targetSdk 36 · JDK 17

Un singur modul Gradle, cu pachete pe straturi:

```
com.medplanner
├── domain/      Kotlin pur: entități, reguli de dozare, generarea ocurențelor, fuziune, rutare
│                (niciun import android.* — verificat de un test)
├── data/        Room, DAO-uri, migrări, repository-uri, backup, sincronizare, poze
├── alarm/       programare, receptoare, serviciul de sunare, câinele de pază, escaladare
├── aplicatie/   servicii de aplicație
└── ui/          ecrane Compose și ViewModel-uri
```

## Compilare și rulare

```bash
./gradlew assembleDebug        # APK-ul în app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # toate testele
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

La prima pornire aplicația te poartă prin permisiuni. Nu sări pasul de pornire automată: pe multe telefoane e diferența dintre o alarmă care sună și una care nu sună.

Nu există versiune pe Google Play. Aplicația se instalează ca APK semnat. Cheile de semnare și `google-services.json` nu fac parte din acest depozit.

## Documentație

- [Design](docs/superpowers/specs/2026-08-23-medplanner-design.md) — specificația completă: model de date, reguli de dozare, motorul de alarme, interfață, sincronizare.
- [Planuri de implementare](docs/superpowers/plans/) — câte unul pe fază.
- [Testare pe dispozitive reale](docs/rezultate-testare-dispozitive.md) — matricea de probe manuale, defectele găsite și de ce niciun test automat nu le-ar fi putut prinde.

## Limitări asumate

MedPlanner este un instrument de evidență și memorie, nu un dispozitiv medical. Nu oferă consiliere medicală și nu verifică interacțiuni medicamentoase — în mod deliberat. Urmează întotdeauna indicațiile medicului și ale farmacistului.

## Licență

Copyright (C) 2026 Danicode Solutions

MedPlanner este software liber: îl poți redistribui și/sau modifica în condițiile [GNU General Public License versiunea 3](LICENSE) sau, la alegerea ta, ale oricărei versiuni ulterioare. Pe scurt: îl poți folosi, studia, modifica și distribui, dar orice aplicație distribuită care pornește de la acest cod trebuie publicată tot sub GPL, cu tot cu codul sursă.

Este distribuit în speranța că va fi util, dar **fără nicio garanție**, nici măcar garanția implicită de vandabilitate sau de potrivire pentru un anumit scop. Textul complet (în engleză, singurul cu valoare legală) este în [LICENSE](LICENSE).

MedPlanner e publicat sub GPLv3 sau ulterioară, cu o permisiune suplimentară care permite combinarea cu biblioteca de plăți Google Play, folosită pentru donații. Textul permisiunii (în engleză, singurul cu valoare legală) e și în fișierul [NOTICE](NOTICE):

```
Additional permission under GNU GPL version 3 section 7

If you modify this Program, or any covered work, by linking or combining it
with the Google Play Billing Library and the libraries it depends on (or
modified versions of those libraries), containing parts covered by the terms
of the Android Software Development Kit License Agreement, the licensors of
this Program grant you additional permission to convey the resulting work.
```

Contribuțiile se acceptă sub aceeași licență, inclusiv cu această permisiune suplimentară.
