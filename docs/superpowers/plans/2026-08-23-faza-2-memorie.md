# MedPlanner Faza 2 — Memorie

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Aplicația își ține minte ce s-a întâmplat — un ecran de istoric cu statistici acționabile — și poate scoate toate datele într-o arhivă pe care utilizatorul o ține unde vrea el, apoi le poate pune la loc.

**Architecture:** Statistica se calculează în funcții pure din `domain`, testabile pe JVM fără nimic Android. Istoricul citește printr-o interogare Room cu `JOIN`, ca ecranul Azi. Backup-ul serializează **entitățile**, nu modelele de domeniu — entitățile sunt deja aplatizate la primitive, deci arhiva nu depinde de tipurile sigilate. Restaurarea înlocuiește tot, într-o singură tranzacție, și se termină obligatoriu printr-o re-armare prin `ServiciiDoze`.

**Tech Stack:** Kotlin · kotlinx.serialization · `java.util.zip` · Storage Access Framework · Jetpack Compose · Room · Hilt · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md) — secțiunea 8.5 (istoric), 9.1 (backup), 12 (ordinea fazelor)

**Planuri precedente:** [Faza 1A](2026-08-23-faza-1a-fundatie-si-domeniu.md), [Faza 1B](2026-08-23-faza-1b-motorul-de-alarme.md), [Faza 1C](2026-08-23-faza-1c-interfata.md) — livrate, 275 de teste

---

## De ce backup-ul vine înaintea sincronizării

Un defect în stratul de sincronizare poate corupe date pe două telefoane simultan. În acel moment vrei să ai deja un punct de restaurare pe care te poți baza. Ordinea din spec, secțiunea 12, nu e o preferință de organizare.

## Global Constraints

- **Nicio scriere nu ocolește `ServiciiDoze`.** Restaurarea nu face excepție: după ce a înlocuit conținutul bazei, apelează `servicii.laPornire("restaurare")`, care regenerează orizontul și re-armează alarma. O restaurare care lasă alarma armată pe o doză care nu mai există este exact genul de defect pe care invariantul din 1B a fost construit să-l prindă.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`, injectat — inclusiv în ViewModel-uri și în stratul de backup.
- Pachetul `com.medplanner.domain` rămâne fără importuri `android.*` / `androidx.*` (verificat de `PuritateDomeniuTest`).
- **Arhiva serializează entități, nu modele de domeniu.** Modelele au tipuri sigilate (`Program`, `Terminare`); entitățile sunt deja aplatizate la primitive de către persistență. A serializa domeniul ar însemna un al doilea mecanism de aplatizare, ținut sincron manual cu primul.
- **Jurnalul de alarme (`evenimente_alarma`) NU intră în arhivă.** E diagnostic strict local, se curăță oricum la 30 de zile, iar la restaurare n-are ce să însemne — evenimentele descriu ce a făcut *acest* telefon.
- **Restaurarea înlocuiește, nu fuzionează.** Fuziunea a două baze fără sincronizare reală produce dubluri și doze fantomă. Exclusă din v1, cu avertisment explicit în interfață.
- `android:allowBackup="false"` rămâne. Exportul manual ține decizia la utilizator, nu la Google Drive-ul contului.
- **Nicio permisiune nouă.** Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) nu cere permisiune de stocare.
- Arhiva poartă un număr de versiune de schemă. Un fișier cu versiune mai mare decât cea cunoscută se refuză cu mesaj clar, nu se citește pe jumătate.
- **Accesibilitate, verificată la fiecare ecran:** ținte de minim 48dp, scala de font până la 200% fără rupere, nicio informație transmisă exclusiv prin culoare.
- Textele vizibile stau în `strings.xml`, în română. Datele și orele se formatează prin helperele existente din `ui/comun/Formatare.kt` și `ui/comun/DialogData.kt`.
- Testele rulează pe JVM. Room și Compose sub Robolectric (`sdk=34`, din `robolectric.properties`). Fără emulator.
- **Backup automat săptămânal: amânat deliberat.** Specificația îl marchează „opțional". Un URI persistat plus WorkManager e o funcționalitate în sine; se adaugă când există o cerere reală, nu preventiv.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── domain/istoric/
│   └── StatisticiIstoric.kt              Task 1   pur: aderenta, intarziere medie, cel mai ratat
├── data/
│   ├── db/dao/DozaDao.kt                 Task 2   + istoric(persoanaId, de, panaLa)
│   ├── db/dao/PersoanaDao.kt             Task 8   + insereazaToate, stergeTot
│   ├── db/dao/TratamentDao.kt            Task 8   + insereazaToate, stergeTot
│   ├── db/dao/MiscareStocDao.kt          Task 8   + insereazaToate, stergeTot, toate
│   ├── db/entitate/*.kt                  Task 6   + @Serializable
│   ├── repository/DozaRepository.kt      Task 2   + istoric(...)
│   └── backup/
│       ├── SerializatoareTimp.kt         Task 6   LocalDate/LocalTime/LocalDateTime/DayOfWeek
│       ├── ContinutBackup.kt             Task 7   forma fisierului date.json
│       ├── FormatBackup.kt               Task 7   codare/decodare + garda de versiune
│       └── ArhivaBackup.kt               Task 8-9 zip in/out, inlocuirea continutului
└── ui/
    ├── Navigatie.kt                      Task 5   a patra destinatie + ruta cu persoana
    ├── istoric/
    │   ├── ModelIstoric.kt               Task 3
    │   └── EcranIstoric.kt               Task 4
    └── setari/
        ├── ModelBackup.kt                Task 10
        ├── EcranSetari.kt                Task 11  sectiunea de backup
        └── SectiuneBackup.kt             Task 11  SAF + dialogul de avertisment
```

Teste:

```
app/src/test/java/com/medplanner/
├── domain/StatisticiIstoricTest.kt       Task 1   ⭐ cel mai valoros test din partea A
├── data/
│   ├── IstoricDaoTest.kt                 Task 2
│   ├── FormatBackupTest.kt               Task 7   ⭐ formatul arhivei, fixat prin test
│   ├── ArhivaScriereTest.kt              Task 8
│   └── ArhivaRestaurareTest.kt           Task 9   ⭐ inclusiv re-armarea dupa restaurare
├── ui/
│   ├── ModelIstoricTest.kt               Task 3
│   ├── EcranIstoricTest.kt               Task 4
│   ├── AccesibilitateTest.kt             Task 4   + istoricul la scala dubla
│   ├── ModelBackupTest.kt                Task 10
│   └── SectiuneBackupTest.kt             Task 11
└── ConfidentialitateTest.kt              Task 12  allowBackup ramane false
```

---

# Partea A — Istoric și aderență

### Task 1: Statistica de aderență, în domeniu

Statistica cea mai valoroasă din spec (§8.5) este „medicamentul cel mai frecvent ratat": un medicament ratat sistematic la 22:00 arată o oră greșit aleasă, nu o problemă de disciplină. Ca să fie de încredere, calculul trebuie să fie pur și acoperit de teste.

Regula de aderență există deja, implicit, în [ModelFisa.kt:88](../../../app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt) — luate raportat la tot ce ar fi trebuit luat. Aici se mută în domeniu și `ModelFisa` o refolosește, ca să nu existe două definiții care pot să dividă.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/istoric/StatisticiIstoric.kt`
- Modify: `app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt`
- Test: `app/src/test/java/com/medplanner/domain/StatisticiIstoricTest.kt`

**Interfaces:**
- Consumes: `com.medplanner.domain.model.StareDoza` (existent)
- Produces:
  - `data class DozaInIstoric(val programatLa: Instant, val stare: StareDoza)`
  - `data class IntrareIstoric(val tratamentId: String, val denumire: String, val programatLa: Instant, val confirmatLa: Instant?, val stare: StareDoza)`
  - `data class StatisticiIstoric(val trecute: Int, val luate: Int, val sarite: Int, val restante: Int, val aderenta: Double?, val intarziereMedieMinute: Long?, val celMaiRatat: String?)`
  - `StatisticiIstoric.GOALA`
  - `fun aderentaDin(doze: List<DozaInIstoric>, acum: Instant): Double?`
  - `fun statisticiDin(intrari: List<IntrareIstoric>, acum: Instant): StatisticiIstoric`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/StatisticiIstoricTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.DozaInIstoric
import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.aderentaDin
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.StareDoza
import org.junit.Test
import java.time.Duration
import java.time.Instant

class StatisticiIstoricTest {

    private val acum: Instant = Instant.parse("2026-09-10T12:00:00Z")

    private fun intrare(
        denumire: String,
        cuOreInUrma: Long,
        stare: StareDoza,
        intarziereMinute: Long? = null,
        tratamentId: String = denumire,
    ): IntrareIstoric {
        val programat = acum.minus(Duration.ofHours(cuOreInUrma))
        return IntrareIstoric(
            tratamentId = tratamentId,
            denumire = denumire,
            programatLa = programat,
            confirmatLa = intarziereMinute?.let { programat.plus(Duration.ofMinutes(it)) },
            stare = stare,
        )
    }

    @Test
    fun `aderenta numara luatele din tot ce ar fi trebuit luat`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(3)), StareDoza.LUATA),
            DozaInIstoric(acum.minus(Duration.ofHours(2)), StareDoza.SARITA),
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.LUATA),
        )

        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(2.0 / 3.0)
    }

    @Test
    fun `restanta trecuta intra la numitor, nu se ignora`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(2)), StareDoza.LUATA),
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE),
        )

        // O doza a carei ora a trecut si care n-a fost confirmata e o doza ratata,
        // nu o doza care nu conteaza. Altfel aderenta ar arata 100% pentru cineva
        // care n-a confirmat nimic.
        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(0.5)
    }

    @Test
    fun `dozele viitoare nu intra in aderenta`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.LUATA),
            DozaInIstoric(acum.plus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE),
        )

        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(1.0)
    }

    @Test
    fun `fara nicio doza trecuta aderenta e necunoscuta, nu zero`() {
        val doze = listOf(DozaInIstoric(acum.plus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE))

        // Zero la suta arata ca un esec; absenta datelor e altceva.
        assertThat(aderentaDin(doze, acum)).isNull()
    }

    @Test
    fun `intarzierea medie se calculeaza doar peste dozele luate`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA, intarziereMinute = 10),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 30),
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
        )

        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isEqualTo(20L)
    }

    @Test
    fun `o doza luata mai devreme nu scade intarzierea medie`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA, intarziereMinute = -20),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 40),
        )

        // Media cu semn ar da 10 minute si ar ascunde intarzierea reala de 40.
        // „Mai devreme" nu e o intarziere negativa, e absenta unei intarzieri.
        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isEqualTo(20L)
    }

    @Test
    fun `fara nicio doza luata intarzierea medie e necunoscuta`() {
        val intrari = listOf(intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA))

        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isNull()
    }

    @Test
    fun `cel mai ratat medicament e cel cu cele mai multe sarite si restante`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.IN_ASTEPTARE),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 0),
            intrare("Concor", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 2, StareDoza.LUATA, intarziereMinute = 0),
        )

        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Nolpaza")
    }

    @Test
    fun `o singura ratare nu e un tipar si nu se raporteaza`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 2, StareDoza.LUATA, intarziereMinute = 0),
        )

        // O ratare e un accident. Afisata ca „medicamentul cel mai ratat", ar
        // impinge utilizatorul sa schimbe o ora pe baza de zgomot.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isNull()
    }

    @Test
    fun `la egalitate se alege determinist, alfabetic`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 3, StareDoza.SARITA),
        )

        // Ordinea din baza nu trebuie sa schimbe ce scrie pe ecran de la o
        // reimprospatare la alta.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Concor")
    }

    @Test
    fun `ratarile se numara pe denumire, nu pe tratament`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA, tratamentId = "tr-vechi"),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.SARITA, tratamentId = "tr-nou"),
        )

        // Acelasi medicament reintrodus ca tratament nou ramane acelasi medicament
        // pentru cineva care se uita la ecran.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Nolpaza")
    }

    @Test
    fun `numaratorile se raporteaza separat, nu doar procentul`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 0),
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 2, StareDoza.IN_ASTEPTARE),
            intrare("Nolpaza", cuOreInUrma = -2, StareDoza.IN_ASTEPTARE),
        )

        val statistici = statisticiDin(intrari, acum)

        assertThat(statistici.trecute).isEqualTo(3)
        assertThat(statistici.luate).isEqualTo(1)
        assertThat(statistici.sarite).isEqualTo(1)
        assertThat(statistici.restante).isEqualTo(1)
    }

    @Test
    fun `un istoric gol produce statistici goale, nu o exceptie`() {
        assertThat(statisticiDin(emptyList(), acum)).isEqualTo(
            com.medplanner.domain.istoric.StatisticiIstoric.GOALA
        )
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.StatisticiIstoricTest"
```

