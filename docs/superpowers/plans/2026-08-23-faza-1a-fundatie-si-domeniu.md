# MedPlanner Faza 1A — Fundație, domeniu și persistență

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Construiește scheletul proiectului Android, întregul strat de domeniu (reguli de dozare, regenerare, stoc) acoperit de teste pe JVM, și persistența Room cu repository-uri — fundația peste care fazele 1B (alarme) și 1C (interfață) se așază fără refactorizare.

**Architecture:** Un singur modul Gradle cu pachete stratificate. `domain` este Kotlin pur, fără niciun import `android.*` sau `androidx.*`, ceea ce face ca toate regulile de dozare să fie testabile pe JVM în secunde, fără emulator. `data` conține Room și maparea către domeniu. Testele Room rulează prin Robolectric, tot pe JVM — faza 1A nu are nevoie de dispozitiv sau emulator pentru niciun test.

**Tech Stack:** Kotlin · Gradle 8.11.1 · AGP 8.11.x · Room (KSP) · Hilt · JUnit4 · Truth · Robolectric · `java.time`

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md)

## Global Constraints

Fiecare task moștenește implicit aceste reguli.

- `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- **Pachetul `com.medplanner.domain` nu conține niciun import `android.*` sau `androidx.*`.** Această regulă e verificată de un test dedicat în Task 3 și se aplică pentru totdeauna.
- Datele și orele se manipulează exclusiv prin `java.time`. Nicio utilizare de `java.util.Date`, `Calendar` sau `SimpleDateFormat`.
- Toate entitățile sincronizabile (`Persoana`, `Tratament`, `Doza`, `MiscareStoc`) poartă câmpurile comune: `id: String` (UUID), `gospodarieId: String`, `creatLa: Long`, `modificatLa: Long`, `dispozitivOrigine: String`, `sters: Boolean`, `sincronizatLa: Long?`.
- **Ștergerea este exclusiv logică.** Niciun DAO nu expune `DELETE`. Faza 1A nu implementează curățarea fizică.
- Faza 1 nu efectuează niciun apel de rețea. Nicio dependență de rețea nu intră în `build.gradle.kts`.
- `android:allowBackup="false"` în manifest.
- Textele vizibile utilizatorului stau în `strings.xml`, în limba română. Faza 1A nu are interfață, dar regula intră în vigoare de la primul text.
- Numele de clase, funcții și câmpuri din `domain` sunt în limba română, conform specificației. Numele de API Android rămân în engleză.
- Fiecare task se termină cu un commit. Mesajele de commit sunt în engleză pentru prefix (`feat:`, `test:`, `chore:`) și în română, fără diacritice, pentru restul.

---

## Structura de fișiere

Produse de acest plan:

```
app/src/main/java/com/medplanner/
├── MedPlannerApp.kt                          Task 2   Clasa Application, punctul de intrare Hilt
├── domain/
│   ├── model/
│   │   ├── Enums.kt                          Task 3   FormaMedicament, RelatieMasa, TiparZile, StareDoza, MotivStoc
│   │   ├── Program.kt                        Task 3   sealed interface Program: Programat / Interval / LaNevoie
│   │   ├── Terminare.kt                      Task 3   sealed interface Terminare + dataTerminare()
│   │   ├── Persoana.kt                       Task 3   entitate de domeniu
│   │   ├── Tratament.kt                      Task 3   entitate de domeniu
│   │   ├── Doza.kt                           Task 3   entitate de domeniu
│   │   └── MiscareStoc.kt                    Task 3   entitate de domeniu
│   ├── dozare/
│   │   ├── OcurentaPlanificata.kt            Task 4   pereche (ora locala intentionata, moment absolut)
│   │   ├── GeneratorOcurente.kt              Task 4-6 genereaza ocurentele unui tratament intr-o fereastra
│   │   ├── ReguliRegenerare.kt               Task 7   ce se sterge si ce se adauga la editarea unui tratament
│   │   └── GardaLaNevoie.kt                  Task 9   interval minim si maxim zilnic
│   └── stoc/
│       └── CalculStoc.kt                     Task 8   consum mediu zilnic, zile ramase, prag de avertizare
└── data/
    ├── db/
    │   ├── MedPlannerDatabase.kt             Task 10  baza Room, versiune 1
    │   ├── Convertoare.kt                    Task 10  TypeConverter pentru java.time si liste
    │   ├── entitate/                         Task 10  PersoanaEntity, TratamentEntity, DozaEntity, MiscareStocEntity, EvenimentAlarmaEntity
    │   └── dao/                              Task 10  PersoanaDao, TratamentDao, DozaDao, MiscareStocDao, EvenimentAlarmaDao
    ├── mapper/
    │   ├── PersoanaMapper.kt                 Task 11  domeniu <-> entitate
    │   ├── TratamentMapper.kt                Task 11  include aplatizarea sealed-urilor Program si Terminare
    │   └── DozaMapper.kt                     Task 11
    ├── repository/
    │   ├── PersoanaRepository.kt             Task 12
    │   ├── TratamentRepository.kt            Task 12
    │   └── DozaRepository.kt                 Task 12
    └── di/
        ├── ModulBazaDeDate.kt                Task 12  furnizeaza baza si DAO-urile
        └── ModulDispozitiv.kt                Task 12  identificatorul de instalare si gospodaria implicita
```

Teste, toate pe JVM:

```
app/src/test/java/com/medplanner/
├── domain/
│   ├── PuritateDomeniuTest.kt                Task 3   verifica absenta importurilor Android
│   ├── TerminareTest.kt                      Task 3
│   ├── GeneratorProgramatTest.kt             Task 4
│   ├── GeneratorIntervalTest.kt              Task 5
│   ├── GeneratorFusOrarTest.kt               Task 6
│   ├── ReguliRegenerareTest.kt               Task 7
│   ├── CalculStocTest.kt                     Task 8
│   └── GardaLaNevoieTest.kt                  Task 9
├── data/
│   ├── ConvertoareTest.kt                    Task 10
│   ├── DozaDaoTest.kt                        Task 10  Robolectric + Room in-memory
│   └── TratamentMapperTest.kt                Task 11
└── fixturi/
    └── Fixturi.kt                            Task 4   constructori de test pentru Tratament si Doza
```

---

## Task 1: Schelet de proiect și wrapper Gradle

Nu se folosește asistentul Android Studio: directorul conține deja `.git`, `README.md` și `docs/`, iar asistentul refuză directoarele nevide. Wrapper-ul se generează cu distribuția Gradle deja prezentă în cache-ul local.

**Files:**
- Create: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`
- Create: `app/proguard-rules.pro`

**Interfaces:**
- Consumes: nimic
- Produces: un proiect Android care se compilează. Toate task-urile următoare rulează `.\gradlew.bat`.

**Ordinea contează:** fișierele de configurare se scriu **înaintea** generării wrapper-ului. Gradle 9 refuză să ruleze sarcina `wrapper` într-un director fără `settings.gradle.kts` — mesajul este `Directory does not contain a Gradle build`.

- [ ] **Step 1: Scrie `local.properties`**

Fișierul este în `.gitignore` și nu se urcă niciodată.

```properties
sdk.dir=C\:\\Users\\petri\\AppData\\Local\\Android\\Sdk
```

- [ ] **Step 2: Scrie `gradle/libs.versions.toml`**

```toml
[versions]
agp = "8.11.1"
kotlin = "2.1.21"
ksp = "2.1.21-2.0.1"
hilt = "2.56.2"
room = "2.7.2"
workmanager = "2.10.1"
coreKtx = "1.16.0"
lifecycle = "2.9.1"
junit = "4.13.2"
truth = "1.4.4"
robolectric = "4.14.1"
coroutines = "1.10.2"
androidxTest = "1.6.1"

[libraries]
androidx-test-core = { group = "androidx.test", name = "core", version.ref = "androidxTest" }
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
androidx-work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "workmanager" }
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-android-compiler", version.ref = "hilt" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
truth = { group = "com.google.truth", name = "truth", version.ref = "truth" }
robolectric = { group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

**Procedură de recuperare dacă o versiune nu se rezolvă.** Gradle raportează `Could not find <grup>:<artefact>:<versiune>`. Deschide pagina artefactului pe [maven.google.com](https://maven.google.com) sau [central.sonatype.com](https://central.sonatype.com), ia cea mai recentă versiune stabilă și actualizează linia din `[versions]`. Pentru KSP, versiunea are forma `<versiune-kotlin>-<versiune-ksp>` și trebuie să corespundă exact versiunii Kotlin folosite — lista completă este la [github.com/google/ksp/releases](https://github.com/google/ksp/releases). Dacă versiunea de Kotlin se schimbă, versiunea KSP trebuie schimbată împreună cu ea.

- [ ] **Step 3: Scrie `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MedPlanner"
include(":app")
```

- [ ] **Step 4: Scrie `build.gradle.kts` (rădăcină)**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
```

- [ ] **Step 5: Scrie `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

- [ ] **Step 6: Scrie `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.medplanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.medplanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 7: Scrie `app/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:name=".MedPlannerApp"
        android:allowBackup="false"
        android:label="@string/nume_aplicatie"
        android:supportsRtl="false"
        android:theme="@android:style/Theme.Material.Light" />

</manifest>
```

- [ ] **Step 8: Scrie `app/src/main/res/values/strings.xml` și `app/proguard-rules.pro`**

`strings.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="nume_aplicatie">MedPlanner</string>
</resources>
```

`proguard-rules.pro` rămâne gol în această fază — creează fișierul cu o singură linie de comentariu:

```
# Reguli de ofuscare. Goale in faza 1, aplicatia se distribuie fara minificare.
```

- [ ] **Step 9: Generează wrapper-ul Gradle**

Rulează din `D:\Proiecte\MedPlanner`:

```powershell
& "C:\Users\petri\.gradle\wrapper\dists\gradle-9.2.0-bin\11i5gvueggl8a5cioxuftxrik\gradle-9.2.0\bin\gradle.bat" -p "D:\Proiecte\MedPlanner" wrapper --gradle-version 8.13
```

**8.13 este versiunea minimă cerută de AGP 8.11.1.** Perechea AGP 8.11.1 + Gradle 8.13 este verificată și funcțională.

Dacă directorul hash `11i5gvueggl8a5cioxuftxrik` nu mai există, orice altă distribuție din `C:\Users\petri\.gradle\wrapper\dists\` funcționează la fel de bine pentru generarea wrapper-ului.

- [ ] **Step 10: Rulează build-ul și verifică**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`. Prima rulare descarcă distribuția Gradle și dependențele; durează câteva minute. Este normal ca AGP să instaleze singur Build-Tools 35 dacă lipsesc.

Dacă apare `Could not find ...`, aplică procedura de recuperare din Step 2 și reia.

Dacă apare `Minimum supported Gradle version is X`, versiunea de AGP cere un Gradle mai nou decât cel din wrapper. Nu regenera wrapper-ul cu `gradlew` — sarcina `wrapper` configurează și modulul `:app`, care aplică AGP-ul incompatibil și eșuează înainte să apuce să scrie ceva. Editează direct linia `distributionUrl` din `gradle/wrapper/gradle-wrapper.properties`, punând `gradle-X-bin.zip`, apoi reia build-ul.

- [ ] **Step 11: Verifică rularea testelor**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, zero teste rulate. Confirmă că infrastructura de test funcționează înainte să existe teste.

- [ ] **Step 12: Verifică `.gitignore` și comite**

Regula pentru directoarele de build trebuie să fie `build/`, nu `/build`. Varianta cu bară la început prinde doar rădăcina și lasă `app/build/` să intre în commit. Adaugă și `.kotlin/`, generat de compilatorul Kotlin.

Confirmă înainte de commit că nu se strecoară artefacte:

```powershell
git status --short
```

Expected: doar fișiere sursă și de configurare. Niciun `build/`, niciun `.gradle/`, niciun `local.properties`.

```powershell
git add -A
git commit -m "chore: schelet proiect Android, wrapper Gradle si dependente"
```

---

## Task 2: Clasa Application și punctul de intrare Hilt

**Files:**
- Create: `app/src/main/java/com/medplanner/MedPlannerApp.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/medplanner/AplicatiePornesteTest.kt`

**Interfaces:**
- Consumes: proiectul din Task 1
- Produces: `MedPlannerApp` — clasa `Application` adnotată `@HiltAndroidApp`, referită din manifest. Toate modulele Hilt din Task 12 se atașează la ea.

- [ ] **Step 1: Scrie testul care eșuează**

`app/src/test/java/com/medplanner/AplicatiePornesteTest.kt`:

```kotlin
package com.medplanner

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AplicatiePornesteTest {

    @Test
    fun `aplicatia porneste si este instanta de MedPlannerApp`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertThat(app).isInstanceOf(MedPlannerApp::class.java)
    }
}
```

- [ ] **Step 2: Fixează versiunea de SDK pe care rulează Robolectric**

Obligatoriu, nu opțional: Robolectric 4.14.1 nu are imagine de sistem pentru API 36, iar fără această configurare orice test adnotat `@RunWith(RobolectricTestRunner::class)` eșuează cu `IllegalArgumentException` din `DefaultSdkPicker`, înainte să apuce să ruleze.

`app/src/test/resources/robolectric.properties`:

```properties
# Robolectric 4.14.1 nu are imagine de sistem pentru API 36.
# Testele ruleaza pe API 34 — irelevant pentru domeniu, Room si java.time,
# care se comporta identic pe tot intervalul minSdk 26 .. targetSdk 36.
sdk=34
```

- [ ] **Step 3: Rulează testul și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.AplicatiePornesteTest"
```

Expected: FAIL — `Unresolved reference: MedPlannerApp`.

- [ ] **Step 4: Scrie implementarea minimă**

`app/src/main/java/com/medplanner/MedPlannerApp.kt`:

```kotlin
package com.medplanner

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedPlannerApp : Application()
```

- [ ] **Step 5: Rulează testul și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.AplicatiePornesteTest"
```

Expected: PASS.

Trecerea acestui test confirmă trei lucruri deodată: Hilt își generează clasa de bază `Hilt_MedPlannerApp`, transformarea de bytecode se aplică și pentru testele unitare, iar Robolectric pornește aplicația reală din manifest — nu una substituită.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: clasa Application cu Hilt"
```

---

## Task 3: Entități de domeniu, enumerări și data de terminare

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/model/Enums.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/Program.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/Terminare.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/Persoana.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/Tratament.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/Doza.kt`
- Create: `app/src/main/java/com/medplanner/domain/model/MiscareStoc.kt`
- Test: `app/src/test/java/com/medplanner/domain/TerminareTest.kt`
- Test: `app/src/test/java/com/medplanner/domain/PuritateDomeniuTest.kt`

