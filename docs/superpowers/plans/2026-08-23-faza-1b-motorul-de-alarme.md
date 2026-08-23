# MedPlanner Faza 1B — Motorul de alarme

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Alarma sună la ora corectă, pe ecran plin, chiar dacă telefonul a dormit, a fost repornit sau i s-a schimbat ora — și, când totuși nu sună, aplicația o știe și o spune.

**Architecture:** Cinci straturi de fiabilitate peste `AlarmManager.setAlarmClock()`, cu o singură alarmă armată la un moment dat. Toată logica de decizie trăiește în `MotorAlarme`, în spatele unei interfețe `ProgramatorAlarme` care are o implementare falsă în teste — astfel invariantul central se verifică pe JVM, fără emulator și fără să aștepte ore reale. Mutațiile trec printr-un singur punct, `ServiciiDoze`, care re-armează după fiecare operație; asta face invariantul valid prin construcție, nu prin disciplină.

**Tech Stack:** Kotlin · AlarmManager · WorkManager · Foreground Service (`specialUse`) · Jetpack Compose · Hilt · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md), secțiunea 7

**Plan precedent:** [Faza 1A](2026-08-23-faza-1a-fundatie-si-domeniu.md) — livrat, 89 de teste

## Global Constraints

- **Motorul de alarme nu atinge rețeaua.** Nicio dependență, niciun apel. O alarmă trebuie să sune pe un telefon în modul avion.
- **O singură alarmă armată la un moment dat**, corespunzând primei doze scadente din întreaga bază. Verificat de `InvariantAlarmaTest` după fiecare mutație.
- **Nicio mutație de doză sau tratament nu ocolește `ServiciiDoze`.** Interfața din faza 1C apelează exclusiv acest strat. Un apel direct la repository dintr-un ViewModel este un defect.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`, injectat.
- Pachetul `com.medplanner.domain` rămâne fără importuri `android.*` / `androidx.*`. Interfața `ProgramatorAlarme` stă în domeniu; implementarea cu AlarmManager stă în `alarm`.
- Robolectric rulează pe API 34 (`app/src/test/resources/robolectric.properties`). Codul care depinde de comportament specific unei versiuni se testează cu `@Config(sdk = [...])` explicit.
- Textele vizibile stau în `strings.xml`, în română.
- Distribuție prin APK: `USE_EXACT_ALARM` se poate declara direct. Codul verifică totuși `canScheduleExactAlarms()` și oferă calea prin setări, ca o publicare ulterioară pe Play să nu ceară rescriere.
- Toate testele rulează pe JVM. **Audio, cronometrare reală și comportamentul în Doze nu se pot testa automat** — Task 14 este matricea manuală și nu poate fi sărită.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── domain/alarma/
│   ├── AlarmaProgramata.kt               Task 2   (dozaId, laMomentul) — Kotlin pur
│   └── ProgramatorAlarme.kt              Task 2   interfata: armeaza / dezarmeaza / armata
├── aplicatie/
│   └── ServiciiDoze.kt                   Task 2   SINGURUL punct de mutatie; re-armeaza dupa fiecare
├── alarm/
│   ├── MotorAlarme.kt                    Task 2   calculeaza si aplica „ce alarma trebuie armata"
│   ├── StareAlarmaStocata.kt             Task 3   ce am armat, persistat in SharedPreferences
│   ├── ProgramatorAlarmManager.kt        Task 3   setAlarmClock + PendingIntent
│   ├── JurnalAlarme.kt                   Task 4   inregistreaza si citeste evenimentele
│   ├── ReceptorAlarma.kt                 Task 5   declansarea: porneste sunarea, marcheaza, re-armeaza
│   ├── ReceptorSistem.kt                 Task 6   pornire, actualizare APK, ora, fus
│   ├── LucratorPaza.kt                   Task 7   WorkManager la 30 min, repara si jurnalizeaza
│   ├── Notificari.kt                     Task 8   canale si constructori de notificari
│   ├── ServiciuAlarma.kt                 Task 8   foreground service: sunet, vibratie, oprire dupa N min
│   ├── ReceptorActiuniAlarma.kt          Task 10  am luat / amana 15 / amana 30 / sar
│   └── AutoTestAlarme.kt                 Task 12  doua alarme de proba, masurate
└── ui/
    ├── alarma/
    │   ├── ActivitateAlarma.kt           Task 9   showWhenLocked, turnScreenOn, dismissKeyguard
    │   ├── EcranAlarma.kt                Task 9   Compose: lista dozelor simultane si butoanele
    │   └── ModelAlarma.kt                Task 9   ViewModel
    ├── configurare/
    │   ├── ActivitateConfigurare.kt      Task 11
    │   ├── EcranConfigurare.kt           Task 11  permisiuni, pas cu pas
    │   └── GhidAutostart.kt              Task 11  intent-uri per producator
    └── sanatate/
        └── EcranSanatateAlarme.kt        Task 13  ultimele 7 zile: la timp / intarziat / recuperat
```

Teste:

```
app/src/test/java/com/medplanner/alarm/
├── ProgramatorFals.kt                    Task 2   implementare in memorie
├── InvariantAlarmaTest.kt                Task 2   ⭐ invariantul central, dupa fiecare mutatie
├── MotorAlarmeTest.kt                    Task 2
├── ProgramatorAlarmManagerTest.kt        Task 3   Robolectric + ShadowAlarmManager
├── JurnalAlarmeTest.kt                   Task 4
├── ReceptorAlarmaTest.kt                 Task 5
├── ReceptorSistemTest.kt                 Task 6
├── LucratorPazaTest.kt                   Task 7
├── NotificariTest.kt                     Task 8
├── ServiciuAlarmaTest.kt                 Task 8
├── ActiuniAlarmaTest.kt                  Task 10
└── AutoTestAlarmeTest.kt                 Task 12
```

---

## Task 1: Permisiuni, canale de notificare și Compose

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/java/com/medplanner/alarm/Notificari.kt`
- Modify: `app/src/main/java/com/medplanner/MedPlannerApp.kt`
- Test: `app/src/test/java/com/medplanner/alarm/NotificariTest.kt`

**Interfaces:**
- Consumes: `MedPlannerApp` din faza 1A
- Produces:
  - `object Canale` cu `ALARME`, `RESTANTE`, `STOC` (identificatori de canal)
  - `fun creeazaCanale(context: Context)` — apelat din `MedPlannerApp.onCreate()`

- [ ] **Step 1: Adaugă Compose în catalogul de versiuni**

În `gradle/libs.versions.toml`, la `[versions]`:

```toml
composeBom = "2025.06.01"
activityCompose = "1.10.1"
hiltNavigationCompose = "1.2.0"
lifecycleViewmodelCompose = "2.9.1"
```

La `[libraries]`:

```toml
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycleViewmodelCompose" }
androidx-hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltNavigationCompose" }
androidx-work-testing = { group = "androidx.work", name = "work-testing", version.ref = "workmanager" }
```

La `[plugins]`:

```toml
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
```

Dacă o versiune nu se rezolvă, procedura de recuperare este cea din faza 1A, Task 1, Step 2.

- [ ] **Step 2: Activează Compose în `app/build.gradle.kts`**

La `plugins`, adaugă `alias(libs.plugins.kotlin.compose)`.

În blocul `android`, după `defaultConfig`:

```kotlin
    buildFeatures {
        compose = true
    }
```

La `dependencies`:

```kotlin
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.androidx.work.testing)
```

- [ ] **Step 3: Declară permisiunile în manifest**

În `app/src/main/AndroidManifest.xml`, înainte de `<application>`:

```xml
    <!-- Alarme exacte. USE_EXACT_ALARM se acorda automat la instalare pe API 33+.
         SCHEDULE_EXACT_ALARM ramane declarata pentru API 31-32 si ca traseu
         de rezerva daca aplicatia ajunge vreodata pe Google Play. -->
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />

    <!-- Re-armarea alarmelor dupa repornire. Fara asta, o repornire noaptea
         inseamna nicio alarma dimineata. -->
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <!-- Sunarea: serviciu in prim-plan, ecran plin, notificari, vibratie, trezirea ecranului. -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />

    <!-- Trecerea peste „Nu deranjati" si scutirea de optimizarea bateriei.
         Ambele se acorda de utilizator, ghidat din ecranul de configurare. -->
    <uses-permission android:name="android.permission.ACCESS_NOTIFICATION_POLICY" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
```

**Nu se declară `INTERNET`.** Deși specificația permite permisiunea de la început pentru faza 3, faza 1 nu face niciun apel de rețea, iar absența ei acum este cea mai ieftină garanție că motorul de alarme nu capătă accidental o dependență de rețea.

- [ ] **Step 4: Scrie testul care eșuează pentru canale**

`app/src/test/java/com/medplanner/alarm/NotificariTest.kt`:

```kotlin
package com.medplanner.alarm

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificariTest {

    private lateinit var context: Context
    private lateinit var manager: NotificationManager

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(NotificationManager::class.java)
        creeazaCanale(context)
    }

    @Test
    fun `cele trei canale exista dupa creare`() {
        val identificatori = manager.notificationChannels.map { it.id }
        assertThat(identificatori).containsAtLeast(Canale.ALARME, Canale.RESTANTE, Canale.STOC)
    }

    @Test
    fun `canalul de alarme are importanta maxima`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
    }

    @Test
    fun `canalul de alarme trece peste Nu deranjati`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.canBypassDnd()).isTrue()
    }

    @Test
    fun `canalul de alarme nu are sunet propriu`() {
        // Sunetul e redat de ServiciuAlarma pe STREAM_ALARM, in bucla si cu durata controlata.
        // Daca ar suna si canalul, s-ar auzi doua surse suprapuse.
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.sound).isNull()
    }

    @Test
    fun `canalul de alarme vibreaza`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.shouldVibrate()).isTrue()
    }

    @Test
    fun `crearea canalelor este idempotenta`() {
        val inainte = manager.notificationChannels.size
        creeazaCanale(context)
        assertThat(manager.notificationChannels).hasSize(inainte)
    }
}
```

- [ ] **Step 5: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.NotificariTest"
```

Expected: FAIL — `Unresolved reference: creeazaCanale`.

- [ ] **Step 6: Scrie `Notificari.kt`**

```kotlin
package com.medplanner.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.medplanner.R

object Canale {
    const val ALARME = "alarme_doze"
    const val RESTANTE = "restante"
    const val STOC = "stoc"
}

/**
 * Creeaza canalele de notificare. Idempotenta: `createNotificationChannel`
 * peste un canal existent nu il reseteaza si nu il dubleaza.
 *
 * Canalul de alarme nu are sunet propriu — sunetul e redat de [ServiciuAlarma]
 * pe STREAM_ALARM, ca sa urmeze volumul de alarma al telefonului si sa poata fi
 * oprit dupa durata configurata.
 */
fun creeazaCanale(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)

    val alarme = NotificationChannel(
        Canale.ALARME,
        context.getString(R.string.canal_alarme),
        NotificationManager.IMPORTANCE_HIGH,
    ).apply {
        description = context.getString(R.string.canal_alarme_descriere)
        setSound(null, null)
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 500, 500, 500)
        setBypassDnd(true)
        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
    }

    val restante = NotificationChannel(
        Canale.RESTANTE,
        context.getString(R.string.canal_restante),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.canal_restante_descriere)
    }

    val stoc = NotificationChannel(
        Canale.STOC,
        context.getString(R.string.canal_stoc),
        NotificationManager.IMPORTANCE_LOW,
    ).apply {
        description = context.getString(R.string.canal_stoc_descriere)
    }

    manager.createNotificationChannels(listOf(alarme, restante, stoc))
}
```

`setBypassDnd(true)` are efect doar dacă utilizatorul a acordat accesul la politica „Nu deranjați". Ecranul de configurare din Task 11 îl cere; până atunci apelul este ignorat tăcut de sistem, fără eroare.

- [ ] **Step 7: Adaugă textele în `strings.xml`**

```xml
    <string name="canal_alarme">Alarme pentru doze</string>
    <string name="canal_alarme_descriere">Sună când vine ora unui medicament. Nu dezactiva acest canal.</string>
    <string name="canal_restante">Doze restante</string>
    <string name="canal_restante_descriere">Rezumatul dozelor neconfirmate.</string>
    <string name="canal_stoc">Stoc pe terminate</string>
    <string name="canal_stoc_descriere">Avertizare când un medicament e pe terminate.</string>
```

- [ ] **Step 8: Creează canalele la pornirea aplicației**

`MedPlannerApp.kt`:

```kotlin
package com.medplanner

import android.app.Application
import com.medplanner.alarm.creeazaCanale
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedPlannerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        creeazaCanale(this)
    }
}
```

- [ ] **Step 9: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.NotificariTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 10: Verifică build-ul complet**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`. Confirmă că pluginul Compose și noile permisiuni nu au stricat nimic.

- [ ] **Step 11: Commit**

```powershell
git add -A
git commit -m "feat: permisiuni de alarma, canale de notificare si Compose"
```

---

## Task 2: Invariantul central — `ProgramatorAlarme`, `MotorAlarme`, `ServiciiDoze`

Task-ul cel mai important din tot planul. Aici se stabilește regula pe care restul fazei doar o respectă.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/alarma/AlarmaProgramata.kt`
- Create: `app/src/main/java/com/medplanner/domain/alarma/ProgramatorAlarme.kt`
- Create: `app/src/main/java/com/medplanner/alarm/MotorAlarme.kt`
- Create: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Test: `app/src/test/java/com/medplanner/alarm/ProgramatorFals.kt`
- Test: `app/src/test/java/com/medplanner/alarm/InvariantAlarmaTest.kt`
- Test: `app/src/test/java/com/medplanner/alarm/MotorAlarmeTest.kt`

**Interfaces:**
- Consumes: `DozaRepository`, `TratamentRepository`, `RegeneratorDoze`, `Ceas` din faza 1A
- Produces:
  - `data class AlarmaProgramata(val dozaId: String, val laMomentul: Instant)`
  - `interface ProgramatorAlarme { fun armeaza(a: AlarmaProgramata); fun dezarmeaza(); fun armata(): AlarmaProgramata? }`
  - `class MotorAlarme` cu `suspend fun rearmeaza(sursa: String)`
  - `class ServiciiDoze` cu `confirma`, `amana`, `sari`, `salveazaTratament`, `stergeTratament`, `laPornire`, `laSchimbareDeTimp`