Expected: FAIL la compilare — `Unresolved reference: istoric`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/istoric/StatisticiIstoric.kt`:

```kotlin
package com.medplanner.domain.istoric

import com.medplanner.domain.model.StareDoza
import java.time.Duration
import java.time.Instant

/** Minimul de care are nevoie calculul de aderenta despre o doza. */
data class DozaInIstoric(
    val programatLa: Instant,
    val stare: StareDoza,
)

/** O doza asa cum apare in istoric, cu medicamentul de care apartine. */
data class IntrareIstoric(
    val tratamentId: String,
    val denumire: String,
    val programatLa: Instant,
    val confirmatLa: Instant?,
    val stare: StareDoza,
) {
    val caDoza: DozaInIstoric get() = DozaInIstoric(programatLa, stare)
}

data class StatisticiIstoric(
    val trecute: Int,
    val luate: Int,
    val sarite: Int,
    val restante: Int,
    /** `null` cand nu exista nicio doza trecuta — zero la suta ar arata ca un esec. */
    val aderenta: Double?,
    val intarziereMedieMinute: Long?,
    val celMaiRatat: String?,
) {
    companion object {
        val GOALA = StatisticiIstoric(
            trecute = 0,
            luate = 0,
            sarite = 0,
            restante = 0,
            aderenta = null,
            intarziereMedieMinute = null,
            celMaiRatat = null,
        )
    }
}

/**
 * Luate raportat la tot ce ar fi trebuit luat: confirmate, sarite si restante
 * trecute. Dozele viitoare nu intra — inca nu au fost ratate.
 */
fun aderentaDin(doze: List<DozaInIstoric>, acum: Instant): Double? {
    val trecute = doze.filter { !it.programatLa.isAfter(acum) }
    if (trecute.isEmpty()) return null
    return trecute.count { it.stare == StareDoza.LUATA }.toDouble() / trecute.size
}

/**
 * Sub acest prag, „medicamentul cel mai ratat" nu se raporteaza. O ratare e un
 * accident; afisata ca tipar, ar impinge utilizatorul sa schimbe o ora pe baza
 * de zgomot.
 */
private const val PRAG_TIPAR_RATARE = 2