**Interfaces:**
- Consumes: nimic din task-urile anterioare
- Produces:
  - `Program` — `sealed interface` cu `Programat(ore, tipar, zileSaptamana, intervalZile)`, `Interval(oraAncora, intervalOre)`, `LaNevoie(intervalMinimMinute, maximZilnic)`
  - `Terminare` — `sealed interface` cu `FaraTermen`, `LaData(data)`, `DupaNZile(zile)`
  - `fun Terminare.dataTerminare(dataStart: LocalDate): LocalDate?`
  - `Tratament`, `Doza`, `Persoana`, `MiscareStoc` — `data class`-uri
  - `StareDoza`, `TiparZile`, `FormaMedicament`, `RelatieMasa`, `MotivStoc`

Toate task-urile ulterioare folosesc exact aceste nume.

- [ ] **Step 1: Scrie testul care eșuează pentru data de terminare**

`app/src/test/java/com/medplanner/domain/TerminareTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.dataTerminare
import org.junit.Test
import java.time.LocalDate

class TerminareTest {

    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `fara termen nu are data de terminare`() {
        assertThat(Terminare.FaraTermen.dataTerminare(start)).isNull()
    }

    @Test
    fun `la data returneaza exact data configurata`() {
        val terminare = Terminare.LaData(LocalDate.of(2026, 9, 10))
        assertThat(terminare.dataTerminare(start)).isEqualTo(LocalDate.of(2026, 9, 10))
    }

    @Test
    fun `sapte zile inseamna inclusiv ziua de start`() {
        assertThat(Terminare.DupaNZile(7).dataTerminare(start))
            .isEqualTo(LocalDate.of(2026, 9, 7))
    }

    @Test
    fun `o zi inseamna doar ziua de start`() {
        assertThat(Terminare.DupaNZile(1).dataTerminare(start)).isEqualTo(start)
    }
}
```

Nota din `sapte zile inseamna inclusiv ziua de start` este cea mai importantă: „antibiotic 7 zile" începând pe 1 septembrie se termină pe 7, nu pe 8. Greșeala de o unitate aici înseamnă o zi în plus de antibiotic.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.TerminareTest"
```

Expected: FAIL — `Unresolved reference: Terminare`.

- [ ] **Step 3: Scrie enumerările**

`app/src/main/java/com/medplanner/domain/model/Enums.kt`:

```kotlin
package com.medplanner.domain.model

enum class FormaMedicament { PASTILA, CAPSULA, SIROP, PICATURI, INJECTIE, PLASTURE, INHALATOR, ALTA }

enum class RelatieMasa { INDIFERENT, INAINTE_MASA, IN_TIMPUL_MESEI, DUPA_MASA, PE_STOMACUL_GOL }

enum class TiparZile { ZILNIC, ZILE_SAPTAMANA, LA_N_ZILE }

enum class StareDoza { IN_ASTEPTARE, LUATA, SARITA }

enum class MotivStoc { DOZA, APROVIZIONARE, CORECTIE }
```

- [ ] **Step 4: Scrie `Terminare`**

`app/src/main/java/com/medplanner/domain/model/Terminare.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.LocalDate

sealed interface Terminare {
    data object FaraTermen : Terminare
    data class LaData(val data: LocalDate) : Terminare
    data class DupaNZile(val zile: Int) : Terminare
}

/**
 * Ultima zi in care tratamentul mai produce doze, inclusiv.
 * `null` inseamna tratament fara termen.
 */
fun Terminare.dataTerminare(dataStart: LocalDate): LocalDate? = when (this) {
    is Terminare.FaraTermen -> null
    is Terminare.LaData -> data
    is Terminare.DupaNZile -> dataStart.plusDays(zile.toLong() - 1)
}
```

- [ ] **Step 5: Scrie `Program`**

`app/src/main/java/com/medplanner/domain/model/Program.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

sealed interface Program {

    /** Ore fixe, filtrate dupa un tipar de zile. */
    data class Programat(
        val ore: List<LocalTime>,
        val tipar: TiparZile,
        val zileSaptamana: Set<DayOfWeek> = emptySet(),
        val intervalZile: Int? = null,
    ) : Program {
        init {
            require(ore.isNotEmpty()) { "Un program cu ore fixe are nevoie de cel putin o ora." }
            if (tipar == TiparZile.ZILE_SAPTAMANA) {
                require(zileSaptamana.isNotEmpty()) { "Tiparul pe zile de saptamana are nevoie de cel putin o zi." }
            }
            if (tipar == TiparZile.LA_N_ZILE) {
                require((intervalZile ?: 0) >= 1) { "Intervalul in zile trebuie sa fie cel putin 1." }
            }
        }
    }

    /** La fiecare N ore, ancorat la data de start si ora de ancora. */
    data class Interval(
        val oraAncora: LocalTime,
        val intervalOre: Int,
    ) : Program {
        init {
            require(intervalOre >= 1) { "Intervalul in ore trebuie sa fie cel putin 1." }
        }
    }

    /** Fara alarme. Dozele se inregistreaza manual. */
    data class LaNevoie(
        val intervalMinimMinute: Int? = null,
        val maximZilnic: Int? = null,
    ) : Program
}
```

Validarea prin `require` în `init` este intenționată: un program invalid nu trebuie să existe niciodată în memorie, iar un `Tratament` construit greșit este o eroare de programare, nu o stare de rulare.

- [ ] **Step 6: Scrie entitățile de domeniu**

`app/src/main/java/com/medplanner/domain/model/Persoana.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.LocalDate

data class Persoana(
    val id: String,
    val gospodarieId: String,
    val nume: String,
    val dataNasterii: LocalDate? = null,
    val culoare: Int,
    val initiala: String,
    val note: String = "",
    val medicNume: String? = null,
    val medicTelefon: String? = null,
    val activa: Boolean = true,
    val dispozitivProprietarId: String? = null,
    val escaladareMinute: Int? = null,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
```

`app/src/main/java/com/medplanner/domain/model/Tratament.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.LocalDate

data class Tratament(
    val id: String,
    val gospodarieId: String,
    val persoanaId: String,
    val denumire: String,
    val doza: String,
    val forma: FormaMedicament,
    val pozaCale: String? = null,
    val note: String? = null,
    val relatieMasa: RelatieMasa = RelatieMasa.INDIFERENT,
    val dataStart: LocalDate,
    val terminare: Terminare,
    val program: Program,
    val stocCurent: Double? = null,
    val unitatePeDoza: Double = 1.0,
    val pragZile: Int? = null,
    val activ: Boolean = true,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
```

`app/src/main/java/com/medplanner/domain/model/Doza.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.Instant
import java.time.LocalDateTime

data class Doza(
    val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val persoanaId: String,
    val programatLa: Instant,
    val programatLocal: LocalDateTime,
    val stare: StareDoza = StareDoza.IN_ASTEPTARE,
    val amanatPanaLa: Instant? = null,
    val numarAmanari: Int = 0,
    val declansatLa: Instant? = null,
    val confirmatLa: Instant? = null,
    val nota: String? = null,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
) {
    /** Momentul la care doza trebuie sa sune acum, tinand cont de amanari. */
    val oraEfectiva: Instant get() = amanatPanaLa ?: programatLa
}
```

`app/src/main/java/com/medplanner/domain/model/MiscareStoc.kt`:

```kotlin
package com.medplanner.domain.model

import java.time.Instant

data class MiscareStoc(
    val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val delta: Double,
    val motiv: MotivStoc,
    val dozaId: String? = null,
    val laData: Instant,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean = false,
    val sincronizatLa: Long? = null,
)
```

- [ ] **Step 7: Rulează testul de terminare și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.TerminareTest"
```

Expected: PASS, 4 teste.

- [ ] **Step 8: Scrie testul de puritate a domeniului**

Acesta este testul care apără constrângerea globală pentru tot restul proiectului. Citește fișierele sursă ca text și verifică absența importurilor Android.

`app/src/test/java/com/medplanner/domain/PuritateDomeniuTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Pachetul `domain` trebuie sa ramana Kotlin pur, fara nicio dependenta de Android.
 * Asta face ca regulile de dozare sa fie testabile pe JVM, fara emulator,
 * si pastreaza deschisa optiunea unui port pe alta platforma.
 */
class PuritateDomeniuTest {

    @Test
    fun `niciun fisier din domain nu importa Android`() {
        val radacina = File("src/main/java/com/medplanner/domain")
        assertThat(radacina.isDirectory).isTrue()

        val vinovate = radacina.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { fisier ->
                fisier.readLines().any { linie ->
                    val curat = linie.trim()
                    curat.startsWith("import android.") || curat.startsWith("import androidx.")
                }
            }
            .map { it.path }
            .toList()

        assertThat(vinovate).isEmpty()
    }

    @Test
    fun `domeniul contine efectiv fisiere de verificat`() {
        val radacina = File("src/main/java/com/medplanner/domain")
        val numar = radacina.walkTopDown().count { it.isFile && it.extension == "kt" }
        assertThat(numar).isAtLeast(5)
    }
}
```

Al doilea test există pentru că primul ar trece trivial dacă directorul ar fi gol sau calea greșită — un test care nu poate eșua nu apără nimic.

- [ ] **Step 9: Rulează întreaga suită**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, 7 teste.

Dacă `PuritateDomeniuTest` eșuează cu `isDirectory` fals, directorul de lucru al testelor nu este `app/`. Extinde blocul `testOptions` existent din `app/build.gradle.kts` (nu adăuga un al doilea):

```kotlin
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all { it.workingDir = project.projectDir }
        }
    }
```

- [ ] **Step 10: Commit**

```powershell
git add -A
git commit -m "feat: entitati de domeniu, enumerari si calculul datei de terminare"
```

---

## Task 4: Generator de ocurențe — program cu ore fixe

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/dozare/OcurentaPlanificata.kt`
- Create: `app/src/main/java/com/medplanner/domain/dozare/GeneratorOcurente.kt`
- Create: `app/src/test/java/com/medplanner/fixturi/Fixturi.kt`
- Test: `app/src/test/java/com/medplanner/domain/GeneratorProgramatTest.kt`

**Interfaces:**
- Consumes: `Tratament`, `Program`, `Terminare`, `dataTerminare()` din Task 3
- Produces:
  - `data class OcurentaPlanificata(val local: LocalDateTime, val instant: Instant)`
  - `class GeneratorOcurente(private val zona: ZoneId)` cu `fun genereaza(tratament: Tratament, de: LocalDate, panaLa: LocalDate): List<OcurentaPlanificata>` — rezultatul e sortat crescător după `instant`
  - `fun tratamentProgramat(...)`, `fun tratamentInterval(...)`, `fun doza(...)` în `com.medplanner.fixturi`

- [ ] **Step 1: Scrie fixturile de test**

`app/src/test/java/com/medplanner/fixturi/Fixturi.kt`:

```kotlin
package com.medplanner.fixturi

import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

const val GOSPODARIE = "gosp-test"
const val DISPOZITIV = "disp-test"
val ZONA_RO: ZoneId = ZoneId.of("Europe/Bucharest")

fun tratamentProgramat(
    id: String = "tr-1",
    ore: List<LocalTime>,
    tipar: TiparZile = TiparZile.ZILNIC,
    zileSaptamana: Set<DayOfWeek> = emptySet(),
    intervalZile: Int? = null,
    dataStart: LocalDate,
    terminare: Terminare = Terminare.FaraTermen,
    unitatePeDoza: Double = 1.0,
    stocCurent: Double? = null,
    pragZile: Int? = null,
): Tratament = Tratament(
    id = id,
    gospodarieId = GOSPODARIE,
    persoanaId = "pers-1",
    denumire = "Test",
    doza = "1 pastila",
    forma = FormaMedicament.PASTILA,
    dataStart = dataStart,
    terminare = terminare,
    program = Program.Programat(ore, tipar, zileSaptamana, intervalZile),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)

fun tratamentInterval(
    id: String = "tr-1",
    oraAncora: LocalTime,
    intervalOre: Int,
    dataStart: LocalDate,
    terminare: Terminare = Terminare.FaraTermen,
    unitatePeDoza: Double = 1.0,
    stocCurent: Double? = null,
    pragZile: Int? = null,
): Tratament = Tratament(
    id = id,
    gospodarieId = GOSPODARIE,
    persoanaId = "pers-1",
    denumire = "Test",
    doza = "1 pastila",
    forma = FormaMedicament.PASTILA,
    dataStart = dataStart,
    terminare = terminare,
    program = Program.Interval(oraAncora, intervalOre),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)

fun doza(
    id: String,
    programatLa: Instant,
    stare: StareDoza = StareDoza.IN_ASTEPTARE,
    confirmatLa: Instant? = null,
    tratamentId: String = "tr-1",
): Doza = Doza(
    id = id,
    gospodarieId = GOSPODARIE,
    tratamentId = tratamentId,
    persoanaId = "pers-1",
    programatLa = programatLa,
    programatLocal = LocalDateTime.ofInstant(programatLa, ZONA_RO),
    stare = stare,
    confirmatLa = confirmatLa,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)
```

- [ ] **Step 2: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/domain/GeneratorProgramatTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class GeneratorProgramatTest {

    private val generator = GeneratorOcurente(ZONA_RO)
    private val start = LocalDate.of(2026, 9, 1) // marti

    @Test
    fun `trei ore pe zi timp de trei zile produc noua ocurente in ordine`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(22, 0), LocalTime.of(8, 0), LocalTime.of(14, 0)),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(2))

        assertThat(ocurente).hasSize(9)
        assertThat(ocurente.map { it.local }).isInOrder()
        assertThat(ocurente.first().local).isEqualTo(start.atTime(8, 0))
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(2).atTime(22, 0))
    }

    @Test
    fun `tiparul pe zile de saptamana produce doze numai in zilele alese`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(6))

        assertThat(ocurente).hasSize(3)
        assertThat(ocurente.map { it.local.dayOfWeek })
            .containsExactly(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.MONDAY)
            .inOrder()
    }

    @Test
    fun `la fiecare doua zile se numara de la data de start`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.LA_N_ZILE,
            intervalZile = 2,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(4))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start, start.plusDays(2), start.plusDays(4))
            .inOrder()
    }

    @Test
    fun `nu se genereaza nimic inainte de data de start`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start.plusDays(3),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(5))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start.plusDays(3), start.plusDays(4), start.plusDays(5))
            .inOrder()
    }

    @Test
    fun `un tratament de sapte zile se opreste in a saptea zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
            terminare = Terminare.DupaNZile(7),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(30))

        assertThat(ocurente).hasSize(7)
        assertThat(ocurente.last().local.toLocalDate()).isEqualTo(start.plusDays(6))
    }

    @Test
    fun `fereastra de generare taie rezultatul la ambele capete`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start.plusDays(2), start.plusDays(4))

        assertThat(ocurente.map { it.local.toLocalDate() })
            .containsExactly(start.plusDays(2), start.plusDays(3), start.plusDays(4))
            .inOrder()
    }

    @Test
    fun `un tratament la nevoie nu genereaza nicio ocurenta`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            dataStart = start,
        ).copy(program = com.medplanner.domain.model.Program.LaNevoie(intervalMinimMinute = 240))

        val ocurente = generator.genereaza(tratament, start, start.plusDays(10))

        assertThat(ocurente).isEmpty()
    }
}
```

- [ ] **Step 3: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GeneratorProgramatTest"
```