Toate task-urile ulterioare apelează `ServiciiDoze` sau `MotorAlarme`, niciodată repository-urile direct.

- [ ] **Step 1: Scrie tipurile de domeniu**

`app/src/main/java/com/medplanner/domain/alarma/AlarmaProgramata.kt`:

```kotlin
package com.medplanner.domain.alarma

import java.time.Instant

/** O alarma armata: pentru ce doza si la ce moment absolut. */
data class AlarmaProgramata(
    val dozaId: String,
    val laMomentul: Instant,
)
```

`app/src/main/java/com/medplanner/domain/alarma/ProgramatorAlarme.kt`:

```kotlin
package com.medplanner.domain.alarma

/**
 * Abstractizarea peste AlarmManager.
 *
 * Exista pentru ca invariantul central sa poata fi verificat pe JVM, cu o
 * implementare falsa, dupa fiecare mutatie posibila — fara emulator si fara
 * sa astepte ore reale.
 *
 * [armata] returneaza ce crede programatorul ca e armat acum. Implementarea
 * reala combina o stare persistata cu verificarea existentei PendingIntent-ului:
 * daca sistemul a curatat alarma, starea persistata singura ar minti.
 */
interface ProgramatorAlarme {
    fun armeaza(alarma: AlarmaProgramata)
    fun dezarmeaza()
    fun armata(): AlarmaProgramata?
}
```

- [ ] **Step 2: Scrie implementarea falsă**

`app/src/test/java/com/medplanner/alarm/ProgramatorFals.kt`:

```kotlin
package com.medplanner.alarm

import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme

/**
 * Programator in memorie. Retine si istoricul apelurilor, ca testele sa poata
 * verifica nu doar starea finala, ci si ca nu s-a re-armat inutil.
 */
class ProgramatorFals : ProgramatorAlarme {

    private var curenta: AlarmaProgramata? = null

    val armari = mutableListOf<AlarmaProgramata>()
    var dezarmari = 0
        private set

    override fun armeaza(alarma: AlarmaProgramata) {
        curenta = alarma
        armari += alarma
    }

    override fun dezarmeaza() {
        curenta = null
        dezarmari++
    }

    override fun armata(): AlarmaProgramata? = curenta

    /** Simuleaza pierderea alarmei de catre sistem, fara ca aplicatia sa afle. */
    fun simuleazaPierdere() {
        curenta = null
    }
}
```

- [ ] **Step 3: Scrie testele care eșuează pentru `MotorAlarme`**

`app/src/test/java/com/medplanner/alarm/MotorAlarmeTest.kt`:

```kotlin
package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class MotorAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var motor: MotorAlarme
    private lateinit var programator: ProgramatorFals

    private val acum: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(acum)
    private val ora = 3_600L

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        programator = ProgramatorFals()
        motor = MotorAlarme(DozaRepository(db.dozaDao(), ceas), programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas)
    }

    @After
    fun inchide() = db.close()

    private suspend fun adaugaDoza(id: String, peste: Long, stare: StareDoza = StareDoza.IN_ASTEPTARE) {
        db.dozaDao().insereaza(
            listOf(
                DozaEntity(
                    id = id,
                    gospodarieId = "g",
                    tratamentId = "t-$id",
                    persoanaId = "p",
                    programatLa = acum.plusSeconds(peste).toEpochMilli(),
                    programatLocal = LocalDateTime.ofInstant(acum.plusSeconds(peste), ZONA_RO),
                    stare = stare,
                    amanatPanaLa = null,
                    numarAmanari = 0,
                    declansatLa = null,
                    confirmatLa = null,
                    nota = null,
                    creatLa = 0,
                    modificatLa = 0,
                    dispozitivOrigine = "d",
                    sters = false,
                    sincronizatLa = null,
                )
            )
        )
    }

    @Test
    fun `fara doze scadente nu se armeaza nimic`() = runTest {
        motor.rearmeaza("test")
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `se armeaza prima doza scadenta`() = runTest {
        adaugaDoza("tarziu", 3 * ora)
        adaugaDoza("devreme", ora)

        motor.rearmeaza("test")

        assertThat(programator.armata()?.dozaId).isEqualTo("devreme")
        assertThat(programator.armata()?.laMomentul).isEqualTo(acum.plusSeconds(ora))
    }

    @Test
    fun `re-armarea cu aceeasi tinta nu apeleaza programatorul din nou`() = runTest {
        adaugaDoza("d1", ora)

        motor.rearmeaza("prima")
        motor.rearmeaza("a doua")

        assertThat(programator.armari).hasSize(1)
    }

    @Test
    fun `disparitia dozei scadente dezarmeaza`() = runTest {
        adaugaDoza("d1", ora)
        motor.rearmeaza("test")

        db.dozaDao().stergeLogic(listOf("d1"), acum.toEpochMilli())
        motor.rearmeaza("test")

        assertThat(programator.armata()).isNull()
        assertThat(programator.dezarmari).isEqualTo(1)
    }

    @Test
    fun `o alarma pierduta de sistem se re-armeaza la urmatoarea trecere`() = runTest {
        adaugaDoza("d1", ora)
        motor.rearmeaza("test")

        programator.simuleazaPierdere()
        motor.rearmeaza("caine de paza")

        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
        assertThat(programator.armari).hasSize(2)
    }
}
```

Ultimul test descrie exact scopul stratului 3 din specificație: după ce producătorul telefonului curăță alarmele, următoarea trecere a câinelui de pază trebuie să repare, nu să constate că „starea salvată zice că e armată" și să plece mai departe.

- [ ] **Step 4: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.MotorAlarmeTest"
```

Expected: FAIL — `Unresolved reference: MotorAlarme`.

- [ ] **Step 5: Scrie `MotorAlarme`**

```kotlin
package com.medplanner.alarm

import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul loc care decide ce alarma trebuie sa fie armata.
 *
 * Invariantul pe care il mentine, verificat de InvariantAlarmaTest dupa fiecare
 * mutatie posibila:
 *
 *     Exista exact o alarma armata, si ea corespunde primei doze scadente.
 */
@Singleton
class MotorAlarme @Inject constructor(
    private val doze: DozaRepository,
    private val programator: ProgramatorAlarme,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    suspend fun rearmeaza(sursa: String) {
        val urmatoarea = doze.urmatoareaScadenta()

        if (urmatoarea == null) {
            if (programator.armata() != null) {
                programator.dezarmeaza()
                jurnal.inregistreaza(TipEvenimentAlarma.REPROGRAMATA, plannedAt = null, sursa = sursa)
            }
            return
        }

        val tinta = AlarmaProgramata(urmatoarea.id, urmatoarea.oraEfectiva)
        if (programator.armata() == tinta) return

        programator.armeaza(tinta)
        jurnal.inregistreaza(
            tip = TipEvenimentAlarma.ARMATA,
            dozaId = tinta.dozaId,
            plannedAt = tinta.laMomentul,
            sursa = sursa,
        )
    }
}
```

Comparația `programator.armata() == tinta` este pe `data class`, deci acoperă și cazul „aceeași doză, alt moment", care apare la amânare.

- [ ] **Step 6: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.MotorAlarmeTest"
```

Expected: PASS, 5 teste. `JurnalAlarme` se implementează complet în Task 4; pentru ca acest task să compileze, scrie-l acum în forma minimă din Step 7.

- [ ] **Step 7: Scrie `JurnalAlarme` în forma minimă**

```kotlin
package com.medplanner.alarm

import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.domain.Ceas
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

class JurnalAlarme @Inject constructor(
    private val dao: EvenimentAlarmaDao,
    private val ceas: Ceas,
) {
    suspend fun inregistreaza(
        tip: TipEvenimentAlarma,
        dozaId: String? = null,
        plannedAt: Instant? = null,
        sursa: String,
    ) {
        val acum = ceas.acum()
        dao.insereaza(
            EvenimentAlarmaEntity(
                id = UUID.randomUUID().toString(),
                dozaId = dozaId,
                tip = tip,
                plannedAt = plannedAt?.toEpochMilli(),
                actualAt = acum.toEpochMilli(),
                deltaMs = plannedAt?.let { acum.toEpochMilli() - it.toEpochMilli() },
                sursa = sursa,
            )
        )
    }
}
```

- [ ] **Step 8: Scrie `ServiciiDoze`**

`app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`:

```kotlin
package com.medplanner.aplicatie

import com.medplanner.alarm.MotorAlarme
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Tratament
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul punct prin care trec mutatiile de doze si tratamente.
 *
 * Fiecare metoda se termina cu o re-armare. Asta face invariantul „exact o
 * alarma armata, corespunzand primei doze scadente" valid prin constructie:
 * nu exista drum prin care starea sa se schimbe fara ca alarma sa fie reevaluata.
 *
 * Interfata din faza 1C apeleaza exclusiv acest strat. Un apel direct la
 * repository dintr-un ViewModel este un defect, nu o scurtatura.
 */
@Singleton
class ServiciiDoze @Inject constructor(
    private val doze: DozaRepository,
    private val tratamente: TratamentRepository,
    private val regenerator: RegeneratorDoze,
    private val motor: MotorAlarme,
    private val ceas: Ceas,
) {

    suspend fun confirma(dozaId: String, laMomentul: Instant? = null) {
        doze.confirma(dozaId, laMomentul ?: ceas.acum())
        motor.rearmeaza("confirmare")
    }

    suspend fun sari(dozaId: String) {
        doze.sari(dozaId)
        motor.rearmeaza("sarita")
    }

    suspend fun amana(dozaId: String, minute: Long) {
        doze.amana(dozaId, ceas.acum().plusSeconds(minute * 60))
        motor.rearmeaza("amanare $minute min")
    }

    suspend fun marcheazaDeclansata(dozaId: String) {
        doze.marcheazaDeclansata(dozaId)
        motor.rearmeaza("declansare")
    }

    suspend fun salveazaTratament(tratament: Tratament) {
        tratamente.salveaza(tratament)
        regenerator.regenereaza(tratament.id)
        motor.rearmeaza("editare tratament")
    }

    suspend fun stergeTratament(id: String) {
        tratamente.sterge(id)
        regenerator.regenereaza(id)
        motor.rearmeaza("stergere tratament")
    }

    /** Pornirea aplicatiei sau a telefonului: extinde orizontul, apoi re-armeaza. */
    suspend fun laPornire(sursa: String) {
        regenerator.regenereazaTot()
        motor.rearmeaza(sursa)
    }

    /** Schimbare de ora sau de fus: dozele viitoare se recalculeaza pe noul ofset. */
    suspend fun laSchimbareDeTimp(sursa: String) {
        regenerator.regenereazaTot()
        motor.rearmeaza(sursa)
    }
}
```

- [ ] **Step 9: Scrie invariantul — testul central al fazei**

`app/src/test/java/com/medplanner/alarm/InvariantAlarmaTest.kt`:

```kotlin
package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.TiparZile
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

/**
 * ⭐ Invariantul central al fazei 1B.
 *
 * Dupa FIECARE mutatie posibila se verifica o singura propozitie:
 *
 *     Exista exact o alarma armata, si ea corespunde primei doze scadente.
 *
 * Aproape orice defect de programare a alarmelor incalca aceasta propozitie,
 * ceea ce face testul disproportionat de valoros fata de costul lui.
 */
@RunWith(RobolectricTestRunner::class)
class InvariantAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var programator: ProgramatorFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(14, 0), LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        programator = ProgramatorFals()
        doze = DozaRepository(db.dozaDao(), ceas)
        val jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, jurnal, ceas),
            ceas = ceas,
        )
    }

    @After
    fun inchide() = db.close()

    /** Propozitia. Se apeleaza dupa fiecare mutatie din fiecare test. */
    private suspend fun verificaInvariantul(context: String) {
        val urmatoarea = doze.urmatoareaScadenta()
        val armata = programator.armata()

        if (urmatoarea == null) {
            assertThat(armata).isNull()
        } else {
            assertThat(armata).isNotNull()
            assertThat(armata!!.dozaId).isEqualTo(urmatoarea.id)
            assertThat(armata.laMomentul).isEqualTo(urmatoarea.oraEfectiva)
        }
    }

    private suspend fun primaDoza() = doze.restante().let { }.let {
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id
    }

    @Test
    fun `dupa crearea unui tratament`() = runTest {
        servicii.salveazaTratament(tratament)
        verificaInvariantul("creare")
    }

    @Test
    fun `dupa confirmarea unei doze`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.confirma(primaDoza())
        verificaInvariantul("confirmare")
    }

    @Test
    fun `dupa amanarea unei doze`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.amana(primaDoza(), 15)
        verificaInvariantul("amanare")
    }

    @Test
    fun `dupa amanare repetata`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        repeat(4) { servicii.amana(id, 30) }
        verificaInvariantul("amanari repetate")
    }

    @Test
    fun `dupa marcarea unei doze ca sarita`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.sari(primaDoza())
        verificaInvariantul("sarita")
    }

    @Test
    fun `dupa editarea orelor tratamentului`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(
            tratament.copy(
                program = Program.Programat(listOf(LocalTime.of(13, 0)), TiparZile.ZILNIC)
            )
        )
        verificaInvariantul("editare")
    }

    @Test
    fun `dupa dezactivarea tratamentului nu mai exista alarma`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(tratament.copy(activ = false))

        verificaInvariantul("dezactivare")
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `dupa stergerea tratamentului`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.stergeTratament(tratament.id)
        verificaInvariantul("stergere")
    }

    @Test
    fun `dupa pornirea telefonului`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere() // repornirea curata alarmele AlarmManager
        servicii.laPornire("BOOT_COMPLETED")
        verificaInvariantul("pornire")
    }

    @Test
    fun `dupa trecerea timpului peste mai multe doze`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 24 * 3600)
        servicii.laPornire("deschidere aplicatie")
        verificaInvariantul("trecerea timpului")
    }

    @Test
    fun `dupa confirmarea tuturor dozelor din orizont`() = runTest {
        servicii.salveazaTratament(tratament)
        db.dozaDao().aleTratamentului(tratament.id).forEach { servicii.confirma(it.id) }
        verificaInvariantul("toate confirmate")
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `doua tratamente concureaza corect pentru alarma`() = runTest {
        servicii.salveazaTratament(tratament)
        val altul = tratamentProgramat(
            id = "tr-2",
            ore = listOf(LocalTime.of(13, 0)),
            dataStart = LocalDate.of(2026, 9, 1),
        )
        servicii.salveazaTratament(altul)

        verificaInvariantul("doua tratamente")
        // Cel de la 13:00 e mai apropiat decat cel de la 14:00.
        val armata = programator.armata()!!
        val doza = db.dozaDao().dupaId(armata.dozaId)!!
        assertThat(doza.tratamentId).isEqualTo("tr-2")
    }
}
```