fun statisticiDin(intrari: List<IntrareIstoric>, acum: Instant): StatisticiIstoric {
    if (intrari.isEmpty()) return StatisticiIstoric.GOALA

    val trecute = intrari.filter { !it.programatLa.isAfter(acum) }

    val luate = trecute.filter { it.stare == StareDoza.LUATA }
    val sarite = trecute.filter { it.stare == StareDoza.SARITA }
    val restante = trecute.filter { it.stare == StareDoza.IN_ASTEPTARE }

    // Intarzierile se taie la zero inainte de medie. O doza luata mai devreme
    // nu e o intarziere negativa care sa compenseze una reala; e absenta unei
    // intarzieri. Media cu semn ar ascunde exact ce ne intereseaza.
    val intarzieri = luate.mapNotNull { intrare ->
        intrare.confirmatLa?.let {
            Duration.between(intrare.programatLa, it).toMinutes().coerceAtLeast(0L)
        }
    }

    val ratariPeDenumire = (sarite + restante)
        .groupingBy { it.denumire }
        .eachCount()

    // Sortarea dupa denumire inainte de maxByOrNull face alegerea determinista
    // la egalitate: ordinea din baza nu trebuie sa schimbe ce scrie pe ecran.
    val celMaiRatat = ratariPeDenumire.entries
        .sortedBy { it.key }
        .maxByOrNull { it.value }
        ?.takeIf { it.value >= PRAG_TIPAR_RATARE }
        ?.key

    return StatisticiIstoric(
        trecute = trecute.size,
        luate = luate.size,
        sarite = sarite.size,
        restante = restante.size,
        aderenta = aderentaDin(intrari.map { it.caDoza }, acum),
        intarziereMedieMinute = if (intarzieri.isEmpty()) null else intarzieri.average().toLong(),
        celMaiRatat = celMaiRatat,
    )
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.StatisticiIstoricTest"
```

Expected: PASS, 13 teste.

- [ ] **Step 5: Refolosește regula în `ModelFisa`**

În `app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt`, șterge metoda privată `aderenta` (liniile 84-92) și adaugă importurile:

```kotlin
import com.medplanner.domain.istoric.DozaInIstoric
import com.medplanner.domain.istoric.aderentaDin
```

Înlocuiește apelul din `combine`:

```kotlin
            aderenta = aderentaDin(
                dozeRecente.map { DozaInIstoric(it.programatLa, it.stare) },
                acum,
            ),
```

Șterge importul devenit nefolosit `com.medplanner.domain.model.Doza` dacă nu mai e referit în fișier.

- [ ] **Step 6: Rulează suita întreagă**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. `ModelFisaTest` trebuie să treacă neschimbat — dacă pică, regula mutată nu e aceeași cu cea veche și asta e defectul, nu testul.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/istoric app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt app/src/test/java/com/medplanner/domain/StatisticiIstoricTest.kt
git commit -m "feat: statistica de aderenta in domeniu, cu o singura definitie"
```

---

### Task 2: Interogarea de istoric

Ecranul Azi citește o zi. Istoricul citește un interval, pentru o persoană sau pentru toată lumea, cel mai recent întâi. Aceeași proiecție `DozaCuContext` — are deja tot ce afișăm.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Test: `app/src/test/java/com/medplanner/data/IstoricDaoTest.kt`

**Interfaces:**
- Consumes: `DozaCuContext` (existent), `PersoanaRepository`, `TratamentRepository`, `ServiciiDoze` (existente)
- Produces:
  - `DozaDao.istoric(persoanaId: String?, de: Long, panaLa: Long): Flow<List<DozaCuContext>>`
  - `DozaRepository.istoric(persoanaId: String?, de: Instant, panaLa: Instant): Flow<List<DozaCuContext>>`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/IstoricDaoTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.flow.first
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
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class IstoricDaoTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        doze = DozaRepository(db.dozaDao(), ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        val persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )

        persoane.salveaza(persoana(id = "pers-1", nume = "Maria"))
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))
        servicii.salveazaTratament(
            tratamentProgramat(id = "tr-1", ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        servicii.salveazaTratament(
            tratamentProgramat(id = "tr-2", ore = listOf(LocalTime.of(9, 0)), dataStart = LocalDate.of(2026, 9, 1))
                .copy(persoanaId = "pers-2", denumire = "Concor")
        )
    }

    @After
    fun inchide() = db.close()

    private fun fereastra(): Pair<Instant, Instant> =
        ceas.acum().minus(Duration.ofDays(30)) to ceas.acum().plus(Duration.ofDays(1))

    @Test
    fun `fara filtru istoricul aduce dozele tuturor persoanelor`() = runTest {
        val (de, panaLa) = fereastra()

        val randuri = doze.istoric(null, de, panaLa).first()

        assertThat(randuri.map { it.numePersoana }.toSet()).containsExactly("Maria", "Ion")
    }

    @Test
    fun `cu filtru istoricul aduce doar dozele persoanei cerute`() = runTest {
        val (de, panaLa) = fereastra()

        val randuri = doze.istoric("pers-2", de, panaLa).first()

        assertThat(randuri.map { it.numePersoana }.toSet()).containsExactly("Ion")
        assertThat(randuri.map { it.denumire }.toSet()).containsExactly("Concor")
    }

    @Test
    fun `istoricul e ordonat descrescator, cel mai recent primul`() = runTest {
        val (de, panaLa) = fereastra()

        val momente = doze.istoric(null, de, panaLa).first().map { it.doza.programatLa }

        assertThat(momente).isInOrder(compareByDescending<Long> { it })
    }

    @Test
    fun `dozele din afara ferestrei nu apar`() = runTest {
        // Fereastra de o ora in urma nu poate contine doza de la 08:00 de maine.
        val randuri = doze.istoric(null, ceas.acum().minus(Duration.ofHours(1)), ceas.acum()).first()

        assertThat(randuri).isEmpty()
    }

    @Test
    fun `un tratament sters isi ia dozele cu el din istoric`() = runTest {
        val (de, panaLa) = fereastra()
        assertThat(doze.istoric(null, de, panaLa).first()).isNotEmpty()

        servicii.stergeTratament("tr-1")

        // JOIN-ul poarta sters = 0 pe ambele tabele: altfel randurile orfane ar
        // ramane vizibile pe ecran, fara denumire de tratament.
        val ramase = doze.istoric(null, de, panaLa).first()
        assertThat(ramase.map { it.denumire }.toSet()).doesNotContain("Test")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.IstoricDaoTest"
```

Expected: FAIL — `Unresolved reference: istoric`.

- [ ] **Step 3: Adaugă interogarea în DAO**

În `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`, după `cuContextIntre`, adaugă:

```kotlin
    /**
     * Istoricul: acelasi context ca ecranul Azi, dar pe un interval, optional
     * pentru o singura persoana, cel mai recent intai.
     *
     * `:persoanaId IS NULL OR ...` tine ambele cazuri intr-o singura interogare;
     * doua metode aproape identice ar diverge la prima modificare a JOIN-urilor.
     */
    @Query(
        """
        SELECT d.*, t.denumire AS denumire, t.doza AS dozaText, t.relatieMasa AS relatieMasa,
               p.nume AS numePersoana, p.initiala AS initiala, p.culoare AS culoare
        FROM doze d
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND (:persoanaId IS NULL OR d.persoanaId = :persoanaId)
          AND COALESCE(d.amanatPanaLa, d.programatLa) BETWEEN :de AND :panaLa
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) DESC
        """
    )
    fun istoric(persoanaId: String?, de: Long, panaLa: Long): Flow<List<DozaCuContext>>
```

- [ ] **Step 4: Adaugă metoda în repository**

În `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`, după `restanteCuContext`:

```kotlin
    fun istoric(persoanaId: String?, de: Instant, panaLa: Instant): Flow<List<DozaCuContext>> =
        dao.istoric(persoanaId, de.toEpochMilli(), panaLa.toEpochMilli())
```

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.IstoricDaoTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data/IstoricDaoTest.kt
git commit -m "feat: interogarea de istoric, cu filtru optional pe persoana"
```

---

### Task 3: `ModelIstoric`

Persoana și intervalul sunt filtre care schimbă interogarea, nu doar lista afișată. Deci `flatMapLatest`, nu un `filter` peste un flux fix — altfel istoricul pe 90 de zile ar aduce mereu 90 de zile de rânduri și le-ar arunca pe cele nefolosite.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/istoric/ModelIstoric.kt`
- Test: `app/src/test/java/com/medplanner/ui/ModelIstoricTest.kt`

**Interfaces:**
- Consumes: `DozaRepository.istoric(...)` (Task 2), `statisticiDin` / `IntrareIstoric` (Task 1), `PersoanaRepository.active()`, `Ceas`, `Rute.ARG_PERSOANA_ID`
- Produces:
  - `data class RandIstoric(val dozaId: String, val zi: LocalDate, val ora: LocalTime, val denumire: String, val dozaText: String, val numePersoana: String, val initiala: String, val culoare: Int, val stare: StareDoza, val trecuta: Boolean, val intarziereMinute: Long?, val confirmatLaOra: LocalTime?)`
  - `data class StareIstoric(val zile: List<Pair<LocalDate, List<RandIstoric>>>, val statistici: StatisticiIstoric, val persoane: List<Persoana>, val persoanaFiltrata: String?, val zileInapoi: Int)`
  - `class ModelIstoric` cu `stare: StateFlow<StareIstoric>`, `fun filtreazaPersoana(id: String?)`, `fun seteazaInterval(zile: Int)`
  - `val INTERVALE: List<Int> = listOf(7, 30, 90)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/ModelIstoricTest.kt`:

```kotlin
package com.medplanner.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.istoric.ModelIstoric
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ModelIstoricTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository
    private lateinit var persoane: PersoanaRepository
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        doze = DozaRepository(db.dozaDao(), ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )

        persoane.salveaza(persoana(id = "pers-1", nume = "Maria"))
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-1",
                ore = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        servicii.salveazaTratament(
            tratamentProgramat(id = "tr-2", ore = listOf(LocalTime.of(9, 0)), dataStart = LocalDate.of(2026, 9, 1))
                .copy(persoanaId = "pers-2", denumire = "Concor")
        )
    }

    @After
    fun inchide() = db.close()

    private fun creeazaModel(persoanaId: String? = null) = ModelIstoric(
        doze = doze,
        persoane = persoane,
        ceas = ceas,
        stareSalvata = SavedStateHandle(
            if (persoanaId == null) emptyMap() else mapOf("persoanaId" to persoanaId)
        ),
    )

    @Test
    fun `istoricul se grupeaza pe zile`() = runTest {
        val model = creeazaModel()

        val zile = model.stare.value.zile

        assertThat(zile).isNotEmpty()
        assertThat(zile.first().first).isEqualTo(LocalDate.of(2026, 9, 1))
    }

    @Test
    fun `argumentul de ruta preselecteaza persoana`() = runTest {
        val model = creeazaModel(persoanaId = "pers-2")

        assertThat(model.stare.value.persoanaFiltrata).isEqualTo("pers-2")
        assertThat(model.stare.value.zile.flatMap { it.second }.map { it.numePersoana }.toSet())
            .containsExactly("Ion")
    }

    @Test
    fun `filtrarea pe persoana schimba si statisticile, nu doar lista`() = runTest {
        ceas.avanseaza(4 * 3600) // e 10:00: au trecut 08:00 (Maria) si 09:00 (Ion)
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id
        servicii.confirma(prima)

        val model = creeazaModel()
        model.filtreazaPersoana("pers-1")

        val statistici = model.stare.value.statistici
        assertThat(statistici.trecute).isEqualTo(1)
        assertThat(statistici.aderenta).isWithin(0.001).of(1.0)
    }

    @Test
    fun `intervalul implicit e de 30 de zile`() = runTest {
        assertThat(creeazaModel().stare.value.zileInapoi).isEqualTo(30)
    }

    @Test
    fun `schimbarea intervalului reinterogheaza`() = runTest {
        val model = creeazaModel()
        model.seteazaInterval(7)

        assertThat(model.stare.value.zileInapoi).isEqualTo(7)
        // Un interval mai scurt nu poate contine mai multe zile decat unul lung.
        assertThat(model.stare.value.zile).isNotEmpty()
    }

    @Test
    fun `randul unei doze luate poarta intarzierea`() = runTest {
        ceas.avanseaza(3 * 3600) // 09:00
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id
        servicii.confirma(prima) // programata la 08:00, confirmata la 09:00

        val rand = creeazaModel().stare.value.zile
            .flatMap { it.second }
            .single { it.dozaId == prima }

        assertThat(rand.stare).isEqualTo(StareDoza.LUATA)
        assertThat(rand.intarziereMinute).isEqualTo(60L)
        assertThat(rand.confirmatLaOra).isEqualTo(LocalTime.of(9, 0))
    }

    @Test
    fun `o doza viitoare e marcata ca netrecuta`() = runTest {
        val randuri = creeazaModel().stare.value.zile.flatMap { it.second }

        // La 06:00, doza de la 20:00 inca n-a fost ratata.
        val seara = randuri.single { it.ora == LocalTime.of(20, 0) && it.zi == LocalDate.of(2026, 9, 1) }
        assertThat(seara.trecuta).isFalse()
    }

    @Test
    fun `zilele vin cu cea mai recenta prima`() = runTest {
        ceas.avanseaza(30 * 3600) // trecem in ziua urmatoare
        val model = creeazaModel()

        val zile = model.stare.value.zile.map { it.first }

        assertThat(zile).isInOrder(compareByDescending<LocalDate> { it })
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelIstoricTest"
```

Expected: FAIL — `Unresolved reference: ModelIstoric`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/istoric/ModelIstoric.kt`:

```kotlin
package com.medplanner.ui.istoric

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.Rute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** Intervalele oferite pe ecran. Trei alegeri, nu un selector de date. */
val INTERVALE: List<Int> = listOf(7, 30, 90)

data class RandIstoric(
    val dozaId: String,
    val zi: LocalDate,
    val ora: LocalTime,
    val denumire: String,
    val dozaText: String,
    val numePersoana: String,
    val initiala: String,
    val culoare: Int,
    val stare: StareDoza,
    /** O doza in asteptare a carei ora a trecut e o restanta; una viitoare nu e. */
    val trecuta: Boolean,
    val intarziereMinute: Long?,
    val confirmatLaOra: LocalTime?,
)

data class StareIstoric(
    val zile: List<Pair<LocalDate, List<RandIstoric>>> = emptyList(),
    val statistici: StatisticiIstoric = StatisticiIstoric.GOALA,
    val persoane: List<Persoana> = emptyList(),
    val persoanaFiltrata: String? = null,
    val zileInapoi: Int = 30,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ModelIstoric @Inject constructor(
    doze: DozaRepository,
    persoane: PersoanaRepository,
    private val ceas: Ceas,
    stareSalvata: SavedStateHandle,
) : ViewModel() {

    // Ruta cu persoana preselectata are argumentul; fila din bara de jos nu.
    private val filtru = MutableStateFlow(
        stareSalvata.get<String>(Rute.ARG_PERSOANA_ID)?.takeIf { it.isNotBlank() }
    )
    private val zileInapoi = MutableStateFlow(30)

    /**
     * Filtrele schimba interogarea, nu doar ce se afiseaza. Un `filter` peste un
     * flux fix ar aduce mereu 90 de zile de randuri si ar arunca ce nu foloseste.
     */
    private val randuri: Flow<List<DozaCuContext>> =
        combine(filtru, zileInapoi) { persoanaId, zile -> persoanaId to zile }
            .flatMapLatest { (persoanaId, zile) ->
                val acum = ceas.acum()
                doze.istoric(
                    persoanaId = persoanaId,
                    de = acum.minus(Duration.ofDays(zile.toLong())),
                    // O zi in fata: dozele de azi care inca n-au venit apar ca
                    // „in asteptare", nu dispar din ziua curenta.
                    panaLa = acum.plus(Duration.ofDays(1)),
                )
            }

    val stare: StateFlow<StareIstoric> = combine(
        randuri,
        persoane.active(),
        filtru,
        zileInapoi,
    ) { lista, toatePersoanele, persoanaFiltrata, zile ->
        val acum = ceas.acum()

        StareIstoric(
            zile = lista
                .map { it.spreRand(acum) }
                .groupBy { it.zi }
                .toList()
                .sortedByDescending { it.first },
            statistici = statisticiDin(lista.map { it.spreIntrare() }, acum),
            persoane = toatePersoanele,
            persoanaFiltrata = persoanaFiltrata,
            zileInapoi = zile,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StareIstoric())

    fun filtreazaPersoana(id: String?) {
        filtru.value = id
    }

    fun seteazaInterval(zile: Int) {
        zileInapoi.value = zile
    }

    private fun DozaCuContext.spreIntrare() = IntrareIstoric(
        tratamentId = doza.tratamentId,
        denumire = denumire,
        programatLa = Instant.ofEpochMilli(doza.programatLa),
        confirmatLa = doza.confirmatLa?.let(Instant::ofEpochMilli),
        stare = doza.stare,
    )

    private fun DozaCuContext.spreRand(acum: Instant): RandIstoric {
        val programat = Instant.ofEpochMilli(doza.programatLa)
        val confirmat = doza.confirmatLa?.let(Instant::ofEpochMilli)

        return RandIstoric(
            dozaId = doza.id,
            zi = doza.programatLocal.toLocalDate(),
            ora = doza.programatLocal.toLocalTime(),
            denumire = denumire,
            dozaText = dozaText,
            numePersoana = numePersoana,
            initiala = initiala,
            culoare = culoare,
            stare = doza.stare,
            trecuta = !programat.isAfter(acum),
            intarziereMinute = confirmat
                ?.let { Duration.between(programat, it).toMinutes().coerceAtLeast(0L) },
            confirmatLaOra = confirmat?.atZone(ceas.zona())?.toLocalTime(),
        )
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelIstoricTest"
```

Expected: PASS, 8 teste.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/ui/istoric app/src/test/java/com/medplanner/ui/ModelIstoricTest.kt
git commit -m "feat: modelul ecranului de istoric, cu filtre care reinterogheaza"
```

---

### Task 4: `EcranIstoric`

Statistica sus, cronologia dedesubt. Starea fiecărei doze se scrie cu text și semn, nu cu o bulină colorată — regula din spec §8.7.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/istoric/EcranIstoric.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/EcranIstoricTest.kt`
- Test: `app/src/test/java/com/medplanner/ui/AccesibilitateTest.kt`

**Interfaces:**
- Consumes: `StareIstoric`, `RandIstoric`, `INTERVALE` (Task 3); `PastilaPersoana`, `oraScurta`, `ziRelativa` (existente); `BaraCuInapoi` (existent)
- Produces:
  - `@Composable fun EcranIstoric(stare: StareIstoric, azi: LocalDate, laPersoana: (String?) -> Unit, laInterval: (Int) -> Unit, laInapoi: (() -> Unit)? = null)`
  - `internal fun textStare(rand: RandIstoric): String`
  - `internal fun textStatistici(statistici: StatisticiIstoric): List<String>`

- [ ] **Step 1: Adaugă textele**

În `app/src/main/res/values/strings.xml`, înainte de `</resources>`:

```xml
    <string name="nav_istoric">Istoric</string>
    <string name="istoric_gol">Niciun istoric în intervalul ales.</string>
    <string name="istoric_toate_persoanele">Toate</string>
    <string name="istoric_interval">Ultimele %1$d zile</string>
    <string name="istoric_vezi">Vezi istoricul</string>
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/EcranIstoricTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.persoana
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.RandIstoric
import com.medplanner.ui.istoric.StareIstoric
import com.medplanner.ui.istoric.textStare
import com.medplanner.ui.istoric.textStatistici
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class EcranIstoricTest {

    @get:Rule val compose = createComposeRule()

    private val azi = LocalDate.of(2026, 9, 10)

    private fun rand(
        id: String = "d1",
        zi: LocalDate = azi,
        ora: LocalTime = LocalTime.of(8, 0),
        stare: StareDoza = StareDoza.LUATA,
        trecuta: Boolean = true,
        intarziere: Long? = 0L,
        confirmatLa: LocalTime? = LocalTime.of(8, 0),
    ) = RandIstoric(
        dozaId = id,
        zi = zi,
        ora = ora,
        denumire = "Nolpaza",
        dozaText = "1 pastilă",
        numePersoana = "Maria",
        initiala = "M",
        culoare = 0xFF1B6CA8.toInt(),
        stare = stare,
        trecuta = trecuta,
        intarziereMinute = intarziere,
        confirmatLaOra = confirmatLa,
    )

    @Test
    fun `o doza luata la timp se scrie cu ora confirmarii`() {
        assertThat(textStare(rand())).isEqualTo("✓ Luat la 08:00")
    }

    @Test
    fun `o intarziere mare se scrie explicit`() {
        val text = textStare(rand(intarziere = 45, confirmatLa = LocalTime.of(8, 45)))

        assertThat(text).isEqualTo("✓ Luat la 08:45, cu 45 min întârziere")
    }

    @Test
    fun `o intarziere mica nu se numeste intarziere`() {
        // Zece minute nu sunt o problema de aderenta; scrise ca „intarziere",
        // ar face un istoric sanatos sa arate plin de abateri.
        val text = textStare(rand(intarziere = 10, confirmatLa = LocalTime.of(8, 10)))

        assertThat(text).isEqualTo("✓ Luat la 08:10")
    }

    @Test
    fun `o doza sarita si una restanta se disting in text`() {
        assertThat(textStare(rand(stare = StareDoza.SARITA, confirmatLa = null, intarziere = null)))
            .isEqualTo("✗ Sărit")
        assertThat(
            textStare(rand(stare = StareDoza.IN_ASTEPTARE, confirmatLa = null, intarziere = null))
        ).isEqualTo("● Restanță")
        assertThat(
            textStare(
                rand(
                    stare = StareDoza.IN_ASTEPTARE,
                    trecuta = false,
                    confirmatLa = null,
                    intarziere = null,
                )
            )
        ).isEqualTo("● În așteptare")
    }

    @Test
    fun `statisticile fara date spun asta, nu afiseaza zero`() {
        val linii = textStatistici(StatisticiIstoric.GOALA)

        assertThat(linii).containsExactly("Încă nu există doze în intervalul ales.")
    }

    @Test
    fun `statisticile complete contin aderenta, intarzierea si medicamentul ratat`() {
        val linii = textStatistici(
            StatisticiIstoric(
                trecute = 10,
                luate = 8,
                sarite = 2,
                restante = 0,
                aderenta = 0.8,
                intarziereMedieMinute = 12,
                celMaiRatat = "Nolpaza",
            )
        )

        assertThat(linii).containsExactly(
            "Aderență: 80% — 8 luate din 10",
            "Întârziere medie: 12 min",
            "Cel mai des ratat: Nolpaza",
        ).inOrder()
    }

    @Test
    fun `ecranul afiseaza ziua, ora si medicamentul`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(zile = listOf(azi to listOf(rand()))),
                    azi = azi,
                    laPersoana = {},
                    laInterval = {},
                )
            }
        }

        compose.onNodeWithText("Azi").assertIsDisplayed()
        compose.onNodeWithText("08:00").assertIsDisplayed()
        compose.onNodeWithText("Nolpaza").assertIsDisplayed()
        compose.onNodeWithText("✓ Luat la 08:00").assertIsDisplayed()
    }

    @Test
    fun `un istoric gol spune ca e gol`() {
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(stare = StareIstoric(), azi = azi, laPersoana = {}, laInterval = {})
            }
        }

        compose.onNodeWithText("Niciun istoric în intervalul ales.").assertIsDisplayed()
    }

    @Test
    fun `alegerea unui interval ajunge la model`() {
        var ales = 0
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(zile = listOf(azi to listOf(rand()))),
                    azi = azi,
                    laPersoana = {},
                    laInterval = { ales = it },
                )
            }
        }

        compose.onNodeWithText("Ultimele 7 zile").performClick()

        assertThat(ales).isEqualTo(7)
    }

    @Test
    fun `alegerea unei persoane ajunge la model`() {
        var ales: String? = "nimic"
        compose.setContent {
            TemaMedPlanner {
                EcranIstoric(
                    stare = StareIstoric(
                        zile = listOf(azi to listOf(rand())),
                        persoane = listOf(persoana(id = "pers-1", nume = "Maria")),
                    ),
                    azi = azi,
                    laPersoana = { ales = it },
                    laInterval = {},
                )
            }
        }

        compose.onNodeWithText("Maria").performClick()

        assertThat(ales).isEqualTo("pers-1")
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.EcranIstoricTest"
```

Expected: FAIL — `Unresolved reference: EcranIstoric`.

- [ ] **Step 4: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/istoric/EcranIstoric.kt`:

```kotlin
package com.medplanner.ui.istoric

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.comun.BaraCuInapoi
import com.medplanner.ui.comun.PastilaPersoana
import com.medplanner.ui.comun.oraScurta
import com.medplanner.ui.comun.ziRelativa
import java.time.LocalDate

/**
 * Sub acest prag, o abatere nu se numeste intarziere. Zece minute intr-un
 * istoric sanatos, scrise ca „intarziere", fac ecranul sa para plin de abateri
 * si il invata pe utilizator sa nu se mai uite la el.
 */
private const val PRAG_INTARZIERE_MINUTE = 15L

/** Starea are semn si text, nu doar culoare — regula din spec, sectiunea 8.7. */
internal fun textStare(rand: RandIstoric): String {
    val ora = rand.confirmatLaOra
    val intarziere = rand.intarziereMinute ?: 0L

    return when {
        rand.stare == StareDoza.LUATA && ora != null && intarziere >= PRAG_INTARZIERE_MINUTE ->
            "✓ Luat la ${oraScurta(ora)}, cu $intarziere min întârziere"
        rand.stare == StareDoza.LUATA && ora != null -> "✓ Luat la ${oraScurta(ora)}"
        rand.stare == StareDoza.LUATA -> "✓ Luat"
        rand.stare == StareDoza.SARITA -> "✗ Sărit"
        rand.trecuta -> "● Restanță"
        else -> "● În așteptare"
    }
}

/**
 * Propozitii, nu un tabel de cifre. Cea de-a treia e singura actionabila: un
 * medicament ratat sistematic arata o ora prost aleasa, nu lipsa de disciplina.
 */
internal fun textStatistici(statistici: StatisticiIstoric): List<String> {
    if (statistici.trecute == 0) return listOf("Încă nu există doze în intervalul ales.")

    val linii = mutableListOf<String>()

    statistici.aderenta?.let {
        linii += "Aderență: ${(it * 100).toInt()}% — ${statistici.luate} luate din ${statistici.trecute}"
    }
    statistici.intarziereMedieMinute?.let { linii += "Întârziere medie: $it min" }
    statistici.celMaiRatat?.let { linii += "Cel mai des ratat: $it" }

    return linii
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranIstoric(
    stare: StareIstoric,
    azi: LocalDate,
    laPersoana: (String?) -> Unit,
    laInterval: (Int) -> Unit,
    laInapoi: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Cu bara, cand ecranul e deschis dintr-o fisa; fara, cand e fila din
        // bara de jos si nu exista un „inapoi".
        if (laInapoi != null) {
            BaraCuInapoi(titlu = stringResource(R.string.nav_istoric), laInapoi = laInapoi)
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (laInapoi == null) {
                Text(
                    text = stringResource(R.string.nav_istoric),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            if (stare.persoane.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = stare.persoanaFiltrata == null,
                        onClick = { laPersoana(null) },
                        label = { Text(stringResource(R.string.istoric_toate_persoanele)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    stare.persoane.forEach { persoana ->
                        FilterChip(
                            selected = stare.persoanaFiltrata == persoana.id,
                            onClick = { laPersoana(persoana.id) },
                            label = { Text(persoana.nume) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INTERVALE.forEach { zile ->
                    FilterChip(
                        selected = stare.zileInapoi == zile,
                        onClick = { laInterval(zile) },
                        label = { Text(stringResource(R.string.istoric_interval, zile)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    textStatistici(stare.statistici).forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            if (stare.zile.isEmpty()) {
                Text(
                    text = stringResource(R.string.istoric_gol),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            stare.zile.forEach { (zi, randuri) ->
                HorizontalDivider()
                Text(ziRelativa(zi, azi), style = MaterialTheme.typography.titleMedium)
                randuri.forEach { Rand(it) }
            }

            Text("", style = MaterialTheme.typography.bodySmall) // spatiu sub ultima zi
        }
    }
}

@Composable
private fun Rand(rand: RandIstoric) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PastilaPersoana(rand.initiala, rand.culoare, rand.numePersoana)
        Column(modifier = Modifier.weight(1f)) {
            Text(rand.denumire, style = MaterialTheme.typography.bodyLarge)
            Text(rand.dozaText, style = MaterialTheme.typography.bodyMedium)
            Text(textStare(rand), style = MaterialTheme.typography.bodyMedium)
        }
        Text(oraScurta(rand.ora), style = MaterialTheme.typography.titleMedium)
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.EcranIstoricTest"
```

Expected: PASS, 10 teste.

- [ ] **Step 6: Adaugă proba de accesibilitate**

În `app/src/test/java/com/medplanner/ui/AccesibilitateTest.kt`, adaugă importurile

```kotlin
import com.medplanner.domain.model.StareDoza
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.RandIstoric
import com.medplanner.ui.istoric.StareIstoric
import java.time.LocalDate
```

și testul, înainte de acolada finală a clasei:

```kotlin
    @Test
    fun `istoricul ramane lizibil la scala de font dubla`() {
        val azi = LocalDate.of(2026, 9, 10)
        laScalaDubla {
            EcranIstoric(
                stare = StareIstoric(
                    zile = listOf(
                        azi to listOf(
                            RandIstoric(
                                dozaId = "d1",
                                zi = azi,
                                ora = LocalTime.of(8, 0),
                                denumire = "Nolpaza",
                                dozaText = "1 pastilă",
                                numePersoana = "Maria",
                                initiala = "M",
                                culoare = 0xFF1B6CA8.toInt(),
                                stare = StareDoza.SARITA,
                                trecuta = true,
                                intarziereMinute = null,
                                confirmatLaOra = null,
                            )
                        )
                    )
                ),
                azi = azi,
                laPersoana = {},
                laInterval = {},
            )
        }

        compose.onNodeWithText("Nolpaza").assertIsDisplayed()
        compose.onNodeWithText("✗ Sărit").assertIsDisplayed()
    }
```

- [ ] **Step 7: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.*"
```

Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/medplanner/ui/istoric app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/ui
git commit -m "feat: ecranul de istoric cu statistici in propozitii"
```

---

### Task 5: A patra destinație

Planul 1C a lăsat locul liber explicit: „Bara de navigație are trei destinații; a patra se adaugă atunci." Acum.

Două rute pentru același ecran: fila din bara de jos (fără persoană preselectată) și intrarea din fișa unei persoane (cu persoana ei). O singură rută cu argument opțional n-ar funcționa — bara de jos ar naviga către tiparul brut `{persoanaId}`.

**Files:**
- Modify: `app/src/main/java/com/medplanner/ui/Navigatie.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/java/com/medplanner/ui/persoane/EcranFisaPersoana.kt`
- Test: `app/src/test/java/com/medplanner/ui/NavigatieTest.kt`

**Interfaces:**
- Consumes: `EcranIstoric`, `ModelIstoric` (Task 3-4)
- Produces:
  - `Destinatie.ISTORIC` cu ruta `"istoric"`
  - `Rute.ISTORIC_PERSOANA = "istoric/{persoanaId}"`, `Rute.istoricPersoana(id: String): String`
  - `EcranFisaPersoana(..., laIstoric: () -> Unit)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/NavigatieTest.kt`:

```kotlin
package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavigatieTest {

    @Test
    fun `bara de jos are patru destinatii, in ordinea de folosire`() {
        assertThat(Destinatie.entries.map { it.ruta })
            .containsExactly("azi", "istoric", "persoane", "setari")
            .inOrder()
    }

    @Test
    fun `fiecare destinatie are eticheta si simbol`() {
        Destinatie.entries.forEach {
            assertThat(it.simbol).isNotEmpty()
            assertThat(it.eticheta).isNotEqualTo(0)
        }
    }

    @Test
    fun `ruta cu persoana e distincta de fila din bara`() {
        // O singura ruta cu argument optional n-ar merge: bara de jos ar naviga
        // catre tiparul brut, cu „{persoanaId}" luat drept valoare.
        assertThat(Rute.istoricPersoana("pers-1")).isEqualTo("istoric/pers-1")
        assertThat(Rute.ISTORIC_PERSOANA).isNotEqualTo(Destinatie.ISTORIC.ruta)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.NavigatieTest"
```

Expected: FAIL — `Unresolved reference: ISTORIC`.

- [ ] **Step 3: Adaugă destinația și ruta**

În `app/src/main/java/com/medplanner/ui/Navigatie.kt`, înlocuiește enumerarea și adaugă rutele:

```kotlin
enum class Destinatie(val ruta: String, @StringRes val eticheta: Int, val simbol: String) {
    AZI("azi", R.string.nav_azi, "◉"),
    ISTORIC("istoric", R.string.nav_istoric, "▤"),
    PERSOANE("persoane", R.string.nav_persoane, "☰"),
    SETARI("setari", R.string.nav_setari, "⚙"),
}
```

În `object Rute`, adaugă:

```kotlin
    /**
     * Acelasi ecran ca fila ISTORIC, dar cu persoana preselectata. Ruta e
     * separata pentru ca bara de jos naviga catre un tipar, nu catre o valoare.
     */
    const val ISTORIC_PERSOANA = "istoric/{persoanaId}"

    fun istoricPersoana(persoanaId: String) = "istoric/$persoanaId"
```

- [ ] **Step 4: Leagă ecranul în graf**

În `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`, adaugă importurile:

```kotlin
import com.medplanner.ui.istoric.EcranIstoric
import com.medplanner.ui.istoric.ModelIstoric
```

În `NavHost`, după ruta `Destinatie.AZI.ruta`, adaugă:

```kotlin
                        composable(Destinatie.ISTORIC.ruta) {
                            val model: ModelIstoric = hiltViewModel()
                            val stare by model.stare.collectAsState()
                            EcranIstoric(
                                stare = stare,
                                azi = LocalDate.now(),
                                laPersoana = model::filtreazaPersoana,
                                laInterval = model::seteazaInterval,
                            )
                        }
                        composable(
                            route = Rute.ISTORIC_PERSOANA,
                            arguments = listOf(
                                navArgument(Rute.ARG_PERSOANA_ID) { type = NavType.StringType }
                            ),
                        ) {
                            val model: ModelIstoric = hiltViewModel()
                            val stare by model.stare.collectAsState()
                            EcranIstoric(
                                stare = stare,
                                azi = LocalDate.now(),
                                laPersoana = model::filtreazaPersoana,
                                laInterval = model::seteazaInterval,
                                laInapoi = { navController.popBackStack() },
                            )
                        }
```

și importul `java.time.LocalDate`.

> `LocalDate.now()` aici e ziua calendaristică folosită doar ca să scrie „Azi" / „Ieri" în capul unei grupe. Regula „nu se apelează `Instant.now()`" ține de momentele care intră în bază și în alarme; toate acelea trec prin `Ceas`. A injecta `Ceas` într-un `Activity` doar pentru eticheta unei grupe ar fi plumbărie fără câștig — iar `ModelIstoric`, care decide ce se citește, folosește deja `Ceas`.

- [ ] **Step 5: Adaugă intrarea din fișa persoanei**

În `app/src/main/java/com/medplanner/ui/persoane/EcranFisaPersoana.kt`, adaugă parametrul `laIstoric: () -> Unit` în semnătură și, imediat sub textul de aderență, butonul:

```kotlin
        OutlinedButton(
            onClick = laIstoric,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.istoric_vezi)) }
```

adăugând importurile `androidx.compose.ui.res.stringResource` și `com.medplanner.R` dacă lipsesc.

În `ActivitatePrincipala.kt`, în ruta `Rute.FISA_PERSOANA`, adaugă argumentul:

```kotlin
                                laIstoric = {
                                    navController.navigate(Rute.istoricPersoana(persoanaId))
                                },
```

- [ ] **Step 6: Rulează suita întreagă**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Dacă un test existent verifica numărul de destinații din bara de jos, actualizează-l — a patra filă e intenția, nu o regresie.

- [ ] **Step 7: Verifică pe emulator**

```bash
gradlew.bat :app:assembleDebug
```

Instalează, deschide fila Istoric, schimbă intervalul și persoana, apoi intră din fișa unei persoane și verifică săgeata de înapoi.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/medplanner/ui app/src/test/java/com/medplanner/ui/NavigatieTest.kt
git commit -m "feat: fila Istoric in bara de jos si intrarea din fisa persoanei"
```

---

# Partea B — Backup și restaurare

### Task 6: Serializare pentru `java.time`

Entitățile sunt deja aplatizate la primitive de către persistență. Le adăugăm `@Serializable` și patru serializatoare pentru tipurile `java.time`, folosind **exact aceleași reprezentări ca `Convertoare`** — zi epocală pentru `LocalDate`, secunda din zi pentru `LocalTime`, ISO pentru `LocalDateTime`, numărul zilei pentru `DayOfWeek`. Un fișier de backup citit cu ochiul liber arată atunci ca baza de date, nu ca o a treia convenție.

Riscul acestei alegeri e că o redenumire de câmp în entitate schimbă tăcut formatul arhivei. Garda e testul de format din Task 7: schimbarea devine vizibilă și deliberată.

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/medplanner/data/backup/SerializatoareTimp.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/PersoanaEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/TratamentEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/DozaEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/MiscareStocEntity.kt`
- Test: `app/src/test/java/com/medplanner/data/SerializatoareTimpTest.kt`

**Interfaces:**
- Produces: `SerializatorLocalDate`, `SerializatorLocalTime`, `SerializatorLocalDateTime`, `SerializatorDayOfWeek` — toate `KSerializer<T>` în `com.medplanner.data.backup`

- [ ] **Step 1: Adaugă dependința**

În `gradle/libs.versions.toml`, la `[versions]`:

```toml
kotlinxSerialization = "1.8.1"
```

la `[libraries]`:

```toml
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }
```

la `[plugins]`:

```toml
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

În `app/build.gradle.kts`, la `plugins`, după `alias(libs.plugins.kotlin.compose)`:

```kotlin
    alias(libs.plugins.kotlin.serialization)
```

la `dependencies`, lângă Room:

```kotlin
    implementation(libs.kotlinx.serialization.json)
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/SerializatoareTimpTest.kt`:

```kotlin
package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.SerializatorDayOfWeek
import com.medplanner.data.backup.SerializatorLocalDate
import com.medplanner.data.backup.SerializatorLocalDateTime
import com.medplanner.data.backup.SerializatorLocalTime
import kotlinx.serialization.json.Json
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Pur JVM: nimic din android.jar, deci fara Robolectric. */
class SerializatoareTimpTest {

    private val json = Json

    @Test
    fun `data se scrie ca zi epocala, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorLocalDate, LocalDate.of(1960, 1, 1))

        assertThat(text).isEqualTo("-3653")
    }

    @Test
    fun `ora se scrie ca secunda din zi, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorLocalTime, LocalTime.of(8, 30))

        assertThat(text).isEqualTo("30600")
    }

    @Test
    fun `momentul local se scrie ISO, ca sa fie citibil cu ochiul`() {
        val text = json.encodeToString(
            SerializatorLocalDateTime,
            LocalDateTime.of(2026, 9, 1, 8, 0),
        )

        assertThat(text).isEqualTo("\"2026-09-01T08:00\"")
    }

    @Test
    fun `ziua saptamanii se scrie ca numar, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorDayOfWeek, DayOfWeek.WEDNESDAY)

        assertThat(text).isEqualTo("3")
    }

    @Test
    fun `fiecare tip se intoarce identic dupa dus-intors`() {
        val data = LocalDate.of(2026, 2, 28)
        val ora = LocalTime.of(23, 59, 59)
        val moment = LocalDateTime.of(2026, 10, 25, 3, 30)

        assertThat(json.decodeFromString(SerializatorLocalDate, json.encodeToString(SerializatorLocalDate, data)))
            .isEqualTo(data)
        assertThat(json.decodeFromString(SerializatorLocalTime, json.encodeToString(SerializatorLocalTime, ora)))
            .isEqualTo(ora)
        assertThat(
            json.decodeFromString(
                SerializatorLocalDateTime,
                json.encodeToString(SerializatorLocalDateTime, moment),
            )
        ).isEqualTo(moment)
        assertThat(
            json.decodeFromString(
                SerializatorDayOfWeek,
                json.encodeToString(SerializatorDayOfWeek, DayOfWeek.SUNDAY),
            )
        ).isEqualTo(DayOfWeek.SUNDAY)
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.SerializatoareTimpTest"
```

Expected: FAIL — `Unresolved reference: backup`.

- [ ] **Step 4: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/backup/SerializatoareTimp.kt`:

```kotlin
package com.medplanner.data.backup

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Aceleasi reprezentari ca `Convertoare`, deliberat.
 *
 * Un fisier de backup deschis cu ochiul liber arata atunci ca baza de date. O a
 * treia conventie de codare a timpului ar fi inca un loc in care se poate gresi.
 */

object SerializatorLocalDate : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeLong(value.toEpochDay())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.ofEpochDay(decoder.decodeLong())
}

object SerializatorLocalTime : KSerializer<LocalTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalTime", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeInt(value.toSecondOfDay())
    override fun deserialize(decoder: Decoder): LocalTime =
        LocalTime.ofSecondOfDay(decoder.decodeInt().toLong())
}

object SerializatorLocalDateTime : KSerializer<LocalDateTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}

object SerializatorDayOfWeek : KSerializer<DayOfWeek> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("DayOfWeek", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: DayOfWeek) = encoder.encodeInt(value.value)
    override fun deserialize(decoder: Decoder): DayOfWeek = DayOfWeek.of(decoder.decodeInt())
}
```

- [ ] **Step 5: Adnotează entitățile**

`@file:UseSerializers` stă **înaintea** declarației de pachet. Fiecare fișier primește doar serializatoarele de care are nevoie.

`PersoanaEntity.kt` — prima linie a fișierului:

```kotlin
@file:UseSerializers(SerializatorLocalDate::class)
```

apoi, la importuri:

```kotlin
import com.medplanner.data.backup.SerializatorLocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
```

și `@Serializable` deasupra lui `@Entity`:

```kotlin
@Serializable
@Entity(tableName = "persoane")
data class PersoanaEntity(
```

`TratamentEntity.kt`:

```kotlin
@file:UseSerializers(
    SerializatorLocalDate::class,
    SerializatorLocalTime::class,
    SerializatorDayOfWeek::class,
)
```

cu importurile corespunzătoare plus `@Serializable` deasupra lui `@Entity`.

`DozaEntity.kt`:

```kotlin
@file:UseSerializers(SerializatorLocalDateTime::class)
```

plus `@Serializable`.

`MiscareStocEntity.kt`: nu are tipuri `java.time`, deci doar `@Serializable` și importul `kotlinx.serialization.Serializable`.

> Enumerările (`StareDoza`, `FormaMedicament`, `RelatieMasa`, `TiparZile`, `MotivStoc`) nu au nevoie de adnotare: kotlinx le serializează implicit, după nume. Asta ține și `domain` curat — nicio adnotare de serializare nu ajunge acolo.

- [ ] **Step 6: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.SerializatoareTimpTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 7: Rulează suita întreagă**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Room trebuie să compileze la fel — `@Serializable` nu schimbă schema.

- [ ] **Step 8: Commit**

```bash
git add gradle/libs.versions.toml app/build.gradle.kts app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data/SerializatoareTimpTest.kt
git commit -m "feat: serializare pentru java.time, cu aceleasi reprezentari ca baza"
```

---

### Task 7: Formatul arhivei

Un fișier de backup trebuie să fie citibil peste doi ani, după migrări de schemă. De aceea poartă un număr de versiune, iar un fișier mai nou decât aplicația se refuză explicit — nu se citește pe jumătate.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/backup/ContinutBackup.kt`
- Create: `app/src/main/java/com/medplanner/data/backup/FormatBackup.kt`
- Test: `app/src/test/java/com/medplanner/data/FormatBackupTest.kt`

**Interfaces:**
- Consumes: entitățile `@Serializable` (Task 6)
- Produces:
  - `@Serializable data class ContinutBackup(val versiuneSchema: Int, val creatLa: Long, val persoane: List<PersoanaEntity>, val tratamente: List<TratamentEntity>, val doze: List<DozaEntity>, val miscariStoc: List<MiscareStocEntity>)`
  - `sealed interface RezultatCitire` cu `Bun(continut)`, `PreaNou(versiuneGasita: Int)`, `Nevalid`
  - `object FormatBackup` cu `VERSIUNE_CURENTA: Int`, `NUME_JSON: String`, `FOLDER_POZE: String`, `fun codeaza(continut: ContinutBackup): String`, `fun decodeaza(text: String): RezultatCitire`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/FormatBackupTest.kt`:

```kotlin
package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.ContinutBackup
import com.medplanner.data.backup.FormatBackup
import com.medplanner.data.backup.RezultatCitire
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.domain.model.StareDoza
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Pur JVM. Formatul arhivei nu are nevoie de Android ca sa fie verificat. */
class FormatBackupTest {

    private val maria = PersoanaEntity(
        id = "p1",
        gospodarieId = "g",
        nume = "Maria",
        dataNasterii = LocalDate.of(1960, 1, 1),
        culoare = -16777216,
        initiala = "M",
        note = "",
        medicNume = null,
        medicTelefon = null,
        activa = true,
        dispozitivProprietarId = null,
        escaladareMinute = null,
        creatLa = 1L,
        modificatLa = 2L,
        dispozitivOrigine = "d",
        sters = false,
        sincronizatLa = null,
    )

    private val doza = DozaEntity(
        id = "d1",
        gospodarieId = "g",
        tratamentId = "t1",
        persoanaId = "p1",
        programatLa = 1000L,
        programatLocal = LocalDateTime.of(2026, 9, 1, 8, 0),
        stare = StareDoza.LUATA,
        amanatPanaLa = null,
        numarAmanari = 0,
        declansatLa = null,
        confirmatLa = 1500L,
        nota = null,
        creatLa = 1L,
        modificatLa = 2L,
        dispozitivOrigine = "d",
        sters = false,
        sincronizatLa = null,
    )

    private fun continut(versiune: Int = FormatBackup.VERSIUNE_CURENTA) = ContinutBackup(
        versiuneSchema = versiune,
        creatLa = 1_700_000_000_000L,
        persoane = listOf(maria),
        tratamente = emptyList(),
        doze = listOf(doza),
        miscariStoc = emptyList(),
    )

    @Test
    fun `arhiva se intoarce identica dupa dus-intors`() {
        val text = FormatBackup.codeaza(continut())

        val rezultat = FormatBackup.decodeaza(text)

        assertThat(rezultat).isInstanceOf(RezultatCitire.Bun::class.java)
        assertThat((rezultat as RezultatCitire.Bun).continut).isEqualTo(continut())
    }

    @Test
    fun `formatul unui rand e fixat prin test, nu prin obisnuinta`() {
        val text = FormatBackup.codeaza(
            continut().copy(doze = emptyList(), persoane = listOf(maria))
        )

        // Acest test NU verifica o preferinta estetica. El exista ca sa faca
        // vizibila orice schimbare de format: o redenumire de camp in entitate
        // schimba tacut arhiva, iar un backup vechi devine necitibil fara ca
        // nimeni sa observe. Cand pica, decizia e „schimbam versiunea de schema
        // si scriem migrarea", nu „actualizam sirul si mergem mai departe".
        assertThat(text).contains(
            """{"id":"p1","gospodarieId":"g","nume":"Maria","dataNasterii":-3653,""" +
                """"culoare":-16777216,"initiala":"M","note":"","medicNume":null,""" +
                """"medicTelefon":null,"activa":true,"dispozitivProprietarId":null,""" +
                """"escaladareMinute":null,"creatLa":1,"modificatLa":2,""" +
                """"dispozitivOrigine":"d","sters":false,"sincronizatLa":null}"""
        )
    }

    @Test
    fun `versiunea de schema se scrie in fisier`() {
        assertThat(FormatBackup.codeaza(continut())).contains("\"versiuneSchema\":1")
    }

    @Test
    fun `un fisier mai nou decat aplicatia se refuza, nu se citeste pe jumatate`() {
        val text = FormatBackup.codeaza(continut(versiune = 99))

        val rezultat = FormatBackup.decodeaza(text)

        assertThat(rezultat).isEqualTo(RezultatCitire.PreaNou(99))
    }

    @Test
    fun `un fisier care nu e JSON se raporteaza ca nevalid`() {
        assertThat(FormatBackup.decodeaza("nu sunt json")).isEqualTo(RezultatCitire.Nevalid)
    }

    @Test
    fun `un JSON fara versiune se raporteaza ca nevalid`() {
        assertThat(FormatBackup.decodeaza("""{"persoane":[]}""")).isEqualTo(RezultatCitire.Nevalid)
    }

    @Test
    fun `un camp necunoscut dintr-o versiune viitoare nu darama citirea`() {
        val text = FormatBackup.codeaza(continut()).replaceFirst("{", """{"cevaNou":true,""")

        // Cu aceeasi versiune de schema, un camp in plus e o adaugare compatibila.
        assertThat(FormatBackup.decodeaza(text)).isInstanceOf(RezultatCitire.Bun::class.java)
    }

    @Test
    fun `jurnalul de alarme nu apare in arhiva`() {
        // Diagnostic strict local, curatat oricum la 30 de zile. Restaurat pe alt
        // moment din timp, n-ar descrie nimic real.
        assertThat(FormatBackup.codeaza(continut())).doesNotContain("evenimente")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.FormatBackupTest"
```

Expected: FAIL — `Unresolved reference: ContinutBackup`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/backup/ContinutBackup.kt`:

```kotlin
package com.medplanner.data.backup

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity
import kotlinx.serialization.Serializable

/**
 * Continutul fisierului `date.json` din arhiva.
 *
 * Randurile sterse logic intra si ele: un backup trebuie sa refaca starea exacta,
 * iar `sters = 1` e stare, nu absenta. Jurnalul de alarme NU intra — e diagnostic
 * strict local, se curata la 30 de zile si nu descrie nimic dupa o restaurare.
 */
@Serializable
data class ContinutBackup(
    val versiuneSchema: Int,
    val creatLa: Long,
    val persoane: List<PersoanaEntity>,
    val tratamente: List<TratamentEntity>,
    val doze: List<DozaEntity>,
    val miscariStoc: List<MiscareStocEntity>,
)

sealed interface RezultatCitire {
    data class Bun(val continut: ContinutBackup) : RezultatCitire
    data class PreaNou(val versiuneGasita: Int) : RezultatCitire
    data object Nevalid : RezultatCitire
}
```

Creează `app/src/main/java/com/medplanner/data/backup/FormatBackup.kt`:

```kotlin
package com.medplanner.data.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object FormatBackup {

    /** Urmeaza versiunea bazei de date. Se ridica odata cu prima migrare. */
    const val VERSIUNE_CURENTA = 1

    const val NUME_JSON = "date.json"

    /**
     * Folderul de poze intra in arhiva gol, de la prima versiune. Pozele se
     * implementeaza abia in faza 4; asa, un backup facut acum se restaureaza
     * fara tratament special dupa actualizare.
     */
    const val FOLDER_POZE = "poze/"

    private val json = Json {
        // Un camp in plus dintr-o versiune viitoare, cu aceeasi schema, e o
        // adaugare compatibila — nu un motiv sa refuzam tot fisierul.
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun codeaza(continut: ContinutBackup): String =
        json.encodeToString(ContinutBackup.serializer(), continut)

    /**
     * Versiunea se citeste INAINTE de decodarea completa. Un fisier scris de o
     * versiune viitoare poate avea o forma pe care decodorul de azi n-o
     * intelege; vrem sa spunem „e prea nou", nu sa aruncam o eroare de parsare.
     */
    fun decodeaza(text: String): RezultatCitire = runCatching {
        val obiect = json.parseToJsonElement(text).jsonObject
        val versiune = obiect["versiuneSchema"]?.jsonPrimitive?.int
            ?: return RezultatCitire.Nevalid

        if (versiune > VERSIUNE_CURENTA) return RezultatCitire.PreaNou(versiune)

        RezultatCitire.Bun(json.decodeFromJsonElement(ContinutBackup.serializer(), obiect))
    }.getOrElse { RezultatCitire.Nevalid }
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.FormatBackupTest"
```

Expected: PASS, 8 teste.

> Dacă testul de format pică din cauza unui detaliu de codare (ordinea câmpurilor, felul în care se scriu `null`-urile), corectează șirul **o singură dată**, la prima trecere pe verde, și notează valoarea. De atunci încolo, orice eșec al lui e o schimbare reală de format și cere un număr de versiune nou.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/data/backup app/src/test/java/com/medplanner/data/FormatBackupTest.kt
git commit -m "feat: formatul arhivei de backup, cu versiune de schema"
```

---

### Task 8: Scrierea arhivei

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/PersoanaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/TratamentDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/MiscareStocDao.kt`
- Create: `app/src/main/java/com/medplanner/data/backup/ArhivaBackup.kt`
- Test: `app/src/test/java/com/medplanner/data/ArhivaScriereTest.kt`

**Interfaces:**
- Consumes: `FormatBackup`, `ContinutBackup` (Task 7); `MedPlannerDatabase`, `ServiciiDoze`, `Ceas` (existente)
- Produces:
  - `PersoanaDao.toateInclusivSterse()`, `.insereazaToate(List<PersoanaEntity>)`, `.stergeTot()`
  - `TratamentDao.toateInclusivSterse()`, `.insereazaToate(List<TratamentEntity>)`, `.stergeTot()`
  - `DozaDao.toateInclusivSterse()`, `.stergeTot()`
  - `MiscareStocDao.toateInclusivSterse()`, `.insereazaToate(List<MiscareStocEntity>)`, `.stergeTot()`
  - `class ArhivaBackup` cu `suspend fun scrie(iesire: OutputStream)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/ArhivaScriereTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.FormatBackup
import com.medplanner.data.backup.RezultatCitire
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
class ArhivaScriereTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        val doze = DozaRepository(db.dozaDao(), ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        val persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        arhiva = ArhivaBackup(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            servicii = servicii,
            ceas = ceas,
        )

        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(
                ore = listOf(LocalTime.of(8, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
                stocCurent = 20.0,
            )
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scrieArhiva(): ByteArray =
        ByteArrayOutputStream().also { arhiva.scrie(it) }.toByteArray()

    private fun intrariDin(octeti: ByteArray): List<String> {
        val nume = mutableListOf<String>()
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                nume += intrare.name
                intrare = zip.nextEntry
            }
        }
        return nume
    }

    private fun jsonDin(octeti: ByteArray): String {
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                if (intrare.name == FormatBackup.NUME_JSON) return zip.readBytes().toString(Charsets.UTF_8)
                intrare = zip.nextEntry
            }
        }
        error("arhiva nu contine ${FormatBackup.NUME_JSON}")
    }

    @Test
    fun `arhiva contine datele si folderul de poze`() = runTest {
        val nume = intrariDin(scrieArhiva())

        assertThat(nume).containsAtLeast(FormatBackup.NUME_JSON, FormatBackup.FOLDER_POZE)
    }

    @Test
    fun `arhiva contine persoanele, tratamentele si dozele`() = runTest {
        val rezultat = FormatBackup.decodeaza(jsonDin(scrieArhiva()))

        assertThat(rezultat).isInstanceOf(RezultatCitire.Bun::class.java)
        val continut = (rezultat as RezultatCitire.Bun).continut
        assertThat(continut.persoane.map { it.nume }).containsExactly("Maria")
        assertThat(continut.tratamente).hasSize(1)
        assertThat(continut.doze).isNotEmpty()
    }

    @Test
    fun `arhiva contine si miscarile de stoc`() = runTest {
        ceas.avanseaza(3 * 3600)
        servicii.confirma(db.dozaDao().aleTratamentului("tr-1").first().id)

        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        // Registrul explica de ce soldul e ce e. Fara el, un stoc restaurat ar
        // fi un numar fara istorie.
        assertThat(continut.miscariStoc).hasSize(1)
    }

    @Test
    fun `randurile sterse logic raman in arhiva`() = runTest {
        servicii.stergeTratament("tr-1")

        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        // `sters = 1` e stare, nu absenta. Un backup trebuie sa refaca starea exacta.
        assertThat(continut.tratamente.single().sters).isTrue()
    }

    @Test
    fun `arhiva poarta momentul crearii, luat de la Ceas`() = runTest {
        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        assertThat(continut.creatLa).isEqualTo(start.toEpochMilli())
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ArhivaScriereTest"
```

Expected: FAIL — `Unresolved reference: ArhivaBackup`.

- [ ] **Step 3: Adaugă metodele în DAO-uri**

În `PersoanaDao.kt`:

```kotlin
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(persoane: List<PersoanaEntity>)

    /** Pentru backup: si randurile sterse logic. `sters = 1` e stare, nu absenta. */
    @Query("SELECT * FROM persoane")
    suspend fun toateInclusivSterse(): List<PersoanaEntity>

    /** Numai pentru restaurare, sub tranzactie. */
    @Query("DELETE FROM persoane")
    suspend fun stergeTot()
```

În `TratamentDao.kt`, la fel, cu `TratamentEntity` și tabela `tratamente`.

În `MiscareStocDao.kt`, la fel, cu `MiscareStocEntity` și tabela `miscari_stoc`.

În `DozaDao.kt` — există deja `insereaza(doze: List<DozaEntity>)`, deci doar:

```kotlin
    @Query("SELECT * FROM doze")
    suspend fun toateInclusivSterse(): List<DozaEntity>

    @Query("DELETE FROM doze")
    suspend fun stergeTot()
```

- [ ] **Step 4: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/backup/ArhivaBackup.kt`:

```kotlin
package com.medplanner.data.backup

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.domain.Ceas
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scrie si citeste arhiva `.zip`.
 *
 * Fluxurile vin de la Storage Access Framework, deci clasa nu stie nimic despre
 * unde ajunge fisierul — decizia aia e a utilizatorului, in dialogul de sistem.
 */
@Singleton
class ArhivaBackup @Inject constructor(
    private val baza: MedPlannerDatabase,
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
) {

    suspend fun scrie(iesire: OutputStream) {
        val continut = ContinutBackup(
            versiuneSchema = FormatBackup.VERSIUNE_CURENTA,
            creatLa = ceas.acum().toEpochMilli(),
            persoane = persoane.toateInclusivSterse(),
            tratamente = tratamente.toateInclusivSterse(),
            doze = doze.toateInclusivSterse(),
            miscariStoc = miscari.toateInclusivSterse(),
        )

        ZipOutputStream(iesire).use { zip ->
            zip.putNextEntry(ZipEntry(FormatBackup.NUME_JSON))
            zip.write(FormatBackup.codeaza(continut).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // Gol acum, dar prezent: un backup facut azi se restaureaza fara
            // tratament special dupa ce pozele apar in faza 4.
            zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
            zip.closeEntry()
        }
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ArhivaScriereTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data/ArhivaScriereTest.kt
git commit -m "feat: scrierea arhivei de backup"
```

---

### Task 9: Restaurarea

Aici e locul unde faza 2 poate strica ce a construit faza 1B. O restaurare care înlocuiește dozele și lasă alarma armată pe o doză care nu mai există rupe invariantul. De aceea restaurarea se termină obligatoriu cu `servicii.laPornire("restaurare")`, iar testul verifică exact asta.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/backup/ArhivaBackup.kt`
- Test: `app/src/test/java/com/medplanner/data/ArhivaRestaurareTest.kt`

**Interfaces:**
- Consumes: DAO-urile cu `stergeTot` / `insereazaToate` (Task 8), `ServiciiDoze.laPornire(sursa)` (existent)
- Produces:
  - `sealed interface RezultatRestaurare` cu `Reusit(persoane: Int, tratamente: Int, doze: Int)`, `PreaNou(versiuneGasita: Int)`, `Nevalid`
  - `ArhivaBackup.restaureaza(intrare: InputStream): RezultatRestaurare`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/ArhivaRestaurareTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.RezultatRestaurare
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ArhivaRestaurareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var servicii: ServiciiDoze
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        programator = ProgramatorFals()
        val doze = DozaRepository(db.dozaDao(), ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        arhiva = ArhivaBackup(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            servicii = servicii,
            ceas = ceas,
        )

        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun arhiveaza(): ByteArray =
        ByteArrayOutputStream().also { arhiva.scrie(it) }.toByteArray()

    @Test
    fun `restaurarea aduce inapoi persoanele si tratamentele`() = runTest {
        val octeti = arhiveaza()
        servicii.stergeTratament("tr-1")
        persoane.sterge("pers-1")

        val rezultat = arhiva.restaureaza(octeti.inputStream())

        assertThat(rezultat).isInstanceOf(RezultatRestaurare.Reusit::class.java)
        assertThat(db.persoanaDao().dupaId("pers-1")?.nume).isEqualTo("Maria")
        assertThat(db.tratamentDao().dupaId("tr-1")).isNotNull()
    }

    @Test
    fun `restaurarea inlocuieste, nu fuzioneaza`() = runTest {
        val octeti = arhiveaza()
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))

        arhiva.restaureaza(octeti.inputStream())

        // Fuziunea a doua baze fara sincronizare reala produce dubluri si doze
        // fantoma. Ce nu era in arhiva dispare — cu avertisment in interfata.
        assertThat(db.persoanaDao().toate().first().map { it.nume }).containsExactly("Maria")
    }

    @Test
    fun `restaurarea re-armeaza alarma`() = runTest {
        val octeti = arhiveaza()
        db.dozaDao().stergeTot()
        programator.simuleazaPierdere()

        arhiva.restaureaza(octeti.inputStream())

        // Invariantul din 1B: exact o alarma armata, corespunzand primei doze
        // scadente. O restaurare care lasa alarma pe o doza inexistenta il rupe.
        val armata = programator.armata()
        assertThat(armata).isNotNull()
        val prima = db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())
        assertThat(armata!!.dozaId).isEqualTo(prima!!.id)
    }

    @Test
    fun `un fisier scris de o versiune mai noua se refuza`() = runTest {
        val rezultat = arhiva.restaureaza(arhivaCuVersiune(99).inputStream())

        assertThat(rezultat).isEqualTo(RezultatRestaurare.PreaNou(99))
    }

    @Test
    fun `un fisier care nu e arhiva se refuza fara sa strice baza`() = runTest {
        val rezultat = arhiva.restaureaza("nu sunt un zip".toByteArray().inputStream())

        assertThat(rezultat).isEqualTo(RezultatRestaurare.Nevalid)
        assertThat(db.persoanaDao().dupaId("pers-1")).isNotNull()
    }

    @Test
    fun `o arhiva fara date-json se refuza`() = runTest {
        val goala = ByteArrayOutputStream().also { iesire ->
            java.util.zip.ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("altceva.txt"))
                zip.write("nimic".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()

        assertThat(arhiva.restaureaza(goala.inputStream())).isEqualTo(RezultatRestaurare.Nevalid)
    }

    /** Arhiva cu o versiune de schema aleasa, construita direct. */
    private fun arhivaCuVersiune(versiune: Int): ByteArray {
        val json = """{"versiuneSchema":$versiune,"creatLa":0,"persoane":[],""" +
            """"tratamente":[],"doze":[],"miscariStoc":[]}"""
        return ByteArrayOutputStream().also { iesire ->
            java.util.zip.ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("date.json"))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ArhivaRestaurareTest"
```

Expected: FAIL — `Unresolved reference: restaureaza`.

- [ ] **Step 3: Write the implementation**

În `app/src/main/java/com/medplanner/data/backup/ArhivaBackup.kt`, adaugă importurile:

```kotlin
import androidx.room.withTransaction
import java.io.InputStream
import java.util.zip.ZipInputStream
```

adaugă tipul de rezultat, deasupra clasei:

```kotlin
sealed interface RezultatRestaurare {
    data class Reusit(val persoane: Int, val tratamente: Int, val doze: Int) : RezultatRestaurare
    data class PreaNou(val versiuneGasita: Int) : RezultatRestaurare
    data object Nevalid : RezultatRestaurare
}
```

și metodele, în clasă:

```kotlin
    /**
     * Inlocuieste tot continutul, intr-o singura tranzactie.
     *
     * Stergerea e fizica — al doilea si ultimul loc din proiect unde se sterge
     * fizic, dupa curatarea jurnalului. Aici e corect: o restaurare care ar
     * marca vechile randuri `sters = 1` ar lasa in baza doua generatii de date
     * si ar face orice sincronizare viitoare de nedescurcat.
     */
    suspend fun restaureaza(intrare: InputStream): RezultatRestaurare {
        val text = citesteJson(intrare) ?: return RezultatRestaurare.Nevalid

        val continut = when (val rezultat = FormatBackup.decodeaza(text)) {
            is RezultatCitire.Bun -> rezultat.continut
            is RezultatCitire.PreaNou -> return RezultatRestaurare.PreaNou(rezultat.versiuneGasita)
            RezultatCitire.Nevalid -> return RezultatRestaurare.Nevalid
        }

        baza.withTransaction {
            doze.stergeTot()
            miscari.stergeTot()
            tratamente.stergeTot()
            persoane.stergeTot()

            persoane.insereazaToate(continut.persoane)
            tratamente.insereazaToate(continut.tratamente)
            doze.insereaza(continut.doze)
            miscari.insereazaToate(continut.miscariStoc)
        }

        // Obligatoriu, nu optional. Dozele s-au schimbat sub picioarele motorului;
        // fara asta, alarma ramane armata pe o doza care poate nu mai exista.
        servicii.laPornire("restaurare")

        return RezultatRestaurare.Reusit(
            persoane = continut.persoane.size,
            tratamente = continut.tratamente.size,
            doze = continut.doze.size,
        )
    }

    private fun citesteJson(intrare: InputStream): String? = runCatching {
        ZipInputStream(intrare).use { zip ->
            var intrareZip = zip.nextEntry
            while (intrareZip != null) {
                if (intrareZip.name == FormatBackup.NUME_JSON) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                intrareZip = zip.nextEntry
            }
        }
        null
    }.getOrNull()
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ArhivaRestaurareTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 5: Rulează suita întreagă, inclusiv invariantul**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. `InvariantAlarmaTest` trebuie să rămână verde — restaurarea nu e o mutație care să-l ocolească.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data/backup app/src/test/java/com/medplanner/data/ArhivaRestaurareTest.kt
git commit -m "feat: restaurarea inlocuieste continutul si re-armeaza alarma"
```

---

### Task 10: `ModelBackup`

ViewModel-ul primește fluxuri deschise, nu `Uri`-uri. Deschiderea prin `ContentResolver` rămâne în compozabil, unde există deja un `Context`; așa modelul se testează cu un `ByteArrayOutputStream`, fără `ContentResolver` fals.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/ModelBackup.kt`
- Test: `app/src/test/java/com/medplanner/ui/ModelBackupTest.kt`

**Interfaces:**
- Consumes: `ArhivaBackup.scrie(...)`, `ArhivaBackup.restaureaza(...)`, `RezultatRestaurare` (Task 8-9)
- Produces:
  - `sealed interface StareBackup` cu `Inactiv`, `InLucru`, `Gata(mesaj: String)`, `Esuat(mesaj: String)`
  - `class ModelBackup` cu `stare: StateFlow<StareBackup>`, `fun exporta(iesire: OutputStream)`, `fun restaureaza(intrare: InputStream)`, `fun inchideMesajul()`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/ModelBackupTest.kt`:

```kotlin
package com.medplanner.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.setari.ModelBackup
import com.medplanner.ui.setari.StareBackup
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ModelBackupTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var persoane: PersoanaRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        val doze = DozaRepository(db.dozaDao(), ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        val servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        arhiva = ArhivaBackup(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            servicii = servicii,
            ceas = ceas,
        )

        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `modelul porneste inactiv`() = runTest {
        assertThat(ModelBackup(arhiva).stare.value).isEqualTo(StareBackup.Inactiv)
    }

    @Test
    fun `exportul reuseste si spune asta`() = runTest {
        val model = ModelBackup(arhiva)
        val iesire = ByteArrayOutputStream()

        model.exporta(iesire).join()

        assertThat(iesire.toByteArray()).isNotEmpty()
        assertThat(model.stare.value).isInstanceOf(StareBackup.Gata::class.java)
    }

    @Test
    fun `restaurarea raporteaza cate randuri a adus`() = runTest {
        val model = ModelBackup(arhiva)
        val iesire = ByteArrayOutputStream()
        model.exporta(iesire).join()

        model.restaureaza(iesire.toByteArray().inputStream()).join()

        val stare = model.stare.value
        assertThat(stare).isInstanceOf(StareBackup.Gata::class.java)
        assertThat((stare as StareBackup.Gata).mesaj).contains("1 persoană")
    }

    @Test
    fun `un fisier nevalid produce un mesaj de esec, nu o exceptie`() = runTest {
        val model = ModelBackup(arhiva)

        model.restaureaza("nu sunt un zip".toByteArray().inputStream()).join()

        val stare = model.stare.value
        assertThat(stare).isInstanceOf(StareBackup.Esuat::class.java)
        assertThat((stare as StareBackup.Esuat).mesaj).contains("nu e o arhivă MedPlanner")
    }

    @Test
    fun `un fisier scris de o versiune mai noua spune ce sa faca utilizatorul`() = runTest {
        val model = ModelBackup(arhiva)
        val json = """{"versiuneSchema":99,"creatLa":0,"persoane":[],""" +
            """"tratamente":[],"doze":[],"miscariStoc":[]}"""
        val octeti = ByteArrayOutputStream().also { iesire ->
            java.util.zip.ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("date.json"))
                zip.write(json.toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()

        model.restaureaza(octeti.inputStream()).join()

        // „Eroare" n-ar ajuta pe nimeni. Utilizatorul trebuie sa stie ca fisierul
        // e bun si aplicatia e veche.
        assertThat((model.stare.value as StareBackup.Esuat).mesaj).contains("Actualizează")
    }

    @Test
    fun `mesajul se poate inchide`() = runTest {
        val model = ModelBackup(arhiva)
        model.exporta(ByteArrayOutputStream()).join()

        model.inchideMesajul()

        assertThat(model.stare.value).isEqualTo(StareBackup.Inactiv)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelBackupTest"
```

Expected: FAIL — `Unresolved reference: ModelBackup`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/setari/ModelBackup.kt`:

```kotlin
package com.medplanner.ui.setari

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.RezultatRestaurare
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

sealed interface StareBackup {
    data object Inactiv : StareBackup
    data object InLucru : StareBackup
    data class Gata(val mesaj: String) : StareBackup
    data class Esuat(val mesaj: String) : StareBackup
}

/**
 * Primeste fluxuri deja deschise, nu `Uri`-uri.
 *
 * Deschiderea prin `ContentResolver` ramane in compozabil, unde exista deja un
 * `Context`. Asa modelul se testeaza cu un `ByteArrayOutputStream`, fara sa
 * falsificam jumatate din Android.
 */
@HiltViewModel
class ModelBackup @Inject constructor(
    private val arhiva: ArhivaBackup,
) : ViewModel() {

    private val _stare = MutableStateFlow<StareBackup>(StareBackup.Inactiv)
    val stare: StateFlow<StareBackup> = _stare

    fun exporta(iesire: OutputStream): Job = viewModelScope.launch {
        _stare.value = StareBackup.InLucru
        _stare.value = runCatching {
            iesire.use { arhiva.scrie(it) }
            StareBackup.Gata("Datele au fost salvate în fișierul ales.")
        }.getOrElse {
            StareBackup.Esuat("Nu am putut scrie fișierul ales.")
        }
    }

    fun restaureaza(intrare: InputStream): Job = viewModelScope.launch {
        _stare.value = StareBackup.InLucru
        _stare.value = runCatching {
            val rezultat = intrare.use { arhiva.restaureaza(it) }
            when (rezultat) {
                is RezultatRestaurare.Reusit -> StareBackup.Gata(
                    "Restaurat: ${numar(rezultat.persoane, "persoană", "persoane")}, " +
                        "${numar(rezultat.tratamente, "tratament", "tratamente")}, " +
                        "${numar(rezultat.doze, "doză", "doze")}."
                )
                // „Eroare" n-ar ajuta pe nimeni: fisierul e bun, aplicatia e veche.
                is RezultatRestaurare.PreaNou -> StareBackup.Esuat(
                    "Fișierul a fost făcut cu o versiune mai nouă a aplicației. " +
                        "Actualizează MedPlanner și încearcă din nou."
                )
                RezultatRestaurare.Nevalid -> StareBackup.Esuat(
                    "Fișierul nu e o arhivă MedPlanner validă."
                )
            }
        }.getOrElse {
            StareBackup.Esuat("Nu am putut citi fișierul ales.")
        }
    }

    fun inchideMesajul() {
        _stare.value = StareBackup.Inactiv
    }

    /** Romana are singular si plural; „1 persoane" arata a program prost scris. */
    private fun numar(cate: Int, singular: String, plural: String): String =
        if (cate == 1) "1 $singular" else "$cate $plural"
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.ModelBackupTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/ui/setari/ModelBackup.kt app/src/test/java/com/medplanner/ui/ModelBackupTest.kt
git commit -m "feat: modelul de backup, cu mesaje care spun ce s-a intamplat"
```

---

### Task 11: Backup în Setări

Storage Access Framework: utilizatorul alege unde scrie și de unde citește, în dialogul de sistem. Nicio permisiune de stocare.

Restaurarea cere confirmare explicită. „Înlocuiește tot" apăsat din greșeală, fără avertisment, e pierdere de date medicale.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/SectiuneBackup.kt`
- Modify: `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/SectiuneBackupTest.kt`

**Interfaces:**
- Consumes: `ModelBackup`, `StareBackup` (Task 10)
- Produces:
  - `internal fun numeArhiva(zi: LocalDate): String`
  - `@Composable fun SectiuneBackup(stare: StareBackup, numeFisier: String, laExport: (Uri) -> Unit, laRestaurare: (Uri) -> Unit, laInchidereMesaj: () -> Unit)`

- [ ] **Step 1: Adaugă textele**

În `app/src/main/res/values/strings.xml`, înainte de `</resources>`:

```xml
    <string name="backup_titlu">Backup</string>
    <string name="backup_explicatie">Salvează toate datele într-un fișier pe care îl ții unde vrei tu. MedPlanner nu trimite nimic în cloud.</string>
    <string name="backup_salveaza">Salvează datele într-un fișier</string>
    <string name="backup_restaureaza">Restaurează dintr-un fișier</string>
    <string name="backup_avertisment_titlu">Restaurarea înlocuiește tot</string>
    <string name="backup_avertisment">Tot ce e acum în aplicație — persoane, tratamente, istoric — se înlocuiește cu ce e în fișier. Acțiunea nu se poate anula.</string>
    <string name="backup_confirma">Înlocuiește</string>
</resources>
```

(păstrează `</resources>` o singură dată — textele intră înaintea lui).

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/SectiuneBackupTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneBackup
import com.medplanner.ui.setari.StareBackup
import com.medplanner.ui.setari.numeArhiva
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SectiuneBackupTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `numele fisierului poarta data, in forma sortabila`() {
        // Aici ISO e forma corecta, spre deosebire de ecrane: fisierele se
        // aseaza in ordine cronologica in orice manager de fisiere.
        assertThat(numeArhiva(LocalDate.of(2026, 9, 1))).isEqualTo("medplanner-2026-09-01.zip")
    }

    private fun afiseaza(stare: StareBackup = StareBackup.Inactiv) {
        compose.setContent {
            TemaMedPlanner {
                SectiuneBackup(
                    stare = stare,
                    numeFisier = "medplanner-2026-09-01.zip",
                    laExport = {},
                    laRestaurare = {},
                    laInchidereMesaj = {},
                )
            }
        }
    }

    @Test
    fun `sectiunea ofera ambele actiuni`() {
        afiseaza()

        compose.onNodeWithText("Salvează datele într-un fișier").assertIsDisplayed()
        compose.onNodeWithText("Restaurează dintr-un fișier").assertIsDisplayed()
    }

    @Test
    fun `restaurarea cere confirmare inainte sa deschida selectorul`() {
        afiseaza()

        compose.onNodeWithText("Restaurează dintr-un fișier").performClick()

        // Fara avertisment, o apasare gresita inseamna pierdere de date medicale.
        compose.onNodeWithText("Restaurarea înlocuiește tot").assertIsDisplayed()
        compose.onNodeWithText("Tot ce e acum în aplicație — persoane, tratamente, istoric — " +
            "se înlocuiește cu ce e în fișier. Acțiunea nu se poate anula.").assertIsDisplayed()
    }

    @Test
    fun `avertismentul se poate refuza`() {
        afiseaza()
        compose.onNodeWithText("Restaurează dintr-un fișier").performClick()

        compose.onNodeWithText("Renunță").performClick()

        compose.onNodeWithText("Restaurarea înlocuiește tot").assertDoesNotExist()
    }

    @Test
    fun `rezultatul reusit se afiseaza`() {
        afiseaza(StareBackup.Gata("Datele au fost salvate în fișierul ales."))

        compose.onNodeWithText("Datele au fost salvate în fișierul ales.").assertIsDisplayed()
    }

    @Test
    fun `esecul se afiseaza cu semn text, nu doar cu culoare`() {
        afiseaza(StareBackup.Esuat("Fișierul nu e o arhivă MedPlanner validă."))

        compose.onNodeWithText("! Fișierul nu e o arhivă MedPlanner validă.").assertIsDisplayed()
    }
}
```

Adaugă importul `androidx.compose.ui.test.assertDoesNotExist` în lista de importuri a testului.

- [ ] **Step 3: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.SectiuneBackupTest"
```

Expected: FAIL — `Unresolved reference: SectiuneBackup`.

- [ ] **Step 4: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/setari/SectiuneBackup.kt`:

```kotlin
package com.medplanner.ui.setari

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R
import java.time.LocalDate

/**
 * ISO, spre deosebire de datele de pe ecrane: fisierele se aseaza in ordine
 * cronologica in orice manager de fisiere.
 */
internal fun numeArhiva(zi: LocalDate): String = "medplanner-$zi.zip"

@Composable
fun SectiuneBackup(
    stare: StareBackup,
    numeFisier: String,
    laExport: (Uri) -> Unit,
    laRestaurare: (Uri) -> Unit,
    laInchidereMesaj: () -> Unit,
) {
    var confirmaRestaurarea by remember { mutableStateOf(false) }

    // Storage Access Framework: utilizatorul alege locul, in dialogul de sistem.
    // Nicio permisiune de stocare.
    val alegeUndeSalvez = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(laExport) }

    val alegeCeRestaurez = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(laRestaurare) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.backup_titlu), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.backup_explicatie),
            style = MaterialTheme.typography.bodyMedium,
        )

        OutlinedButton(
            onClick = { alegeUndeSalvez.launch(numeFisier) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.backup_salveaza)) }

        OutlinedButton(
            onClick = { confirmaRestaurarea = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.backup_restaureaza)) }

        when (stare) {
            is StareBackup.InLucru -> Text("Lucrez…", style = MaterialTheme.typography.bodyMedium)
            is StareBackup.Gata -> Mesaj(stare.mesaj, laInchidereMesaj)
            // Semn text, nu doar culoare — regula din spec, sectiunea 8.7.
            is StareBackup.Esuat -> Mesaj("! " + stare.mesaj, laInchidereMesaj)
            StareBackup.Inactiv -> Unit
        }
    }

    if (confirmaRestaurarea) {
        AlertDialog(
            onDismissRequest = { confirmaRestaurarea = false },
            title = { Text(stringResource(R.string.backup_avertisment_titlu)) },
            text = { Text(stringResource(R.string.backup_avertisment)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmaRestaurarea = false
                    alegeCeRestaurez.launch(arrayOf("application/zip"))
                }) { Text(stringResource(R.string.backup_confirma)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmaRestaurarea = false }) {
                    Text(stringResource(R.string.confirmare_renunta))
                }
            },
        )
    }
}

@Composable
private fun Mesaj(text: String, laInchidere: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = laInchidere, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Am înțeles")
        }
    }
}
```

- [ ] **Step 5: Leagă secțiunea în ecranul de Setări**

În `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt`, adaugă parametrul `sectiuneBackup: @Composable () -> Unit` la sfârșitul semnăturii și, între blocul „Fiabilitate" și „Persoane arhivate":

```kotlin
        HorizontalDivider()
        sectiuneBackup()
```

> Secțiunea intră ca lambda, nu ca parametri desfăcuți: `EcranSetari` rămâne un compozabil fără dependențe de `Uri` sau de lansatoare de activități, deci testele lui existente nu se schimbă.

În `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`, în ruta `Destinatie.SETARI.ruta`, adaugă importurile

```kotlin
import androidx.compose.ui.platform.LocalContext
import com.medplanner.ui.setari.ModelBackup
import com.medplanner.ui.setari.SectiuneBackup
import com.medplanner.ui.setari.numeArhiva
```

și argumentul, ultimul în apelul `EcranSetari(...)`:

```kotlin
                                sectiuneBackup = {
                                    val modelBackup: ModelBackup = hiltViewModel()
                                    val stareBackup by modelBackup.stare.collectAsState()
                                    val context = LocalContext.current
                                    SectiuneBackup(
                                        stare = stareBackup,
                                        numeFisier = numeArhiva(LocalDate.now()),
                                        laExport = { uri ->
                                            context.contentResolver.openOutputStream(uri)
                                                ?.let(modelBackup::exporta)
                                        },
                                        laRestaurare = { uri ->
                                            context.contentResolver.openInputStream(uri)
                                                ?.let(modelBackup::restaureaza)
                                        },
                                        laInchidereMesaj = modelBackup::inchideMesajul,
                                    )
                                },
```

- [ ] **Step 6: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Dacă un test existent construiește `EcranSetari(...)`, adaugă-i `sectiuneBackup = {}`.

- [ ] **Step 7: Verifică pe emulator**

```bash
gradlew.bat :app:assembleDebug
```

Instalează, Setări → „Salvează datele într-un fișier" → alege un loc → verifică mesajul. Apoi „Restaurează dintr-un fișier" → confirmă avertismentul → alege fișierul salvat → verifică mesajul cu numărul de rânduri și că ecranul Azi arată aceleași doze.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/medplanner/ui app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/ui/SectiuneBackupTest.kt
git commit -m "feat: backup si restaurare din Setari, prin Storage Access Framework"
```

---

### Task 12: Închiderea fazei

**Files:**
- Create: `app/src/test/java/com/medplanner/ConfidentialitateTest.kt`
- Modify: `docs/rezultate-testare-dispozitive.md`

- [ ] **Step 1: Write the test**

Creează `app/src/test/java/com/medplanner/ConfidentialitateTest.kt`:

```kotlin
package com.medplanner

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.FormatBackup
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ConfidentialitateTest {

    @Test
    fun `Android nu are voie sa trimita singur baza de date in cloud`() {
        val info = ApplicationProvider.getApplicationContext<Context>().applicationInfo

        // Cu allowBackup="true", Android urca automat baza cu date medicale in
        // Google Drive-ul contului, fara o decizie explicita a utilizatorului.
        // Exportul manual tine decizia la om.
        assertThat(info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP).isEqualTo(0)
    }

    @Test
    fun `versiunea arhivei o urmeaza pe cea a bazei de date`() {
        // Cand se ridica versiunea bazei, se ridica si a arhivei — altfel un
        // backup vechi se citeste intr-o schema care nu-l mai poate primi.
        assertThat(FormatBackup.VERSIUNE_CURENTA).isEqualTo(1)
    }
}
```

- [ ] **Step 2: Rulează suita întreagă, de la zero**

```bash
gradlew.bat :app:testDebugUnitTest --rerun-tasks
```

Expected: PASS, toate testele.

- [ ] **Step 3: Adaugă probele manuale**

În `docs/rezultate-testare-dispozitive.md`, adaugă o secțiune „Faza 2" cu trei probe care nu se pot automatiza:

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| B1 | Backup pe stocare reală | Setări → salvează → deschide fișierul cu un manager de fișiere, verifică că e un `.zip` care conține `date.json` | |
| B2 | Restaurare pe telefon curat | Dezinstalează, reinstalează, restaurează arhiva, verifică că ecranul Azi arată aceleași doze | |
| B3 | Alarma după restaurare | După restaurare, Sănătatea alarmelor arată un eveniment `armata · restaurare` | |

- [ ] **Step 4: Commit**

```bash
git add app/src/test/java/com/medplanner/ConfidentialitateTest.kt docs/rezultate-testare-dispozitive.md
git commit -m "test: confidentialitatea backup-ului si probele manuale ale fazei 2"
```

---

## Verificare finală, înainte de merge

- [ ] `gradlew.bat :app:testDebugUnitTest --rerun-tasks` — verde
- [ ] `gradlew.bat :app:assembleDebug` — se construiește
- [ ] Fila Istoric: schimbă persoana și intervalul, verifică statisticile
- [ ] Fișa unei persoane → „Vezi istoricul" → săgeata de înapoi funcționează
- [ ] Salvează o arhivă, șterge un tratament, restaurează, verifică că a revenit
- [ ] Sănătatea alarmelor arată `armata · restaurare` după restaurare
- [ ] `InvariantAlarmaTest` — verde (restaurarea nu ocolește motorul)

## Ce rămâne conștient în afara acestei faze

- **Backup automat săptămânal.** Specificația îl marchează opțional. Un URI persistat plus WorkManager e o funcționalitate în sine, cu propriile moduri de eșec — se adaugă la cerere.
- **Fuziunea a două arhive.** Exclusă din v1: fără sincronizare reală produce dubluri și doze fantomă.
- **Pozele din arhivă.** Folderul intră gol de acum; conținutul apare în faza 4, când există poze.
- **Raportul PDF pentru medic.** Faza 4. Istoricul construit aici e sursa lui de date.