Expected: FAIL — `Unresolved reference: GeneratorOcurente`.

- [ ] **Step 4: Scrie `OcurentaPlanificata`**

`app/src/main/java/com/medplanner/domain/dozare/OcurentaPlanificata.kt`:

```kotlin
package com.medplanner.domain.dozare

import java.time.Instant
import java.time.LocalDateTime

/**
 * O doza planificata, inainte de a fi scrisa in baza.
 *
 * [local] este ora locala intentionata de utilizator, pastrata pentru afisare si diagnostic.
 * [instant] este momentul absolut calculat cu fusul curent al dispozitivului.
 */
data class OcurentaPlanificata(
    val local: LocalDateTime,
    val instant: Instant,
)
```

- [ ] **Step 5: Scrie generatorul, deocamdată doar pentru `Programat` și `LaNevoie`**

`app/src/main/java/com/medplanner/domain/dozare/GeneratorOcurente.kt`:

```kotlin
package com.medplanner.domain.dozare

import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import com.medplanner.domain.model.dataTerminare
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Transforma programul unui tratament in ocurente concrete, intr-o fereastra de date.
 *
 * Orele sunt tinute ca ora locala. Momentul absolut se calculeaza cu [zona],
 * deci la schimbarea fusului sau a orei sezoniere ocurentele viitoare trebuie regenerate.
 */
class GeneratorOcurente(private val zona: ZoneId) {

    fun genereaza(
        tratament: Tratament,
        de: LocalDate,
        panaLa: LocalDate,
    ): List<OcurentaPlanificata> = when (val program = tratament.program) {
        is Program.Programat -> programat(tratament, program, de, panaLa)
        is Program.Interval -> emptyList() // Task 5
        is Program.LaNevoie -> emptyList()
    }

    private fun programat(
        tratament: Tratament,
        program: Program.Programat,
        de: LocalDate,
        panaLa: LocalDate,
    ): List<OcurentaPlanificata> {
        val prima = maxOf(de, tratament.dataStart)
        val ultima = tratament.terminare.dataTerminare(tratament.dataStart)
            ?.let { minOf(panaLa, it) }
            ?: panaLa
        if (prima > ultima) return emptyList()

        val oreSortate = program.ore.sorted()
        val rezultat = mutableListOf<OcurentaPlanificata>()
        var zi = prima
        while (zi <= ultima) {
            if (ziSePotriveste(zi, program, tratament.dataStart)) {
                for (ora in oreSortate) {
                    rezultat += ocurenta(LocalDateTime.of(zi, ora))
                }
            }
            zi = zi.plusDays(1)
        }
        return rezultat.sortedBy { it.instant }
    }

    private fun ziSePotriveste(
        zi: LocalDate,
        program: Program.Programat,
        dataStart: LocalDate,
    ): Boolean = when (program.tipar) {
        TiparZile.ZILNIC -> true
        TiparZile.ZILE_SAPTAMANA -> zi.dayOfWeek in program.zileSaptamana
        TiparZile.LA_N_ZILE -> {
            val n = program.intervalZile ?: 1
            ChronoUnit.DAYS.between(dataStart, zi) % n == 0L
        }
    }

    private fun ocurenta(local: LocalDateTime) =
        OcurentaPlanificata(local = local, instant = local.atZone(zona).toInstant())
}
```

`local.atZone(zona)` este locul unde se rezolvă ora de vară: pentru o oră locală inexistentă `java.time` deplasează momentul înainte, iar pentru una dublată alege primul ofset. Comportamentul este verificat explicit în Task 6.

- [ ] **Step 6: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GeneratorProgramatTest"
```

Expected: PASS, 7 teste.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: generator de ocurente pentru programul cu ore fixe"
```

---

## Task 5: Generator de ocurențe — program la interval

**Files:**
- Modify: `app/src/main/java/com/medplanner/domain/dozare/GeneratorOcurente.kt`
- Test: `app/src/test/java/com/medplanner/domain/GeneratorIntervalTest.kt`

**Interfaces:**
- Consumes: `GeneratorOcurente.genereaza(...)`, `tratamentInterval(...)` din Task 4
- Produces: aceeași semnătură publică, extinsă să trateze `Program.Interval`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/domain/GeneratorIntervalTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.model.Terminare
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentInterval
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class GeneratorIntervalTest {

    private val generator = GeneratorOcurente(ZONA_RO)
    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `la fiecare opt ore de la sase produce trei doze pe zi`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start)

        assertThat(ocurente.map { it.local.toLocalTime() })
            .containsExactly(LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
            .inOrder()
    }

    @Test
    fun `orele raman ancorate si a doua zi`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(1))

        assertThat(ocurente).hasSize(6)
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(1).atTime(22, 0))
    }

    @Test
    fun `un interval care nu imparte exact douazeci si patru aluneca peste zile`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(8, 0),
            intervalOre = 5,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(1))

        assertThat(ocurente.map { it.local })
            .containsExactly(
                start.atTime(8, 0),
                start.atTime(13, 0),
                start.atTime(18, 0),
                start.atTime(23, 0),
                start.plusDays(1).atTime(4, 0),
                start.plusDays(1).atTime(9, 0),
                start.plusDays(1).atTime(14, 0),
                start.plusDays(1).atTime(19, 0),
            )
            .inOrder()
    }

    @Test
    fun `fereastra taie inceputul fara sa deplaseze ancora`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
        )

        val ocurente = generator.genereaza(tratament, start.plusDays(2), start.plusDays(2))

        assertThat(ocurente.map { it.local.toLocalTime() })
            .containsExactly(LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
            .inOrder()
    }

    @Test
    fun `terminarea dupa doua zile opreste generarea la sfarsitul zilei a doua`() {
        val tratament = tratamentInterval(
            oraAncora = LocalTime.of(6, 0),
            intervalOre = 8,
            dataStart = start,
            terminare = Terminare.DupaNZile(2),
        )

        val ocurente = generator.genereaza(tratament, start, start.plusDays(30))

        assertThat(ocurente).hasSize(6)
        assertThat(ocurente.last().local).isEqualTo(start.plusDays(1).atTime(22, 0))
    }
}
```

Testul `fereastra taie inceputul fara sa deplaseze ancora` este cel care apără decizia din specificație: orele sunt stricte față de ancoră, nu recalculate din fereastra de generare.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GeneratorIntervalTest"
```

Expected: FAIL — toate cele 5 teste eșuează cu liste goale, pentru că `Program.Interval` returnează `emptyList()`.

- [ ] **Step 3: Implementează ramura de interval**

În `GeneratorOcurente.kt`, înlocuiește linia `is Program.Interval -> emptyList() // Task 5` cu `is Program.Interval -> interval(tratament, program, de, panaLa)` și adaugă metoda:

```kotlin
    private fun interval(
        tratament: Tratament,
        program: Program.Interval,
        de: LocalDate,
        panaLa: LocalDate,
    ): List<OcurentaPlanificata> {
        val ancora = LocalDateTime.of(tratament.dataStart, program.oraAncora)
        val ultimaZi = tratament.terminare.dataTerminare(tratament.dataStart)
            ?.let { minOf(panaLa, it) }
            ?: panaLa
        val limita = ultimaZi.plusDays(1).atStartOfDay() // exclusiv
        val deLa = de.atStartOfDay()

        val rezultat = mutableListOf<OcurentaPlanificata>()
        var pas = 0L
        while (true) {
            val local = ancora.plusHours(pas * program.intervalOre)
            if (!local.isBefore(limita)) break
            if (!local.isBefore(deLa)) rezultat += ocurenta(local)
            pas++
            check(pas < MAX_PASI) { "Prea multe ocurente generate. Interval sau fereastra invalide." }
        }
        return rezultat
    }

    private companion object {
        /** Garda impotriva unei ferestre absurde. 14 zile la interval de 1 ora inseamna 336 de pasi. */
        const val MAX_PASI = 100_000L
    }
```

Adaugă importul lipsă în capul fișierului:

```kotlin
import java.time.LocalDateTime
```

(dacă nu e deja prezent din Task 4).

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GeneratorIntervalTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 5: Rulează întreaga suită, ca să confirmi că Task 4 nu s-a stricat**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, 19 teste.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: generator de ocurente pentru programul la interval"
```

---

## Task 6: Ora de vară și fusul orar

Nu se scrie cod nou. Se verifică prin teste că generatorul se comportă exact cum descrie specificația la trecerile sezoniere, și comportamentul se blochează cu teste ca să nu regreseze.

**Files:**
- Test: `app/src/test/java/com/medplanner/domain/GeneratorFusOrarTest.kt`

**Interfaces:**
- Consumes: `GeneratorOcurente`, fixturile
- Produces: nimic nou. Task-ul livrează certitudine, nu API.

**Date reale folosite în teste, pentru `Europe/Bucharest`:**
- 2026-03-29 — trecerea la ora de vară, ceasul sare de la 03:00 la 04:00. Orele locale 03:00–03:59 nu există.
- 2026-10-25 — trecerea la ora de iarnă, ceasul revine de la 04:00 la 03:00. Orele locale 03:00–03:59 apar de două ori.

- [ ] **Step 1: Scrie testele**

`app/src/test/java/com/medplanner/domain/GeneratorFusOrarTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class GeneratorFusOrarTest {

    private val generator = GeneratorOcurente(ZONA_RO)

    @Test
    fun `o ora inexistenta la trecerea la ora de vara se deplaseaza inainte`() {
        val zi = LocalDate.of(2026, 3, 29)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(3, 30)), dataStart = zi)

        val ocurente = generator.genereaza(tratament, zi, zi)

        assertThat(ocurente).hasSize(1)
        val realaLocal = ocurente.single().instant.atZone(ZONA_RO).toLocalTime()
        assertThat(realaLocal).isEqualTo(LocalTime.of(4, 30))
    }

    @Test
    fun `o ora dublata la trecerea la ora de iarna foloseste primul ofset`() {
        val zi = LocalDate.of(2026, 10, 25)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(3, 30)), dataStart = zi)

        val ocurente = generator.genereaza(tratament, zi, zi)

        assertThat(ocurente).hasSize(1)
        val ofset = ocurente.single().instant.atZone(ZONA_RO).offset
        assertThat(ofset).isEqualTo(ZoneOffset.ofHours(3)) // EEST, ofsetul de vara
    }

    @Test
    fun `o doza de dimineata ramane la aceeasi ora locala peste trecerea sezoniera`() {
        val inainte = LocalDate.of(2026, 3, 28)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = inainte)

        val ocurente = generator.genereaza(tratament, inainte, inainte.plusDays(1))

        assertThat(ocurente).hasSize(2)
        assertThat(ocurente.map { it.instant.atZone(ZONA_RO).toLocalTime() })
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(8, 0))
    }

    @Test
    fun `momentele absolute difera cu douazeci si trei de ore peste trecerea la ora de vara`() {
        val inainte = LocalDate.of(2026, 3, 28)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = inainte)

        val ocurente = generator.genereaza(tratament, inainte, inainte.plusDays(1))

        val diferentaOre = java.time.Duration
            .between(ocurente[0].instant, ocurente[1].instant)
            .toHours()
        assertThat(diferentaOre).isEqualTo(23L)
    }

    @Test
    fun `acelasi tratament produce momente diferite in fusuri diferite`() {
        val zi = LocalDate.of(2026, 9, 1)
        val tratament = tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = zi)

        val inRomania = GeneratorOcurente(ZONA_RO).genereaza(tratament, zi, zi).single()
        val inLondra = GeneratorOcurente(ZoneId.of("Europe/London")).genereaza(tratament, zi, zi).single()

        assertThat(inRomania.local).isEqualTo(inLondra.local)
        assertThat(inRomania.instant).isNotEqualTo(inLondra.instant)
        assertThat(java.time.Duration.between(inRomania.instant, inLondra.instant).toHours())
            .isEqualTo(2L)
    }
}
```

Testul cu diferența de 23 de ore este cel mai valoros din grup: demonstrează că între doza de dimineață de sâmbătă și cea de duminică trece efectiv o oră mai puțin de timp real, ceea ce este corect și este exact motivul pentru care momentele absolute nu pot fi calculate o singură dată și păstrate la nesfârșit.

- [ ] **Step 2: Rulează testele**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GeneratorFusOrarTest"
```

Expected: PASS, 5 teste, fără nicio modificare de cod de producție.

Dacă un test eșuează, **nu modifica testul ca să treacă.** Comportamentul așteptat este cel documentat în specificație, secțiunea 6.3. Un eșec aici înseamnă fie că baza de date de fusuri orare a JDK-ului diferă de cea presupusă, fie că datele trecerilor sezoniere din 2026 sunt altele. Verifică datele reale înainte de a schimba orice.

- [ ] **Step 3: Commit**

```powershell
git add -A
git commit -m "test: comportamentul la ora de vara si la schimbarea fusului"
```

---

## Task 7: Reguli de regenerare — invariantul critic