- [ ] **Step 10: Curăță ajutorul `primaDoza`**

Varianta din Step 9 conține un `let { }` fără rost, rămas dintr-o iterație. Înlocuiește-o cu:

```kotlin
    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id
```

- [ ] **Step 11: Rulează invariantul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.InvariantAlarmaTest"
```

Expected: PASS, 12 teste.

Dacă vreunul eșuează, **nu relaxa aserțiunea.** Un eșec aici înseamnă că există un drum prin care starea se schimbă fără re-armare — adică exact defectul pe care testul are rolul să-l prindă. Găsește metoda din `ServiciiDoze` căreia îi lipsește `motor.rearmeaza(...)`.

**Defect găsit de acest test la prima rulare, deja corectat în faza 1A.** Testul `dupa stergerea tratamentului nu mai exista alarma` eșua: un tratament șters continua să sune. Cauza era în `RegeneratorDoze`, care cerea tratamentul prin `TratamentDao.dupaId` — interogare ce filtrează `sters = 0` — primea `null` și ieșea înainte să șteargă dozele viitoare.

Corecția, dacă reconstruiești proiectul de la zero: adaugă în `TratamentDao`

```kotlin
    @Query("SELECT * FROM tratamente WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): TratamentEntity?
```

folosește-o în `RegeneratorDoze.regenereaza`, și schimbă condiția de generare în `if (tratament.activ && !tratament.sters)`.

Merită observat de ce invariantul singur nu ar fi prins defectul: cu dozele rămase în bază, „exact o alarmă armată, corespunzând primei doze scadente" era în continuare adevărat. Aserțiunea suplimentară `assertThat(programator.armata()).isNull()` e cea care a expus problema — un invariant corect nu e suficient dacă starea peste care se verifică e ea însăși greșită.

- [ ] **Step 12: Commit**

```powershell
git add -A
git commit -m "feat: motorul de alarme si invariantul central verificat dupa fiecare mutatie"
```

---

## Task 3: `ProgramatorAlarmManager` — implementarea reală

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/StareAlarmaStocata.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ProgramatorAlarmManager.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ReceptorAlarma.kt` (deocamdată doar carcasa)
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`
- Test: `app/src/test/java/com/medplanner/alarm/ProgramatorAlarmManagerTest.kt`

**Interfaces:**
- Consumes: `ProgramatorAlarme`, `AlarmaProgramata` din Task 2
- Produces:
  - `class StareAlarmaStocata` cu `salveaza`, `citeste`, `sterge`
  - `class ProgramatorAlarmManager : ProgramatorAlarme`
  - `ReceptorAlarma` cu `ACTIUNE_DECLANSARE`, `EXTRA_DOZA_ID`, `EXTRA_MOMENT`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/ProgramatorAlarmManagerTest.kt`:

```kotlin
package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.alarma.AlarmaProgramata
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class ProgramatorAlarmManagerTest {

    private lateinit var context: Context
    private lateinit var programator: ProgramatorAlarmManager

    private val moment = Instant.ofEpochMilli(1_790_000_000_000L)

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        programator = ProgramatorAlarmManager(context, StareAlarmaStocata(context))
        programator.dezarmeaza()
    }

    private fun alarmeProgramate() =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test
    fun `armarea programeaza o alarma la momentul cerut`() {
        programator.armeaza(AlarmaProgramata("d1", moment))

        val alarme = alarmeProgramate()
        assertThat(alarme).hasSize(1)
        assertThat(alarme.first().triggerAtTime).isEqualTo(moment.toEpochMilli())
    }

    @Test
    fun `armarea foloseste tipul care trezeste telefonul`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        assertThat(alarmeProgramate().first().type).isEqualTo(AlarmManager.RTC_WAKEUP)
    }

    @Test
    fun `starea armata poate fi citita inapoi`() {
        val alarma = AlarmaProgramata("d1", moment)
        programator.armeaza(alarma)
        assertThat(programator.armata()).isEqualTo(alarma)
    }

    @Test
    fun `o a doua armare inlocuieste prima, nu se aduna`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        programator.armeaza(AlarmaProgramata("d2", moment.plusSeconds(3600)))

        assertThat(alarmeProgramate()).hasSize(1)
        assertThat(programator.armata()?.dozaId).isEqualTo("d2")
    }

    @Test
    fun `dezarmarea sterge si alarma si starea`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        programator.dezarmeaza()

        assertThat(alarmeProgramate()).isEmpty()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `starea supravietuieste recrearii obiectului`() {
        programator.armeaza(AlarmaProgramata("d1", moment))

        val altInstanta = ProgramatorAlarmManager(context, StareAlarmaStocata(context))
        assertThat(altInstanta.armata()?.dozaId).isEqualTo("d1")
    }
}
```

Ultimul test contează pentru că procesul aplicației moare des: după repornirea procesului, `armata()` trebuie să știe în continuare ce a fost armat, altfel câinele de pază ar re-arma la fiecare trecere.

Dacă `scheduledAlarms` nu există în versiunea de Robolectric instalată, echivalentele sunt `getScheduledAlarms()` sau `peekNextScheduledAlarm()` pe același shadow. Ajustează apelul, nu aserțiunea.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ProgramatorAlarmManagerTest"
```

Expected: FAIL — `Unresolved reference: ProgramatorAlarmManager`.

- [ ] **Step 3: Scrie `StareAlarmaStocata`**

```kotlin
package com.medplanner.alarm

import android.content.Context
import com.medplanner.domain.alarma.AlarmaProgramata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ce alarma am armat, persistat.
 *
 * AlarmManager nu ofera nicio interogare de tipul „ce am eu programat", iar
 * procesul aplicatiei moare des. Fara aceasta stare, dupa fiecare repornire de
 * proces am considera ca nu e nimic armat si am re-arma inutil.
 */
@Singleton
class StareAlarmaStocata @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("alarma", Context.MODE_PRIVATE)

    fun salveaza(alarma: AlarmaProgramata) {
        prefs.edit()
            .putString(CHEIE_DOZA, alarma.dozaId)
            .putLong(CHEIE_MOMENT, alarma.laMomentul.toEpochMilli())
            .apply()
    }

    fun citeste(): AlarmaProgramata? {
        val dozaId = prefs.getString(CHEIE_DOZA, null) ?: return null
        val moment = prefs.getLong(CHEIE_MOMENT, -1L)
        if (moment < 0) return null
        return AlarmaProgramata(dozaId, Instant.ofEpochMilli(moment))
    }

    fun sterge() {
        prefs.edit().remove(CHEIE_DOZA).remove(CHEIE_MOMENT).apply()
    }

    private companion object {
        const val CHEIE_DOZA = "doza_id"
        const val CHEIE_MOMENT = "moment"
    }
}
```

- [ ] **Step 4: Scrie carcasa receptorului**

Programatorul are nevoie de o țintă pentru `PendingIntent`. Logica se completează în Task 5.

```kotlin
package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReceptorAlarma : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Completat in Task 5.
    }

    companion object {
        const val ACTIUNE_DECLANSARE = "com.medplanner.DECLANSARE_ALARMA"
        const val EXTRA_DOZA_ID = "doza_id"
        const val EXTRA_MOMENT = "moment"
    }
}
```

- [ ] **Step 5: Scrie `ProgramatorAlarmManager`**

```kotlin
package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programeaza alarma reala prin `setAlarmClock`.
 *
 * `setAlarmClock` si nu `setExactAndAllowWhileIdle`: a doua e gatuita la
 * aproximativ o declansare la 9 minute in Doze adanc, ceea ce transforma o
 * alarma de 08:00 intr-una de 08:07. `setAlarmClock` iese complet din Doze si
 * afiseaza pictograma de ceas in bara de stare — o confirmare vizuala permanenta
 * ca sistemul cunoaste urmatoarea doza.
 */
@Singleton
class ProgramatorAlarmManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stare: StareAlarmaStocata,
) : ProgramatorAlarme {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun armeaza(alarma: AlarmaProgramata) {
        val operatie = pendingIntent(alarma, PendingIntent.FLAG_UPDATE_CURRENT)!!

        if (poateProgramaExact()) {
            // showIntent este null pana in Task 11, cand exista o activitate
            // catre care pictograma de ceas poate duce utilizatorul.
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(alarma.laMomentul.toEpochMilli(), null),
                operatie,
            )
        } else {
            // Traseu de rezerva daca utilizatorul a revocat permisiunea de alarme
            // exacte. Mai slab, dar mai bun decat nimic — ecranul de configurare
            // din Task 11 il duce pe utilizator sa o reacorde.
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alarma.laMomentul.toEpochMilli(),
                operatie,
            )
        }

        stare.salveaza(alarma)
    }

    override fun dezarmeaza() {
        pendingIntent(null, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
        stare.sterge()
    }

    /**
     * Starea persistata, dar numai daca PendingIntent-ul mai exista.
     *
     * Daca sistemul a curatat alarmele — repornire, sau producatorul telefonului
     * a oprit procesul — PendingIntent-ul dispare, iar starea salvata singura ar
     * minti. Cainele de paza din Task 7 se bazeaza pe aceasta distinctie.
     */
    override fun armata(): AlarmaProgramata? {
        val salvata = stare.citeste() ?: return null
        val exista = pendingIntent(null, PendingIntent.FLAG_NO_CREATE) != null
        return if (exista) salvata else null
    }

    fun poateProgramaExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    /**
     * Egalitatea PendingIntent-urilor ignora extras, deci o cautare cu
     * FLAG_NO_CREATE si un intent fara extras gaseste intentul armat anterior.
     */
    private fun pendingIntent(alarma: AlarmaProgramata?, flag: Int): PendingIntent? {
        val intent = Intent(context, ReceptorAlarma::class.java).apply {
            action = ReceptorAlarma.ACTIUNE_DECLANSARE
            alarma?.let {
                putExtra(ReceptorAlarma.EXTRA_DOZA_ID, it.dozaId)
                putExtra(ReceptorAlarma.EXTRA_MOMENT, it.laMomentul.toEpochMilli())
            }
        }
        return PendingIntent.getBroadcast(
            context,
            COD_CERERE,
            intent,
            flag or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        /** O singura alarma armata la un moment dat, deci un singur cod de cerere. */
        const val COD_CERERE = 1
    }
}
```

- [ ] **Step 6: Declară receptorul în manifest**

În `<application>`:

```xml
        <receiver
            android:name=".alarm.ReceptorAlarma"
            android:exported="false" />
```

- [ ] **Step 7: Leagă implementarea în Hilt**

În `ModulLegaturi.kt`:

```kotlin
    @Binds
    @Singleton
    abstract fun programatorAlarme(implementare: ProgramatorAlarmManager): ProgramatorAlarme
```

plus importurile pentru `ProgramatorAlarmManager` și `ProgramatorAlarme`.

- [ ] **Step 8: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ProgramatorAlarmManagerTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 9: Commit**

```powershell
git add -A
git commit -m "feat: programator real de alarme peste setAlarmClock"
```

---

## Task 4: Jurnalul de sănătate a alarmelor

Fără acest jurnal, „nu a sunat alarma" este nedepanabil. Cu el, un telefon care începe să omoare aplicația se vede înainte să conteze.

**Files:**
- Modify: `app/src/main/java/com/medplanner/alarm/JurnalAlarme.kt`
- Test: `app/src/test/java/com/medplanner/alarm/JurnalAlarmeTest.kt`

**Interfaces:**
- Consumes: `EvenimentAlarmaDao`, `Ceas` din faza 1A
- Produces:
  - `JurnalAlarme.inregistreaza(tip, dozaId, plannedAt, sursa)` (deja din Task 2)
  - `suspend fun evenimente(deAcum: Duration): List<EvenimentAlarmaEntity>`
  - `suspend fun rezumat(deAcum: Duration): RezumatSanatate`
  - `suspend fun curata()`
  - `data class RezumatSanatate(val declansate: Int, val laTimp: Int, val intarziate: Int, val recuperate: Int, val intarziereMaximaMs: Long?)`
  - `const val TOLERANTA_LA_TIMP_MS = 60_000L`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/JurnalAlarmeTest.kt`:

```kotlin
package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class JurnalAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var jurnal: JurnalAlarme

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `o declansare la fix are intarziere zero`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        val eveniment = jurnal.evenimente(Duration.ofDays(1)).single()
        assertThat(eveniment.deltaMs).isEqualTo(0L)
    }

    @Test
    fun `o declansare intarziata isi retine intarzierea`() = runTest {
        ceas.avanseaza(420) // 7 minute, cazul clasic de gatuire in Doze
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        assertThat(jurnal.evenimente(Duration.ofDays(1)).single().deltaMs).isEqualTo(420_000L)
    }

    @Test
    fun `rezumatul separa declansarile la timp de cele intarziate`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")
        ceas.avanseaza(600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d2", ceas.acum().minusSeconds(600), "test")

        val rezumat = jurnal.rezumat(Duration.ofDays(7))

        assertThat(rezumat.declansate).isEqualTo(2)
        assertThat(rezumat.laTimp).isEqualTo(1)
        assertThat(rezumat.intarziate).isEqualTo(1)
        assertThat(rezumat.intarziereMaximaMs).isEqualTo(600_000L)
    }

    @Test
    fun `o intarziere sub un minut se considera la timp`() = runTest {
        ceas.avanseaza(30)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        assertThat(jurnal.rezumat(Duration.ofDays(1)).laTimp).isEqualTo(1)
    }

    @Test
    fun `reparatiile cainelui de paza se numara separat`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.RATATA_REPARATA, "d1", start, "paza")
        jurnal.inregistreaza(TipEvenimentAlarma.ARMATA, "d1", start, "paza")

        val rezumat = jurnal.rezumat(Duration.ofDays(7))
        assertThat(rezumat.recuperate).isEqualTo(1)
        assertThat(rezumat.declansate).isEqualTo(0)
    }

    @Test
    fun `evenimentele mai vechi decat fereastra nu apar`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "vechi", start, "test")
        ceas.avanseaza(3 * 24 * 3600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "nou", ceas.acum(), "test")

        val recente = jurnal.evenimente(Duration.ofDays(1))
        assertThat(recente.map { it.dozaId }).containsExactly("nou")
    }

    @Test
    fun `curatarea sterge evenimentele mai vechi de treizeci de zile`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "vechi", start, "test")
        ceas.avanseaza(31L * 24 * 3600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "nou", ceas.acum(), "test")

        jurnal.curata()

        assertThat(jurnal.evenimente(Duration.ofDays(365)).map { it.dozaId }).containsExactly("nou")
    }
}
```

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.JurnalAlarmeTest"
```

Expected: FAIL — `Unresolved reference: evenimente`.

- [ ] **Step 3: Completează `JurnalAlarme`**

Adaugă la clasa scrisă în Task 2:

```kotlin
/** Sub un minut intarziere se considera „la timp". Peste, utilizatorul observa. */
const val TOLERANTA_LA_TIMP_MS = 60_000L

data class RezumatSanatate(
    val declansate: Int,
    val laTimp: Int,
    val intarziate: Int,
    val recuperate: Int,
    val intarziereMaximaMs: Long?,
)
```

și metodele:

```kotlin
    suspend fun evenimente(deAcum: Duration): List<EvenimentAlarmaEntity> =
        dao.de(ceas.acum().minus(deAcum).toEpochMilli())

    suspend fun rezumat(deAcum: Duration): RezumatSanatate {
        val toate = evenimente(deAcum)
        val declansari = toate.filter { it.tip == TipEvenimentAlarma.DECLANSATA }
        val intarzieri = declansari.mapNotNull { it.deltaMs }

        return RezumatSanatate(
            declansate = declansari.size,
            laTimp = intarzieri.count { it <= TOLERANTA_LA_TIMP_MS },
            intarziate = intarzieri.count { it > TOLERANTA_LA_TIMP_MS },
            recuperate = toate.count { it.tip == TipEvenimentAlarma.RATATA_REPARATA },
            intarziereMaximaMs = intarzieri.maxOrNull(),
        )
    }

    /** Jurnalul se pastreaza 30 de zile. Singura stergere fizica din tot proiectul. */
    suspend fun curata() {
        dao.curata(ceas.acum().minus(Duration.ofDays(30)).toEpochMilli())
    }
```

plus importurile `java.time.Duration` și `com.medplanner.data.db.entitate.EvenimentAlarmaEntity`.

- [ ] **Step 4: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.JurnalAlarmeTest"
```

Expected: PASS, 7 teste.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "feat: jurnal si rezumat de sanatate a alarmelor"
```

---

## Task 5: Declanșarea — receptorul de alarmă

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/LogicaDeclansare.kt`
- Modify: `app/src/main/java/com/medplanner/alarm/ReceptorAlarma.kt`
- Test: `app/src/test/java/com/medplanner/alarm/ReceptorAlarmaTest.kt`

**Interfaces:**
- Consumes: `ServiciiDoze`, `JurnalAlarme` din Task 2 și 4
- Produces: `class LogicaDeclansare` cu `suspend fun declansat(dozaId: String, planificatLa: Instant?)`

**De ce logica stă separat de receptor:** un `BroadcastReceiver` cu injecție Hilt este greu de instanțiat corect într-un test JVM, iar ce contează de verificat este comportamentul, nu carcasa. Receptorul rămâne câteva linii care deleagă; el se validează în matricea manuală din Task 14. Același tipar se repetă la Task 6 și Task 7.

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/ReceptorAlarmaTest.kt`:

```kotlin
package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class ReceptorAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var logica: LogicaDeclansare
    private lateinit var jurnal: JurnalAlarme
    private lateinit var programator: ProgramatorFals
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(14, 0), LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        programator = ProgramatorFals()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        val doze = DozaRepository(db.dozaDao(), ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, jurnal, ceas),
            ceas = ceas,
        )
        logica = LogicaDeclansare(servicii, jurnal)
    }

    @After
    fun inchide() = db.close()

    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id

    @Test
    fun `declansarea marcheaza doza ca sunata`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(id, start.plusSeconds(2 * 3600))

        assertThat(db.dozaDao().dupaId(id)?.declansatLa).isNotNull()
    }

    @Test
    fun `doza ramane in asteptare dupa declansare`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(id, ceas.acum())

        assertThat(db.dozaDao().dupaId(id)?.stare)
            .isEqualTo(com.medplanner.domain.model.StareDoza.IN_ASTEPTARE)
    }

    @Test
    fun `declansarea se inregistreaza in jurnal cu intarzierea reala`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        val planificat = ceas.acum().plusSeconds(2 * 3600)
        ceas.avanseaza(2 * 3600 + 300) // cinci minute intarziere

        logica.declansat(id, planificat)

        val eveniment = jurnal.evenimente(Duration.ofDays(1))
            .single { it.tip == TipEvenimentAlarma.DECLANSATA }
        assertThat(eveniment.deltaMs).isEqualTo(300_000L)
    }

    @Test
    fun `declansarea armeaza urmatoarea doza`() = runTest {
        servicii.salveazaTratament(tratament)
        val prima = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(prima, ceas.acum())

        val armata = programator.armata()
        assertThat(armata).isNotNull()
        assertThat(armata!!.dozaId).isNotEqualTo(prima)
    }

    @Test
    fun `o doza inexistenta nu produce exceptie`() = runTest {
        logica.declansat("inexistent", ceas.acum())
        // Nu arunca. Cazul apare daca doza a fost stearsa intre armare si declansare.
    }
}
```

Ultimul test descrie un caz real: utilizatorul șterge tratamentul la 07:59, alarma armată pentru 08:00 se declanșează oricum pentru că anularea nu a apucat să ajungă la sistem.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ReceptorAlarmaTest"
```

