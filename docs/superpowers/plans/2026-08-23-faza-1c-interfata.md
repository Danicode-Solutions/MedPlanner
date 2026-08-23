# MedPlanner Faza 1C — Interfața

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Aplicația devine utilizabilă de un om — se adaugă persoane și tratamente, se vede ce e de luat azi, se confirmă dozele — fără ca nimic din interfață să ocolească motorul de alarme.

**Architecture:** Navigație Compose cu trei destinații, un ViewModel per ecran, `Flow`-uri Room care propagă automat orice schimbare. Toate mutațiile trec prin `ServiciiDoze`, deci fiecare acțiune din interfață re-armează alarma prin construcție. Logica de prezentare care merită testată — descrierea în limbaj natural a unui tratament, validarea asistentului, previzualizarea dozelor — stă în funcții pure, testabile pe JVM.

**Tech Stack:** Kotlin · Jetpack Compose · Navigation Compose · Room `Flow` · Hilt · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md), secțiunea 8

**Planuri precedente:** [Faza 1A](2026-08-23-faza-1a-fundatie-si-domeniu.md) și [Faza 1B](2026-08-23-faza-1b-motorul-de-alarme.md) — livrate, 166 de teste

## Global Constraints

- **Niciun ViewModel nu apelează un repository pentru a scrie.** Citirile merg prin repository (`Flow`); scrierile merg exclusiv prin `ServiciiDoze`. Un `tratamentRepository.salveaza(...)` într-un ViewModel este un defect: sare peste regenerare și peste re-armare.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`, injectat — inclusiv în ViewModel-uri.
- **Accesibilitate, verificată la fiecare ecran, nu la final:** ținte de minim 48dp, scala de font până la 200% fără rupere, nicio informație transmisă exclusiv prin culoare.
- Textele vizibile stau în `strings.xml`, în română. Formatarea de dată și oră folosește `DateTimeFormatter` cu `Locale("ro")`.
- Pachetul `com.medplanner.domain` rămâne fără importuri `android.*` / `androidx.*`.
- Fila **Istoric** nu se construiește aici. Specificația o pune în faza 2, împreună cu backup-ul. Bara de navigație are trei destinații; a patra se adaugă atunci.
- Testele Compose rulează pe Robolectric, ca restul suitei. Fără emulator, nici în 1C.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── ui/
│   ├── ActivitatePrincipala.kt            Task 1   LAUNCHER, gazduieste graful de navigatie
│   ├── Navigatie.kt                       Task 1   rutele si bara de jos
│   ├── comun/
│   │   ├── PastilaPersoana.kt             Task 3   cerc cu culoare SI initiala
│   │   └── Formatare.kt                   Task 3   ore, date, durate, in romana
│   ├── azi/
│   │   ├── ModelAzi.kt                    Task 2   stare + actiuni
│   │   ├── EcranAzi.kt                    Task 3   restante, cronologie, filtrare
│   │   ├── PanouConfirmare.kt             Task 4   am luat / alta ora / amana / sar
│   │   └── SectiuneLaNevoie.kt            Task 6
│   ├── persoane/
│   │   ├── ModelPersoane.kt               Task 7
│   │   ├── EcranPersoane.kt               Task 7
│   │   ├── ModelFisa.kt                   Task 8
│   │   └── EcranFisaPersoana.kt           Task 8
│   ├── tratament/
│   │   ├── StareAsistent.kt               Task 9   starea celor cinci pasi + validare
│   │   ├── ModelAsistent.kt               Task 9
│   │   ├── EcranAsistent.kt               Task 9-10
│   │   └── PasiAsistent.kt                Task 9-10 compozabilele fiecarui pas
│   └── setari/
│       ├── ModelSetari.kt                 Task 11
│       └── EcranSetari.kt                 Task 11
├── domain/prezentare/
│   ├── DescriereTratament.kt              Task 9   „1 pastila, la fiecare 8 ore, 7 zile, dupa masa"
│   └── ValidareTratament.kt               Task 9   ce lipseste ca sa poti salva
└── data/db/
    ├── dao/DozaDao.kt                     Task 2   interogare cu context (JOIN)
    └── proiectie/DozaCuContext.kt         Task 2
```

Teste:

```
app/src/test/java/com/medplanner/
├── domain/
│   ├── DescriereTratamentTest.kt          Task 9   ⭐ cel mai valoros test din faza
│   └── ValidareTratamentTest.kt           Task 9
├── data/DozaCuContextTest.kt              Task 2
└── ui/
    ├── ModelAziTest.kt                    Task 2
    ├── FormatareTest.kt                   Task 3
    ├── ModelAsistentTest.kt               Task 10  previzualizarea urmatoarelor 5 doze
    ├── EcranAziTest.kt                    Task 5   Compose, pe Robolectric
    └── ModelFisaTest.kt                   Task 8
```

---

## Task 1: Navigație și ecranul principal

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Create: `app/src/main/java/com/medplanner/ui/Navigatie.kt`
- Create: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/medplanner/alarm/ProgramatorAlarmManager.kt`
- Modify: `strings.xml`

**Interfaces:**
- Produces:
  - `enum class Destinatie { AZI, PERSOANE, SETARI }` cu ruta și eticheta
  - `ActivitatePrincipala` — activitatea de lansare

- [ ] **Step 1: Adaugă Navigation Compose**

În `libs.versions.toml`:

```toml
navigationCompose = "2.9.0"
composeUiTest = "1.8.2"
```

```toml
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
androidx-compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
androidx-compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }
```

În `app/build.gradle.kts`:

```kotlin
    implementation(libs.androidx.navigation.compose)

    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