Acesta este task-ul cel mai important din tot planul 1A. Regula pe care o implementează decide dacă istoricul medical rămâne corect atunci când cineva editează un tratament.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/dozare/ReguliRegenerare.kt`
- Test: `app/src/test/java/com/medplanner/domain/ReguliRegenerareTest.kt`

**Interfaces:**
- Consumes: `Doza`, `StareDoza` din Task 3, `OcurentaPlanificata` din Task 4
- Produces:
  - `data class PlanRegenerare(val deSters: List<Doza>, val deAdaugat: List<OcurentaPlanificata>)`
  - `object ReguliRegenerare` cu `fun calculeaza(existente: List<Doza>, planificate: List<OcurentaPlanificata>, acum: Instant): PlanRegenerare`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/domain/ReguliRegenerareTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.OcurentaPlanificata
import com.medplanner.domain.dozare.ReguliRegenerare
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.doza
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class ReguliRegenerareTest {

    private val acum: Instant = LocalDateTime.of(2026, 9, 10, 12, 0).atZone(ZONA_RO).toInstant()

    private fun moment(zi: Int, ora: Int): Instant =
        LocalDateTime.of(2026, 9, zi, ora, 0).atZone(ZONA_RO).toInstant()

    private fun planificata(zi: Int, ora: Int) = OcurentaPlanificata(
        local = LocalDateTime.of(2026, 9, zi, ora, 0),
        instant = moment(zi, ora),
    )

    @Test
    fun `o doza confirmata in trecut nu se sterge niciodata`() {
        val confirmata = doza("d1", moment(8, 8), StareDoza.LUATA, confirmatLa = moment(8, 8))

        val plan = ReguliRegenerare.calculeaza(listOf(confirmata), emptyList(), acum)

        assertThat(plan.deSters).isEmpty()
    }

    @Test
    fun `o restanta din trecut ramane in asteptare si nu se sterge`() {
        val restanta = doza("d1", moment(5, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(listOf(restanta), emptyList(), acum)

        assertThat(plan.deSters).isEmpty()
    }

    @Test
    fun `o doza in asteptare din viitor se sterge`() {
        val viitoare = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(listOf(viitoare), emptyList(), acum)

        assertThat(plan.deSters.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza confirmata in avans nu se sterge si nu se dubleaza`() {
        val luataInAvans = doza("d1", moment(12, 8), StareDoza.LUATA, confirmatLa = moment(11, 20))

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(luataInAvans),
            planificate = listOf(planificata(12, 8), planificata(13, 8)),
            acum = acum,
        )

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(13, 8))
    }

    @Test
    fun `nu se adauga ocurente in trecut`() {
        val plan = ReguliRegenerare.calculeaza(
            existente = emptyList(),
            planificate = listOf(planificata(5, 8), planificata(12, 8)),
            acum = acum,
        )

        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(12, 8))
    }

    @Test
    fun `o doza sarita in viitor nu se sterge`() {
        val sarita = doza("d1", moment(12, 8), StareDoza.SARITA)

        val plan = ReguliRegenerare.calculeaza(listOf(sarita), listOf(planificata(12, 8)), acum)

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat).isEmpty()
    }

    @Test
    fun `o doza in asteptare care ramane in program nu se atinge`() {
        val neschimbata = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(neschimbata),
            planificate = listOf(planificata(12, 8)),
            acum = acum,
        )

        assertThat(plan.deSters).isEmpty()
        assertThat(plan.deAdaugat).isEmpty()
    }

    @Test
    fun `a doua rulare nu mai produce nimic`() {
        val planificate = listOf(planificata(11, 8), planificata(12, 8))

        val primaRulare = ReguliRegenerare.calculeaza(emptyList(), planificate, acum)
        assertThat(primaRulare.deAdaugat).hasSize(2)

        // Simuleaza aplicarea planului: ocurentele devin doze in asteptare.
        val dupaAplicare = primaRulare.deAdaugat.mapIndexed { index, ocurenta ->
            doza("nou-$index", ocurenta.instant, StareDoza.IN_ASTEPTARE)
        }

        val aDouaRulare = ReguliRegenerare.calculeaza(dupaAplicare, planificate, acum)

        assertThat(aDouaRulare.deSters).isEmpty()
        assertThat(aDouaRulare.deAdaugat).isEmpty()
    }

    @Test
    fun `mutarea orei sterge doza veche si o adauga pe cea noua`() {
        val vecheaOra = doza("d1", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(vecheaOra),
            planificate = listOf(planificata(12, 9)),
            acum = acum,
        )

        assertThat(plan.deSters.map { it.id }).containsExactly("d1")
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(12, 9))
    }

    @Test
    fun `restantele supravietuiesc unei regenerari complete`() {
        val restanta = doza("veche", moment(1, 8), StareDoza.IN_ASTEPTARE)
        val viitoare = doza("noua", moment(12, 8), StareDoza.IN_ASTEPTARE)

        val plan = ReguliRegenerare.calculeaza(
            existente = listOf(restanta, viitoare),
            planificate = listOf(planificata(13, 8)),
            acum = acum,
        )

        assertThat(plan.deSters.map { it.id }).containsExactly("noua")
        assertThat(plan.deAdaugat.map { it.instant }).containsExactly(moment(13, 8))
    }
}
```

Testul `restantele supravietuiesc unei regenerari complete` este cel care apără decizia de produs din specificație: dozele neconfirmate rămân în așteptare pe termen nelimitat, iar editarea unui tratament nu le șterge.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.ReguliRegenerareTest"
```

Expected: FAIL — `Unresolved reference: ReguliRegenerare`.

- [ ] **Step 3: Scrie implementarea**

`app/src/main/java/com/medplanner/domain/dozare/ReguliRegenerare.kt`:

```kotlin
package com.medplanner.domain.dozare

import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import java.time.Instant

/**
 * Ce se schimba in baza atunci cand un tratament este creat, editat sau cand
 * orizontul de generare este extins.
 */
data class PlanRegenerare(
    val deSters: List<Doza>,
    val deAdaugat: List<OcurentaPlanificata>,
)

object ReguliRegenerare {

    /**
     * Invariantul care apara istoricul medical:
     *
     * Se sterg EXCLUSIV dozele aflate in asteptare, cu ora programata in viitor,
     * al caror moment NU mai apare in noul program.
     *
     * Orice doza cu ora programata in trecut ramane neatinsa, indiferent de stare —
     * inclusiv restantele neconfirmate, care nu expira niciodata automat.
     * Orice doza deja confirmata sau sarita ramane neatinsa, chiar daca e in viitor.
     *
     * Conditia „nu mai apare in noul program" nu e o optimizare, ci o necesitate:
     * stergerea e logica, iar randul sters ocupa in continuare indexul unic
     * (tratamentId, programatLa). Daca am sterge si am reinsera acelasi moment,
     * am intra in conflict cu propria noastra piatra funerara.
     */
    fun calculeaza(
        existente: List<Doza>,
        planificate: List<OcurentaPlanificata>,
        acum: Instant,
    ): PlanRegenerare {
        val momentePlanificate = planificate.mapTo(HashSet()) { it.instant }

        val deSters = existente.filter { doza ->
            doza.stare == StareDoza.IN_ASTEPTARE &&
                doza.programatLa.isAfter(acum) &&
                doza.programatLa !in momentePlanificate
        }

        val idDeSters = deSters.mapTo(HashSet()) { it.id }
        val momentePastrate = existente
            .filterNot { it.id in idDeSters }
            .mapTo(HashSet()) { it.programatLa }

        val deAdaugat = planificate.filter { ocurenta ->
            ocurenta.instant.isAfter(acum) && ocurenta.instant !in momentePastrate
        }

        return PlanRegenerare(deSters = deSters, deAdaugat = deAdaugat)
    }
}
```

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.ReguliRegenerareTest"
```

Expected: PASS, 10 teste.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "feat: reguli de regenerare a dozelor la editarea tratamentului"
```

---

## Task 8: Calculul stocului

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/stoc/CalculStoc.kt`
- Test: `app/src/test/java/com/medplanner/domain/CalculStocTest.kt`

**Interfaces:**
- Consumes: `Tratament`, `Program`, `TiparZile` din Task 3
- Produces: `object CalculStoc` cu:
  - `fun dozePeZi(program: Program): Double?` — `null` pentru `LaNevoie`
  - `fun consumMediuZilnic(tratament: Tratament): Double?`
  - `fun zileRamase(tratament: Tratament): Double?`
  - `fun subPrag(tratament: Tratament): Boolean`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/domain/CalculStocTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.stoc.CalculStoc
import com.medplanner.fixturi.tratamentInterval
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class CalculStocTest {

    private val start = LocalDate.of(2026, 9, 1)
    private val trei = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
    private val toleranta = 0.0001

    @Test
    fun `trei ore pe zi inseamna trei doze pe zi`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start)
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0)
    }

    @Test
    fun `trei zile pe saptamana se mediaza la aproape jumatate de doza pe zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0 / 7.0)
    }

    @Test
    fun `la fiecare doua zile inseamna jumatate de doza pe zi`() {
        val tratament = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.LA_N_ZILE,
            intervalZile = 2,
            dataStart = start,
        )
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(0.5)
    }

    @Test
    fun `intervalul de opt ore inseamna trei doze pe zi`() {
        val tratament = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
        assertThat(CalculStoc.dozePeZi(tratament.program)).isWithin(toleranta).of(3.0)
    }

    @Test
    fun `la nevoie nu are consum previzibil`() {
        assertThat(CalculStoc.dozePeZi(Program.LaNevoie(intervalMinimMinute = 240))).isNull()
    }

    @Test
    fun `jumatatea de pastila injumatateste consumul`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, unitatePeDoza = 0.5)
        assertThat(CalculStoc.consumMediuZilnic(tratament)).isWithin(toleranta).of(1.5)
    }

    @Test
    fun `treizeci de pastile la trei pe zi ajung zece zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 30.0)
        assertThat(CalculStoc.zileRamase(tratament)).isWithin(toleranta).of(10.0)
    }

    @Test
    fun `fara stoc introdus nu se poate calcula nimic`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = null)
        assertThat(CalculStoc.zileRamase(tratament)).isNull()
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `stocul pentru doua zile trece sub pragul de trei zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 6.0, pragZile = 3)
        assertThat(CalculStoc.subPrag(tratament)).isTrue()
    }

    @Test
    fun `stocul pentru cinci zile nu trece sub pragul de trei zile`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 15.0, pragZile = 3)
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `fara prag configurat nu se avertizeaza niciodata`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 1.0, pragZile = null)
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }

    @Test
    fun `un tratament la nevoie nu declanseaza avertizare de stoc`() {
        val tratament = tratamentProgramat(ore = trei, dataStart = start, stocCurent = 1.0, pragZile = 3)
            .copy(program = Program.LaNevoie(intervalMinimMinute = 240))
        assertThat(CalculStoc.subPrag(tratament)).isFalse()
    }
}
```

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.CalculStocTest"
```

Expected: FAIL — `Unresolved reference: CalculStoc`.

- [ ] **Step 3: Scrie implementarea**

`app/src/main/java/com/medplanner/domain/stoc/CalculStoc.kt`:

```kotlin
package com.medplanner.domain.stoc

import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament

/**
 * Estimeaza cat mai ajunge stocul unui tratament.
 *
 * Pentru tratamentele la nevoie nu se calculeaza nimic: consumul este imprevizibil
 * si o estimare inventata ar fi mai rea decat absenta ei.
 */
object CalculStoc {

    fun dozePeZi(program: Program): Double? = when (program) {
        is Program.Programat -> when (program.tipar) {
            TiparZile.ZILNIC -> program.ore.size.toDouble()
            TiparZile.ZILE_SAPTAMANA -> program.ore.size * program.zileSaptamana.size / 7.0
            TiparZile.LA_N_ZILE -> program.ore.size / (program.intervalZile ?: 1).toDouble()
        }
        is Program.Interval -> 24.0 / program.intervalOre
        is Program.LaNevoie -> null
    }

    fun consumMediuZilnic(tratament: Tratament): Double? =
        dozePeZi(tratament.program)?.times(tratament.unitatePeDoza)

    fun zileRamase(tratament: Tratament): Double? {
        val stoc = tratament.stocCurent ?: return null
        val consum = consumMediuZilnic(tratament) ?: return null
        if (consum <= 0.0) return null
        return stoc / consum
    }

    fun subPrag(tratament: Tratament): Boolean {
        val prag = tratament.pragZile ?: return false
        val zile = zileRamase(tratament) ?: return false
        return zile < prag
    }
}
```

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.CalculStocTest"
```

Expected: PASS, 12 teste.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "feat: calculul consumului si al pragului de stoc"
```

---

## Task 9: Garda pentru tratamentele la nevoie

Garda **avertizează, nu blochează.** Specificația este explicită: aplicația nu știe mai bine decât omul care are durere. Rezultatul este o informație pe care interfața o afișează, nu o interdicție.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/dozare/GardaLaNevoie.kt`
- Test: `app/src/test/java/com/medplanner/domain/GardaLaNevoieTest.kt`

**Interfaces:**
- Consumes: `Program.LaNevoie`, `Doza` din Task 3
- Produces:
  - `sealed interface RezultatGarda` cu `Permis`, `PreaDevreme(minuteRamase: Long)`, `MaximAtins(maxim: Int)`
  - `object GardaLaNevoie` cu `fun verifica(program: Program.LaNevoie, dozeAzi: List<Doza>, acum: Instant): RezultatGarda`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/domain/GardaLaNevoieTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.dozare.GardaLaNevoie
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.doza
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class GardaLaNevoieTest {

    private val acum: Instant = LocalDateTime.of(2026, 9, 10, 12, 0).atZone(ZONA_RO).toInstant()

    private fun luataAcum(minuteInUrma: Long, id: String = "d1") =
        doza(id, acum.minusSeconds(minuteInUrma * 60), StareDoza.LUATA, confirmatLa = acum.minusSeconds(minuteInUrma * 60))

    @Test
    fun `fara restrictii configurate se permite oricand`() {
        val rezultat = GardaLaNevoie.verifica(Program.LaNevoie(), emptyList(), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `fara nicio doza luata azi se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4)
        val rezultat = GardaLaNevoie.verifica(program, emptyList(), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `la o ora dupa ultima doza cu interval minim de patru ore mai sunt trei ore`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val rezultat = GardaLaNevoie.verifica(program, listOf(luataAcum(60)), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.PreaDevreme(minuteRamase = 180))
    }

    @Test
    fun `dupa trecerea intervalului minim se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val rezultat = GardaLaNevoie.verifica(program, listOf(luataAcum(300)), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `se ia in calcul cea mai recenta doza, nu prima`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val doze = listOf(luataAcum(600, "vechi"), luataAcum(30, "recent"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.PreaDevreme(minuteRamase = 210))
    }

    @Test
    fun `maximul zilnic atins are prioritate fata de intervalul minim`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 2)
        val doze = listOf(luataAcum(600, "a"), luataAcum(30, "b"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.MaximAtins(maxim = 2))
    }

    @Test
    fun `sub maximul zilnic si peste intervalul minim se permite`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4)
        val doze = listOf(luataAcum(600, "a"), luataAcum(300, "b"))
        val rezultat = GardaLaNevoie.verifica(program, doze, acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }

    @Test
    fun `dozele sarite nu conteaza la intervalul minim`() {
        val program = Program.LaNevoie(intervalMinimMinute = 240)
        val sarita = doza("s1", acum.minusSeconds(1800), StareDoza.SARITA)
        val rezultat = GardaLaNevoie.verifica(program, listOf(sarita), acum)
        assertThat(rezultat).isEqualTo(RezultatGarda.Permis)
    }
}
```

Ultimul test fixează o decizie care altfel ar rămâne ambiguă: o doză marcată ca sărită nu a fost administrată, deci nu pornește ceasul intervalului minim.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GardaLaNevoieTest"
```

Expected: FAIL — `Unresolved reference: GardaLaNevoie`.

- [ ] **Step 3: Scrie implementarea**

`app/src/main/java/com/medplanner/domain/dozare/GardaLaNevoie.kt`:

```kotlin
package com.medplanner.domain.dozare