Expected: FAIL — `Unresolved reference: LogicaDeclansare`.

- [ ] **Step 3: Scrie `LogicaDeclansare`**

```kotlin
package com.medplanner.alarm

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import java.time.Instant
import javax.inject.Inject

/**
 * Ce se intampla cand alarma suna. Separat de BroadcastReceiver ca sa fie
 * testabil pe JVM; receptorul ramane o carcasa care deleaga aici.
 */
class LogicaDeclansare @Inject constructor(
    private val servicii: ServiciiDoze,
    private val jurnal: JurnalAlarme,
) {

    suspend fun declansat(dozaId: String, planificatLa: Instant?) {
        jurnal.inregistreaza(
            tip = TipEvenimentAlarma.DECLANSATA,
            dozaId = dozaId,
            plannedAt = planificatLa,
            sursa = "ReceptorAlarma",
        )
        // Marcheaza declansarea si re-armeaza urmatoarea doza. Daca doza a fost
        // stearsa intre timp, marcarea nu face nimic, dar re-armarea tot trebuie
        // sa se intample — altfel lantul de alarme se rupe aici.
        servicii.marcheazaDeclansata(dozaId)
    }
}
```

`ServiciiDoze.marcheazaDeclansata` apelează `doze.marcheazaDeclansata`, care iese tăcut dacă doza nu există, apoi `motor.rearmeaza`. Lanțul continuă chiar și pe o doză dispărută.

- [ ] **Step 4: Completează receptorul**

```kotlin
package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class ReceptorAlarma : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaDeclansare

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTIUNE_DECLANSARE) return
        val dozaId = intent.getStringExtra(EXTRA_DOZA_ID) ?: return
        val moment = intent.getLongExtra(EXTRA_MOMENT, -1L)

        // Sunarea porneste PRIMA. Declansarea unei alarme exacte acorda o
        // fereastra scurta de pornire din fundal; orice lucru cu baza de date
        // facut inainte risca sa o consume.
        ContextCompat.startForegroundService(context, ServiciuAlarma.intentPornire(context, dozaId))

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.declansat(dozaId, if (moment >= 0) Instant.ofEpochMilli(moment) else null)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTIUNE_DECLANSARE = "com.medplanner.DECLANSARE_ALARMA"
        const val EXTRA_DOZA_ID = "doza_id"
        const val EXTRA_MOMENT = "moment"
    }
}
```

`ServiciuAlarma` se scrie în Task 8. Până atunci, comentează linia de pornire a serviciului ca să compileze, și decomenteaz-o în Task 8 — un `TODO` care traversează două task-uri este mai onest decât o clasă goală care pretinde că există.

- [ ] **Step 5: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ReceptorAlarmaTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: declansarea alarmei, marcarea dozei si re-armarea lantului"
```

---

## Task 6: Receptoare de sistem — pornire, actualizare, oră, fus

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/ReceptorSistem.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/medplanner/alarm/ReceptorSistemTest.kt`

**Interfaces:**
- Consumes: `ServiciiDoze`, `JurnalAlarme`
- Produces: `class LogicaSistem` cu `suspend fun laEveniment(actiune: String)`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/ReceptorSistemTest.kt` — folosește aceeași construcție de `@Before` ca `ReceptorAlarmaTest` (repetată integral, ca testul să poată fi citit singur), plus:

```kotlin
    private lateinit var logicaSistem: LogicaSistem

    // in @Before, dupa constructia lui `servicii`:
    // logicaSistem = LogicaSistem(servicii, jurnal)

    @Test
    fun `pornirea telefonului re-armeaza alarma pierduta`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        logicaSistem.laEveniment(Intent.ACTION_BOOT_COMPLETED)

        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `pornirea se inregistreaza in jurnal`() = runTest {
        logicaSistem.laEveniment(Intent.ACTION_BOOT_COMPLETED)

        val tipuri = jurnal.evenimente(Duration.ofDays(1)).map { it.tip }
        assertThat(tipuri).contains(TipEvenimentAlarma.PORNIRE_SISTEM)
    }

    @Test
    fun `schimbarea fusului se inregistreaza cu tipul ei`() = runTest {
        logicaSistem.laEveniment(Intent.ACTION_TIMEZONE_CHANGED)

        val tipuri = jurnal.evenimente(Duration.ofDays(1)).map { it.tip }
        assertThat(tipuri).contains(TipEvenimentAlarma.SCHIMBARE_FUS)
    }

    @Test
    fun `schimbarea fusului regenereaza dozele viitoare`() = runTest {
        servicii.salveazaTratament(tratament)
        val inainte = db.dozaDao().aleTratamentului(tratament.id).map { it.programatLa }

        ceas.schimbaZona(java.time.ZoneId.of("Europe/London"))
        logicaSistem.laEveniment(Intent.ACTION_TIMEZONE_CHANGED)

        val dupa = db.dozaDao().aleTratamentului(tratament.id).map { it.programatLa }
        assertThat(dupa).isNotEqualTo(inainte)
    }

    @Test
    fun `actualizarea aplicatiei re-armeaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        logicaSistem.laEveniment(Intent.ACTION_MY_PACKAGE_REPLACED)

        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `o actiune necunoscuta nu face nimic`() = runTest {
        logicaSistem.laEveniment("ceva.aiurea")
        assertThat(jurnal.evenimente(Duration.ofDays(1))).isEmpty()
    }
```

Testul cu fusul are nevoie ca `CeasFix` să poată schimba zona. Adaugă în `Fixturi.kt`:

```kotlin
    private var zonaCurenta: ZoneId = zona
    override fun zona(): ZoneId = zonaCurenta
    fun schimbaZona(noua: ZoneId) { zonaCurenta = noua }
```

înlocuind câmpul `zona` folosit direct în `override fun zona()`.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ReceptorSistemTest"
```

Expected: FAIL — `Unresolved reference: LogicaSistem`.

- [ ] **Step 3: Scrie `LogicaSistem` și receptorul**

```kotlin
package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

class LogicaSistem @Inject constructor(
    private val servicii: ServiciiDoze,
    private val jurnal: JurnalAlarme,
) {

    suspend fun laEveniment(actiune: String) {
        val tip = when (actiune) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> TipEvenimentAlarma.PORNIRE_SISTEM

            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED -> TipEvenimentAlarma.SCHIMBARE_FUS

            else -> return
        }

        jurnal.inregistreaza(tip = tip, sursa = actiune)

        // Ambele cazuri cer acelasi lucru: dozele viitoare se recalculeaza pe
        // ofsetul curent, apoi se re-armeaza. Alarmele AlarmManager se pierd la
        // repornire, iar momentele absolute devin gresite la schimbarea orei.
        servicii.laSchimbareDeTimp(actiune)
    }
}

@AndroidEntryPoint
class ReceptorSistem : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaSistem

    override fun onReceive(context: Context, intent: Intent) {
        val actiune = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.laEveniment(actiune)
            } finally {
                pending.finish()
            }
        }
    }
}
```

- [ ] **Step 4: Declară receptorul în manifest**

```xml
        <receiver
            android:name=".alarm.ReceptorSistem"
            android:exported="true"
            android:directBootAware="false">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />
                <action android:name="android.intent.action.TIME_SET" />
                <action android:name="android.intent.action.DATE_CHANGED" />
            </intent-filter>
        </receiver>
```

`android:directBootAware="false"` este deliberat. Baza de date stă în stocare criptată cu credențiale și nu e citibilă înainte de prima deblocare. Alternativa — o a doua bază necriptată — ar însemna date medicale în clar, pentru un câștig care se manifestă doar dacă telefonul repornește noaptea și nimeni nu îl deblochează.

`android:exported="true"` este necesar pentru difuzările de sistem.

- [ ] **Step 5: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ReceptorSistemTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "feat: receptoare de sistem pentru pornire, actualizare, ora si fus"
```

---

## Task 7: Câinele de pază

Plasa de siguranță pentru cazul în care producătorul telefonului a oprit procesul și a curățat alarmele — comportament întâlnit pe Xiaomi, Huawei, Oppo, Vivo și ocazional Samsung.

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/LogicaPaza.kt`
- Create: `app/src/main/java/com/medplanner/alarm/LucratorPaza.kt`
- Modify: `app/src/main/java/com/medplanner/MedPlannerApp.kt`
- Test: `app/src/test/java/com/medplanner/alarm/LucratorPazaTest.kt`

**Interfaces:**
- Consumes: `MotorAlarme`, `DozaRepository`, `JurnalAlarme`, `ProgramatorAlarme`
- Produces:
  - `class LogicaPaza` cu `suspend fun verificaSiRepara(): RaportPaza`
  - `data class RaportPaza(val alarmaReparata: Boolean, val ratateGasite: Int, val deSunatAcum: List<String>)`
  - `const val FEREASTRA_SUNARE_INTARZIATA_MINUTE = 30L`
  - `object Paza { fun programeaza(context: Context) }`

- [ ] **Step 1: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/LucratorPazaTest.kt` — aceeași construcție de `@Before`, plus `logicaPaza = LogicaPaza(doze, programator, MotorAlarme(...), jurnal, ceas)`:

```kotlin
    @Test
    fun `o alarma armata corect nu se atinge`() = runTest {
        servicii.salveazaTratament(tratament)
        val armariInainte = programator.armari.size

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isFalse()
        assertThat(programator.armari).hasSize(armariInainte)
    }

    @Test
    fun `o alarma pierduta se re-armeaza si se jurnalizeaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isTrue()
        assertThat(programator.armata()).isNotNull()
        assertThat(jurnal.evenimente(Duration.ofDays(1)).map { it.tip })
            .contains(TipEvenimentAlarma.RATATA_REPARATA)
    }

    @Test
    fun `o alarma armata pentru alta doza decat cea scadenta se corecteaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.armeaza(
            com.medplanner.domain.alarma.AlarmaProgramata("gresit", ceas.acum().plusSeconds(99999))
        )

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isTrue()
        assertThat(programator.armata()?.dozaId).isNotEqualTo("gresit")
    }

    @Test
    fun `dozele cu ora trecuta care nu au sunat sunt raportate`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 3600) // trece de doza de la 14:00

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.ratateGasite).isEqualTo(1)
    }

    @Test
    fun `o doza ratata de mai putin de treizeci de minute se suna acum`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(2 * 3600 + 600) // 14:00 plus zece minute

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.deSunatAcum).hasSize(1)
    }

    @Test
    fun `o doza ratata de trei ore nu mai suna, doar se raporteaza`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(5 * 3600) // cu mult peste fereastra de 30 de minute

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.ratateGasite).isAtLeast(1)
        assertThat(raport.deSunatAcum).isEmpty()
    }
```

Ultimele două teste fixează o decizie de produs pe care specificația nu o acoperea explicit: o doză ratată acum zece minute merită încă o alarmă, una ratată acum trei ore nu — la ora aceea sunetul nu mai ajută pe nimeni, dar restanța trebuie să rămână vizibilă.

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.LucratorPazaTest"
```

Expected: FAIL — `Unresolved reference: LogicaPaza`.

- [ ] **Step 3: Scrie `LogicaPaza`**

```kotlin
package com.medplanner.alarm

import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import java.time.Duration
import javax.inject.Inject

/**
 * O doza ratata acum zece minute merita inca o alarma. Una ratata acum trei ore
 * nu — sunetul nu mai ajuta pe nimeni la ora aceea, dar restanta ramane vizibila.
 */
const val FEREASTRA_SUNARE_INTARZIATA_MINUTE = 30L

data class RaportPaza(
    val alarmaReparata: Boolean,
    val ratateGasite: Int,
    val deSunatAcum: List<String>,
)

class LogicaPaza @Inject constructor(
    private val doze: DozaRepository,
    private val programator: ProgramatorAlarme,
    private val motor: MotorAlarme,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    suspend fun verificaSiRepara(): RaportPaza {
        val urmatoarea = doze.urmatoareaScadenta()
        val tinta = urmatoarea?.let { AlarmaProgramata(it.id, it.oraEfectiva) }
        val armata = programator.armata()

        val trebuieReparata = armata != tinta
        if (trebuieReparata) {
            jurnal.inregistreaza(
                tip = TipEvenimentAlarma.RATATA_REPARATA,
                dozaId = tinta?.dozaId,
                plannedAt = tinta?.laMomentul,
                sursa = "caine de paza",
            )
            motor.rearmeaza("caine de paza")
        }

        val ratate = doze.ratateNedeclansate()
        val prag = ceas.acum().minus(Duration.ofMinutes(FEREASTRA_SUNARE_INTARZIATA_MINUTE))
        val deSunat = ratate.filter { it.oraEfectiva.isAfter(prag) }.map { it.id }

        return RaportPaza(
            alarmaReparata = trebuieReparata,
            ratateGasite = ratate.size,
            deSunatAcum = deSunat,
        )
    }
}
```

- [ ] **Step 4: Scrie lucrătorul**

Se folosește un `EntryPoint` în loc de `@HiltWorker`, ca să nu fie nevoie de `androidx.hilt:hilt-work` și de o `Configuration.Provider` proprie — mai puține piese pentru același rezultat.

```kotlin
package com.medplanner.alarm

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PunctDeIntrarePaza {
    fun logicaPaza(): LogicaPaza
}

class LucratorPaza(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val logica = EntryPointAccessors
            .fromApplication(applicationContext, PunctDeIntrarePaza::class.java)
            .logicaPaza()

        val raport = logica.verificaSiRepara()

        raport.deSunatAcum.firstOrNull()?.let { dozaId ->
            ContextCompat.startForegroundService(
                applicationContext,
                ServiciuAlarma.intentPornire(applicationContext, dozaId),
            )
        }

        return Result.success()
    }
}

object Paza {
    private const val NUME = "caine_de_paza_alarme"

    fun programeaza(context: Context) {
        val cerere = PeriodicWorkRequestBuilder<LucratorPaza>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            NUME,
            ExistingPeriodicWorkPolicy.KEEP,
            cerere,
        )
    }
}
```

Se sună doar prima doză din listă, nu toate: dacă trei doze au fost ratate în ultima jumătate de oră, ecranul de alarmă din Task 9 le afișează oricum pe toate cele simultane, iar trei servicii pornite simultan s-ar călca în sunet.

- [ ] **Step 5: Programează paza — dar NU din `Application.onCreate`**

`WorkManager` se inițializează printr-un `ContentProvider` (`androidx.startup`), iar în `Application.onCreate` nu e garantat gata. Sub Robolectric aruncă `IllegalStateException: WorkManager is not initialized properly`, ceea ce face să eșueze **fiecare** test care pornește aplicația — 75 dintr-o lovitură, la prima încercare.

Programarea se face din carcasele care au deja un context viu și nu sunt instanțiate de testele unitare:

În `ReceptorSistem.onReceive`, înainte de `goAsync()`:

```kotlin
        // Repornirea curata si lucrarile periodice de pe unele telefoane.
        runCatching { Paza.programeaza(context) }
```

Și în `ActivitateConfigurare.onCreate` (Task 11), același apel.

`ExistingPeriodicWorkPolicy.KEEP` face apelul idempotent: se verifică existența, nu se reprogramează. Consecință acceptată: până la prima deschidere a aplicației sau prima repornire, câinele de pază nu rulează — dar aplicația e oricum inutilizabilă până când utilizatorul trece prin ecranul de configurare.

Adaugă în `MedPlannerApp` un comentariu care explică de ce apelul **nu** e acolo; altfel cineva îl va muta înapoi.

- [ ] **Step 6: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.LucratorPazaTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: cainele de paza care repara alarmele pierdute"
```

---

## Task 8: Serviciul de sunare

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt` (interogare pentru doze simultane)
- Modify: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Create: `app/src/main/java/com/medplanner/alarm/SetariAlarme.kt`
- Create: `app/src/main/java/com/medplanner/alarm/PregatireAlarma.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ServiciuAlarma.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `strings.xml`
- Test: `app/src/test/java/com/medplanner/alarm/ServiciuAlarmaTest.kt`

**Interfaces:**
- Consumes: `DozaRepository`, `PersoanaRepository`, `TratamentRepository`, `JurnalAlarme`
- Produces:
  - `DozaDao.scadenteIntre(de: Long, panaLa: Long): List<DozaEntity>`
  - `DozaRepository.simultaneCu(dozaId: String, toleranta: Duration): List<Doza>`
  - `class SetariAlarme` cu `durataSunareMinute` (implicit 5) și `amanariDisponibile` (15, 30)
  - `data class ContinutAlarma(val dozaIds: List<String>, val titlu: String, val randuri: List<String>)`
  - `class PregatireAlarma` cu `suspend fun continut(dozaId: String): ContinutAlarma?`
  - `ServiciuAlarma.intentPornire(context, dozaId)` și `ServiciuAlarma.intentOprire(context)`

**Tipul de foreground service.** `specialUse`, cu subtipul declarat `medication_alarm`. `shortService` ar fi mai puțin intruziv, dar are un plafon de aproximativ 3 minute, iar durata implicită de sunare este 5. Distribuția prin APK face inutilă justificarea pe care Google Play ar cere-o pentru `specialUse`.

- [ ] **Step 1: Adaugă interogarea pentru doze simultane**

În `DozaDao`:

```kotlin
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) BETWEEN :de AND :panaLa
        ORDER BY persoanaId, programatLa
        """
    )
    suspend fun scadenteIntre(de: Long, panaLa: Long): List<DozaEntity>
```

În `DozaRepository`:

```kotlin
    /**
     * Toate dozele in asteptare a caror ora efectiva cade in aceeasi fereastra
     * cu doza data. Doua medicamente la 08:00 produc UN ecran de alarma, nu doua
     * alarme suprapuse care se calca in sunet.
     */
    suspend fun simultaneCu(dozaId: String, toleranta: Duration): List<Doza> {
        val referinta = dao.dupaId(dozaId)?.spreDomeniu() ?: return emptyList()
        val centru = referinta.oraEfectiva.toEpochMilli()
        return dao.scadenteIntre(centru - toleranta.toMillis(), centru + toleranta.toMillis())
            .map { it.spreDomeniu() }
    }
```

plus importul `java.time.Duration`.

- [ ] **Step 2: Scrie testele care eșuează**

`app/src/test/java/com/medplanner/alarm/ServiciuAlarmaTest.kt` — aceeași construcție de `@Before` ca la Task 5, plus `pregatire = PregatireAlarma(doze, persoane, tratamente)`:

```kotlin
    @Test
    fun `o singura doza produce un rand cu numele persoanei si al medicamentului`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza", doza = "1 pastila"))
        val id = primaDoza()

        val continut = pregatire.continut(id)!!

        assertThat(continut.randuri).hasSize(1)
        assertThat(continut.randuri.single()).contains("Maria")
        assertThat(continut.randuri.single()).contains("Nolpaza")
        assertThat(continut.randuri.single()).contains("1 pastila")
    }

    @Test
    fun `doua medicamente la aceeasi ora produc un singur continut cu doua randuri`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza"))
        servicii.salveazaTratament(
            tratament.copy(id = "tr-2", denumire = "Vitamina D")
        )
        val id = primaDoza()

        val continut = pregatire.continut(id)!!

        assertThat(continut.dozaIds).hasSize(2)
        assertThat(continut.randuri).hasSize(2)
    }

    @Test
    fun `medicamentele la ore diferite nu se grupeaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza"))
        servicii.salveazaTratament(
            tratament.copy(
                id = "tr-2",
                denumire = "Altceva",
                program = Program.Programat(listOf(LocalTime.of(19, 0)), TiparZile.ZILNIC),
            )
        )
        val id = primaDoza()

        assertThat(pregatire.continut(id)!!.dozaIds).hasSize(1)
    }

    @Test
    fun `eticheta de masa apare in rand cand exista`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratament.copy(relatieMasa = RelatieMasa.DUPA_MASA)
        )
        val id = primaDoza()

        assertThat(pregatire.continut(id)!!.randuri.single()).contains("Dupa masa")
    }

    @Test
    fun `o doza inexistenta nu produce continut`() = runTest {
        assertThat(pregatire.continut("inexistent")).isNull()
    }

    @Test
    fun `durata implicita de sunare este cinci minute`() {
        val setari = SetariAlarme(ApplicationProvider.getApplicationContext())
        assertThat(setari.durataSunareMinute).isEqualTo(5)
    }
```

Ai nevoie de un ajutor `persoana(...)` în `Fixturi.kt`:

```kotlin
fun persoana(
    id: String = "pers-1",
    nume: String,
    culoare: Int = 0xFF4CAF50.toInt(),
): Persoana = Persoana(
    id = id,
    gospodarieId = GOSPODARIE,
    nume = nume,
    culoare = culoare,
    initiala = nume.first().uppercase(),
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)
```

- [ ] **Step 3: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ServiciuAlarmaTest"
```

Expected: FAIL — `Unresolved reference: PregatireAlarma`.

- [ ] **Step 4: Scrie `SetariAlarme`**

```kotlin
package com.medplanner.alarm

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SetariAlarme @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("setari_alarme", Context.MODE_PRIVATE)

    /**
     * Cat suna alarma inainte sa taca si sa lase o notificare persistenta.
     * Fara aceasta limita, o alarma la 3 noaptea suna pana se descarca telefonul.
     */
    var durataSunareMinute: Int
        get() = prefs.getInt(CHEIE_DURATA, 5)
        set(valoare) = prefs.edit().putInt(CHEIE_DURATA, valoare).apply()

    /** Amanarile nu sunt limitate ca numar — decizie de produs, vezi spec sectiunea 7. */
    val amanariDisponibile: List<Int> = listOf(15, 30)

    private companion object {
        const val CHEIE_DURATA = "durata_sunare_minute"
    }
}
```

- [ ] **Step 5: Scrie `PregatireAlarma`**

```kotlin
package com.medplanner.alarm

import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.RelatieMasa
import java.time.Duration
import javax.inject.Inject

data class ContinutAlarma(
    val dozaIds: List<String>,
    val titlu: String,
    val randuri: List<String>,
)

/** Fereastra in care doua doze se considera „la aceeasi ora". */
private val TOLERANTA_SIMULTANE: Duration = Duration.ofSeconds(60)

class PregatireAlarma @Inject constructor(
    private val doze: DozaRepository,
    private val persoane: PersoanaRepository,
    private val tratamente: TratamentRepository,
) {

    suspend fun continut(dozaId: String): ContinutAlarma? {
        val grup = doze.simultaneCu(dozaId, TOLERANTA_SIMULTANE)
        if (grup.isEmpty()) return null

        val randuri = grup.map { doza ->
            val tratament = tratamente.dupaId(doza.tratamentId)
            val persoana = persoane.dupaId(doza.persoanaId)
            buildString {
                persoana?.let { append(it.nume).append(" — ") }
                append(tratament?.denumire ?: "Medicament")
                tratament?.doza?.let { append(", ").append(it) }
                tratament?.relatieMasa
                    ?.takeIf { it != RelatieMasa.INDIFERENT }
                    ?.let { append(" · ").append(etichetaMasa(it)) }
            }
        }

        val titlu = if (grup.size == 1) "Este ora medicamentului" else "${grup.size} medicamente"

        return ContinutAlarma(
            dozaIds = grup.map { it.id },
            titlu = titlu,
            randuri = randuri,
        )
    }

    private fun etichetaMasa(relatie: RelatieMasa): String = when (relatie) {
        RelatieMasa.INDIFERENT -> ""
        RelatieMasa.INAINTE_MASA -> "Inainte de masa"
        RelatieMasa.IN_TIMPUL_MESEI -> "In timpul mesei"
        RelatieMasa.DUPA_MASA -> "Dupa masa"
        RelatieMasa.PE_STOMACUL_GOL -> "Pe stomacul gol"
    }
}
```