```

Cele două artefacte de test Compose sunt fără versiune explicită: vin din BOM-ul deja declarat.

- [ ] **Step 2: Scrie destinațiile**

`Navigatie.kt`:

```kotlin
package com.medplanner.ui

import androidx.annotation.StringRes
import com.medplanner.R

enum class Destinatie(val ruta: String, @StringRes val eticheta: Int, val simbol: String) {
    AZI("azi", R.string.nav_azi, "◉"),
    PERSOANE("persoane", R.string.nav_persoane, "☰"),
    SETARI("setari", R.string.nav_setari, "⚙"),
}

/** Rute care nu apar in bara de jos. */
object Rute {
    const val FISA_PERSOANA = "persoana/{id}"
    const val ASISTENT_NOU = "tratament/nou?persoanaId={persoanaId}"
    const val ASISTENT_EDITARE = "tratament/{id}"

    fun fisaPersoana(id: String) = "persoana/$id"
    fun tratamentNou(persoanaId: String?) = "tratament/nou?persoanaId=${persoanaId.orEmpty()}"
    fun tratamentEditare(id: String) = "tratament/$id"
}
```

Simbolurile text însoțesc etichetele; bara de jos afișează **și** text, nu doar pictogramă — cerință de accesibilitate, nu preferință estetică.

- [ ] **Step 3: Scrie activitatea principală**

`ActivitatePrincipala.kt` — `ComponentActivity` cu `@AndroidEntryPoint`, `NavHost` peste cele trei destinații plus rutele de detaliu, `NavigationBar` cu trei elemente. Fiecare element are `label` vizibil și `contentDescription`.

Ecranele se adaugă pe măsură ce sunt scrise; până atunci, fiecare rută afișează un `Text` cu numele ei. Așa Task 1 se poate încheia cu un build verde și o aplicație navigabilă.

- [ ] **Step 4: Mută lansarea și leagă pictograma de ceas**

În manifest: scoate filtrul `MAIN`/`LAUNCHER` de pe `ActivitateConfigurare` și pune-l pe `ActivitatePrincipala`. `ActivitateConfigurare` rămâne activitate separată — are nevoie de `onResume` ca să recitească permisiunile la revenirea din setări — și se deschide din fila Setări.

În `ProgramatorAlarmManager.armeaza`, înlocuiește `null` cu un `showIntent` real:

```kotlin
        val afisare = PendingIntent.getActivity(
            context,
            COD_AFISARE,
            Intent(context, ActivitatePrincipala::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(alarma.laMomentul.toEpochMilli(), afisare),
            operatie,
        )
```

cu `COD_AFISARE = 2`. Acum apăsarea pictogramei de ceas din bara de stare deschide aplicația, nu ecranul de sistem.

- [ ] **Step 5: Textele**

```xml
    <string name="nav_azi">Azi</string>
    <string name="nav_persoane">Persoane</string>
    <string name="nav_setari">Setări</string>
```

- [ ] **Step 6: Compilează și rulează suita**

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, cele 166 de teste existente trec în continuare.

- [ ] **Step 7: Commit**

```powershell
git add -A
git commit -m "feat: navigatie cu trei destinatii si ecran principal de lansare"
```

---

## Task 2: Datele ecranului Azi

**Files:**
- Create: `app/src/main/java/com/medplanner/data/db/proiectie/DozaCuContext.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Create: `app/src/main/java/com/medplanner/ui/azi/ModelAzi.kt`
- Test: `app/src/test/java/com/medplanner/data/DozaCuContextTest.kt`
- Test: `app/src/test/java/com/medplanner/ui/ModelAziTest.kt`

**Interfaces:**
- Produces:
  - `data class DozaCuContext(@Embedded val doza: DozaEntity, val denumire: String, ...)`
  - `DozaDao.cuContextIntre(de: Long, panaLa: Long): Flow<List<DozaCuContext>>`
  - `DozaDao.restanteCuContext(acum: Long): Flow<List<DozaCuContext>>`
  - `ModelAzi` cu `stare: StateFlow<StareAzi>`, `filtreazaPersoana(id: String?)`, și acțiunile de confirmare

**De ce o proiecție cu JOIN și nu trei interogări:** ecranul Azi afișează, pentru fiecare doză, numele persoanei și denumirea medicamentului. Cu interogări separate ar însemna N+1 accesări pentru un ecran care se reîmprospătează la fiecare confirmare.

- [ ] **Step 1: Scrie proiecția**

```kotlin
package com.medplanner.data.db.proiectie

import androidx.room.Embedded
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.RelatieMasa

data class DozaCuContext(
    @Embedded val doza: DozaEntity,
    val denumire: String,
    val dozaText: String,
    val relatieMasa: RelatieMasa,
    val numePersoana: String,
    val initiala: String,
    val culoare: Int,
)
```

- [ ] **Step 2: Scrie testul care eșuează pentru interogări**

`DozaCuContextTest.kt` — construiește o persoană, două tratamente și dozele lor, apoi verifică:

- interogarea de zi returnează dozele în ordinea orei;
- fiecare rând poartă numele persoanei și denumirea medicamentului;
- restanțele returnează exclusiv doze cu ora efectivă trecută și starea `IN_ASTEPTARE`;
- o doză a cărei persoană a fost ștearsă logic **nu** apare (JOIN pe `persoane` cu `sters = 0`);
- filtrarea pe persoană returnează doar dozele ei.

Ultimul punct al listei e cel care prinde un `JOIN` scris greșit: fără condiția pe `sters`, ștergerea unei persoane ar lăsa dozele ei orfane vizibile pe ecran.

- [ ] **Step 3: Scrie interogările**

```kotlin
    @Query(
        """
        SELECT d.*, t.denumire AS denumire, t.doza AS dozaText, t.relatieMasa AS relatieMasa,
               p.nume AS numePersoana, p.initiala AS initiala, p.culoare AS culoare
        FROM doze d
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND COALESCE(d.amanatPanaLa, d.programatLa) BETWEEN :de AND :panaLa
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa)
        """
    )
    fun cuContextIntre(de: Long, panaLa: Long): Flow<List<DozaCuContext>>
```

și analog pentru restanțe, cu `stare = 'IN_ASTEPTARE'` și `COALESCE(...) <= :acum`, sortat descrescător.

- [ ] **Step 4: Scrie `ModelAzi`**

Starea:

```kotlin
data class StareAzi(
    val restante: List<DozaCuContext> = emptyList(),
    val aziDupaOra: Map<LocalTime, List<DozaCuContext>> = emptyMap(),
    val laNevoie: List<Tratament> = emptyList(),
    val persoane: List<Persoana> = emptyList(),
    val persoanaFiltrata: String? = null,
)
```

ViewModel-ul combină `Flow`-urile cu `combine`, aplică filtrul pe persoană și grupează cronologia pe oră locală. **Toate acțiunile deleagă lui `ServiciiDoze`.**

- [ ] **Step 5: Scrie testul de ViewModel**

`ModelAziTest.kt`, pe Robolectric cu Room în memorie și `CeasFix`:

- fără tratamente, starea e goală, nu `null`;
- o doză confirmată dispare din restanțe fără reîncărcare manuală — dovada că `Flow`-ul propagă;
- filtrul pe persoană restrânge și cronologia, și restanțele;
- confirmarea prin ViewModel re-armează alarma (verificat cu `ProgramatorFals`) — dovada că interfața nu ocolește motorul.

Ultimul test e cel care apără constrângerea globală. Merită repetat în fiecare ViewModel care scrie.

- [ ] **Step 6: Rulează, verifică, comite**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.DozaCuContextTest" --tests "com.medplanner.ui.ModelAziTest"
```

```powershell
git add -A
git commit -m "feat: proiectia cu context si modelul ecranului Azi"
```

---

## Task 3: Ecranul Azi

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/comun/PastilaPersoana.kt`
- Create: `app/src/main/java/com/medplanner/ui/comun/Formatare.kt`
- Create: `app/src/main/java/com/medplanner/ui/azi/EcranAzi.kt`
- Test: `app/src/test/java/com/medplanner/ui/FormatareTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun PastilaPersoana(initiala: String, culoare: Int, nume: String)`
  - `fun oraScurta(moment: LocalTime): String`, `fun ziRelativa(data: LocalDate, azi: LocalDate): String`
  - `@Composable fun EcranAzi(...)`

- [ ] **Step 1: Testele de formatare**

`FormatareTest.kt` — pur, fără Robolectric... **atenție: Robolectric este obligatoriu** dacă formatarea atinge resurse sau `Locale` de sistem. Vezi capcana din faza 1B, Task 11: `isReturnDefaultValues` întoarce `null` tăcut din `android.jar`. Dacă funcția e pur `java.time`, testul poate rămâne simplu.

Cazuri:
- `ziRelativa` pentru azi → „Azi"; ieri → „Ieri"; acum 5 zile → „vineri, 28 august";
- `oraScurta(8:00)` → „08:00", nu „8:00" — coloana de ore trebuie să se alinieze vizual;
- durata până la o doză: 90 de minute → „peste 1 h 30 min".

- [ ] **Step 2: Pastila persoanei**

Cerc colorat cu **inițiala scrisă în el**, plus `contentDescription` cu numele complet. Culoarea singură nu identifică persoana — regula de accesibilitate din spec, secțiunea 8.7.

- [ ] **Step 3: Ecranul**

Structura, de sus în jos:

1. **Restanțe**, dacă există — antet cu numărul lor, listă, și butonul de acțiune în masă (Task 5).
2. **Rând de chip-uri** pentru filtrarea pe persoană; „Toți" e prima opțiune și e selectată implicit.
3. **Cronologia zilei**, grupată pe oră: antet cu ora, apoi rândurile de doze. Fiecare rând: pastila persoanei, denumirea, doza, eticheta de masă, starea cu pictogramă și text.
4. **La nevoie** (Task 6).

Ora curentă marchează vizual poziția în cronologie — un separator subțire între ce a trecut și ce urmează.

Stările de doză au **pictogramă plus text**, nu doar culoare: `✓ Luată`, `⊘ Sărită`, `● În așteptare`, `◷ Amânată`.

- [ ] **Step 4: Compilează și comite**

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
git add -A
git commit -m "feat: ecranul Azi cu restante, cronologie si filtrare pe persoana"
```

---

## Task 4: Confirmarea unei doze

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/azi/PanouConfirmare.kt`
- Modify: `app/src/main/java/com/medplanner/ui/azi/ModelAzi.kt`
- Modify: `strings.xml`
- Test: extinde `ModelAziTest.kt`

**Interfaces:**
- Produces: `@Composable fun PanouConfirmare(doza: DozaCuContext, amanari: List<Int>, ...)` — `ModalBottomSheet`

- [ ] **Step 1: Scrie testele de ViewModel care eșuează**

Adaugă în `ModelAziTest.kt`:

```kotlin
    @Test
    fun `confirmarea retroactiva pastreaza momentul ales, nu momentul apasarii`() = runTest {
        // Doza de la 08:00, confirmata la 12:00 dar declarata ca luata la 08:15.
        ...
        model.confirmaLaOra(dozaId, LocalTime.of(8, 15))

        val confirmata = db.dozaDao().dupaId(dozaId)!!
        assertThat(confirmata.confirmatLa).isEqualTo(momentul(8, 15).toEpochMilli())
    }

    @Test
    fun `o ora de confirmare din viitor este respinsa`() = runTest {
        val rezultat = model.confirmaLaOra(dozaId, LocalTime.of(23, 0))
        assertThat(rezultat).isInstanceOf(RezultatConfirmare.OraInViitor::class.java)
    }

    @Test
    fun `confirmarea scade stocul`() = runTest {
        // tratament cu stocCurent = 10, unitatePeDoza = 1
        model.confirma(dozaId)
        assertThat(db.miscareStocDao().soldul(tratamentId)).isEqualTo(-1.0)
    }
```

Al doilea test fixează o decizie: bifarea retroactivă acceptă doar ore din trecut. „Am luat la 23:00" apăsat la ora 12:00 e o greșeală de degete, nu o intenție.

**Notă de implementare:** scăderea stocului nu există încă. `DozaRepository.confirma` doar schimbă starea. Adaugă în `ServiciiDoze.confirma` înregistrarea mișcării de stoc, cu `MotivStoc.DOZA` și `delta = -unitatePeDoza`, și un test în `ServiciiDoze` pentru ea. Este singura funcționalitate de domeniu care mai lipsea din faza 1A.

- [ ] **Step 2: Scrie panoul**

`ModalBottomSheet` cu, în ordine:

- antetul dozei: persoana, medicamentul, doza, ora programată;
- **Am luat** — buton principal, minim 64dp;
- **Am luat la altă oră** — deschide un `TimePicker`; orele din viitor sunt refuzate cu un mesaj, nu dezactivate tăcut;
- **Amână** — câte un buton per valoare din `SetariAlarme.amanariDisponibile`;
- **Sar peste**;
- câmp de notă liberă, opțional.

- [ ] **Step 3: Rulează, verifică, comite**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelAziTest"
```

```powershell
git add -A
git commit -m "feat: panou de confirmare cu bifare retroactiva si scaderea stocului"
```

---

## Task 5: Restanțele și acțiunea în masă

Decizia de produs din specificație — dozele neconfirmate rămân în așteptare la nesfârșit — se plătește aici. După două săptămâni de vacanță sunt 40 de rânduri de restanțe.

**Files:**
- Modify: `app/src/main/java/com/medplanner/ui/azi/EcranAzi.kt`
- Modify: `app/src/main/java/com/medplanner/ui/azi/ModelAzi.kt`
- Test: `app/src/test/java/com/medplanner/ui/EcranAziTest.kt` (primul test Compose din proiect)

**Interfaces:**
- Produces: `ModelAzi.marcheazaToateSarite(pana: LocalDate)`

- [ ] **Step 1: Scrie testul Compose**

Primul test de interfață din proiect. Rulează pe Robolectric, ca restul suitei.

```kotlin
@RunWith(RobolectricTestRunner::class)
class EcranAziTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `restantele se afiseaza cu numarul lor`() {
        compose.setContent {
            TemaMedPlanner {
                EcranAzi(stare = stareCu(restante = 3), /* ... */)
            }
        }
        compose.onNodeWithText("3 restanțe").assertIsDisplayed()
    }

    @Test
    fun `actiunea in masa cere confirmare inainte sa marcheze`() {
        var apelat = false
        compose.setContent { /* ... laMarcheazaToate = { apelat = true } */ }

        compose.onNodeWithText("Marchează toate ca sărite").performClick()
        assertThat(apelat).isFalse() // inca nu — a aparut dialogul

        compose.onNodeWithText("Confirmă").performClick()
        assertThat(apelat).isTrue()
    }

    @Test
    fun `fara restante sectiunea nu apare deloc`() {
        compose.setContent { /* stare fara restante */ }
        compose.onNodeWithText("Marchează toate ca sărite").assertDoesNotExist()
    }
}
```

Testul din mijloc e motivul pentru care merită un test Compose aici: o acțiune care șterge din istoric 40 de doze dintr-o apăsare trebuie să treacă printr-un dialog, iar asta e comportament de interfață, nu de ViewModel.

- [ ] **Step 2: Implementează**

Antet cu numărul de restanțe, listă, și un buton care deschide un `AlertDialog` cu textul exact: *„Marchezi N doze ca sărite? Acțiunea nu se poate anula."*

- [ ] **Step 3: Rulează, verifică, comite**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.EcranAziTest"
```