import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.Program
import java.time.Instant
import java.time.temporal.ChronoUnit

sealed interface RezultatGarda {
    data object Permis : RezultatGarda
    data class PreaDevreme(val minuteRamase: Long) : RezultatGarda
    data class MaximAtins(val maxim: Int) : RezultatGarda
}

/**
 * Verifica daca o doza la nevoie poate fi luata acum.
 *
 * Rezultatul este informativ. Interfata AVERTIZEAZA, nu blocheaza:
 * aplicatia nu stie mai bine decat omul care are durere.
 */
object GardaLaNevoie {

    fun verifica(
        program: Program.LaNevoie,
        dozeAzi: List<Doza>,
        acum: Instant,
    ): RezultatGarda {
        val confirmate = dozeAzi.mapNotNull { it.confirmatLa }

        program.maximZilnic?.let { maxim ->
            if (confirmate.size >= maxim) return RezultatGarda.MaximAtins(maxim)
        }

        program.intervalMinimMinute?.let { minim ->
            val ultima = confirmate.maxOrNull() ?: return RezultatGarda.Permis
            val trecute = ChronoUnit.MINUTES.between(ultima, acum)
            if (trecute < minim) return RezultatGarda.PreaDevreme(minim - trecute)
        }

        return RezultatGarda.Permis
    }
}
```

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.GardaLaNevoieTest"
```

Expected: PASS, 8 teste.

- [ ] **Step 5: Rulează întreaga suită**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, 54 de teste. Domeniul este complet și integral acoperit.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: garda de interval minim si maxim zilnic pentru dozele la nevoie"
```

---

## Task 10: Convertoare Room pentru `java.time`

**Files:**
- Create: `app/src/main/java/com/medplanner/data/db/Convertoare.kt`
- Test: `app/src/test/java/com/medplanner/data/ConvertoareTest.kt`

**Interfaces:**
- Consumes: nimic
- Produces: `class Convertoare` cu perechi `@TypeConverter` pentru `LocalDate`, `LocalTime`, `LocalDateTime`, `Instant`, `List<LocalTime>`, `Set<DayOfWeek>`

**Formatul de stocare**, ales pentru a fi lizibil la inspecția manuală a bazei acolo unde contează:

| Tip Kotlin | Coloană SQLite | Format |
|---|---|---|
| `LocalDate` | `INTEGER` | zi epocală |
| `LocalTime` | `INTEGER` | secunda din zi |
| `LocalDateTime` | `TEXT` | ISO-8601, lizibil în inspector |
| `Instant` | `INTEGER` | milisecunde epocale |
| `List<LocalTime>` | `TEXT` | secunde din zi, separate prin virgulă |
| `Set<DayOfWeek>` | `TEXT` | valori 1–7, separate prin virgulă |

Enumerările nu au nevoie de convertoare: Room le stochează automat ca text, folosind `name`. Interogările din Task 12 se bazează pe acest lucru (`stare = 'IN_ASTEPTARE'`), iar testele DAO îl verifică.

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/data/ConvertoareTest.kt`:

```kotlin
package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.Convertoare
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ConvertoareTest {

    private val c = Convertoare()

    @Test
    fun `o data face dus-intors fara pierdere`() {
        val data = LocalDate.of(2026, 3, 29)
        assertThat(c.spreLocalDate(c.dinLocalDate(data))).isEqualTo(data)
    }

    @Test
    fun `o ora face dus-intors fara pierdere`() {
        val ora = LocalTime.of(22, 45)
        assertThat(c.spreLocalTime(c.dinLocalTime(ora))).isEqualTo(ora)
    }

    @Test
    fun `un moment local face dus-intors fara pierdere`() {
        val moment = LocalDateTime.of(2026, 10, 25, 3, 30)
        assertThat(c.spreLocalDateTime(c.dinLocalDateTime(moment))).isEqualTo(moment)
    }

    @Test
    fun `un instant face dus-intors la precizie de milisecunda`() {
        val instant = Instant.ofEpochMilli(1_790_000_000_123L)
        assertThat(c.spreInstant(c.dinInstant(instant))).isEqualTo(instant)
    }

    @Test
    fun `o lista de ore isi pastreaza ordinea`() {
        val ore = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0))
        assertThat(c.spreListaOre(c.dinListaOre(ore))).containsExactlyElementsIn(ore).inOrder()
    }

    @Test
    fun `o lista goala de ore ramane goala, nu devine null`() {
        assertThat(c.spreListaOre(c.dinListaOre(emptyList()))).isEmpty()
    }

    @Test
    fun `zilele saptamanii fac dus-intors`() {
        val zile = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertThat(c.spreZileSaptamana(c.dinZileSaptamana(zile))).containsExactlyElementsIn(zile)
    }

    @Test
    fun `valorile nule raman nule in ambele sensuri`() {
        assertThat(c.dinLocalDate(null)).isNull()
        assertThat(c.spreLocalDate(null)).isNull()
        assertThat(c.dinListaOre(null)).isNull()
        assertThat(c.spreListaOre(null)).isNull()
        assertThat(c.dinZileSaptamana(null)).isNull()
        assertThat(c.spreZileSaptamana(null)).isNull()
    }
}
```

Testul cu lista goală există pentru că o implementare naivă bazată pe `split(",")` transformă șirul gol într-o listă cu un element gol, iar de acolo urmează un `NumberFormatException` la citire — un defect care apare abia la primul tratament fără ore configurate.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ConvertoareTest"
```

Expected: FAIL — `Unresolved reference: Convertoare`.

- [ ] **Step 3: Scrie implementarea**

`app/src/main/java/com/medplanner/data/db/Convertoare.kt`:

```kotlin
package com.medplanner.data.db

import androidx.room.TypeConverter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class Convertoare {

    @TypeConverter fun dinLocalDate(valoare: LocalDate?): Long? = valoare?.toEpochDay()
    @TypeConverter fun spreLocalDate(valoare: Long?): LocalDate? = valoare?.let(LocalDate::ofEpochDay)

    @TypeConverter fun dinLocalTime(valoare: LocalTime?): Int? = valoare?.toSecondOfDay()

    // `ofSecondOfDay` primeste Long, nu Int — referinta de metoda nu se potriveste aici.
    @TypeConverter fun spreLocalTime(valoare: Int?): LocalTime? =
        valoare?.let { LocalTime.ofSecondOfDay(it.toLong()) }

    @TypeConverter fun dinLocalDateTime(valoare: LocalDateTime?): String? = valoare?.toString()
    @TypeConverter fun spreLocalDateTime(valoare: String?): LocalDateTime? = valoare?.let(LocalDateTime::parse)

    @TypeConverter fun dinInstant(valoare: Instant?): Long? = valoare?.toEpochMilli()
    @TypeConverter fun spreInstant(valoare: Long?): Instant? = valoare?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun dinListaOre(valoare: List<LocalTime>?): String? =
        valoare?.joinToString(SEPARATOR) { it.toSecondOfDay().toString() }

    @TypeConverter
    fun spreListaOre(valoare: String?): List<LocalTime>? = when {
        valoare == null -> null
        valoare.isEmpty() -> emptyList()
        else -> valoare.split(SEPARATOR).map { LocalTime.ofSecondOfDay(it.toLong()) }
    }

    @TypeConverter
    fun dinZileSaptamana(valoare: Set<DayOfWeek>?): String? =
        valoare?.sortedBy { it.value }?.joinToString(SEPARATOR) { it.value.toString() }

    @TypeConverter
    fun spreZileSaptamana(valoare: String?): Set<DayOfWeek>? = when {
        valoare == null -> null
        valoare.isEmpty() -> emptySet()
        else -> valoare.split(SEPARATOR).map { DayOfWeek.of(it.toInt()) }.toSet()
    }

    private companion object {
        const val SEPARATOR = ","
    }
}
```

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ConvertoareTest"
```

Expected: PASS, 8 teste.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "feat: convertoare Room pentru tipurile java.time"
```

---

## Task 11: Entități Room și baza de date

Domeniul folosește tipuri sigilate (`Program`, `Terminare`); baza de date folosește coloane aplatizate, pentru că SQLite nu are tipuri sumă. Discriminatorii `TipProgram` și `TipTerminare` există exclusiv în stratul de date. Maparea între cele două reprezentări e Task 13.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/db/entitate/TipuriPersistenta.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/PersoanaEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/TratamentEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/DozaEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/MiscareStocEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/EvenimentAlarmaEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/MedPlannerDatabase.kt`
- Modify: `app/build.gradle.kts` (export schema)

**Interfaces:**
- Consumes: `Convertoare` din Task 10, enumerările de domeniu din Task 3
- Produces: `MedPlannerDatabase` (versiune 1) și cele cinci entități. Task 12 adaugă DAO-urile.

- [ ] **Step 1: Activează exportul schemei**

Schema exportată e obligatorie de la prima versiune: fără ea, migrările viitoare nu pot fi testate, iar backup-urile vechi devin nerestaurabile.

În `app/build.gradle.kts`, adaugă **la nivelul de sus al fișierului**, după blocul `android { ... }` — `ksp` este o extensie proprie, nu face parte din `android`:

```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```

Și, în interiorul blocului `android`, imediat după `buildTypes`:

```kotlin
    sourceSets {
        getByName("test") {
            assets.srcDirs(files("$projectDir/schemas"))
        }
    }
```

- [ ] **Step 2: Scrie discriminatorii de persistență**

`app/src/main/java/com/medplanner/data/db/entitate/TipuriPersistenta.kt`:

```kotlin
package com.medplanner.data.db.entitate

/**
 * Discriminatori folositi doar pentru aplatizarea tipurilor sigilate din domeniu
 * in coloane SQLite. Nu au corespondent in `domain` si nu trebuie folositi acolo.
 */
enum class TipProgram { PROGRAMAT, INTERVAL, LA_NEVOIE }

enum class TipTerminare { FARA_TERMEN, LA_DATA, DUPA_N_ZILE }

enum class TipEvenimentAlarma {
    ARMATA, DECLANSATA, RATATA_REPARATA, REPROGRAMATA, PORNIRE_SISTEM, SCHIMBARE_FUS
}
```

- [ ] **Step 3: Scrie entitățile**

`PersoanaEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "persoane")
data class PersoanaEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val nume: String,
    val dataNasterii: LocalDate?,
    val culoare: Int,
    val initiala: String,
    val note: String,
    val medicNume: String?,
    val medicTelefon: String?,
    val activa: Boolean,
    val dispozitivProprietarId: String?,
    val escaladareMinute: Int?,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

`TratamentEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.TiparZile
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "tratamente",
    indices = [Index("persoanaId"), Index("activ")],
)
data class TratamentEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val persoanaId: String,
    val denumire: String,
    val doza: String,
    val forma: FormaMedicament,
    val pozaCale: String?,
    val note: String?,
    val relatieMasa: RelatieMasa,
    val dataStart: LocalDate,

    // Terminare aplatizata
    val tipTerminare: TipTerminare,
    val dataStop: LocalDate?,
    val numarZile: Int?,

    // Program aplatizat
    val tipProgram: TipProgram,
    val ore: List<LocalTime>?,
    val tiparZile: TiparZile?,
    val zileSaptamana: Set<DayOfWeek>?,
    val intervalZile: Int?,
    val oraAncora: LocalTime?,
    val intervalOre: Int?,
    val intervalMinimMinute: Int?,
    val maximZilnic: Int?,

    val stocCurent: Double?,
    val unitatePeDoza: Double,
    val pragZile: Int?,
    val activ: Boolean,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

`DozaEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.domain.model.StareDoza
import java.time.LocalDateTime

@Entity(
    tableName = "doze",
    indices = [
        Index(value = ["tratamentId", "programatLa"], unique = true),
        Index("persoanaId"),
        Index("programatLa"),
    ],
)
data class DozaEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val persoanaId: String,
    /** Milisecunde epocale. Coloana e Long direct, nu Instant, ca sa poata fi comparata in SQL. */
    val programatLa: Long,
    val programatLocal: LocalDateTime,
    val stare: StareDoza,
    val amanatPanaLa: Long?,
    val numarAmanari: Int,
    val declansatLa: Long?,
    val confirmatLa: Long?,
    val nota: String?,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

Momentele din `DozaEntity` sunt `Long`, nu `Instant`, deliberat: interogarea „următoarea doză scadentă" din Task 12 compară și sortează după `COALESCE(amanatPanaLa, programatLa)` direct în SQL, iar asta cere o coloană numerică nemediată de convertor.

`MiscareStocEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.domain.model.MotivStoc

@Entity(tableName = "miscari_stoc", indices = [Index("tratamentId")])
data class MiscareStocEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val delta: Double,
    val motiv: MotivStoc,
    val dozaId: String?,
    val laData: Long,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

`EvenimentAlarmaEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Jurnal de diagnostic, strict local. Nu se sincronizeaza niciodata
 * si nu poarta campurile comune de sincronizare.
 */
@Entity(tableName = "evenimente_alarma", indices = [Index("actualAt")])
data class EvenimentAlarmaEntity(
    @PrimaryKey val id: String,
    val dozaId: String?,
    val tip: TipEvenimentAlarma,
    val plannedAt: Long?,
    val actualAt: Long,
    val deltaMs: Long?,
    val sursa: String,
)
```

- [ ] **Step 4: Scrie baza de date**

`app/src/main/java/com/medplanner/data/db/MedPlannerDatabase.kt`:

```kotlin
package com.medplanner.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity

@Database(
    entities = [
        PersoanaEntity::class,
        TratamentEntity::class,
        DozaEntity::class,
        MiscareStocEntity::class,
        EvenimentAlarmaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Convertoare::class)
abstract class MedPlannerDatabase : RoomDatabase()
```

DAO-urile se adaugă în Task 12.

- [ ] **Step 5: Compilează și verifică generarea schemei**

```powershell
.\gradlew.bat :app:kspDebugKotlin
```

Expected: `BUILD SUCCESSFUL` și apariția fișierului `app/schemas/com.medplanner.data.db.MedPlannerDatabase/1.json`.

Dacă Room raportează că nu știe să persiste o enumerare, adaugă o pereche de `@TypeConverter` pentru ea în `Convertoare.kt`, după modelul celor existente, folosind `name` la scriere și `valueOf` la citire.

- [ ] **Step 6: Verifică faptul că schema a fost scrisă**

```powershell
Test-Path "app\schemas\com.medplanner.data.db.MedPlannerDatabase\1.json"
```