Etichetele sunt în cod, nu în `strings.xml`, pentru că `PregatireAlarma` nu primește `Context`. Dacă apare o a doua limbă, mută-le la momentul acela împreună cu injectarea contextului — până atunci ar fi complexitate fără câștig.

- [ ] **Step 6: Scrie `ServiciuAlarma`**

```kotlin
package com.medplanner.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.medplanner.R
import com.medplanner.ui.alarma.ActivitateAlarma
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ServiciuAlarma : Service() {

    @Inject lateinit var pregatire: PregatireAlarma
    @Inject lateinit var setari: SetariAlarme

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var oprireProgramata: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTIUNE_OPRIRE) {
            opreste()
            return START_NOT_STICKY
        }

        val dozaId = intent?.getStringExtra(EXTRA_DOZA_ID) ?: run {
            stopSelf()
            return START_NOT_STICKY
        }

        // Notificarea minimala PRIMA: startForeground trebuie apelat in cateva
        // secunde de la pornire, iar incarcarea din baza e asincrona.
        porneste(notificare(getString(R.string.alarma_titlu_generic), emptyList(), listOf(dozaId)))

        porneșteSunetul()
        programeazaOprirea()

        scope.launch {
            val continut = pregatire.continut(dozaId)
            if (continut == null) {
                opreste()
                return@launch
            }
            actualizeaza(notificare(continut.titlu, continut.randuri, continut.dozaIds))
            deschideEcranulDeAlarma(continut.dozaIds)
        }

        return START_STICKY
    }

    private fun notificare(titlu: String, randuri: List<String>, dozaIds: List<String>): Notification {
        val ecranPlin = PendingIntent.getActivity(
            this,
            0,
            ActivitateAlarma.intent(this, dozaIds),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, Canale.ALARME)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(titlu)
            .setContentText(randuri.firstOrNull().orEmpty())
            .setStyle(NotificationCompat.InboxStyle().also { stil -> randuri.forEach(stil::addLine) })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(ecranPlin, true)
            .setContentIntent(ecranPlin)
            // Actiunile se adauga in Task 10.
            .build()
    }

    private fun porneste(notificare: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                ID_NOTIFICARE,
                notificare,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(ID_NOTIFICARE, notificare)
        }

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "medplanner:alarma")
            .apply { acquire(setari.durataSunareMinute * 60_000L + 30_000L) }
    }

    private fun actualizeaza(notificare: Notification) {
        getSystemService(android.app.NotificationManager::class.java)
            .notify(ID_NOTIFICARE, notificare)
    }

    /**
     * Sunetul merge pe STREAM_ALARM, deci urmeaza volumul de alarma al telefonului,
     * nu volumul media si nu al soneriei. Altfel doza se rateaza pentru ca cineva
     * a dat media pe zero.
     */
    private fun porneșteSunetul() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(this@ServiciuAlarma, uri)
            isLooping = true
            prepare()
            start()
        }
    }

    private fun programeazaOprirea() {
        oprireProgramata?.cancel()
        oprireProgramata = scope.launch {
            delay(setari.durataSunareMinute * 60_000L)
            opreste()
        }
    }

    private fun deschideEcranulDeAlarma(dozaIds: List<String>) {
        startActivity(
            ActivitateAlarma.intent(this, dozaIds)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun opreste() {
        oprireProgramata?.cancel()
        player?.runCatching { stop(); release() }
        player = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        opreste()
        super.onDestroy()
    }

    companion object {
        private const val ID_NOTIFICARE = 1001
        private const val EXTRA_DOZA_ID = "doza_id"
        const val ACTIUNE_OPRIRE = "com.medplanner.OPRESTE_ALARMA"

        fun intentPornire(context: Context, dozaId: String): Intent =
            Intent(context, ServiciuAlarma::class.java).putExtra(EXTRA_DOZA_ID, dozaId)

        fun intentOprire(context: Context): Intent =
            Intent(context, ServiciuAlarma::class.java).setAction(ACTIUNE_OPRIRE)
    }
}
```

Decomentează acum linia din `ReceptorAlarma` care pornea serviciul (Task 5, Step 4).

- [ ] **Step 7: Declară serviciul în manifest**

```xml
        <service
            android:name=".alarm.ServiciuAlarma"
            android:exported="false"
            android:foregroundServiceType="specialUse">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="medication_alarm" />
        </service>
```

Textul din `strings.xml`:

```xml
    <string name="alarma_titlu_generic">Este ora unui medicament</string>
```

- [ ] **Step 8: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ServiciuAlarmaTest"
```

Expected: PASS, 6 teste.

**Ce nu acoperă aceste teste, deliberat:** redarea audio, vibrația, cronometrarea reală a opririi după 5 minute și comportamentul `startForeground` sub restricțiile de pornire din fundal. Toate patru intră în matricea manuală din Task 14. Testele de aici acoperă ce se poate acoperi onest — gruparea dozelor simultane și conținutul afișat.

- [ ] **Step 9: Commit**

```powershell
git add -A
git commit -m "feat: serviciul de sunare cu sunet pe STREAM_ALARM si grupare a dozelor simultane"
```

---

## Task 9: Ecranul de alarmă cu ecran plin

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/alarma/ActivitateAlarma.kt`
- Create: `app/src/main/java/com/medplanner/ui/alarma/ModelAlarma.kt`
- Create: `app/src/main/java/com/medplanner/ui/alarma/EcranAlarma.kt`
- Create: `app/src/main/java/com/medplanner/ui/Tema.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `strings.xml`
- Test: acoperit de `ServiciuAlarmaTest` (conținut) și de matricea manuală (comportamentul pe ecran blocat)

**Interfaces:**
- Consumes: `PregatireAlarma`, `ServiciiDoze`, `SetariAlarme`
- Produces: `ActivitateAlarma.intent(context, dozaIds: List<String>): Intent`

- [ ] **Step 1: Scrie tema minimală**

```kotlin
package com.medplanner.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun TemaMedPlanner(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
```

- [ ] **Step 2: Scrie ViewModel-ul**

```kotlin
package com.medplanner.ui.alarma

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.alarm.PregatireAlarma
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelAlarma @Inject constructor(
    private val pregatire: PregatireAlarma,
    private val servicii: ServiciiDoze,
    val setari: SetariAlarme,
) : ViewModel() {

    private val _continut = MutableStateFlow<ContinutAlarma?>(null)
    val continut: StateFlow<ContinutAlarma?> = _continut

    fun incarca(dozaIds: List<String>) {
        val primul = dozaIds.firstOrNull() ?: return
        viewModelScope.launch { _continut.value = pregatire.continut(primul) }
    }

    fun amLuatTot(dozaIds: List<String>, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.confirma(it) }
        laFinal()
    }

    fun amLuat(dozaId: String) = viewModelScope.launch { servicii.confirma(dozaId) }

    fun amana(dozaIds: List<String>, minute: Long, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.amana(it, minute) }
        laFinal()
    }

    fun sar(dozaIds: List<String>, laFinal: () -> Unit) = viewModelScope.launch {
        dozaIds.forEach { servicii.sari(it) }
        laFinal()
    }
}
```

- [ ] **Step 3: Scrie ecranul**

`EcranAlarma.kt` — un `Composable` care primește `ContinutAlarma`, lista de amânări disponibile și patru callback-uri. Cerințe de accesibilitate, obligatorii:

- fiecare buton are înălțime minimă `56.dp` (peste minimul de 48dp, pentru că se apasă pe întuneric, pe jumătate treaz);
- ora și numele medicamentului la `headlineMedium` sau mai mare;
- starea fiecărei doze are pictogramă, nu doar culoare;
- textul nu se rupe la scala de font 200% — verifică în previzualizare cu `fontScale = 2f`.

Structura:

```kotlin
@Composable
fun EcranAlarma(
    continut: ContinutAlarma,
    amanari: List<Int>,
    laAmLuatTot: () -> Unit,
    laAmanare: (Int) -> Unit,
    laSarPeste: () -> Unit,
    laConfirmareIndividuala: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(continut.titlu, style = MaterialTheme.typography.headlineLarge)

        continut.randuri.forEachIndexed { index, rand ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp).heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(rand, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (continut.dozaIds.size > 1) {
                        TextButton(onClick = { laConfirmareIndividuala(continut.dozaIds[index]) }) {
                            Text(stringResource(R.string.alarma_am_luat))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = laAmLuatTot,
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        ) {
            Text(
                stringResource(
                    if (continut.dozaIds.size > 1) R.string.alarma_am_luat_tot else R.string.alarma_am_luat
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            amanari.forEach { minute ->
                OutlinedButton(
                    onClick = { laAmanare(minute) },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) {
                    Text(stringResource(R.string.alarma_amana, minute))
                }
            }
        }

        TextButton(
            onClick = laSarPeste,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.alarma_sar_peste))
        }
    }
}
```

Textele:

```xml
    <string name="alarma_am_luat">Am luat</string>
    <string name="alarma_am_luat_tot">Am luat tot</string>
    <string name="alarma_amana">Amână %1$d min</string>
    <string name="alarma_sar_peste">Sar peste</string>
```

- [ ] **Step 4: Scrie activitatea**

```kotlin
package com.medplanner.ui.alarma

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.medplanner.alarm.ServiciuAlarma
import com.medplanner.ui.TemaMedPlanner
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ActivitateAlarma : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ecranul se aprinde peste ecranul blocat. Fara aceste trei apeluri,
        // fullScreenIntent afiseaza doar o notificare extinsa.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)

        val dozaIds = intent.getStringArrayListExtra(EXTRA_DOZA_IDS)?.toList().orEmpty()

        setContent {
            TemaMedPlanner {
                val model: ModelAlarma = viewModel()
                val continut by model.continut.collectAsState()

                androidx.compose.runtime.LaunchedEffect(dozaIds) { model.incarca(dozaIds) }

                continut?.let {
                    EcranAlarma(
                        continut = it,
                        amanari = model.setari.amanariDisponibile,
                        laAmLuatTot = { model.amLuatTot(it.dozaIds, ::inchide) },
                        laAmanare = { minute -> model.amana(it.dozaIds, minute.toLong(), ::inchide) },
                        laSarPeste = { model.sar(it.dozaIds, ::inchide) },
                        laConfirmareIndividuala = model::amLuat,
                    )
                }
            }
        }
    }

    private fun inchide() {
        startService(ServiciuAlarma.intentOprire(this))
        finish()
    }

    companion object {
        private const val EXTRA_DOZA_IDS = "doza_ids"

        fun intent(context: Context, dozaIds: List<String>): Intent =
            Intent(context, ActivitateAlarma::class.java)
                .putStringArrayListExtra(EXTRA_DOZA_IDS, ArrayList(dozaIds))
    }
}
```

- [ ] **Step 5: Declară activitatea în manifest**

```xml
        <activity
            android:name=".ui.alarma.ActivitateAlarma"
            android:exported="false"
            android:launchMode="singleTask"
            android:excludeFromRecents="true"
            android:showWhenLocked="true"
            android:turnScreenOn="true"
            android:taskAffinity=".alarma"
            android:theme="@android:style/Theme.Material.NoActionBar" />
```

`excludeFromRecents` și `taskAffinity` separat: ecranul de alarmă nu trebuie să apară în lista de aplicații recente și nu trebuie să se amestece cu activitatea principală.

- [ ] **Step 6: Compilează și verifică**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: ecranul de alarma pe ecran plin, cu doze simultane"
```

---

## Task 10: Acțiuni din notificare

Ecranul plin nu apare întotdeauna — pe Android 14+ depinde de o permisiune care poate lipsi, iar utilizatorul poate fi deja în altă aplicație. Notificarea trebuie să fie complet acționabilă singură.

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/LogicaActiuni.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ReceptorActiuniAlarma.kt`
- Modify: `app/src/main/java/com/medplanner/alarm/ServiciuAlarma.kt` (adaugă acțiunile în notificare)
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/medplanner/alarm/ActiuniAlarmaTest.kt`

**Interfaces:**
- Produces: `class LogicaActiuni` cu `suspend fun executa(actiune: String, dozaIds: List<String>)`, constantele `AM_LUAT`, `AMANA`, `SAR`

- [ ] **Step 1: Scrie testele care eșuează**

Aceeași construcție de `@Before` ca la Task 5, plus `actiuni = LogicaActiuni(servicii)`:

```kotlin
    @Test
    fun `am luat confirma toate dozele din grup`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(tratament.copy(id = "tr-2", denumire = "Altul"))
        val grup = db.dozaDao()
            .scadenteIntre(ceas.acum().toEpochMilli(), ceas.acum().plusSeconds(3 * 3600).toEpochMilli())
            .map { it.id }

        actiuni.executa(LogicaActiuni.AM_LUAT, grup)

        grup.forEach {
            assertThat(db.dozaDao().dupaId(it)?.stare).isEqualTo(StareDoza.LUATA)
        }
    }

    @Test
    fun `amanarea de cincisprezece minute muta ora efectiva`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        val inainte = db.dozaDao().dupaId(id)!!.programatLa

        actiuni.executa("${LogicaActiuni.AMANA}:15", listOf(id))

        val dupa = db.dozaDao().dupaId(id)!!
        assertThat(dupa.amanatPanaLa).isEqualTo(ceas.acum().plusSeconds(15 * 60).toEpochMilli())
        assertThat(dupa.programatLa).isEqualTo(inainte)
    }

    @Test
    fun `amanarea creste contorul de amanari`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id))
        actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id))

        assertThat(db.dozaDao().dupaId(id)?.numarAmanari).isEqualTo(2)
    }

    @Test
    fun `amanarea a cincea oara functioneaza in continuare`() = runTest {
        // Decizie de produs: amanarile NU sunt limitate ca numar. O limita ar taia
        // insistenta exact cand e cel mai necesara.
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        repeat(5) { actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id)) }

        assertThat(db.dozaDao().dupaId(id)?.stare).isEqualTo(StareDoza.IN_ASTEPTARE)
        assertThat(db.dozaDao().dupaId(id)?.numarAmanari).isEqualTo(5)
    }

    @Test
    fun `sar peste marcheaza dozele ca sarite`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        actiuni.executa(LogicaActiuni.SAR, listOf(id))

        assertThat(db.dozaDao().dupaId(id)?.stare).isEqualTo(StareDoza.SARITA)
    }

    @Test
    fun `dupa orice actiune alarma ramane corect armata`() = runTest {
        servicii.salveazaTratament(tratament)
        actiuni.executa(LogicaActiuni.AM_LUAT, listOf(primaDoza()))

        val urmatoarea = db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())
        assertThat(programator.armata()?.dozaId).isEqualTo(urmatoarea?.id)
    }
```

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ActiuniAlarmaTest"
```

Expected: FAIL — `Unresolved reference: LogicaActiuni`.

- [ ] **Step 3: Scrie `LogicaActiuni` și receptorul**

```kotlin
package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.medplanner.aplicatie.ServiciiDoze
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