```powershell
git add -A
git commit -m "feat: sectiunea de restante cu actiune in masa si confirmare"
```

---

## Task 6: Secțiunea „la nevoie"

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/azi/SectiuneLaNevoie.kt`
- Modify: `app/src/main/java/com/medplanner/ui/azi/ModelAzi.kt`
- Modify: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Test: extinde `ModelAziTest.kt`

**Interfaces:**
- Produces:
  - `ServiciiDoze.inregistreazaLaNevoie(tratamentId: String): RezultatGarda` — creează doza confirmată pe loc
  - `ModelAzi.amLuatAcum(tratamentId: String)`

- [ ] **Step 1: Scrie testele care eșuează**

```kotlin
    @Test
    fun `am luat acum creeaza o doza deja confirmata`() = runTest {
        servicii.inregistreazaLaNevoie(tratamentLaNevoie.id)

        val doze = db.dozaDao().aleTratamentului(tratamentLaNevoie.id)
        assertThat(doze).hasSize(1)
        assertThat(doze.single().stare).isEqualTo(StareDoza.LUATA)
        assertThat(doze.single().confirmatLa).isEqualTo(ceas.acum().toEpochMilli())
    }

    @Test
    fun `garda avertizeaza dar nu blocheaza`() = runTest {
        servicii.inregistreazaLaNevoie(id) // prima, permisa
        val rezultat = servicii.inregistreazaLaNevoie(id) // a doua, prea devreme

        assertThat(rezultat).isInstanceOf(RezultatGarda.PreaDevreme::class.java)
        // Dar doza EXISTA: aplicatia nu stie mai bine decat omul care are durere.
        assertThat(db.dozaDao().aleTratamentului(id)).hasSize(2)
    }

    @Test
    fun `dozele la nevoie nu produc alarme`() = runTest {
        servicii.inregistreazaLaNevoie(id)
        assertThat(programator.armata()).isNull()
    }