Expected: `True`. Fișierul se urcă în git — este referința pentru toate migrările viitoare.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: entitati Room, baza de date versiunea 1 si export de schema"
```

---

## Task 12: DAO-uri și testele lor pe Robolectric

**Files:**
- Create: `app/src/main/java/com/medplanner/data/db/dao/PersoanaDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/TratamentDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/MiscareStocDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/EvenimentAlarmaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/MedPlannerDatabase.kt`
- Test: `app/src/test/java/com/medplanner/data/DozaDaoTest.kt`

**Interfaces:**
- Consumes: entitățile și `MedPlannerDatabase` din Task 11
- Produces: `MedPlannerDatabase.persoanaDao()`, `.tratamentDao()`, `.dozaDao()`, `.miscareStocDao()`, `.evenimentAlarmaDao()`.
  Metoda cea mai importantă pentru faza 1B: `DozaDao.urmatoareaScadenta(acum: Long): DozaEntity?`

- [ ] **Step 1: Scrie testul care eșuează**

`app/src/test/java/com/medplanner/data/DozaDaoTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.StareDoza
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class DozaDaoTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var dao: DozaDao

    private val acum = 1_790_000_000_000L
    private val ora = 3_600_000L

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.dozaDao()
    }

    @After
    fun inchide() {
        db.close()
    }

    private fun entitate(
        id: String,
        programatLa: Long,
        stare: StareDoza = StareDoza.IN_ASTEPTARE,
        amanatPanaLa: Long? = null,
        declansatLa: Long? = null,
        tratamentId: String = "tr-1",
    ) = DozaEntity(
        id = id,
        gospodarieId = "gosp",
        tratamentId = tratamentId,
        persoanaId = "pers",
        programatLa = programatLa,
        programatLocal = LocalDateTime.of(2026, 9, 10, 8, 0),
        stare = stare,
        amanatPanaLa = amanatPanaLa,
        numarAmanari = 0,
        declansatLa = declansatLa,
        confirmatLa = null,
        nota = null,
        creatLa = 0L,
        modificatLa = 0L,
        dispozitivOrigine = "disp",
        sters = false,
        sincronizatLa = null,
    )

    @Test
    fun `o doza inserata poate fi citita dupa id`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        assertThat(dao.dupaId("d1")?.id).isEqualTo("d1")
    }

    @Test
    fun `urmatoarea scadenta este cea mai apropiata doza in asteptare`() = runTest {
        dao.insereaza(
            listOf(
                entitate("tarziu", acum + 3 * ora),
                entitate("devreme", acum + ora),
                entitate("mediu", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("devreme")
    }

    @Test
    fun `dozele confirmate sunt ignorate de urmatoarea scadenta`() = runTest {
        dao.insereaza(
            listOf(
                entitate("luata", acum + ora, stare = StareDoza.LUATA),
                entitate("asteptare", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("asteptare")
    }

    @Test
    fun `amanarea muta doza in coada ordinii`() = runTest {
        dao.insereaza(
            listOf(
                entitate("amanata", acum + ora, amanatPanaLa = acum + 5 * ora),
                entitate("normala", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("normala")
    }

    @Test
    fun `dozele din trecut nu apar ca urmatoarea scadenta`() = runTest {
        dao.insereaza(listOf(entitate("restanta", acum - ora)))
        assertThat(dao.urmatoareaScadenta(acum)).isNull()
    }

    @Test
    fun `dozele ratate si nedeclansate sunt raportate cainelui de paza`() = runTest {
        dao.insereaza(
            listOf(
                entitate("ratata", acum - 2 * ora),
                entitate("sunata", acum - ora, declansatLa = acum - ora),
                entitate("viitoare", acum + ora),
            )
        )
        assertThat(dao.ratateNedeclansate(acum).map { it.id }).containsExactly("ratata")
    }

    @Test
    fun `stergerea logica ascunde doza din interogari`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        dao.stergeLogic(listOf("d1"), acum)

        assertThat(dao.dupaId("d1")).isNull()
        assertThat(dao.urmatoareaScadenta(acum)).isNull()
        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(1)
    }

    @Test
    fun `aceeasi ora pentru acelasi tratament nu produce randuri duplicate`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        dao.insereaza(listOf(entitate("d2", acum + ora)))

        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(1)
    }

    @Test
    fun `acelasi moment pentru tratamente diferite este permis`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora, tratamentId = "tr-1")))
        dao.insereaza(listOf(entitate("d2", acum + ora, tratamentId = "tr-2")))

        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(2)
    }
}
```

Ultimele două teste apără indexul unic: regenerarea trebuie să fie idempotentă pentru un tratament, dar două medicamente luate la aceeași oră sunt un caz normal, nu un conflict.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.DozaDaoTest"
```

Expected: FAIL — `Unresolved reference: dozaDao`.

- [ ] **Step 3: Scrie `DozaDao`**

`app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.DozaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DozaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(doze: List<DozaEntity>)

    @Update
    suspend fun actualizeaza(doza: DozaEntity)

    @Query("SELECT * FROM doze WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): DozaEntity?

    /**
     * Prima doza scadenta din intreaga baza, indiferent de persoana.
     * Faza 1B armeaza o singura alarma, pentru randul returnat de aceasta interogare.
     */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) > :acum
        ORDER BY COALESCE(amanatPanaLa, programatLa) ASC
        LIMIT 1
        """
    )
    suspend fun urmatoareaScadenta(acum: Long): DozaEntity?

    /** Doze cu ora efectiva trecuta care nu au sunat niciodata. Sursa de adevar a cainelui de paza. */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) <= :acum
          AND declansatLa IS NULL
        ORDER BY COALESCE(amanatPanaLa, programatLa) ASC
        """
    )
    suspend fun ratateNedeclansate(acum: Long): List<DozaEntity>

    @Query("SELECT * FROM doze WHERE sters = 0 AND tratamentId = :tratamentId ORDER BY programatLa")
    suspend fun aleTratamentului(tratamentId: String): List<DozaEntity>

    @Query("SELECT * FROM doze WHERE sters = 0 AND programatLa BETWEEN :de AND :panaLa ORDER BY programatLa")
    fun intreMomente(de: Long, panaLa: Long): Flow<List<DozaEntity>>

    /** Restantele: ora trecuta, inca neconfirmate, oricat de vechi. */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) <= :acum
        ORDER BY programatLa DESC
        """
    )
    fun restante(acum: Long): Flow<List<DozaEntity>>

    @Query("UPDATE doze SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id IN (:ids)")
    suspend fun stergeLogic(ids: List<String>, acum: Long)

    /** Numai pentru teste: numara inclusiv randurile sterse logic. */
    @Query("SELECT COUNT(*) FROM doze")
    suspend fun numarTotalInclusivSterse(): Int
}
```

- [ ] **Step 4: Scrie celelalte patru DAO-uri**

`PersoanaDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.PersoanaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersoanaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(persoana: PersoanaEntity)

    @Update
    suspend fun actualizeaza(persoana: PersoanaEntity)

    @Query("SELECT * FROM persoane WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): PersoanaEntity?

    @Query("SELECT * FROM persoane WHERE sters = 0 AND activa = 1 ORDER BY nume")
    fun active(): Flow<List<PersoanaEntity>>

    @Query("SELECT * FROM persoane WHERE sters = 0 ORDER BY activa DESC, nume")
    fun toate(): Flow<List<PersoanaEntity>>

    @Query("UPDATE persoane SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id = :id")
    suspend fun stergeLogic(id: String, acum: Long)
}
```

`TratamentDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.TratamentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TratamentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(tratament: TratamentEntity)

    @Update
    suspend fun actualizeaza(tratament: TratamentEntity)

    @Query("SELECT * FROM tratamente WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): TratamentEntity?

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND activ = 1")
    suspend fun toateActive(): List<TratamentEntity>

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND persoanaId = :persoanaId ORDER BY activ DESC, denumire")
    fun alePersoanei(persoanaId: String): Flow<List<TratamentEntity>>

    @Query("UPDATE tratamente SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id = :id")
    suspend fun stergeLogic(id: String, acum: Long)
}
```

`MiscareStocDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.MiscareStocEntity

@Dao
interface MiscareStocDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(miscare: MiscareStocEntity)

    @Query("SELECT * FROM miscari_stoc WHERE sters = 0 AND tratamentId = :tratamentId ORDER BY laData DESC")
    suspend fun aleTratamentului(tratamentId: String): List<MiscareStocEntity>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM miscari_stoc WHERE sters = 0 AND tratamentId = :tratamentId")
    suspend fun soldul(tratamentId: String): Double
}
```

`EvenimentAlarmaDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity

@Dao
interface EvenimentAlarmaDao {

    @Insert
    suspend fun insereaza(eveniment: EvenimentAlarmaEntity)

    @Query("SELECT * FROM evenimente_alarma WHERE actualAt >= :de ORDER BY actualAt DESC")
    suspend fun de(de: Long): List<EvenimentAlarmaEntity>

    /** Jurnalul se pastreaza 30 de zile. Aici e singura stergere fizica din tot proiectul. */
    @Query("DELETE FROM evenimente_alarma WHERE actualAt < :inainteDe")
    suspend fun curata(inainteDe: Long)
}
```

Ștergerea fizică din `EvenimentAlarmaDao.curata` este singura excepție admisă de la regula globală, pentru că jurnalul de diagnostic nu se sincronizează și nu are valoare istorică dincolo de fereastra de 30 de zile.

- [ ] **Step 5: Leagă DAO-urile de bază**

În `MedPlannerDatabase.kt`, adaugă importurile DAO-urilor și corpul clasei:

```kotlin
abstract class MedPlannerDatabase : RoomDatabase() {
    abstract fun persoanaDao(): PersoanaDao
    abstract fun tratamentDao(): TratamentDao
    abstract fun dozaDao(): DozaDao
    abstract fun miscareStocDao(): MiscareStocDao
    abstract fun evenimentAlarmaDao(): EvenimentAlarmaDao
}
```

- [ ] **Step 6: Rulează testele DAO și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.DozaDaoTest"
```

Expected: PASS, 9 teste.

Dacă testele eșuează la comparația `stare = 'IN_ASTEPTARE'`, înseamnă că Room nu stochează enumerarea ca text. Verifică fișierul `app/schemas/.../1.json` pentru tipul coloanei `stare`. Dacă este `INTEGER`, adaugă în `Convertoare.kt`:

```kotlin
    @TypeConverter fun dinStareDoza(valoare: StareDoza?): String? = valoare?.name
    @TypeConverter fun spreStareDoza(valoare: String?): StareDoza? = valoare?.let(StareDoza::valueOf)
```

și regenerează schema.

- [ ] **Step 7: Rulează întreaga suită**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, 71 de teste.

- [ ] **Step 8: Commit**

```powershell
git add -A
git commit -m "feat: DAO-uri Room si interogarea urmatoarei doze scadente"
```

---

## Task 13: Maparea între domeniu și persistență

**Files:**
- Create: `app/src/main/java/com/medplanner/data/mapper/PersoanaMapper.kt`
- Create: `app/src/main/java/com/medplanner/data/mapper/TratamentMapper.kt`
- Create: `app/src/main/java/com/medplanner/data/mapper/DozaMapper.kt`
- Test: `app/src/test/java/com/medplanner/data/TratamentMapperTest.kt`

**Interfaces:**
- Consumes: entitățile din Task 11, modelele de domeniu din Task 3
- Produces: funcții de extensie `spreDomeniu()` și `spreEntitate()` pentru `Persoana`, `Tratament`, `Doza`, în pachetul `com.medplanner.data.mapper`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/data/TratamentMapperTest.kt`:

```kotlin
package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.entitate.TipProgram
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.fixturi.tratamentInterval
import com.medplanner.fixturi.tratamentProgramat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class TratamentMapperTest {

    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `un program cu ore fixe face dus-intors fara pierdere`() {
        val original = tratamentProgramat(
            ore = listOf(LocalTime.of(8, 0), LocalTime.of(22, 0)),
            dataStart = start,
        )
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `un program pe zile de saptamana isi pastreaza zilele`() {
        val original = tratamentProgramat(
            ore = listOf(LocalTime.of(9, 0)),
            tipar = TiparZile.ZILE_SAPTAMANA,
            zileSaptamana = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            dataStart = start,
        )
        val reconstruit = original.spreEntitate().spreDomeniu()
        val program = reconstruit.program as Program.Programat
        assertThat(program.zileSaptamana).containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
    }

    @Test
    fun `un program la interval face dus-intors fara pierdere`() {
        val original = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `un program la nevoie face dus-intors fara pierdere`() {
        val original = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
            .copy(program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4))
        assertThat(original.spreEntitate().spreDomeniu()).isEqualTo(original)
    }

    @Test
    fun `cele trei feluri de terminare fac dus-intors`() {
        val fara = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
        val laData = fara.copy(terminare = Terminare.LaData(LocalDate.of(2026, 9, 20)))
        val dupaZile = fara.copy(terminare = Terminare.DupaNZile(7))

        assertThat(fara.spreEntitate().spreDomeniu().terminare).isEqualTo(Terminare.FaraTermen)
        assertThat(laData.spreEntitate().spreDomeniu().terminare)
            .isEqualTo(Terminare.LaData(LocalDate.of(2026, 9, 20)))
        assertThat(dupaZile.spreEntitate().spreDomeniu().terminare).isEqualTo(Terminare.DupaNZile(7))
    }

    @Test
    fun `un program la interval nu scrie coloanele programului cu ore fixe`() {
        val entitate = tratamentInterval(oraAncora = LocalTime.of(6, 0), intervalOre = 8, dataStart = start)
            .spreEntitate()

        assertThat(entitate.tipProgram).isEqualTo(TipProgram.INTERVAL)
        assertThat(entitate.ore).isNull()
        assertThat(entitate.tiparZile).isNull()
        assertThat(entitate.zileSaptamana).isNull()
    }

    @Test
    fun `o inregistrare corupta esueaza cu un mesaj clar, nu cu NullPointerException`() {
        val corupta = tratamentProgramat(ore = listOf(LocalTime.of(9, 0)), dataStart = start)
            .spreEntitate()
            .copy(ore = null)

        val eroare = assertThrows(IllegalArgumentException::class.java) { corupta.spreDomeniu() }
        assertThat(eroare).hasMessageThat().contains("ore")
    }
}
```

Ultimul test contează: o bază coruptă trebuie să spună ce coloană lipsește, nu să arunce o excepție anonimă la trei niveluri distanță de cauză.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.TratamentMapperTest"
```

Expected: FAIL — `Unresolved reference: spreEntitate`.

- [ ] **Step 3: Scrie `TratamentMapper`**

`app/src/main/java/com/medplanner/data/mapper/TratamentMapper.kt`:

```kotlin
package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.TipProgram
import com.medplanner.data.db.entitate.TipTerminare
import com.medplanner.data.db.entitate.TratamentEntity
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.Tratament

fun TratamentEntity.spreDomeniu(): Tratament = Tratament(
    id = id,
    gospodarieId = gospodarieId,
    persoanaId = persoanaId,
    denumire = denumire,
    doza = doza,
    forma = forma,
    pozaCale = pozaCale,
    note = note,
    relatieMasa = relatieMasa,
    dataStart = dataStart,
    terminare = terminareDeDomeniu(),
    program = programDeDomeniu(),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    activ = activ,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

private fun TratamentEntity.terminareDeDomeniu(): Terminare = when (tipTerminare) {
    TipTerminare.FARA_TERMEN -> Terminare.FaraTermen
    TipTerminare.LA_DATA -> Terminare.LaData(
        requireNotNull(dataStop) { "Tratamentul $id are tipTerminare LA_DATA dar coloana dataStop este goala." }
    )
    TipTerminare.DUPA_N_ZILE -> Terminare.DupaNZile(
        requireNotNull(numarZile) { "Tratamentul $id are tipTerminare DUPA_N_ZILE dar coloana numarZile este goala." }
    )
}

private fun TratamentEntity.programDeDomeniu(): Program = when (tipProgram) {
    TipProgram.PROGRAMAT -> Program.Programat(
        ore = requireNotNull(ore) { "Tratamentul $id are tipProgram PROGRAMAT dar coloana ore este goala." },
        tipar = requireNotNull(tiparZile) { "Tratamentul $id are tipProgram PROGRAMAT dar coloana tiparZile este goala." },
        zileSaptamana = zileSaptamana ?: emptySet(),
        intervalZile = intervalZile,
    )
    TipProgram.INTERVAL -> Program.Interval(
        oraAncora = requireNotNull(oraAncora) { "Tratamentul $id are tipProgram INTERVAL dar coloana oraAncora este goala." },
        intervalOre = requireNotNull(intervalOre) { "Tratamentul $id are tipProgram INTERVAL dar coloana intervalOre este goala." },
    )
    TipProgram.LA_NEVOIE -> Program.LaNevoie(
        intervalMinimMinute = intervalMinimMinute,
        maximZilnic = maximZilnic,
    )
}

fun Tratament.spreEntitate(): TratamentEntity {
    val programat = program as? Program.Programat
    val interval = program as? Program.Interval
    val laNevoie = program as? Program.LaNevoie

    return TratamentEntity(
        id = id,
        gospodarieId = gospodarieId,
        persoanaId = persoanaId,
        denumire = denumire,
        doza = doza,
        forma = forma,
        pozaCale = pozaCale,
        note = note,
        relatieMasa = relatieMasa,
        dataStart = dataStart,

        tipTerminare = when (terminare) {
            is Terminare.FaraTermen -> TipTerminare.FARA_TERMEN
            is Terminare.LaData -> TipTerminare.LA_DATA
            is Terminare.DupaNZile -> TipTerminare.DUPA_N_ZILE
        },
        dataStop = (terminare as? Terminare.LaData)?.data,
        numarZile = (terminare as? Terminare.DupaNZile)?.zile,

        tipProgram = when (program) {
            is Program.Programat -> TipProgram.PROGRAMAT
            is Program.Interval -> TipProgram.INTERVAL
            is Program.LaNevoie -> TipProgram.LA_NEVOIE
        },
        ore = programat?.ore,
        tiparZile = programat?.tipar,
        zileSaptamana = programat?.zileSaptamana,
        intervalZile = programat?.intervalZile,
        oraAncora = interval?.oraAncora,
        intervalOre = interval?.intervalOre,
        intervalMinimMinute = laNevoie?.intervalMinimMinute,
        maximZilnic = laNevoie?.maximZilnic,

        stocCurent = stocCurent,
        unitatePeDoza = unitatePeDoza,
        pragZile = pragZile,
        activ = activ,
        creatLa = creatLa,
        modificatLa = modificatLa,
        dispozitivOrigine = dispozitivOrigine,
        sters = sters,
        sincronizatLa = sincronizatLa,
    )
}
```

- [ ] **Step 4: Scrie `DozaMapper` și `PersoanaMapper`**

`app/src/main/java/com/medplanner/data/mapper/DozaMapper.kt`:

```kotlin
package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.Doza
import java.time.Instant

fun DozaEntity.spreDomeniu(): Doza = Doza(
    id = id,
    gospodarieId = gospodarieId,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = Instant.ofEpochMilli(programatLa),
    programatLocal = programatLocal,
    stare = stare,
    amanatPanaLa = amanatPanaLa?.let(Instant::ofEpochMilli),
    numarAmanari = numarAmanari,
    declansatLa = declansatLa?.let(Instant::ofEpochMilli),
    confirmatLa = confirmatLa?.let(Instant::ofEpochMilli),
    nota = nota,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

fun Doza.spreEntitate(): DozaEntity = DozaEntity(
    id = id,
    gospodarieId = gospodarieId,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = programatLa.toEpochMilli(),
    programatLocal = programatLocal,
    stare = stare,
    amanatPanaLa = amanatPanaLa?.toEpochMilli(),
    numarAmanari = numarAmanari,
    declansatLa = declansatLa?.toEpochMilli(),
    confirmatLa = confirmatLa?.toEpochMilli(),
    nota = nota,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)
```

`app/src/main/java/com/medplanner/data/mapper/PersoanaMapper.kt`:

```kotlin
package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.domain.model.Persoana

fun PersoanaEntity.spreDomeniu(): Persoana = Persoana(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = dataNasterii,
    culoare = culoare,
    initiala = initiala,
    note = note,
    medicNume = medicNume,
    medicTelefon = medicTelefon,
    activa = activa,
    dispozitivProprietarId = dispozitivProprietarId,
    escaladareMinute = escaladareMinute,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

fun Persoana.spreEntitate(): PersoanaEntity = PersoanaEntity(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = dataNasterii,
    culoare = culoare,
    initiala = initiala,
    note = note,
    medicNume = medicNume,
    medicTelefon = medicTelefon,
    activa = activa,
    dispozitivProprietarId = dispozitivProprietarId,
    escaladareMinute = escaladareMinute,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)
```

- [ ] **Step 5: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.TratamentMapperTest"
```

Expected: PASS, 7 teste.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: maparea intre modelele de domeniu si entitatile Room"
```

---

## Task 14: Ceas, identitatea dispozitivului, injecție și repository-uri

Ceasul devine o dependență injectată, nu un apel direct la `Instant.now()`. Fără asta, faza 1B nu poate testa motorul de alarme fără să aștepte ore reale.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/Ceas.kt`
- Create: `app/src/main/java/com/medplanner/data/CeasSistem.kt`
- Create: `app/src/main/java/com/medplanner/data/IdentitateDispozitiv.kt`
- Create: `app/src/main/java/com/medplanner/data/di/ModulDate.kt`
- Create: `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`
- Create: `app/src/main/java/com/medplanner/data/repository/PersoanaRepository.kt`
- Create: `app/src/main/java/com/medplanner/data/repository/TratamentRepository.kt`
- Create: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Modify: `app/src/test/java/com/medplanner/fixturi/Fixturi.kt`
- Test: `app/src/test/java/com/medplanner/data/TratamentRepositoryTest.kt`

**Interfaces:**
- Consumes: DAO-urile din Task 12, maparea din Task 13
- Produces:
  - `interface Ceas { fun acum(): Instant; fun zona(): ZoneId }` în `com.medplanner.domain`
  - `interface IdentitateDispozitiv { val dispozitivId: String; val gospodarieId: String }`
  - `TratamentRepository.salveaza(tratament: Tratament)`, `.dupaId(id): Tratament?`, `.toateActive(): List<Tratament>`, `.alePersoanei(persoanaId): Flow<List<Tratament>>`, `.sterge(id)`
  - `DozaRepository.confirma(dozaId, laMomentul)`, `.amana(dozaId, panaLa)`, `.sari(dozaId)`, `.urmatoareaScadenta(): Doza?`, `.restante(): Flow<List<Doza>>`
  - `class CeasFix(moment, zona)` în fixturi

- [ ] **Step 1: Scrie ceasul și fixtura lui**

`app/src/main/java/com/medplanner/domain/Ceas.kt`:

```kotlin
package com.medplanner.domain

import java.time.Instant
import java.time.ZoneId

/**
 * Sursa de timp a aplicatiei. Injectata peste tot, niciodata apelata direct ca `Instant.now()`.
 * Motorul de alarme din faza 1B se testeaza inlocuind implementarea, nu asteptand ore reale.
 */
interface Ceas {
    fun acum(): Instant
    fun zona(): ZoneId
}
```

Adaugă la finalul fișierului `app/src/test/java/com/medplanner/fixturi/Fixturi.kt`:

```kotlin
class CeasFix(
    private var moment: Instant,
    private val zona: ZoneId = ZONA_RO,
) : com.medplanner.domain.Ceas {
    override fun acum(): Instant = moment
    override fun zona(): ZoneId = zona

    fun avanseaza(secunde: Long) {
        moment = moment.plusSeconds(secunde)
    }
}
```

- [ ] **Step 2: Scrie testul care eșuează**

`app/src/test/java/com/medplanner/data/TratamentRepositoryTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class TratamentRepositoryTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var repository: TratamentRepository

    private val momentFix = Instant.ofEpochMilli(1_790_000_000_000L)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp-fix"
        override val gospodarieId = "gosp-fix"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TratamentRepository(db.tratamentDao(), CeasFix(momentFix), identitate)
    }

    @After
    fun inchide() = db.close()

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(8, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Test
    fun `un tratament salvat poate fi citit inapoi identic in partea de continut`() = runTest {
        repository.salveaza(tratament)
        val citit = repository.dupaId(tratament.id)

        assertThat(citit?.denumire).isEqualTo(tratament.denumire)
        assertThat(citit?.program).isEqualTo(tratament.program)
    }

    @Test
    fun `salvarea stampileaza momentul modificarii cu ceasul injectat`() = runTest {
        repository.salveaza(tratament)
        assertThat(repository.dupaId(tratament.id)?.modificatLa).isEqualTo(momentFix.toEpochMilli())
    }

    @Test
    fun `salvarea stampileaza dispozitivul de origine`() = runTest {
        repository.salveaza(tratament)
        assertThat(repository.dupaId(tratament.id)?.dispozitivOrigine).isEqualTo("disp-fix")
    }

    @Test
    fun `salvarea marcheaza randul ca nesincronizat`() = runTest {
        repository.salveaza(tratament.copy(sincronizatLa = 12345L))
        assertThat(repository.dupaId(tratament.id)?.sincronizatLa).isNull()
    }

    @Test
    fun `un tratament sters logic nu mai apare in interogari`() = runTest {
        repository.salveaza(tratament)
        repository.sterge(tratament.id)

        assertThat(repository.dupaId(tratament.id)).isNull()
        assertThat(repository.toateActive()).isEmpty()
    }
}
```

Testul `salvarea marcheaza randul ca nesincronizat` apără mecanismul de outbox: orice scriere locală trebuie să reintre în coada de sincronizare, altfel modificarea nu ajunge niciodată pe celălalt telefon în faza 3.

- [ ] **Step 3: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.TratamentRepositoryTest"
```

Expected: FAIL — `Unresolved reference: TratamentRepository`.

- [ ] **Step 4: Scrie implementările de infrastructură**

`app/src/main/java/com/medplanner/data/CeasSistem.kt`:

```kotlin
package com.medplanner.data

import com.medplanner.domain.Ceas
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

class CeasSistem @Inject constructor() : Ceas {
    override fun acum(): Instant = Instant.now()
    override fun zona(): ZoneId = ZoneId.systemDefault()
}
```

`app/src/main/java/com/medplanner/data/IdentitateDispozitiv.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Identitatea locala a instalarii. Ambele valori se genereaza o singura data,
 * la prima pornire, si raman stabile pana la dezinstalare.
 *
 * In faza 1 gospodaria are un singur dispozitiv. In faza 3, `gospodarieId`
 * este inlocuit la intrarea intr-o gospodarie existenta prin cod de invitatie.
 */
interface IdentitateDispozitiv {
    val dispozitivId: String
    val gospodarieId: String
}

@Singleton
class IdentitateDispozitivPref @Inject constructor(
    @ApplicationContext context: Context,
) : IdentitateDispozitiv {

    private val prefs = context.getSharedPreferences("identitate", Context.MODE_PRIVATE)

    override val dispozitivId: String get() = citesteSauCreeaza(CHEIE_DISPOZITIV)
    override val gospodarieId: String get() = citesteSauCreeaza(CHEIE_GOSPODARIE)

    private fun citesteSauCreeaza(cheie: String): String {
        prefs.getString(cheie, null)?.let { return it }
        val nou = UUID.randomUUID().toString()
        prefs.edit().putString(cheie, nou).apply()
        return nou
    }

    private companion object {
        const val CHEIE_DISPOZITIV = "dispozitiv_id"
        const val CHEIE_GOSPODARIE = "gospodarie_id"
    }
}
```

- [ ] **Step 5: Scrie repository-urile**

`app/src/main/java/com/medplanner/data/repository/TratamentRepository.kt`:

```kotlin
package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Tratament
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TratamentRepository @Inject constructor(
    private val dao: TratamentDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    /**
     * Orice scriere locala stampileaza momentul modificarii, dispozitivul de origine,
     * si reintra in coada de sincronizare punand `sincronizatLa` pe null.
     */
    suspend fun salveaza(tratament: Tratament) {
        val acum = ceas.acum().toEpochMilli()
        val pregatit = tratament.copy(
            gospodarieId = identitate.gospodarieId,
            modificatLa = acum,
            creatLa = if (tratament.creatLa == 0L) acum else tratament.creatLa,
            dispozitivOrigine = identitate.dispozitivId,
            sincronizatLa = null,
        )
        dao.insereaza(pregatit.spreEntitate())
    }

    suspend fun dupaId(id: String): Tratament? = dao.dupaId(id)?.spreDomeniu()

    suspend fun toateActive(): List<Tratament> = dao.toateActive().map { it.spreDomeniu() }

    fun alePersoanei(persoanaId: String): Flow<List<Tratament>> =
        dao.alePersoanei(persoanaId).map { lista -> lista.map { it.spreDomeniu() } }

    suspend fun sterge(id: String) = dao.stergeLogic(id, ceas.acum().toEpochMilli())
}
```

`app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`:

```kotlin
package com.medplanner.data.repository

import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class DozaRepository @Inject constructor(
    private val dao: DozaDao,
    private val ceas: Ceas,
) {

    suspend fun urmatoareaScadenta(): Doza? =
        dao.urmatoareaScadenta(ceas.acum().toEpochMilli())?.spreDomeniu()

    suspend fun ratateNedeclansate(): List<Doza> =
        dao.ratateNedeclansate(ceas.acum().toEpochMilli()).map { it.spreDomeniu() }

    fun restante(): Flow<List<Doza>> =
        dao.restante(ceas.acum().toEpochMilli()).map { lista -> lista.map { it.spreDomeniu() } }

    fun intreMomente(de: Instant, panaLa: Instant): Flow<List<Doza>> =
        dao.intreMomente(de.toEpochMilli(), panaLa.toEpochMilli())
            .map { lista -> lista.map { it.spreDomeniu() } }

    /** Confirmarea accepta un moment explicit, pentru bifarea retroactiva onesta. */
    suspend fun confirma(dozaId: String, laMomentul: Instant = ceas.acum()) {
        actualizeaza(dozaId) {
            it.copy(stare = StareDoza.LUATA, confirmatLa = laMomentul, amanatPanaLa = null)
        }
    }

    suspend fun sari(dozaId: String) {
        actualizeaza(dozaId) { it.copy(stare = StareDoza.SARITA, amanatPanaLa = null) }
    }

    suspend fun amana(dozaId: String, panaLa: Instant) {
        actualizeaza(dozaId) { it.copy(amanatPanaLa = panaLa, numarAmanari = it.numarAmanari + 1) }
    }

    suspend fun marcheazaDeclansata(dozaId: String, laMomentul: Instant = ceas.acum()) {
        actualizeaza(dozaId) { it.copy(declansatLa = laMomentul) }
    }

    private suspend fun actualizeaza(dozaId: String, transformare: (Doza) -> Doza) {
        val curenta = dao.dupaId(dozaId)?.spreDomeniu() ?: return
        val noua = transformare(curenta).copy(
            modificatLa = ceas.acum().toEpochMilli(),
            sincronizatLa = null,
        )
        dao.actualizeaza(noua.spreEntitate())
    }
}
```

`app/src/main/java/com/medplanner/data/repository/PersoanaRepository.kt`:

```kotlin
package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Persoana
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PersoanaRepository @Inject constructor(
    private val dao: PersoanaDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    suspend fun salveaza(persoana: Persoana) {
        val acum = ceas.acum().toEpochMilli()
        val pregatita = persoana.copy(
            gospodarieId = identitate.gospodarieId,
            modificatLa = acum,
            creatLa = if (persoana.creatLa == 0L) acum else persoana.creatLa,
            dispozitivOrigine = identitate.dispozitivId,
            sincronizatLa = null,
        )
        dao.insereaza(pregatita.spreEntitate())
    }

    suspend fun dupaId(id: String): Persoana? = dao.dupaId(id)?.spreDomeniu()

    fun active(): Flow<List<Persoana>> =
        dao.active().map { lista -> lista.map { it.spreDomeniu() } }

    fun toate(): Flow<List<Persoana>> =
        dao.toate().map { lista -> lista.map { it.spreDomeniu() } }

    suspend fun sterge(id: String) = dao.stergeLogic(id, ceas.acum().toEpochMilli())
}
```

- [ ] **Step 6: Scrie modulele Hilt**

`app/src/main/java/com/medplanner/data/di/ModulDate.kt`:

```kotlin
package com.medplanner.data.di

import android.content.Context
import androidx.room.Room
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ModulDate {

    @Provides
    @Singleton
    fun baza(@ApplicationContext context: Context): MedPlannerDatabase =
        Room.databaseBuilder(context, MedPlannerDatabase::class.java, "medplanner.db").build()

    @Provides fun persoanaDao(baza: MedPlannerDatabase): PersoanaDao = baza.persoanaDao()
    @Provides fun tratamentDao(baza: MedPlannerDatabase): TratamentDao = baza.tratamentDao()
    @Provides fun dozaDao(baza: MedPlannerDatabase): DozaDao = baza.dozaDao()
    @Provides fun miscareStocDao(baza: MedPlannerDatabase): MiscareStocDao = baza.miscareStocDao()
    @Provides fun evenimentAlarmaDao(baza: MedPlannerDatabase): EvenimentAlarmaDao = baza.evenimentAlarmaDao()
}
```

`app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`:

```kotlin
package com.medplanner.data.di

import com.medplanner.data.CeasSistem
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.IdentitateDispozitivPref
import com.medplanner.domain.Ceas
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ModulLegaturi {

    @Binds
    abstract fun ceas(implementare: CeasSistem): Ceas

    @Binds
    @Singleton
    abstract fun identitate(implementare: IdentitateDispozitivPref): IdentitateDispozitiv
}
```

- [ ] **Step 7: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.TratamentRepositoryTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 8: Commit**

```powershell
git add -A
git commit -m "feat: ceas injectabil, identitate de dispozitiv, module Hilt si repository-uri"
```

---

## Task 15: Regeneratorul de doze — integrarea completă

Capstone-ul planului 1A. Leagă generatorul, regulile de regenerare și persistența într-o singură componentă, și demonstrează la nivel de bază de date invariantul care apără istoricul medical. Faza 1B apelează exact această componentă înainte de fiecare re-armare de alarmă.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/RegeneratorDoze.kt`
- Test: `app/src/test/java/com/medplanner/data/RegeneratorDozeTest.kt`

**Interfaces:**
- Consumes: `GeneratorOcurente` (Task 4–6), `ReguliRegenerare` (Task 7), DAO-urile (Task 12), maparea (Task 13), `Ceas` și `IdentitateDispozitiv` (Task 14)
- Produces:
  - `class RegeneratorDoze` cu `suspend fun regenereaza(tratamentId: String)` și `suspend fun regenereazaTot()`
  - `const val ORIZONT_ZILE = 14L`

- [ ] **Step 1: Scrie testul care eșuează**

`app/src/test/java/com/medplanner/data/RegeneratorDozeTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class RegeneratorDozeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var regenerator: RegeneratorDoze
    private lateinit var tratamente: TratamentRepository

    /** Marti, 1 septembrie 2026, ora 12:00, ora Romaniei. */
    private val acum: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(acum)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp-fix"
        override val gospodarieId = "gosp-fix"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate)
    }

    @After
    fun inchide() = db.close()

    private val laOra20 = tratamentProgramat(
        ore = listOf(LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Test
    fun `regenerarea creeaza doze pe tot orizontul`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        val doze = db.dozaDao().aleTratamentului(laOra20.id)
        assertThat(doze).hasSize(15) // ziua curenta plus 14 zile de orizont
    }

    @Test
    fun `regenerarea nu creeaza doze in trecut`() = runTest {
        val tratamentDeIeri = laOra20.copy(dataStart = LocalDate.of(2026, 8, 25))
        tratamente.salveaza(tratamentDeIeri)
        regenerator.regenereaza(tratamentDeIeri.id)

        val doze = db.dozaDao().aleTratamentului(tratamentDeIeri.id)
        assertThat(doze.map { it.programatLa }.minOrNull()).isGreaterThan(acum.toEpochMilli())
    }

    @Test
    fun `a doua regenerare nu schimba nimic`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)
        val dupaPrima = db.dozaDao().aleTratamentului(laOra20.id).map { it.id }.toSet()

        regenerator.regenereaza(laOra20.id)
        val dupaADoua = db.dozaDao().aleTratamentului(laOra20.id).map { it.id }.toSet()

        assertThat(dupaADoua).isEqualTo(dupaPrima)
    }

    @Test
    fun `mutarea orei pastreaza istoricul confirmat si rescrie doar viitorul`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        // Confirma prima doza, apoi avanseaza ceasul cu o zi.
        val prima = db.dozaDao().aleTratamentului(laOra20.id).first()
        db.dozaDao().actualizeaza(prima.copy(stare = StareDoza.LUATA, confirmatLa = acum.toEpochMilli()))
        ceas.avanseaza(24 * 3600)

        // Muta tratamentul de la 20:00 la 21:00.
        tratamente.salveaza(
            laOra20.copy(
                program = com.medplanner.domain.model.Program.Programat(
                    ore = listOf(LocalTime.of(21, 0)),
                    tipar = com.medplanner.domain.model.TiparZile.ZILNIC,
                ),
            )
        )
        regenerator.regenereaza(laOra20.id)

        val doze = db.dozaDao().aleTratamentului(laOra20.id)
        val confirmata = doze.single { it.id == prima.id }

        assertThat(confirmata.stare).isEqualTo(StareDoza.LUATA)
        assertThat(confirmata.programatLocal.toLocalTime()).isEqualTo(LocalTime.of(20, 0))
        // Orizontul de la 2 septembrie acopera 15 zile, toate mutate la ora noua.
        val inAsteptare = doze.filter { it.stare == StareDoza.IN_ASTEPTARE }
        assertThat(inAsteptare).hasSize(15)
        assertThat(inAsteptare.map { it.programatLocal.toLocalTime() }.toSet())
            .containsExactly(LocalTime.of(21, 0))
    }

    @Test
    fun `restantele supravietuiesc regenerarii in baza`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        // Trec trei zile fara nicio confirmare.
        ceas.avanseaza(3 * 24 * 3600)
        regenerator.regenereaza(laOra20.id)

        val restante = db.dozaDao().ratateNedeclansate(ceas.acum().toEpochMilli())
        assertThat(restante).hasSize(3)
        assertThat(restante.map { it.stare }).containsExactly(
            StareDoza.IN_ASTEPTARE, StareDoza.IN_ASTEPTARE, StareDoza.IN_ASTEPTARE,
        )
    }

    @Test
    fun `un tratament dezactivat nu mai produce doze viitoare`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)
        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isNotEmpty()

        tratamente.salveaza(laOra20.copy(activ = false))
        regenerator.regenereaza(laOra20.id)

        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isEmpty()
    }
}
```

Testul `mutarea orei pastreaza istoricul confirmat si rescrie doar viitorul` este demonstrația la nivel de bază de date a invariantului central. Dacă acest test trece, editarea unui tratament nu poate rescrie istoricul medical.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.RegeneratorDozeTest"
```

Expected: FAIL — `Unresolved reference: RegeneratorDoze`.

- [ ] **Step 3: Scrie implementarea**

`app/src/main/java/com/medplanner/data/RegeneratorDoze.kt`:

```kotlin
package com.medplanner.data

import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.dozare.OcurentaPlanificata
import com.medplanner.domain.dozare.ReguliRegenerare
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** Cate zile inainte se materializeaza dozele. */
const val ORIZONT_ZILE = 14L

/**
 * Aduce dozele materializate in acord cu programul curent al tratamentelor.
 *
 * Se apeleaza la: creare sau editare de tratament, pornirea aplicatiei,
 * pornirea telefonului, schimbarea orei sau a fusului, si o data pe zi
 * pentru extinderea orizontului.
 */
class RegeneratorDoze @Inject constructor(
    private val tratamentDao: TratamentDao,
    private val dozaDao: DozaDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    suspend fun regenereazaTot() {
        tratamentDao.toateActive().forEach { regenereaza(it.id) }
    }

    suspend fun regenereaza(tratamentId: String) {
        val tratament = tratamentDao.dupaId(tratamentId)?.spreDomeniu() ?: return
        val acum = ceas.acum()
        // `LocalDate.ofInstant` exista abia din Java 9 si nu e disponibil pe API 26.
        val azi = acum.atZone(ceas.zona()).toLocalDate()

        val planificate = if (tratament.activ) {
            GeneratorOcurente(ceas.zona()).genereaza(tratament, azi, azi.plusDays(ORIZONT_ZILE))
        } else {
            emptyList()
        }

        val existente = dozaDao.aleTratamentului(tratamentId).map { it.spreDomeniu() }
        val plan = ReguliRegenerare.calculeaza(existente, planificate, acum)

        if (plan.deSters.isNotEmpty()) {
            dozaDao.stergeLogic(plan.deSters.map { it.id }, acum.toEpochMilli())
        }
        if (plan.deAdaugat.isNotEmpty()) {
            dozaDao.insereaza(plan.deAdaugat.map { it.spreDozaNoua(tratament) })
        }
    }

    private fun OcurentaPlanificata.spreDozaNoua(tratament: Tratament) = Doza(
        id = UUID.randomUUID().toString(),
        gospodarieId = identitate.gospodarieId,
        tratamentId = tratament.id,
        persoanaId = tratament.persoanaId,
        programatLa = instant,
        programatLocal = local,
        stare = StareDoza.IN_ASTEPTARE,
        creatLa = ceas.acum().toEpochMilli(),
        modificatLa = ceas.acum().toEpochMilli(),
        dispozitivOrigine = identitate.dispozitivId,
        sincronizatLa = null,
    ).spreEntitate()
}
```

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.RegeneratorDozeTest"
```

Expected: PASS, 6 teste.

Dacă testul `regenerarea creeaza doze pe tot orizontul` raportează 14 în loc de 15, verifică dacă ora 20:00 din ziua curentă este încă în viitor față de ceasul fix de la 12:00. Așteptarea corectă este 15: ziua curentă mai are o doză neconsumată, plus 14 zile de orizont.

- [ ] **Step 5: Rulează întreaga suită**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, 89 de teste.

- [ ] **Step 6: Compilează aplicația completă**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: regeneratorul de doze si dovada invariantului la nivel de baza de date"
```

- [ ] **Step 8: Publică pe GitHub**

```powershell
git push
```

---

## Ce livrează planul 1A

La finalul acestor 15 task-uri, proiectul are:

- Un proiect Android care se compilează și rulează 89 de teste pe JVM, în câteva secunde, fără emulator.
- Întregul strat de reguli de dozare, acoperit de teste — inclusiv cele două treceri sezoniere de oră din 2026, verificate cu date reale.
- Invariantul care apără istoricul medical, demonstrat de două ori: pur, în domeniu, și integrat, la nivel de bază de date.
- Persistență completă, cu schema exportată pentru migrările viitoare.
- Interogarea `urmatoareaScadenta`, pe care se sprijină tot motorul de alarme din faza 1B.
- Ceasul injectabil, fără de care faza 1B nu ar putea fi testată fără să aștepte ore reale.

Ce **nu** are: nicio interfață și nicio alarmă. Aplicația se instalează, dar nu face nimic vizibil. Acest lucru este intenționat — 1A construiește fundația pe care riscul real se poate ataca în siguranță.

## Ce urmează

**Planul 1B — Motorul de alarme.** `AlarmScheduler` în spatele unei interfețe, cu implementare falsă în teste; invariantul „exact o alarmă armată, corespunzând primei doze scadente", verificat după fiecare mutație; receptoarele de sistem; serviciul de sunare și ecranul plin; câinele de pază; configurarea de permisiuni cu ghid per producător; auto-testul; jurnalul și ecranul de sănătate a alarmelor.

**Planul 1C — Interfața.** Ecranul Azi cu restanțe și filtrare pe persoană, confirmarea, persoanele cu fișă, asistentul de tratament în cinci pași cu previzualizarea următoarelor 5 doze.