class LogicaActiuni @Inject constructor(
    private val servicii: ServiciiDoze,
) {

    suspend fun executa(actiune: String, dozaIds: List<String>) {
        when {
            actiune == AM_LUAT -> dozaIds.forEach { servicii.confirma(it) }
            actiune == SAR -> dozaIds.forEach { servicii.sari(it) }
            actiune.startsWith("$AMANA:") -> {
                val minute = actiune.substringAfter(':').toLongOrNull() ?: return
                dozaIds.forEach { servicii.amana(it, minute) }
            }
        }
    }

    companion object {
        const val AM_LUAT = "com.medplanner.AM_LUAT"
        const val AMANA = "com.medplanner.AMANA"
        const val SAR = "com.medplanner.SAR"
        const val EXTRA_DOZA_IDS = "doza_ids"
    }
}

@AndroidEntryPoint
class ReceptorActiuniAlarma : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaActiuni

    override fun onReceive(context: Context, intent: Intent) {
        val actiune = intent.action ?: return
        val dozaIds = intent.getStringArrayListExtra(LogicaActiuni.EXTRA_DOZA_IDS)?.toList().orEmpty()
        if (dozaIds.isEmpty()) return

        // Sunetul se opreste imediat, fara sa astepte baza de date.
        context.startService(ServiciuAlarma.intentOprire(context))

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.executa(actiune, dozaIds)
            } finally {
                pending.finish()
            }
        }
    }
}
```

- [ ] **Step 4: Adaugă acțiunile în notificare**

În `ServiciuAlarma.notificare(...)`, înlocuiește comentariul `// Actiunile se adauga in Task 10.` cu:

```kotlin
            .addAction(0, getString(R.string.alarma_am_luat), actiune(LogicaActiuni.AM_LUAT, dozaIds, 10))
            .addAction(0, getString(R.string.alarma_amana, 15), actiune("${LogicaActiuni.AMANA}:15", dozaIds, 11))
            .addAction(0, getString(R.string.alarma_amana, 30), actiune("${LogicaActiuni.AMANA}:30", dozaIds, 12))
```

și adaugă metoda:

```kotlin
    private fun actiune(actiune: String, dozaIds: List<String>, cod: Int): PendingIntent {
        val intent = Intent(this, ReceptorActiuniAlarma::class.java)
            .setAction(actiune)
            .putStringArrayListExtra(LogicaActiuni.EXTRA_DOZA_IDS, ArrayList(dozaIds))
        return PendingIntent.getBroadcast(
            this,
            cod,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
```

Codurile de cerere trebuie să difere între acțiuni; altfel `FLAG_UPDATE_CURRENT` suprascrie același `PendingIntent` și toate cele trei butoane ajung să facă același lucru — un defect care se vede abia pe telefon.

- [ ] **Step 5: Declară receptorul în manifest**

```xml
        <receiver
            android:name=".alarm.ReceptorActiuniAlarma"
            android:exported="false">
            <intent-filter>
                <action android:name="com.medplanner.AM_LUAT" />
                <action android:name="com.medplanner.SAR" />
            </intent-filter>
        </receiver>
```

Acțiunile de amânare poartă sufixul cu minutele, deci nu se pot enumera în filtru; ele ajung la receptor pentru că `PendingIntent`-ul indică explicit componenta.

- [ ] **Step 6: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ActiuniAlarmaTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: actiuni de confirmare si amanare direct din notificare"
```

---

## Task 11: Ecranul de configurare și ghidul de autostart

Cauza numărul unu a alarmelor ratate nu e o permisiune Android, ci un reglaj proprietar al producătorului, care nu poate fi citit și nici setat din cod. Se poate doar explica, ghida și, mai târziu, detecta consecința.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/configurare/StarePermisiuni.kt`
- Create: `app/src/main/java/com/medplanner/ui/configurare/GhidAutostart.kt`
- Create: `app/src/main/java/com/medplanner/ui/configurare/EcranConfigurare.kt`
- Create: `app/src/main/java/com/medplanner/ui/configurare/ActivitateConfigurare.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/GhidAutostartTest.kt`

**Interfaces:**
- Produces:
  - `data class StarePermisiuni(...)` și `fun citestePermisiuni(context: Context): StarePermisiuni`
  - `object GhidAutostart` cu `fun intentPentru(producator: String): Intent?` și `fun instructiuni(producator: String): Int` (identificator de resursă text)
  - `ActivitateConfigurare` — activitatea de lansare

- [ ] **Step 1: Scrie testele pentru ghid**

**Testul trebuie să ruleze pe Robolectric**, deși pare să nu atingă Android. `testOptions.unitTests.isReturnDefaultValues = true` face ca apelurile către `android.jar` să returneze valori implicite în loc să arunce. Fără `@RunWith(RobolectricTestRunner::class)`, `Intent().setComponent(...)` returnează `null` tăcut, iar testul eșuează cu un mesaj care nu spune de ce — o jumătate de oră pierdută căutând o eroare în hartă.

`app/src/test/java/com/medplanner/ui/GhidAutostartTest.kt`:

```kotlin
package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.configurare.GhidAutostart
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GhidAutostartTest {

    @Test
    fun `xiaomi are un intent dedicat`() {
        val intent = GhidAutostart.intentPentru("Xiaomi")
        assertThat(intent?.component?.packageName).isEqualTo("com.miui.securitycenter")
    }

    @Test
    fun `numele producatorului se compara fara sa conteze majusculele`() {
        assertThat(GhidAutostart.intentPentru("xiaomi")).isNotNull()
        assertThat(GhidAutostart.intentPentru("XIAOMI")).isNotNull()
    }

    @Test
    fun `toti producatorii cunoscuti au intent`() {
        listOf("Xiaomi", "Redmi", "POCO", "HUAWEI", "HONOR", "OPPO", "vivo", "realme", "samsung")
            .forEach { assertThat(GhidAutostart.intentPentru(it)).isNotNull() }
    }

    @Test
    fun `un producator necunoscut nu are intent dedicat`() {
        assertThat(GhidAutostart.intentPentru("Nokia")).isNull()
    }

    @Test
    fun `fiecare producator cunoscut are si instructiuni scrise`() {
        listOf("Xiaomi", "HUAWEI", "OPPO", "vivo", "samsung").forEach {
            assertThat(GhidAutostart.instructiuni(it)).isNotEqualTo(0)
        }
    }
}
```

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.GhidAutostartTest"
```

Expected: FAIL — `Unresolved reference: GhidAutostart`.

- [ ] **Step 3: Scrie ghidul**

```kotlin
package com.medplanner.ui.configurare

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.medplanner.R

/**
 * Ecranele proprietare de „autostart" / „aplicatii protejate".
 *
 * Nicio permisiune Android nu acopera acest reglaj, si nu exista niciun API prin
 * care sa afli daca a fost acordat. Se poate doar deschide ecranul potrivit si
 * explica ce trebuie bifat. Este cauza numarul unu a alarmelor ratate.
 *
 * Componentele se schimba intre versiunile de interfata ale producatorilor.
 * Apelantul trebuie sa prinda ActivityNotFoundException si sa cada inapoi pe
 * [intentSetariAplicatie].
 */
object GhidAutostart {

    private val componente: Map<String, ComponentName> = mapOf(
        "xiaomi" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "redmi" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "poco" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "huawei" to ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        "honor" to ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        "oppo" to ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        "realme" to ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        "vivo" to ComponentName(
            "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        ),
        "samsung" to ComponentName(
            "com.samsung.android.lool",
            "com.samsung.android.sm.battery.ui.BatteryActivity",
        ),
    )

    private val texte: Map<String, Int> = mapOf(
        "xiaomi" to R.string.autostart_xiaomi,
        "redmi" to R.string.autostart_xiaomi,
        "poco" to R.string.autostart_xiaomi,
        "huawei" to R.string.autostart_huawei,
        "honor" to R.string.autostart_huawei,
        "oppo" to R.string.autostart_oppo,
        "realme" to R.string.autostart_oppo,
        "vivo" to R.string.autostart_vivo,
        "samsung" to R.string.autostart_samsung,
    )

    fun intentPentru(producator: String): Intent? =
        componente[producator.lowercase()]?.let { Intent().setComponent(it) }

    fun instructiuni(producator: String): Int =
        texte[producator.lowercase()] ?: R.string.autostart_generic

    fun producatorCurent(): String = Build.MANUFACTURER.orEmpty()

    fun intentSetariAplicatie(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
}
```

Textele din `strings.xml` (câte unul per producător, cu pașii concreți):

```xml
    <string name="autostart_xiaomi">Securitate → Permisiuni → Pornire automată → activează MedPlanner. Apoi Setări → Aplicații → MedPlanner → Economisire baterie → Fără restricții.</string>
    <string name="autostart_huawei">Optimizator → Gestionare pornire aplicații → dezactivează gestionarea automată pentru MedPlanner și bifează toate cele trei opțiuni.</string>
    <string name="autostart_oppo">Setări → Baterie → Optimizare baterie → MedPlanner → Nu optimiza. Apoi Manager telefon → Pornire automată → activează MedPlanner.</string>
    <string name="autostart_vivo">iManager → Manager aplicații → Pornire automată → activează MedPlanner. Apoi Baterie → Consum mare de energie în fundal → permite MedPlanner.</string>
    <string name="autostart_samsung">Setări → Baterie → Limite utilizare în fundal → Aplicații inactive → scoate MedPlanner din listă.</string>
    <string name="autostart_generic">Caută în setările telefonului „pornire automată", „aplicații protejate" sau „optimizare baterie" și permite MedPlanner să ruleze în fundal.</string>
```

- [ ] **Step 4: Scrie starea permisiunilor**

```kotlin
package com.medplanner.ui.configurare

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

data class StarePermisiuni(
    val alarmeExacte: Boolean,
    val notificari: Boolean,
    val ecranPlin: Boolean,
    val nuDeranja: Boolean,
    val scutitDeOptimizare: Boolean,
) {
    val totulEsteAcordat: Boolean
        get() = alarmeExacte && notificari && ecranPlin && nuDeranja && scutitDeOptimizare
}

fun citestePermisiuni(context: Context): StarePermisiuni {
    val alarme = context.getSystemService(AlarmManager::class.java)
    val notificari = context.getSystemService(NotificationManager::class.java)
    val energie = context.getSystemService(PowerManager::class.java)

    return StarePermisiuni(
        alarmeExacte = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarme.canScheduleExactAlarms()
        } else true,

        notificari = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true,

        ecranPlin = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificari.canUseFullScreenIntent()
        } else true,

        nuDeranja = notificari.isNotificationPolicyAccessGranted,

        scutitDeOptimizare = energie.isIgnoringBatteryOptimizations(context.packageName),
    )
}
```

**Autostart lipsește deliberat din această structură.** Nu există niciun API care să-l citească; a-l reprezenta ca `Boolean` ar însemna să inventăm o valoare. Ecranul îl tratează ca pas de verificat manual, nu ca stare.

- [ ] **Step 5: Scrie ecranul și activitatea**

`EcranConfigurare` — o listă de pași, fiecare cu pictogramă de stare, explicație în limbaj obișnuit și un buton care deschide ecranul de sistem corespunzător:

| Pas | Intent |
|---|---|
| Alarme exacte | `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` |
| Notificări | cerere de permisiune `POST_NOTIFICATIONS` |
| Ecran plin | `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` |
| Nu deranja | `Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS` |
| Baterie | `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` |
| Autostart | `GhidAutostart.intentPentru(Build.MANUFACTURER)`, cu instrucțiunile afișate sub buton |

Fiecare deschidere de intent trebuie învelită în `runCatching` — ecranele proprietare dispar și se redenumesc între versiuni. La eșec se deschide `GhidAutostart.intentSetariAplicatie(context)` și se afișează instrucțiunile scrise.

Starea se recitește în `onResume`, ca revenirea din setări să actualizeze pictogramele fără repornirea aplicației.

`ActivitateConfigurare` este activitatea de lansare:

```xml
        <activity
            android:name=".ui.configurare.ActivitateConfigurare"
            android:exported="true"
            android:label="@string/nume_aplicatie">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
```

În faza 1C ecranul principal preia rolul de lansare, iar configurarea se mută în Setări. Până atunci, aplicația trebuie să poată fi deschisă de undeva.

- [ ] **Step 6: Rulează testele și compilează**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.GhidAutostartTest"
```

Expected: PASS, 5 teste.

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: ecran de configurare a permisiunilor si ghid de autostart per producator"
```

---

## Task 12: Auto-testul

Un buton care programează două alarme de probă și măsoară cât de târziu au sunat. Rămâne permanent în aplicație, nu doar la prima pornire: se rulează din nou după fiecare actualizare majoră de sistem, când comportamentul se poate schimba sub picioare.

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/AutoTestAlarme.kt`
- Modify: `app/src/main/java/com/medplanner/alarm/JurnalAlarme.kt` (exclude proba din statistici)
- Modify: `app/src/main/AndroidManifest.xml`, `strings.xml`
- Modify: `app/src/main/java/com/medplanner/ui/configurare/EcranConfigurare.kt`
- Test: `app/src/test/java/com/medplanner/alarm/AutoTestAlarmeTest.kt`

**Interfaces:**
- Produces:
  - `class AutoTestAlarme` cu `fun porneste()` și `suspend fun rezultate(): List<RezultatProba>`
  - `data class RezultatProba(val planificatLa: Instant, val declansatLa: Instant?, val intarziereMs: Long?)`
  - `const val SURSA_AUTOTEST = "autotest"`

- [ ] **Step 1: Scrie testele care eșuează**