```

Testul din mijloc codifică decizia din specificație, secțiunea 8.1: garda **avertizează**, nu blochează. O implementare care refuză înregistrarea ar trece un test scris neatent și ar fi greșită.

- [ ] **Step 2: Implementează**

`inregistreazaLaNevoie` evaluează `GardaLaNevoie`, **creează doza indiferent de rezultat**, și returnează rezultatul gărzii pentru afișare.

Secțiunea de ecran: câte un card per tratament `LA_NEVOIE` activ, cu ora ultimei administrări și un buton „Am luat acum". La `PreaDevreme` se afișează un mesaj cu timpul rămas și se cere o a doua apăsare de confirmare; la `MaximAtins`, un mesaj cu maximul zilnic.

- [ ] **Step 3: Rulează, verifică, comite**

```powershell
git add -A
git commit -m "feat: sectiunea la nevoie, cu garda care avertizeaza fara sa blocheze"
```

---

## Task 7: Lista de persoane

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/persoane/ModelPersoane.kt`
- Create: `app/src/main/java/com/medplanner/ui/persoane/EcranPersoane.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/PersoanaDao.kt`
- Modify: `strings.xml`

**Interfaces:**
- Produces:
  - `data class PersoanaCuRezumat(val persoana: Persoana, val dozeAzi: Int, val luateAzi: Int, val restante: Int)`
  - `ModelPersoane` cu `stare: StateFlow<List<PersoanaCuRezumat>>`, `adauga(...)`, `arhiveaza(id)`

- [ ] **Step 1: Rezumatul per persoană**

O interogare cu `COUNT` grupat pe persoană, peste dozele de azi și restanțe. Se pot face și în Kotlin peste `Flow`-urile existente; alege interogarea dacă lista depășește câteva persoane — la o familie, oricare variantă e corectă și cea în Kotlin e mai ușor de citit.

- [ ] **Step 2: Ecranul**

Listă cu pastila persoanei, numele, și rezumatul: „3 din 4 luate azi · 1 restantă". Buton plutitor pentru adăugarea unei persoane — un dialog cu nume, culoare (paletă fixă de 8 culori distincte și la daltonism) și, opțional, data nașterii.

Persoanele inactive apar la final, sub un separator, estompate **și** etichetate „arhivată".

- [ ] **Step 3: Rulează, verifică, comite**

```powershell
git add -A
git commit -m "feat: lista de persoane cu rezumatul zilei"
```

---

## Task 8: Fișa persoanei

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt`
- Create: `app/src/main/java/com/medplanner/ui/persoane/EcranFisaPersoana.kt`
- Test: `app/src/test/java/com/medplanner/ui/ModelFisaTest.kt`

**Interfaces:**
- Produces: `ModelFisa` cu `stare: StateFlow<StareFisa>`, `salveaza(persoana)`, `comutaActiv(tratamentId)`, `sterge(tratamentId)`

- [ ] **Step 1: Testele**

- salvarea fișei trece prin `ServiciiDoze`... **nu**: persoana nu are doze, deci `PersoanaRepository.salveaza` e suficient. Constrângerea globală se referă la ce afectează dozele. Scrie asta în comentariu, ca următorul cititor să nu „corecteze" spre `ServiciiDoze`.
- oprirea unui tratament din fișă șterge dozele lui viitoare (prin `ServiciiDoze.salveazaTratament` cu `activ = false`);
- ștergerea unui tratament nu atinge istoricul confirmat;
- aderența pe 30 de zile se calculează ca `luate / (luate + sărite + restante trecute)`, iar fără nicio doză returnează `null`, nu `0%` — zero la sută arată ca un eșec, absența datelor e altceva.

- [ ] **Step 2: Ecranul**

Antet cu pastila și numele. Câmpuri editabile: nume, data nașterii, note libere (alergii, diagnostic), medic curant, telefon medic cu buton de apelare (`Intent.ACTION_DIAL`, nu `ACTION_CALL` — nu cerem permisiunea de telefonie pentru atât).

Sub ele: aderența pe 30 de zile, lista tratamentelor active cu comutator pornit/oprit, lista celor oprite, și un buton „Adaugă tratament" care deschide asistentul cu persoana precompletată.

- [ ] **Step 3: Rulează, verifică, comite**

```powershell
git add -A
git commit -m "feat: fisa persoanei cu note medicale, aderenta si tratamentele ei"
```

---

## Task 9: Descrierea în limbaj natural și validarea

Cel mai valoros test din faza 1C. Fraza generată aici e ce citește utilizatorul la pasul 5 al asistentului ca să-și dea seama dacă a configurat corect tratamentul — și, mai târziu, în lista din fișa persoanei. Dacă fraza minte, greșeala de configurare rămâne nedescoperită până când cineva ratează o doză.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/prezentare/DescriereTratament.kt`
- Create: `app/src/main/java/com/medplanner/domain/prezentare/ValidareTratament.kt`
- Create: `app/src/main/java/com/medplanner/ui/tratament/StareAsistent.kt`
- Create: `app/src/main/java/com/medplanner/ui/tratament/ModelAsistent.kt`
- Test: `app/src/test/java/com/medplanner/domain/DescriereTratamentTest.kt`
- Test: `app/src/test/java/com/medplanner/domain/ValidareTratamentTest.kt`