```kotlin
package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class AutoTestAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var context: Context
    private lateinit var autoTest: AutoTestAlarme
    private lateinit var jurnal: JurnalAlarme

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        autoTest = AutoTestAlarme(context, jurnal, ceas)
    }

    @After
    fun inchide() = db.close()

    private fun alarmeProgramate() =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test
    fun `auto-testul programeaza doua probe`() {
        autoTest.porneste()
        assertThat(alarmeProgramate()).hasSize(2)
    }

    @Test
    fun `prima proba e peste un minut, a doua peste un sfert de ora`() {
        autoTest.porneste()

        val momente = alarmeProgramate().map { it.triggerAtTime }.sorted()
        assertThat(momente[0]).isEqualTo(start.plusSeconds(60).toEpochMilli())
        assertThat(momente[1]).isEqualTo(start.plusSeconds(900).toEpochMilli())
    }

    @Test
    fun `probele nu murdaresc statisticile reale`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "ReceptorAlarma")
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, null, start, SURSA_AUTOTEST)

        assertThat(jurnal.rezumat(Duration.ofDays(1)).declansate).isEqualTo(1)
    }

    @Test
    fun `rezultatele probelor se pot citi separat`() = runTest {
        ceas.avanseaza(65)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, null, start.plusSeconds(60), SURSA_AUTOTEST)

        val rezultate = autoTest.rezultate()
        assertThat(rezultate).hasSize(1)
        assertThat(rezultate.single().intarziereMs).isEqualTo(5_000L)
    }

    @Test
    fun `o a doua pornire inlocuieste probele, nu le aduna`() {
        autoTest.porneste()
        autoTest.porneste()
        assertThat(alarmeProgramate()).hasSize(2)
    }
}
```

- [ ] **Step 2: Rulează și verifică eșecul**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.AutoTestAlarmeTest"
```

Expected: FAIL — `Unresolved reference: AutoTestAlarme`.

- [ ] **Step 3: Exclude proba din statistici**

În `JurnalAlarme.rezumat(...)`, înlocuiește prima linie a calculului:

```kotlin
        val toate = evenimente(deAcum).filterNot { it.sursa == SURSA_AUTOTEST }
```

Fără asta, două probe rulate seara ar arăta a doua zi ca două alarme reale declanșate perfect, iar ecranul de sănătate ar minți în direcția liniștitoare — cel mai prost fel de a minți.

- [ ] **Step 4: Scrie `AutoTestAlarme`**

```kotlin
package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.domain.Ceas
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

const val SURSA_AUTOTEST = "autotest"

data class RezultatProba(
    val planificatLa: Instant,
    val declansatLa: Instant?,
    val intarziereMs: Long?,
)

/**
 * Doua alarme de proba, la 60 de secunde si la 15 minute.
 *
 * Cea de 60 de secunde verifica traseul de baza. Cea de 15 minute e cea care
 * conteaza: se declanseaza dupa ce telefonul a apucat sa intre in Doze, deci
 * masoara exact ce se intampla noaptea.
 */
class AutoTestAlarme @Inject constructor(
    @ApplicationContext private val context: Context,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun porneste() {
        listOf(60L to COD_PROBA_SCURTA, 900L to COD_PROBA_LUNGA).forEach { (secunde, cod) ->
            val moment = ceas.acum().plusSeconds(secunde)
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(moment.toEpochMilli(), null),
                pendingIntent(moment, cod),
            )
        }
    }

    suspend fun rezultate(): List<RezultatProba> =
        jurnal.evenimente(Duration.ofDays(1))
            .filter { it.sursa == SURSA_AUTOTEST && it.tip == TipEvenimentAlarma.DECLANSATA }
            .map {
                RezultatProba(
                    planificatLa = Instant.ofEpochMilli(it.plannedAt ?: it.actualAt),
                    declansatLa = Instant.ofEpochMilli(it.actualAt),
                    intarziereMs = it.deltaMs,
                )
            }

    private fun pendingIntent(moment: Instant, cod: Int): PendingIntent {
        val intent = Intent(context, ReceptorAutoTest::class.java)
            .setAction(ACTIUNE_PROBA)
            .putExtra(EXTRA_PLANIFICAT, moment.toEpochMilli())
        return PendingIntent.getBroadcast(
            context,
            cod,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTIUNE_PROBA = "com.medplanner.PROBA_ALARMA"
        const val EXTRA_PLANIFICAT = "planificat_la"
        private const val COD_PROBA_SCURTA = 90
        private const val COD_PROBA_LUNGA = 91
    }
}
```

- [ ] **Step 5: Scrie receptorul probei**

Un `BroadcastReceiver` care înregistrează `DECLANSATA` cu `sursa = SURSA_AUTOTEST` și postează o notificare pe canalul `RESTANTE` cu textul „Proba a sunat la timp" sau „Proba a sunat cu N minute întârziere". Declară-l în manifest, `exported="false"`.

Notificarea contează: dacă utilizatorul a lăsat telefonul cu ecranul stins, textul e singurul mod în care află rezultatul fără să deschidă aplicația.

- [ ] **Step 6: Adaugă butonul în ecranul de configurare**

Un buton „Testează alarmele" care apelează `porneste()` și afișează instrucțiunea: *„Stinge ecranul și lasă telefonul în pace 15 minute. Rezultatele apar în Sănătatea alarmelor."*

Fără instrucțiune, utilizatorul ține telefonul în mână și testul măsoară cel mai favorabil caz — adică nu măsoară nimic.

- [ ] **Step 7: Rulează testele și verifică trecerea**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.AutoTestAlarmeTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 8: Commit**

```powershell
git add -A
git commit -m "feat: auto-test cu doua alarme de proba, separat de statisticile reale"
```

---

## Task 13: Ecranul de sănătate a alarmelor

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/sanatate/ModelSanatate.kt`
- Create: `app/src/main/java/com/medplanner/ui/sanatate/EcranSanatateAlarme.kt`
- Modify: `app/src/main/java/com/medplanner/ui/configurare/ActivitateConfigurare.kt` (navigare către el)
- Modify: `strings.xml`

**Interfaces:**
- Consumes: `JurnalAlarme`, `AutoTestAlarme`
- Produces: `EcranSanatateAlarme` — compozabil

- [ ] **Step 1: Scrie ViewModel-ul**

```kotlin
package com.medplanner.ui.sanatate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.alarm.AutoTestAlarme
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.RezultatProba
import com.medplanner.alarm.RezumatSanatate
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

data class StareSanatate(
    val rezumat: RezumatSanatate? = null,
    val evenimente: List<EvenimentAlarmaEntity> = emptyList(),
    val probe: List<RezultatProba> = emptyList(),
)

@HiltViewModel
class ModelSanatate @Inject constructor(
    private val jurnal: JurnalAlarme,
    private val autoTest: AutoTestAlarme,
) : ViewModel() {

    private val _stare = MutableStateFlow(StareSanatate())
    val stare: StateFlow<StareSanatate> = _stare

    fun reincarca() = viewModelScope.launch {
        val fereastra = Duration.ofDays(7)
        _stare.value = StareSanatate(
            rezumat = jurnal.rezumat(fereastra),
            evenimente = jurnal.evenimente(fereastra),
            probe = autoTest.rezultate(),
        )
    }
}
```

- [ ] **Step 2: Scrie ecranul**

Trei secțiuni:

1. **Verdict, o singură propoziție.** Derivat din rezumat, nu o listă de cifre pe care utilizatorul trebuie s-o interpreteze:
   - toate la timp și zero recuperări → *„Alarmele au sunat la timp în ultimele 7 zile."*
   - există întârzieri sau recuperări → *„În ultimele 7 zile, N alarme au sunat târziu (cel mult M minute). Verifică setările de autostart."*, cu buton către ecranul de configurare.
   - zero declanșări → *„Nu a sunat nicio alarmă în ultimele 7 zile."* — nu neapărat un semn bun, poate nu existau doze; textul spune asta.

2. **Cifrele:** declanșate, la timp, întârziate, recuperate de câinele de pază, întârzierea maximă.

3. **Jurnalul brut**, ultimele 7 zile, cel mai recent sus: ora reală, tipul, sursa și întârzierea. E ecranul pe care îl citește cineva care depanează, nu utilizatorul obișnuit — dar când e nevoie de el, e nevoie de el întreg.

Sub ele, rezultatele ultimului auto-test, dacă există.

Regulile de accesibilitate din Task 9 se aplică identic: stările au pictogramă pe lângă culoare, textul rezistă la scala 200%.

- [ ] **Step 3: Compilează**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Rulează întreaga suită**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Faza 1A avea 89 de teste; faza 1B adaugă în jur de 56, deci aproximativ **145**. Numărul exact depinde de câte cazuri ai adăugat pe parcurs — ce contează e că nu eșuează niciunul.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "feat: ecranul de sanatate a alarmelor"
```

---

## Task 14: Matricea manuală pe dispozitiv

**Acest task nu poate fi sărit și nu poate fi automatizat.** Fiabilitatea alarmelor pe Android nu se demonstrează cu teste unitare — se demonstrează pe telefonul real, cu ecranul stins.

Până aici, tot ce s-a verificat este că logica e corectă. Ce urmează verifică dacă sistemul o lasă să ruleze.

- [ ] **Step 1: Instalează pe fiecare telefon din familie**

```powershell
.\gradlew.bat :app:assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- [ ] **Step 2: Parcurge ecranul de configurare, complet, pe fiecare telefon**

Inclusiv pasul de autostart. Notează ce a cerut fiecare model — lista din `GhidAutostart` are nevoie de corecturi de fiecare dată când apare o versiune nouă de interfață.

- [ ] **Step 3: Proba în Doze forțat**

Creează un tratament cu o doză peste 20 de minute. Apoi, cu ecranul stins:

```bash
adb shell dumpsys deviceidle force-idle
```

Verifică declanșarea la ora corectă. La final:

```bash
adb shell dumpsys deviceidle unforce
```

Rezultat așteptat: alarma sună, întârzierea din jurnal este sub un minut.

- [ ] **Step 4: Proba de repornire**

Programează o doză peste 15 minute, apoi:

```bash
adb reboot
```

**Deblochează telefonul după repornire** — baza de date nu e accesibilă înainte de prima deblocare, iar asta e o limitare acceptată, nu un defect. Verifică în jurnal apariția unui eveniment `PORNIRE_SISTEM` urmat de `ARMATA`.

- [ ] **Step 5: Proba de actualizare a aplicației**

Cu o alarmă armată, reinstalează peste versiunea existentă:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Rezultat așteptat: `PORNIRE_SISTEM` în jurnal (din `MY_PACKAGE_REPLACED`) și alarma re-armată. Fără asta, fiecare actualizare ar lăsa utilizatorul fără alarme până la următoarea deschidere a aplicației.

- [ ] **Step 6: Proba de schimbare a fusului orar**

Din Setări → Data și ora, dezactivează fusul automat și mută-l cu câteva ore. Verifică în aplicație că dozele viitoare au rămas la aceeași **oră locală**, nu s-au deplasat cu diferența de fus.

- [ ] **Step 7: Proba de trecere la ora de vară**

Mută data sistemului pe 28 martie 2026, seara, cu o doză programată a doua zi dimineața. Treci peste miezul nopții și verifică ora. Repetă pentru 24 octombrie 2026.

Aceasta este singura probă din matrice care verifică cod deja acoperit de teste (faza 1A, `GeneratorFusOrarTest`) — dar îl verifică împreună cu ceasul real al sistemului și cu re-armarea, ceea ce testele nu pot face.

- [ ] **Step 8: Noaptea reală**

Programează o doză la ora 3 dimineața. Lasă telefonul neatins, cu ecranul stins, deconectat de la încărcător.

Aceasta e proba care contează cel mai mult și singura care nu poate fi grăbită. Un telefon care trece toate celelalte probe și cade aici este un telefon pe care nu te poți baza.

- [ ] **Step 9: Auto-testul din aplicație**

Rulează-l pe fiecare telefon și verifică rezultatele în ecranul de sănătate. Proba de 15 minute e cea relevantă.

- [ ] **Step 10: Consemnează rezultatele**

Creează `docs/rezultate-testare-dispozitive.md` cu un tabel: model, versiune Android, versiune de interfață, rezultatul fiecărei probe, reglaje de autostart necesare.

Documentul se completează la fiecare telefon nou și la fiecare actualizare majoră de sistem. Un model care eșuează repetat la pașii 3 sau 8 necesită fie reglaje suplimentare, fie o discuție onestă cu persoana care îl folosește.

- [ ] **Step 11: Commit**

```powershell
git add -A
git commit -m "docs: rezultatele testarii pe dispozitive reale"
```

---

## Self-review al planului

Verificat înainte de livrare:

- **Acoperirea specificației, secțiunea 7.** Strat 1 (`setAlarmClock`, o alarmă înlănțuită) → Task 2 și 3. Strat 2 (receptoare de sistem) → Task 6. Strat 3 (câinele de pază) → Task 7. Strat 4 (sunarea, ecranul plin, dozele simultane, durata limitată, amânări nelimitate) → Task 8, 9, 10. Strat 5 (configurare, autostart, auto-test) → Task 11 și 12. Jurnalul și ecranul de sănătate → Task 4 și 13.
- **Ce rămâne deliberat neacoperit de teste automate:** redarea audio, vibrația, cronometrarea reală, restricțiile de pornire din fundal, comportamentul în Doze și reglajele proprietare. Toate sunt enumerate explicit în Task 14, nu ascunse.
- **Datorie traversând task-uri:** `ReceptorAlarma` (Task 5) referă `ServiciuAlarma`, scris în Task 8; linia se comentează la Task 5 și se decomentează la Task 8. Este singura dependență înainte din plan și este marcată în ambele locuri.

## Ce livrează faza 1B

O aplicație care sună. Fără interfață de administrare — tratamentele se creează încă doar din teste sau prin `ServiciiDoze` — dar cu întregul lanț funcțional: programare, declanșare, sunare pe ecran plin, confirmare, amânare, recuperare după repornire și după intervenția sistemului, plus dovezi despre cât de bine a mers.

## Ce urmează

**Planul 1C — Interfața.** Ecranul Azi cu restanțe, filtrare pe persoană și secțiunea „la nevoie"; confirmarea cu bifare retroactivă; persoanele cu fișă; asistentul de tratament în cinci pași, cu previzualizarea următoarelor 5 doze. Tot ce apelează `ServiciiDoze` și nimic care ocolește.