**Interfaces:**
- Produces:
  - `fun descrie(tratament: Tratament): String` — Kotlin pur, fără `Context`
  - `enum class PasAsistent { PERSOANA, PROGRAM, PERIOADA, STOC, REZUMAT }`
  - `data class ProblemaValidare(val pas: PasAsistent, val mesaj: String)`
  - `fun valideaza(stare: StareAsistent): List<ProblemaValidare>`

**De ce în `domain` și nu în `ui`:** ambele sunt funcții pure peste modelul de domeniu, se testează pe JVM fără nicio piesă Android, iar `descrie` e folosită din trei ecrane diferite. Textele fiind în română și nefiind în `strings.xml`, mutarea la o a doua limbă cere injectarea unui `Context` — consemnat ca datorie acceptată, la fel ca la `PregatireAlarma` în faza 1B.

- [ ] **Step 1: Scrie testele care eșuează pentru descriere**

```kotlin
class DescriereTratamentTest {

    private val baza = tratamentProgramat(
        ore = listOf(LocalTime.of(8, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    ).copy(doza = "1 pastilă")

    @Test
    fun `o ora pe zi`() {
        assertThat(descrie(baza)).isEqualTo("1 pastilă, zilnic la 08:00")
    }

    @Test
    fun `doua ore pe zi se leaga cu si`() {
        val t = baza.copy(program = Program.Programat(
            listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), TiparZile.ZILNIC))
        assertThat(descrie(t)).isEqualTo("1 pastilă, zilnic la 08:00 și 20:00")
    }

    @Test
    fun `trei ore folosesc virgula si apoi si`() {
        val t = baza.copy(program = Program.Programat(
            listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(22, 0)), TiparZile.ZILNIC))
        assertThat(descrie(t)).isEqualTo("1 pastilă, zilnic la 08:00, 14:00 și 22:00")
    }

    @Test
    fun `zilele saptamanii apar in forma de repetitie`() {
        val t = baza.copy(program = Program.Programat(
            listOf(LocalTime.of(9, 0)),
            TiparZile.ZILE_SAPTAMANA,
            setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        ))
        assertThat(descrie(t)).isEqualTo("1 pastilă, lunea, miercurea și vinerea la 09:00")
    }

    @Test
    fun `la fiecare doua zile`() {
        val t = baza.copy(program = Program.Programat(
            listOf(LocalTime.of(9, 0)), TiparZile.LA_N_ZILE, intervalZile = 2))
        assertThat(descrie(t)).isEqualTo("1 pastilă, la fiecare 2 zile la 09:00")
    }

    @Test
    fun `intervalul mentioneaza ancora`() {
        val t = baza.copy(program = Program.Interval(LocalTime.of(6, 0), 8))
        assertThat(descrie(t)).isEqualTo("1 pastilă, la fiecare 8 ore, începând de la 06:00")
    }

    @Test
    fun `la nevoie mentioneaza ambele limite`() {
        val t = baza.copy(program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4))
        assertThat(descrie(t))
            .isEqualTo("1 pastilă, la nevoie, cel mult 4 pe zi, la minimum 4 ore distanță")
    }

    @Test
    fun `durata in zile se adauga la final`() {
        assertThat(descrie(baza.copy(terminare = Terminare.DupaNZile(7))))
            .isEqualTo("1 pastilă, zilnic la 08:00, timp de 7 zile")
    }

    @Test
    fun `data de sfarsit se scrie in cuvinte`() {
        assertThat(descrie(baza.copy(terminare = Terminare.LaData(LocalDate.of(2026, 9, 20)))))
            .isEqualTo("1 pastilă, zilnic la 08:00, până la 20 septembrie")
    }

    @Test
    fun `relatia cu masa incheie fraza`() {
        assertThat(descrie(baza.copy(relatieMasa = RelatieMasa.DUPA_MASA)))
            .isEqualTo("1 pastilă, zilnic la 08:00, după masă")
    }

    @Test
    fun `fraza completa aduna toate partile in ordine`() {
        val t = baza.copy(
            program = Program.Interval(LocalTime.of(6, 0), 8),
            terminare = Terminare.DupaNZile(7),
            relatieMasa = RelatieMasa.DUPA_MASA,
        )
        assertThat(descrie(t)).isEqualTo(
            "1 pastilă, la fiecare 8 ore, începând de la 06:00, timp de 7 zile, după masă"
        )
    }
}
```

Ultimul test e cel care contează: părțile se compun în ordinea corectă și nu se calcă. E și cazul din specificație, secțiunea 8.4.

- [ ] **Step 2: Scrie testele de validare**

Fiecare problemă poartă pasul de care aparține, ca asistentul să poată sări direct acolo:

- fără persoană → problemă la `PERSOANA`;
- denumire goală, sau doar spații → `PERSOANA`;
- doză goală → `PERSOANA`;
- program cu ore fixe fără nicio oră → `PROGRAM`;
- tipar pe zile de săptămână fără nicio zi bifată → `PROGRAM`;
- interval de 0 ore → `PROGRAM`;
- dată de sfârșit înainte de data de start → `PERIOADA`;
- durată de 0 zile → `PERIOADA`;
- unități pe doză 0 sau negative, când stocul e completat → `STOC`;
- un tratament valid complet → listă goală.

- [ ] **Step 3: Implementează**

`descrie` construiește o listă de fragmente și le unește cu `, `. `valideaza` returnează o listă, nu un boolean: asistentul afișează toate problemele deodată, nu una câte una.

- [ ] **Step 4: Scrie starea asistentului**

`StareAsistent` e un `data class` cu toate câmpurile celor cinci pași, plus `pasCurent: PasAsistent`. Conversia spre `Tratament` se face printr-o funcție `spreTratament(): Tratament?` care returnează `null` cât timp validarea are probleme — imposibil de salvat un tratament invalid.

- [ ] **Step 5: Rulează, verifică, comite**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.DescriereTratamentTest" --tests "com.medplanner.domain.ValidareTratamentTest"
```

```powershell
git add -A
git commit -m "feat: descrierea in limbaj natural si validarea unui tratament"
```

---

## Task 10: Asistentul de tratament

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/tratament/EcranAsistent.kt`
- Create: `app/src/main/java/com/medplanner/ui/tratament/PasiAsistent.kt`
- Modify: `app/src/main/java/com/medplanner/ui/tratament/ModelAsistent.kt`
- Test: `app/src/test/java/com/medplanner/ui/ModelAsistentTest.kt`

**Interfaces:**
- Produces: `ModelAsistent.previzualizare(): List<OcurentaPlanificata>` — următoarele 5 doze, calculate fără a scrie nimic în bază

- [ ] **Step 1: Scrie testele pentru previzualizare**

```kotlin
    @Test
    fun `previzualizarea arata exact urmatoarele cinci doze`() = runTest {
        model.seteazaInterval(oraAncora = LocalTime.of(6, 0), ore = 8)

        val doze = model.previzualizare()

        assertThat(doze).hasSize(5)
        assertThat(doze.map { it.local.toLocalTime() }).containsExactly(
            LocalTime.of(14, 0), LocalTime.of(22, 0),
            LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0),
        ).inOrder()
    }

    @Test
    fun `previzualizarea nu scrie nimic in baza`() = runTest {
        model.seteazaInterval(LocalTime.of(6, 0), 8)
        model.previzualizare()

        assertThat(db.dozaDao().numarTotalInclusivSterse()).isEqualTo(0)
    }

    @Test
    fun `previzualizarea expune orele de noapte`() = runTest {
        // Exact greseala pe care pasul 5 exista sa o prinda: „la fiecare 8 ore
        // de la 06:00" inseamna si 22:00, iar la fiecare 5 ore inseamna 3 noaptea.
        model.seteazaInterval(LocalTime.of(8, 0), 5)

        val ore = model.previzualizare().map { it.local.toLocalTime() }
        assertThat(ore).contains(LocalTime.of(23, 0))
    }

    @Test
    fun `previzualizarea e goala pentru un tratament la nevoie`() = runTest {
        model.seteazaLaNevoie(intervalMinimMinute = 240, maximZilnic = 4)
        assertThat(model.previzualizare()).isEmpty()
    }

    @Test
    fun `salvarea trece prin ServiciiDoze si armeaza alarma`() = runTest {
        model.completeazaValid()
        model.salveaza()

        assertThat(programator.armata()).isNotNull()
    }
```

Al treilea test e rațiunea de a fi a întregului pas 5. Al cincilea apără constrângerea globală, ca în Task 2.

- [ ] **Step 2: Construiește pașii**

1. **Persoană și medicament** — selector de persoană (precompletat dacă asistentul a fost deschis din fișă), denumire, doză ca text liber, formă din listă. Câmpul pentru poză se afișează dezactivat, cu eticheta „în faza 4" — mai onest decât să lipsească fără explicație.
2. **Program** — trei opțiuni mari; ecranul de sub ele se schimbă complet în funcție de alegere. Ore fixe: listă de ore cu adăugare/ștergere, plus tiparul de zile. Interval: oră de ancoră și număr de ore. La nevoie: interval minim și maxim zilnic.
3. **Perioadă și relația cu masa** — dată de start (implicit azi), terminare cu trei variante, etichetă de masă.
4. **Stoc** — unități, consum pe doză, prag. Pas care se poate sări: butonul „Sar peste" e la fel de vizibil ca „Continuă".
5. **Rezumat** — fraza din `descrie(...)` cu literă mare și corp mare, apoi **următoarele 5 doze cu dată și oră exactă**, apoi butonul de salvare.

Navigația între pași păstrează starea. Problemele de validare apar la pasul lor, iar la pasul 5 se afișează toate, fiecare cu un buton care sare la pasul respectiv.

- [ ] **Step 3: Editarea unui tratament existent**

Aceeași interfață, precompletată. La salvare, `ServiciiDoze.salveazaTratament` regenerează dozele, iar `ReguliRegenerare` păstrează istoricul confirmat — invariantul demonstrat în faza 1A.

Dacă tratamentul are deja doze confirmate, pasul 5 afișează un avertisment: *„Dozele deja confirmate rămân în istoric. Se modifică doar dozele viitoare."*

- [ ] **Step 4: Rulează, verifică, comite**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelAsistentTest"
```

```powershell
git add -A
git commit -m "feat: asistentul de tratament in cinci pasi, cu previzualizarea dozelor"
```

---

## Task 11: Setări

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/ModelSetari.kt`
- Create: `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt`
- Modify: `strings.xml`

**Interfaces:**
- Consumes: `SetariAlarme`, `ActivitateConfigurare`, `ActivitateSanatate`

- [ ] **Step 1: Ecranul**

Grupat pe secțiuni:

**Alarme** — durata sunării (selector 1–10 minute, implicit 5), cu explicația: *„După acest timp alarma tace, dar doza rămâne în așteptare."*

**Fiabilitate** — buton către ecranul de configurare a permisiunilor, buton către sănătatea alarmelor, buton de auto-test. Dacă `citestePermisiuni` arată ceva neacordat, secțiunea poartă un avertisment vizibil în capul ecranului, nu ascuns în listă.

**Persoane arhivate** — listă cu buton de reactivare.

**Despre** — versiunea aplicației și o linie care spune explicit ce nu face: *„MedPlanner nu oferă consiliere medicală și nu verifică interacțiuni între medicamente."*

- [ ] **Step 2: Rulează, verifică, comite**

```powershell
git add -A
git commit -m "feat: ecranul de setari"
```

---

## Task 12: Trecerea de accesibilitate și verificarea finală

**Files:**
- Modify: orice ecran care nu trece verificările
- Create: `app/src/test/java/com/medplanner/ui/AccesibilitateTest.kt`

- [ ] **Step 1: Testul de scală a fontului**

Un test Compose care randează fiecare ecran principal la `fontScale = 2f` și verifică prezența elementelor esențiale — dacă textul se rupe sau butoanele dispar sub marginea ecranului, nodurile nu mai sunt găsite.

```kotlin
    @Test
    fun `ecranul Azi ramane utilizabil la scala de font dubla`() {
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2f)
            ) {
                TemaMedPlanner { EcranAzi(stare = stareCuDoze(), /* ... */) }
            }
        }
        compose.onNodeWithText("Azi").assertIsDisplayed()
        compose.onAllNodesWithText("Am luat").onFirst().assertIsDisplayed()
    }
```

Repetă pentru ecranul de alarmă (faza 1B), asistent și fișa persoanei.

- [ ] **Step 2: Trecerea manuală, cu lista în mână**

Pentru fiecare ecran:

- toate țintele de atingere au minim 48dp — verifică vizual cu opțiunea de dezvoltator „Afișează limitele layout-ului";
- nicio stare nu e transmisă exclusiv prin culoare;
- fiecare pictogramă fără text are `contentDescription`;
- contrastul textului secundar e suficient în ambele teme;
- navigația funcționează cu TalkBack pornit, măcar pentru fluxul „adaug un tratament și confirm o doză".

Ultimul punct nu are cum să fie automatizat și e singurul care spune dacă aplicația chiar e utilizabilă de cineva cu vedere slabă.

- [ ] **Step 3: Verificare finală**

```powershell
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks
```

```powershell
.\gradlew.bat :app:assembleDebug
```

- [ ] **Step 4: Plimbarea prin aplicație, pe telefon**

Fluxul complet, pe dispozitiv real:

1. Adaugi o persoană.
2. Adaugi un tratament cu ore fixe, peste 2 minute.
3. Verifici că previzualizarea de la pasul 5 arată exact orele așteptate.
4. Aștepți alarma. Confirmi din ecranul plin.
5. Verifici că doza apare confirmată în ecranul Azi și că stocul a scăzut.
6. Adaugi un al doilea tratament la aceeași oră și verifici că alarma le grupează.
7. Amâni 15 minute și verifici că alarma revine.
8. Oprești tratamentul și verifici că nu mai sună.

Consemnează rezultatele în [docs/rezultate-testare-dispozitive.md](../../rezultate-testare-dispozitive.md), împreună cu matricea din faza 1B.

- [ ] **Step 5: Commit**

```powershell
git add -A
git commit -m "test: verificari de accesibilitate la scala de font dubla"
```

---

## Ce livrează faza 1C

Aplicația devine utilizabilă: se adaugă persoane și tratamente, se vede ce e de luat azi, se confirmă dozele, iar fiecare acțiune din interfață re-armează alarma pentru că trece prin `ServiciiDoze`.

Cu asta **faza 1 e completă** — nucleul fiabil din specificația secțiunea 12.

## Ce urmează

**Faza 2 — memorie.** Fila Istoric cu aderență și statistici, apoi backup și restaurare în fișier. Backup-ul înaintea sincronizării, deliberat: un defect în stratul de sincronizare poate corupe date pe ambele telefoane deodată, iar atunci vrei să ai deja un punct de restaurare.

**Faza 3 — sincronizare.** Firebase, gospodărie și dispozitive, escaladare către îngrijitor. Câmpurile necesare există în model de la faza 1A.

**Faza 4 — poze la cutii și raportul PDF pentru medic.**

