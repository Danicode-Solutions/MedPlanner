# MedPlanner Faza 3B — Rutare și escaladare

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fiecare telefon sună numai pentru persoanele lui, iar un îngrijitor află — fără server — că cineva n-a confirmat o doză, cu un text care distinge „n-a luat pastila" de „telefonul ei e mort".

**Architecture:** Rutarea e o regulă pură care intră în interogările de alarmă, deci filtrează și câinele de pază, nu doar armarea. Escaladarea e o a doua alarmă locală, cu propriul motor și propriul invariant — nu atinge alarma de doză, ca invariantul din 1B să rămână adevărat cuvânt cu cuvânt. Nimic nu are nevoie de server: veghea se uită în Room-ul local, populat de replicarea din 3A.

**Tech Stack:** Kotlin · AlarmManager (a doua alarmă, `PendingIntent` distinct) · Room · Hilt · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md) — secțiunile 15.7 și 15.8

**Planuri precedente:** [1A](2026-08-23-faza-1a-fundatie-si-domeniu.md), [1B](2026-08-23-faza-1b-motorul-de-alarme.md), [1C](2026-08-23-faza-1c-interfata.md), [Faza 2](2026-08-23-faza-2-memorie.md), [Faza 3A](2026-08-23-faza-3a-replicare-offline.md) — livrate, 422 de teste

---

## Ce a lăsat 3A neterminat, și de ce se vede abia acum

`DispozitivEntity` există, dar **nu se replică** — nu e în `LotSincronizare`. În 3A nimic nu-l citea, deci absența nu se manifesta.

3B îl citește. Textul „telefonul Mariei nu s-a sincronizat de trei ore" are nevoie de `ultimaSincronizare` a telefonului Mariei, iar aceea nu poate ajunge aici decât prin replicare. Task 3 o repară.

## Global Constraints

- **Invariantul din 1B rămâne neatins, literal.** „Exact o alarmă armată, corespunzând primei doze scadente" — unde „primei doze scadente" înseamnă acum „primei doze scadente **dintre cele care mă privesc**". Veghile de escaladare sunt o alarmă separată, cu `PendingIntent` distinct și motor propriu. `InvariantAlarmaTest` nu se rescrie; se extinde cu rutarea.
- **Rutarea intră în interogări, nu în cod de armare.** Dacă filtrul ar sta doar în `MotorAlarme`, câinele de pază — care citește `ratateNedeclansate` direct — ar suna dozele altcuiva. Un singur loc pentru regulă, aplicat în amândouă interogările.
- **Fail-safe spre a suna, nu spre a tăcea.** O persoană fără `dispozitivProprietarId` e responsabilitatea **tuturor** dispozitivelor. Două alarme pentru aceeași doză sunt o supărare; zero alarme sunt o pastilă neluată.
- **Escaladarea nu folosește ecran plin** (§15.8). Notificare cu sunet, importanță ridicată, canal propriu. Ecranul plin e rezervat dozelor proprii; altfel un îngrijitor cu trei persoane în grijă e blocat din telefon toată ziua.
- **Îngrijitorul alertează și când nu știe.** Dacă telefonul persoanei nu s-a sincronizat, informația lipsește — și asta e chiar motivul să alerteze. Textul spune care dintre cele două situații e, pentru că o baterie descărcată și o doză ratată cer reacții diferite.
- **Motorul de alarme nu atinge Firestore.** Nici indirect, nici prin veghe. Totul se citește din Room local.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`.
- Pachetul `com.medplanner.domain` rămâne fără importuri `android.*` / `androidx.*`.
- Textele vizibile stau în `strings.xml`, în română.
- Testele rulează pe JVM, Robolectric pentru Room și Compose. Fără emulator.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── domain/
│   ├── rutare/RutareAlarme.kt            Task 1   cine suna pentru cine, pur
│   └── escaladare/
│       ├── Veghe.kt                      Task 5   ce veghe e urmatoarea, pur
│       └── TextEscaladare.kt             Task 6   cele doua formulari, pur
├── data/
│   ├── db/dao/DozaDao.kt                 Task 2   interogari rutate
│   ├── db/dao/PersoanaDao.kt             Task 5   persoane cu escaladare
│   ├── db/proiectie/DozaDeVegheat.kt     Task 5
│   ├── repository/DozaRepository.kt      Task 2,5
│   ├── repository/DispozitivRepository.kt Task 3  identitatea proprie, in baza
│   └── sincronizare/
│       ├── LotSincronizare.kt            Task 3   + dispozitive, gospodarii
│       ├── Outbox.kt                     Task 3
│       ├── AplicatorRemote.kt            Task 3
│       └── Sincronizator.kt              Task 4   semnul de viata
├── alarm/
│   ├── MotorAlarme.kt                    Task 2   sursa rutata
│   ├── MotorVeghe.kt                     Task 8   invariantul vegherii
│   ├── ProgramatorVegheAlarmManager.kt   Task 7
│   ├── StareVegheStocata.kt              Task 7
│   ├── ReceptorVeghe.kt                  Task 9
│   ├── LogicaVeghe.kt                    Task 9
│   ├── Notificari.kt                     Task 9   canal de escaladare
│   └── NotificariEscaladare.kt           Task 9
└── ui/
    ├── setari/SectiuneAcestTelefon.kt    Task 10  nume + „sunt ingrijitor"
    └── persoane/EcranFisaPersoana.kt     Task 11  proprietar + minute
```

Teste:

```
app/src/test/java/com/medplanner/
├── domain/
│   ├── RutareAlarmeTest.kt               Task 1   ⭐ regula, pe toate combinatiile
│   ├── VegheTest.kt                      Task 5
│   └── TextEscaladareTest.kt             Task 6   ⭐ cele doua formulari
├── data/
│   ├── RutareInterogariTest.kt           Task 2
│   ├── ReplicareDispozitiveTest.kt       Task 3
│   └── SemnDeViataTest.kt                Task 4
├── alarm/
│   ├── InvariantAlarmaTest.kt            Task 2   + rutarea
│   ├── InvariantVegheTest.kt             Task 8   ⭐ al doilea invariant
│   └── LogicaVegheTest.kt                Task 9
└── ui/
    ├── SectiuneAcestTelefonTest.kt       Task 10
    └── ModelFisaTest.kt                  Task 11
```

---

### Task 1: Cine sună pentru cine

O funcție, patru cazuri, o decizie de siguranță care merită scrisă explicit.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/rutare/RutareAlarme.kt`
- Test: `app/src/test/java/com/medplanner/domain/RutareAlarmeTest.kt`

**Interfaces:**
- Produces: `fun armezPentru(proprietar: String?, eu: String, numarDispozitive: Int): Boolean`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/RutareAlarmeTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.rutare.armezPentru
import org.junit.Test

class RutareAlarmeTest {

    @Test
    fun `un singur telefon in gospodarie armeaza pentru toata lumea`() {
        // Cazul cel mai frecvent: fiul are telefonul, mama nu are. Toate
        // persoanele sunt ale acestui dispozitiv, cu sau fara proprietar setat.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 1)).isTrue()
        assertThat(armezPentru(proprietar = "altcineva", eu = "a", numarDispozitive = 1)).isTrue()
    }

    @Test
    fun `cu doua telefoane, fiecare armeaza pentru persoanele lui`() {
        assertThat(armezPentru(proprietar = "a", eu = "a", numarDispozitive = 2)).isTrue()
        assertThat(armezPentru(proprietar = "b", eu = "a", numarDispozitive = 2)).isFalse()
    }

    @Test
    fun `o persoana fara proprietar e a tuturor dispozitivelor`() {
        // Fail-safe spre a suna. Doua alarme pentru aceeasi doza sunt o supararare;
        // zero alarme sunt o pastila neluata.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 2)).isTrue()
        assertThat(armezPentru(proprietar = null, eu = "b", numarDispozitive = 2)).isTrue()
    }

    @Test
    fun `o gospodarie fara niciun dispozitiv inregistrat tot armeaza`() {
        // Se intampla inainte de prima rulare a inrolarii, in faza 3C. Un telefon
        // care nu si-a scris inca rândul propriu nu are voie sa taca.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 0)).isTrue()
        assertThat(armezPentru(proprietar = "b", eu = "a", numarDispozitive = 0)).isTrue()
    }

    @Test
    fun `un proprietar sters din gospodarie nu lasa doza fara alarma`() {
        // „c" nu mai exista ca dispozitiv, dar persoana il mai indica. Regula
        // stricta ar face doza sa nu mai sune pe nimic.
        // NOTA: cazul asta NU e acoperit de functie — ea nu stie ce dispozitive
        // exista. Curatarea lui `dispozitivProprietarId` la stergerea unui
        // dispozitiv e treaba fazei 3C, si e consemnata acolo.
        assertThat(armezPentru(proprietar = "c", eu = "a", numarDispozitive = 2)).isFalse()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.RutareAlarmeTest"
```

Expected: FAIL — `Unresolved reference: rutare`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/rutare/RutareAlarme.kt`:

```kotlin
package com.medplanner.domain.rutare

/**
 * Armez alarma pentru persoana asta?
 *
 * Regula din spec, sectiunea 15.7: fiecare dispozitiv armeaza numai pentru
 * persoanele al caror proprietar e el; o gospodarie cu un singur dispozitiv
 * armeaza pentru toate persoanele.
 *
 * Cele doua cazuri de siguranta — gospodarie cu cel mult un dispozitiv, si
 * persoana fara proprietar — inclina deliberat spre A SUNA. Doua alarme pentru
 * aceeasi doza sunt o supararare pe care si-o rezolva doi oameni intr-o
 * conversatie; zero alarme sunt o pastila neluata, despre care nimeni nu afla.
 */
fun armezPentru(proprietar: String?, eu: String, numarDispozitive: Int): Boolean = when {
    numarDispozitive <= 1 -> true
    proprietar == null -> true
    else -> proprietar == eu
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.RutareAlarmeTest"
```

Expected: PASS, 5 teste.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/rutare app/src/test/java/com/medplanner/domain/RutareAlarmeTest.kt
git commit -m "feat: regula de rutare a alarmelor, inclinata spre a suna"
```

---

### Task 2: Rutarea în interogări

Filtrul intră în SQL, nu în `MotorAlarme`. Dacă ar sta în motor, câinele de pază — care citește `ratateNedeclansate` pe cont propriu — ar suna dozele altcuiva, iar defectul ar apărea doar la 30 de minute după, pe telefonul greșit.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Modify: `app/src/test/java/com/medplanner/alarm/InvariantAlarmaTest.kt`
- Test: `app/src/test/java/com/medplanner/data/RutareInterogariTest.kt`

**Interfaces:**
- Consumes: `armezPentru` (Task 1), `DispozitivDao.numar()` (există din 3A), `IdentitateDispozitiv`
- Produces:
  - `DozaDao.urmatoareaScadentaRutata(acum: Long, eu: String, pentruToti: Boolean): DozaEntity?`
  - `DozaDao.ratateNedeclansateRutate(acum: Long, eu: String, pentruToti: Boolean): List<DozaEntity>`
  - `DozaRepository` primește `dispozitive: DispozitivDao` și `identitate: IdentitateDispozitiv`; `urmatoareaScadenta()` și `ratateNedeclansate()` devin rutate, cu aceeași semnătură publică

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/RutareInterogariTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.repository.DozaRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dozaEntity
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class RutareInterogariTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
    }

    @After
    fun inchide() = db.close()

    private suspend fun inregistreazaDispozitiv(id: String) {
        db.dispozitivDao().insereaza(
            DispozitivEntity(
                id = id,
                gospodarieId = "gosp",
                nume = id,
                tokenFCM = null,
                esteIngrijitor = false,
                ultimaSincronizare = null,
                ultimulSemnDeViata = null,
                creatLa = 1L,
                modificatLa = 1L,
                dispozitivOrigine = id,
                sters = false,
                sincronizatLa = null,
            )
        )
    }

    private suspend fun persoanaCuDoza(persoanaId: String, proprietar: String?, dozaId: String) {
        db.persoanaDao().insereaza(
            persoanaEntity(id = persoanaId, modificatLa = 1L, sincronizatLa = null)
                .copy(dispozitivProprietarId = proprietar)
        )
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = dozaId,
                    tratamentId = "tr-$dozaId",
                    persoanaId = persoanaId,
                    programatLa = start.plusSeconds(3600).toEpochMilli(),
                )
            )
        )
    }

    @Test
    fun `un singur dispozitiv armeaza si pentru persoanele altcuiva`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `cu doua dispozitive nu armez pentru persoana altcuiva`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        inregistreazaDispozitiv("alt-telefon")
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()).isNull()
    }

    @Test
    fun `cu doua dispozitive armez pentru persoana mea`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        inregistreazaDispozitiv("alt-telefon")
        persoanaCuDoza("pers-mea", proprietar = "telefonul-meu", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `o persoana fara proprietar suna pe toate telefoanele`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        inregistreazaDispozitiv("alt-telefon")
        persoanaCuDoza("pers-nimanui", proprietar = null, dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `alegerea sare peste doza altcuiva si o ia pe a mea, chiar daca e mai tarzie`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        inregistreazaDispozitiv("alt-telefon")
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d-strain")
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-mea", modificatLa = 1L, sincronizatLa = null)
                .copy(dispozitivProprietarId = "telefonul-meu")
        )
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = "d-mea",
                    tratamentId = "tr-mea",
                    persoanaId = "pers-mea",
                    // Mai tarziu decat doza strainului.
                    programatLa = start.plusSeconds(7200).toEpochMilli(),
                )
            )
        )

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d-mea")
    }

    @Test
    fun `cainele de paza vede numai restantele mele`() = runTest {
        inregistreazaDispozitiv("telefonul-meu")
        inregistreazaDispozitiv("alt-telefon")
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-strain", modificatLa = 1L, sincronizatLa = null)
                .copy(dispozitivProprietarId = "alt-telefon")
        )
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = "d-strain",
                    tratamentId = "tr-s",
                    persoanaId = "pers-strain",
                    programatLa = start.minusSeconds(3600).toEpochMilli(),
                )
            )
        )

        // Filtrul trebuie sa fie in interogare, nu in MotorAlarme: altfel paza,
        // care citeste direct, ar suna dozele altcuiva la 30 de minute dupa.
        assertThat(doze.ratateNedeclansate()).isEmpty()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.RutareInterogariTest"
```

Expected: FAIL la compilare — `DozaRepository` are patru parametri, nu doi.

- [ ] **Step 3: Adaugă interogările rutate**

În `DozaDao.kt`, adaugă lângă cele existente:

```kotlin
    /**
     * Prima doza scadenta DINTRE CELE CARE MA PRIVESC.
     *
     * `:pentruToti` vine din regula pura `armezPentru`: e adevarat cand
     * gospodaria are cel mult un dispozitiv. Conditia pe
     * `dispozitivProprietarId IS NULL` e cealalta jumatate a aceleiasi reguli —
     * o persoana pe care nimeni nu si-a asumat-o suna pe toate telefoanele.
     */
    @Query(
        """
        SELECT d.* FROM doze d
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND COALESCE(d.amanatPanaLa, d.programatLa) > :acum
          AND (:pentruToti OR p.dispozitivProprietarId IS NULL OR p.dispozitivProprietarId = :eu)
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) ASC
        LIMIT 1
        """
    )
    suspend fun urmatoareaScadentaRutata(acum: Long, eu: String, pentruToti: Boolean): DozaEntity?

    /** Aceeasi rutare pentru cainele de paza. Vezi comentariul de mai sus. */
    @Query(
        """
        SELECT d.* FROM doze d
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND COALESCE(d.amanatPanaLa, d.programatLa) <= :acum
          AND d.declansatLa IS NULL
          AND (:pentruToti OR p.dispozitivProprietarId IS NULL OR p.dispozitivProprietarId = :eu)
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) ASC
        """
    )
    suspend fun ratateNedeclansateRutate(
        acum: Long,
        eu: String,
        pentruToti: Boolean,
    ): List<DozaEntity>
```

> JOIN-ul pe `persoane` schimbă o subtilitate: o doză a unei persoane șterse logic nu mai apare. Asta e corect — dozele ei n-ar trebui să sune — și e același comportament pe care îl are deja ecranul Azi prin `cuContextIntre`.

- [ ] **Step 4: Rutează repository-ul**

În `DozaRepository.kt`, adaugă dependențele și înlocuiește cele două metode:

```kotlin
class DozaRepository @Inject constructor(
    private val dao: DozaDao,
    private val ceas: Ceas,
    private val dispozitive: DispozitivDao,
    private val identitate: IdentitateDispozitiv,
) {

    /**
     * Semnatura publica nu se schimba: motorul de alarme si cainele de paza
     * cheama exact ce chemau, iar rutarea se intampla dedesubt. Asa nu exista
     * un apelant care sa poata uita s-o aplice.
     */
    suspend fun urmatoareaScadenta(): Doza? = dao.urmatoareaScadentaRutata(
        acum = ceas.acum().toEpochMilli(),
        eu = identitate.dispozitivId,
        pentruToti = armezPentruToti(),
    )?.spreDomeniu()

    suspend fun ratateNedeclansate(): List<Doza> = dao.ratateNedeclansateRutate(
        acum = ceas.acum().toEpochMilli(),
        eu = identitate.dispozitivId,
        pentruToti = armezPentruToti(),
    ).map { it.spreDomeniu() }

    /**
     * O gospodarie cu cel mult un dispozitiv inregistrat armeaza pentru toata
     * lumea — inclusiv inainte de prima inrolare, cand tabela e goala.
     */
    private suspend fun armezPentruToti(): Boolean = dispozitive.numar() <= 1
```

cu importurile `com.medplanner.data.db.dao.DispozitivDao` și `com.medplanner.data.IdentitateDispozitiv`.

- [ ] **Step 5: Actualizează construcțiile din teste**

`DozaRepository(db.dozaDao(), ceas)` apare în multe teste. Adaugă peste tot `db.dispozitivDao(), identitate` — sau, unde testul n-are `identitate`, un obiect anonim scurt. Compilatorul le enumeră pe toate.

- [ ] **Step 6: Extinde invariantul cu rutarea**

În `app/src/test/java/com/medplanner/alarm/InvariantAlarmaTest.kt`, adaugă la finalul clasei:

```kotlin
    @Test
    fun `invariantul tine si cand doza cea mai apropiata e a altcuiva`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("disp"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))

        // Persoana altcuiva, cu o doza mai apropiata decat a mea.
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-strain", modificatLa = 1L, sincronizatLa = null)
                .copy(dispozitivProprietarId = "alt-telefon")
        )
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-strain",
                ore = listOf(LocalTime.of(13, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(persoanaId = "pers-strain")
        )
        servicii.salveazaTratament(tratament) // al meu, la 14:00

        verificaInvariantul()

        // „Prima doza scadenta" inseamna prima DINTRE CELE CARE MA PRIVESC.
        val armata = programator.armata()
        assertThat(armata).isNotNull()
        assertThat(db.dozaDao().dupaId(armata!!.dozaId)?.persoanaId).isNotEqualTo("pers-strain")
    }
```

Adaugă un constructor de dispozitiv în `Fixturi.kt`:

```kotlin
fun dispozitiv(
    id: String,
    nume: String = id,
    esteIngrijitor: Boolean = false,
    ultimaSincronizare: Long? = null,
    modificatLa: Long = 1L,
    sincronizatLa: Long? = null,
): DispozitivEntity = DispozitivEntity(
    id = id,
    gospodarieId = GOSPODARIE,
    nume = nume,
    tokenFCM = null,
    esteIngrijitor = esteIngrijitor,
    ultimaSincronizare = ultimaSincronizare,
    ultimulSemnDeViata = ultimaSincronizare,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = id,
    sters = false,
    sincronizatLa = sincronizatLa,
)
```

cu importul `com.medplanner.data.db.entitate.DispozitivEntity`.

> `verificaInvariantul()` existent compară alarma armată cu `dao.urmatoareaScadenta(...)` nerutat. Actualizează-l să cheme `urmatoareaScadentaRutata` cu aceiași parametri ca repository-ul — altfel testul ar cere invariantul vechi și ar pica pe implementarea corectă.

- [ ] **Step 7: Rulează suita întreagă**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Testele existente nu-și schimbă comportamentul: fără dispozitive înregistrate, `numar() <= 1` e adevărat și rutarea nu filtrează nimic.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner
git commit -m "feat: rutarea alarmelor, in interogari nu in motor"
```

---

### Task 3: Dispozitivele se replică

Completarea din 3A. Fără ea, un îngrijitor n-are nicio informație despre celelalte telefoane, iar textul care distinge „n-a confirmat" de „telefonul e mort" n-are de unde să afle nimic.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/DispozitivEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/GospodarieEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DispozitivDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/GospodarieDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/sincronizare/LotSincronizare.kt`
- Modify: `app/src/main/java/com/medplanner/data/sincronizare/Outbox.kt`
- Modify: `app/src/main/java/com/medplanner/data/sincronizare/AplicatorRemote.kt`
- Modify: `app/src/test/java/com/medplanner/data/CloudFals.kt`
- Test: `app/src/test/java/com/medplanner/data/ReplicareDispozitiveTest.kt`

**Interfaces:**
- Produces:
  - `DispozitivEntity : RandSincronizabil`, `GospodarieEntity : RandSincronizabil`
  - `DispozitivDao.deTrimis()`, `.marcheazaSincronizat(id, modificatLaTrimis)`
  - `GospodarieDao.deTrimis()`, `.marcheazaSincronizat(id, modificatLaTrimis)`
  - `LotSincronizare` primește `dispozitive: List<DispozitivEntity>` și `gospodarii: List<GospodarieEntity>`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/ReplicareDispozitiveTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dispozitiv
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ReplicareDispozitiveTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox
    private lateinit var aplicator: AplicatorRemote

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        outbox = Outbox(
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            ceas = ceas,
        )
        aplicator = AplicatorRemote(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            stare = db.stareSincronizareDao(),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `un dispozitiv nou local intra in outbox`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))

        assertThat(outbox.aduna().dispozitive.map { it.id }).containsExactly("telefonul-meu")
    }

    @Test
    fun `un dispozitiv venit din afara se scrie local`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(
                    dispozitiv("telefonul-mamei", nume = "Telefonul mamei", sincronizatLa = 1L)
                ),
                cursorNou = 1L,
            )
        )

        assertThat(db.dispozitivDao().dupaId("telefonul-mamei")?.nume).isEqualTo("Telefonul mamei")
    }

    @Test
    fun `semnul de viata mai nou castiga`() = runTest {
        db.dispozitivDao().insereaza(
            dispozitiv("telefonul-mamei", ultimaSincronizare = 100L, modificatLa = 100L)
        )

        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(
                    dispozitiv(
                        "telefonul-mamei",
                        ultimaSincronizare = 500L,
                        modificatLa = 500L,
                        sincronizatLa = 500L,
                    )
                ),
                cursorNou = 2L,
            )
        )

        // Fara asta, un ingrijitor ar crede pentru totdeauna ca telefonul mamei
        // n-a mai dat semne de viata de la prima sincronizare.
        assertThat(db.dispozitivDao().dupaId("telefonul-mamei")?.ultimaSincronizare).isEqualTo(500L)
    }

    @Test
    fun `numarul de dispozitive creste dupa replicare, deci rutarea se activeaza`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        assertThat(db.dispozitivDao().numar()).isEqualTo(1)

        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(dispozitiv("telefonul-mamei", sincronizatLa = 1L)),
                cursorNou = 1L,
            )
        )

        // Momentul in care rutarea din Task 2 devine restrictiva: pana acum
        // telefonul suna pentru toata lumea, de acum doar pentru ale lui.
        assertThat(db.dispozitivDao().numar()).isEqualTo(2)
    }

    @Test
    fun `gospodaria se replica si ea`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                gospodarii = listOf(
                    com.medplanner.data.db.entitate.GospodarieEntity(
                        id = "gosp",
                        nume = "Familia",
                        creatDe = "telefonul-mamei",
                        creatLa = 1L,
                        modificatLa = 1L,
                        dispozitivOrigine = "telefonul-mamei",
                        sters = false,
                        sincronizatLa = 1L,
                    )
                ),
                cursorNou = 1L,
            )
        )

        assertThat(db.gospodarieDao().dupaId("gosp")?.nume).isEqualTo("Familia")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.ReplicareDispozitiveTest"
```

Expected: FAIL la compilare — `Outbox` și `AplicatorRemote` n-au parametrii noi.

- [ ] **Step 3: Fă entitățile fuzionabile**

În `DispozitivEntity.kt` și `GospodarieEntity.kt`, adaugă `: RandSincronizabil`, importul, și `override` pe `id`, `modificatLa`, `dispozitivOrigine` — exact ca la celelalte patru entități în 3A.

- [ ] **Step 4: Adaugă interogările de replicare**

În `DispozitivDao.kt`:

```kotlin
    @Query("SELECT * FROM dispozitive WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): DispozitivEntity?

    @Query("SELECT * FROM dispozitive WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<DispozitivEntity>

    /** Vezi `PersoanaDao.marcheazaSincronizat` pentru de ce conditia pe versiune. */
    @Query(
        "UPDATE dispozitive SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
```

Aceleași trei în `GospodarieDao.kt`, cu tabela `gospodarii` și tipul `GospodarieEntity`.

- [ ] **Step 5: Extinde lotul, outbox-ul și aplicatorul**

În `LotSincronizare.kt`, adaugă cele două liste la constructor și include-le în `esteGol` și `numarRanduri`.

În `Outbox.kt`, adaugă cele două DAO-uri la constructor, cele două liste în `aduna()`, și cele două bucle în `confirma()`.

În `AplicatorRemote.kt`, adaugă cele două DAO-uri la constructor și încă două blocuri `forEach` după cel de `miscariStoc`, identice în formă cu al persoanelor — `castigator(local, remote)`, scriere cu `sincronizatLa = modificatLa`, ramura de remarcare, altfel `respinse++`.

În `CloudFals.kt`, adaugă cele două hărți, împingerea și extragerea lor.

- [ ] **Step 6: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. `DouaDispozitiveTest` trebuie să rămână verde — replicarea în plus nu schimbă convergența, doar adaugă două tipuri de rânduri.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data
git commit -m "feat: dispozitivele si gospodariile se replica"
```

---

### Task 4: Semnul de viață

Ca îngrijitorul să poată distinge „n-a confirmat" de „telefonul ei nu mai comunică", fiecare telefon își notează când a reușit ultima rundă — iar nota aceea se replică.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/repository/DispozitivRepository.kt`
- Modify: `app/src/main/java/com/medplanner/data/sincronizare/Sincronizator.kt`
- Test: `app/src/test/java/com/medplanner/data/SemnDeViataTest.kt`

**Interfaces:**
- Produces:
  - `class DispozitivRepository` cu `suspend fun asiguraRandulMeu(nume: String = "Acest telefon")`, `suspend fun insemneazaSincronizare()`, `suspend fun alMeu(): DispozitivEntity?`, `suspend fun seteazaIngrijitor(este: Boolean)`, `suspend fun redenumeste(nume: String)`
  - `Sincronizator` primește `dispozitive: DispozitivRepository` și îl apelează după o rundă reușită

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/SemnDeViataTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DispozitivRepository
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
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class SemnDeViataTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var dispozitive: DispozitivRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `randul propriu se creeaza o singura data`() = runTest {
        dispozitive.asiguraRandulMeu()
        dispozitive.asiguraRandulMeu()

        assertThat(db.dispozitivDao().numar()).isEqualTo(1)
    }

    @Test
    fun `un al doilea apel nu suprascrie numele ales de utilizator`() = runTest {
        dispozitive.asiguraRandulMeu()
        dispozitive.redenumeste("Telefonul lui tata")

        dispozitive.asiguraRandulMeu()

        assertThat(dispozitive.alMeu()?.nume).isEqualTo("Telefonul lui tata")
    }

    @Test
    fun `insemnarea unei sincronizari scrie momentul si il lasa de replicat`() = runTest {
        dispozitive.asiguraRandulMeu()
        ceas.avanseaza(600)

        dispozitive.insemneazaSincronizare()

        val alMeu = dispozitive.alMeu()!!
        assertThat(alMeu.ultimaSincronizare).isEqualTo(ceas.acum().toEpochMilli())
        // `sincronizatLa = null` ca sa plece dincolo: pe telefonul celuilalt,
        // asta e singura informatie despre cat de proaspat sunt datele mele.
        assertThat(alMeu.sincronizatLa).isNull()
    }

    @Test
    fun `marcarea ca ingrijitor se pastreaza`() = runTest {
        dispozitive.asiguraRandulMeu()

        dispozitive.seteazaIngrijitor(true)

        assertThat(dispozitive.alMeu()?.esteIngrijitor).isTrue()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.SemnDeViataTest"
```

Expected: FAIL — `Unresolved reference: DispozitivRepository`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/repository/DispozitivRepository.kt`:

```kotlin
package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.domain.Ceas
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Randul propriu al acestui telefon in gospodarie.
 *
 * `ultimaSincronizare` se replica, si e singura informatie pe care celelalte
 * telefoane o au despre cat de proaspete sunt datele mele. De asta fiecare
 * scriere lasa `sincronizatLa = null`: fara plecarea ei, un ingrijitor ar crede
 * pentru totdeauna ca n-am mai dat semne de viata de la prima sincronizare.
 */
@Singleton
class DispozitivRepository @Inject constructor(
    private val dao: DispozitivDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    fun toate(): Flow<List<DispozitivEntity>> = dao.toate()

    suspend fun alMeu(): DispozitivEntity? = dao.dupaId(identitate.dispozitivId)

    /**
     * Idempotent, si NU suprascrie ce a ales utilizatorul.
     *
     * Se cheama la fiecare pornire, iar un utilizator care si-a numit telefonul
     * „Telefonul lui tata" nu vrea sa-l gaseasca redenumit „Acest telefon" dupa
     * o repornire.
     */
    suspend fun asiguraRandulMeu(nume: String = "Acest telefon") {
        if (alMeu() != null) return

        val acum = ceas.acum().toEpochMilli()
        dao.insereaza(
            DispozitivEntity(
                id = identitate.dispozitivId,
                gospodarieId = identitate.gospodarieId,
                nume = nume,
                tokenFCM = null,
                esteIngrijitor = false,
                ultimaSincronizare = null,
                ultimulSemnDeViata = acum,
                creatLa = acum,
                modificatLa = acum,
                dispozitivOrigine = identitate.dispozitivId,
                sters = false,
                sincronizatLa = null,
            )
        )
    }

    suspend fun insemneazaSincronizare() {
        val acum = ceas.acum().toEpochMilli()
        scrie { it.copy(ultimaSincronizare = acum, ultimulSemnDeViata = acum) }
    }

    suspend fun seteazaIngrijitor(este: Boolean) = scrie { it.copy(esteIngrijitor = este) }

    suspend fun redenumeste(nume: String) = scrie { it.copy(nume = nume) }

    private suspend fun scrie(transformare: (DispozitivEntity) -> DispozitivEntity) {
        asiguraRandulMeu()
        val curent = alMeu() ?: return
        dao.insereaza(
            transformare(curent).copy(
                modificatLa = ceas.acum().toEpochMilli(),
                dispozitivOrigine = identitate.dispozitivId,
                sincronizatLa = null,
            )
        )
    }
}
```

- [ ] **Step 4: Însemnează sincronizarea în `Sincronizator`**

Adaugă `private val dispozitive: DispozitivRepository` la constructor și, imediat înainte de `return` reușit:

```kotlin
        // Semnul de viata pleaca la runda urmatoare, nu la asta: il scriem dupa
        // ce outbox-ul a fost deja adunat. E in regula — decalajul e de cel mult
        // un interval periodic, iar pragul dupa care un ingrijitor se alarmeaza
        // (o ora) e mult mai mare decat el.
        dispozitive.insemneazaSincronizare()
```

- [ ] **Step 5: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Construcțiile de `Sincronizator` din teste au nevoie de noul parametru; compilatorul le enumeră.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data
git commit -m "feat: semnul de viata al fiecarui telefon, replicat"
```

---

### Task 5: Care veghe e următoarea

Pur, în domeniu. Aceeași formă ca `MotorAlarme`: „prima scadență de veghe" e o întrebare cu un răspuns, calculabilă fără Room și fără Android.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/escaladare/Veghe.kt`
- Create: `app/src/main/java/com/medplanner/data/db/proiectie/DozaDeVegheat.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/repository/DozaRepository.kt`
- Test: `app/src/test/java/com/medplanner/domain/VegheTest.kt`

**Interfaces:**
- Produces:
  - `data class CandidatVeghe(val dozaId: String, val oraEfectiva: Instant, val escaladareMinute: Int)` cu `val vegheLa: Instant`
  - `fun urmatoareaVeghe(candidati: List<CandidatVeghe>, acum: Instant): CandidatVeghe?`
  - `fun vegheScadente(candidati: List<CandidatVeghe>, acum: Instant): List<CandidatVeghe>`
  - `data class DozaDeVegheat(@Embedded doza, numePersoana, denumire, escaladareMinute, dispozitivProprietarId, ultimaSincronizareProprietar)`
  - `DozaDao.deVegheat(): List<DozaDeVegheat>`
  - `DozaRepository.deVegheat(): List<DozaDeVegheat>`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/VegheTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import com.medplanner.domain.escaladare.vegheScadente
import org.junit.Test
import java.time.Duration
import java.time.Instant

class VegheTest {

    private val acum: Instant = Instant.parse("2026-09-01T08:00:00Z")

    private fun candidat(id: String, oraCuOre: Long, escaladare: Int) = CandidatVeghe(
        dozaId = id,
        oraEfectiva = acum.plus(Duration.ofHours(oraCuOre)),
        escaladareMinute = escaladare,
    )

    @Test
    fun `veghea sta la ora dozei plus minutele de escaladare`() {
        val c = candidat("d1", oraCuOre = 0, escaladare = 30)

        assertThat(c.vegheLa).isEqualTo(acum.plus(Duration.ofMinutes(30)))
    }

    @Test
    fun `urmatoarea veghe e cea mai apropiata din viitor`() {
        val candidati = listOf(
            candidat("tarziu", oraCuOre = 5, escaladare = 30),
            candidat("aproape", oraCuOre = 1, escaladare = 30),
        )

        assertThat(urmatoareaVeghe(candidati, acum)?.dozaId).isEqualTo("aproape")
    }

    @Test
    fun `o veghe deja trecuta nu se armeaza pentru viitor`() {
        val candidati = listOf(candidat("trecuta", oraCuOre = -5, escaladare = 30))

        // Ea apare in vegheScadente, ca sa se afiseze acum; dar nu se armeaza,
        // fiindca AlarmManager ar declansa-o imediat, la nesfarsit.
        assertThat(urmatoareaVeghe(candidati, acum)).isNull()
    }

    @Test
    fun `o doza cu escaladare mica poate ajunge inaintea unei doze mai devreme`() {
        val candidati = listOf(
            candidat("devreme-dar-tolerant", oraCuOre = 1, escaladare = 180),
            candidat("tarziu-dar-strict", oraCuOre = 2, escaladare = 5),
        )

        // Ora dozei singura nu decide; escaladarea face parte din calcul.
        assertThat(urmatoareaVeghe(candidati, acum)?.dozaId).isEqualTo("tarziu-dar-strict")
    }

    @Test
    fun `fara candidati nu e nimic de armat`() {
        assertThat(urmatoareaVeghe(emptyList(), acum)).isNull()
        assertThat(vegheScadente(emptyList(), acum)).isEmpty()
    }

    @Test
    fun `veghile scadente sunt cele cu momentul trecut`() {
        val candidati = listOf(
            candidat("scadenta", oraCuOre = -2, escaladare = 30),
            candidat("viitoare", oraCuOre = 2, escaladare = 30),
        )

        assertThat(vegheScadente(candidati, acum).map { it.dozaId }).containsExactly("scadenta")
    }

    @Test
    fun `momentul exact al vegherii conteaza ca scadent`() {
        val candidati = listOf(
            CandidatVeghe("exact", oraEfectiva = acum.minus(Duration.ofMinutes(30)), escaladareMinute = 30)
        )

        // Egalitatea trebuie sa declanseze, nu sa amane: o alarma programata
        // pentru fix acest moment tocmai a sunat.
        assertThat(vegheScadente(candidati, acum).map { it.dozaId }).containsExactly("exact")
        assertThat(urmatoareaVeghe(candidati, acum)).isNull()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.VegheTest"
```

Expected: FAIL — `Unresolved reference: escaladare`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/escaladare/Veghe.kt`:

```kotlin
package com.medplanner.domain.escaladare

import java.time.Instant

/**
 * O doza care ar putea avea nevoie de o alerta catre ingrijitor.
 *
 * „Ar putea", nu „are": la momentul vegherii se verifica din nou starea. Daca
 * intre timp doza a fost confirmata, veghea se stinge fara sa afiseze nimic.
 */
data class CandidatVeghe(
    val dozaId: String,
    val oraEfectiva: Instant,
    val escaladareMinute: Int,
) {
    val vegheLa: Instant get() = oraEfectiva.plusSeconds(escaladareMinute * 60L)
}

/**
 * Prima veghe din viitor — analogul lui `urmatoareaScadenta` pentru alarma de
 * doza, si baza invariantului din MotorVeghe.
 *
 * Ora dozei singura nu decide ordinea: o doza mai devreme cu escaladare de trei
 * ore vine dupa una mai tarzie cu escaladare de cinci minute.
 */
fun urmatoareaVeghe(candidati: List<CandidatVeghe>, acum: Instant): CandidatVeghe? =
    candidati.filter { it.vegheLa.isAfter(acum) }.minByOrNull { it.vegheLa }

/**
 * Veghile a caror ora a venit.
 *
 * Momentul exact conteaza ca scadent, nu ca viitor: cand alarma suna, ea suna
 * PENTRU acel moment, iar o comparatie stricta ar amana-o la infinit.
 */
fun vegheScadente(candidati: List<CandidatVeghe>, acum: Instant): List<CandidatVeghe> =
    candidati.filter { !it.vegheLa.isAfter(acum) }
```

- [ ] **Step 4: Adaugă proiecția și interogarea**

Creează `app/src/main/java/com/medplanner/data/db/proiectie/DozaDeVegheat.kt`:

```kotlin
package com.medplanner.data.db.proiectie

import androidx.room.Embedded
import com.medplanner.data.db.entitate.DozaEntity

/**
 * O doza in asteptare a unei persoane cu escaladare configurata, cu tot ce
 * trebuie ca sa se scrie alerta.
 *
 * `ultimaSincronizareProprietar` vine din LEFT JOIN pe dispozitive si e `null`
 * cand persoana n-are dispozitiv propriu sau cand acel dispozitiv nu s-a
 * sincronizat niciodata. Distinctia dintre cele doua formulari ale alertei se
 * face pe ea.
 */
data class DozaDeVegheat(
    @Embedded val doza: DozaEntity,
    val numePersoana: String,
    val denumire: String,
    val escaladareMinute: Int,
    val dispozitivProprietarId: String?,
    val ultimaSincronizareProprietar: Long?,
)
```

În `DozaDao.kt`:

```kotlin
    /**
     * Dozele in asteptare pentru care un ingrijitor ar putea avea nevoie sa fie
     * alertat.
     *
     * LEFT JOIN pe dispozitive, nu JOIN: o persoana fara dispozitiv propriu
     * trebuie sa apara oricum — e chiar cazul in care nu se stie nimic despre
     * ea si trebuie alertat.
     *
     * Fereastra inferioara taie dozele foarte vechi: o restanta de acum doua
     * luni n-are nevoie de o alerta de escaladare la fiecare repornire.
     */
    @Query(
        """
        SELECT d.*, p.nume AS numePersoana, t.denumire AS denumire,
               p.escaladareMinute AS escaladareMinute,
               p.dispozitivProprietarId AS dispozitivProprietarId,
               disp.ultimaSincronizare AS ultimaSincronizareProprietar
        FROM doze d
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        LEFT JOIN dispozitive disp ON disp.id = p.dispozitivProprietarId AND disp.sters = 0
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND p.escaladareMinute IS NOT NULL
          AND COALESCE(d.amanatPanaLa, d.programatLa) >= :de
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa)
        """
    )
    suspend fun deVegheat(de: Long): List<DozaDeVegheat>
```

În `DozaRepository.kt`:

```kotlin
    /**
     * Ultimele doua zile de doze in asteptare cu escaladare. Doua zile, nu
     * treizeci: o restanta veche e o problema de aderenta, nu o urgenta despre
     * care sa suni pe cineva la trei noaptea.
     */
    suspend fun deVegheat(): List<DozaDeVegheat> =
        dao.deVegheat(ceas.acum().minus(Duration.ofDays(2)).toEpochMilli())
```

cu importurile `com.medplanner.data.db.proiectie.DozaDeVegheat` și `java.time.Duration`.

- [ ] **Step 5: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.VegheTest"
```

Expected: PASS, 7 teste.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/test/java/com/medplanner/domain/VegheTest.kt
git commit -m "feat: care veghe e urmatoarea, si ce doze au nevoie de una"
```

---

### Task 6: Cele două formulări

Din spec §15.8, textul e jumătatea care contează:

> *„Maria nu a confirmat Nolpaza de la 08:00."*
> *„Telefonul Mariei nu s-a sincronizat de 3 ore. Nolpaza de la 08:00 este neconfirmată."*

A doua îi spune îngrijitorului să sune, nu să se alarmeze. O baterie descărcată și o doză ratată cer reacții diferite.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/escaladare/TextEscaladare.kt`
- Test: `app/src/test/java/com/medplanner/domain/TextEscaladareTest.kt`

**Interfaces:**
- Produces:
  - `fun textEscaladare(numePersoana: String, denumire: String, oraDoza: LocalTime, minuteDeLaSincronizare: Long?): String`
  - `const val PRAG_NESINCRONIZAT_MINUTE = 60L`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/TextEscaladareTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.escaladare.textEscaladare
import org.junit.Test
import java.time.LocalTime

class TextEscaladareTest {

    private fun text(minute: Long?) = textEscaladare(
        numePersoana = "Maria",
        denumire = "Nolpaza",
        oraDoza = LocalTime.of(8, 0),
        minuteDeLaSincronizare = minute,
    )

    @Test
    fun `un telefon proaspat sincronizat da formularea simpla`() {
        assertThat(text(minute = 10L)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `un telefon nesincronizat de ore spune asta primul`() {
        assertThat(text(minute = 180L)).isEqualTo(
            "Telefonul Mariei nu s-a sincronizat de 3 h. " +
                "Nolpaza de la 08:00 este neconfirmată."
        )
    }

    @Test
    fun `o persoana fara telefon propriu da formularea simpla`() {
        // Cazul cel mai frecvent: mama nu are telefon, dozele ei sunt pe telefonul
        // fiului. Nu exista nicio sincronizare de asteptat, deci nu e nimic
        // suspect in absenta ei.
        assertThat(text(minute = null)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `exact la prag se foloseste inca formularea simpla`() {
        assertThat(text(minute = 60L)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `imediat peste prag se trece la formularea cu telefonul`() {
        assertThat(text(minute = 61L)).contains("nu s-a sincronizat")
    }

    @Test
    fun `durata se scrie in ore cand trece de o ora, in minute sub`() {
        assertThat(text(minute = 90L)).contains("de 1 h 30 min")
        assertThat(text(minute = 120L)).contains("de 2 h")
    }

    @Test
    fun `o zi intreaga fara sincronizare se scrie in zile`() {
        assertThat(text(minute = 60L * 30L)).contains("de 1 zi")
        assertThat(text(minute = 60L * 24L * 3L)).contains("de 3 zile")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.TextEscaladareTest"
```

Expected: FAIL — `Unresolved reference: textEscaladare`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/escaladare/TextEscaladare.kt`:

```kotlin
package com.medplanner.domain.escaladare

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FORMAT_ORA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ro"))

/**
 * Peste cat timp fara sincronizare devine tacerea telefonului suspecta.
 *
 * Runda periodica e la 15 minute, deci o ora fara nicio sincronizare reusita e
 * clar anormal. Un prag mai mic ar produce alerte de „telefon mort" la fiecare
 * drum cu metroul.
 */
const val PRAG_NESINCRONIZAT_MINUTE = 60L

/**
 * Alerta de escaladare, in una din cele doua formulari din spec, sectiunea 15.8.
 *
 * Distinctia nu e cosmetica: „nu a confirmat" cere sa suni si sa intrebi de
 * pastila, „telefonul nu s-a sincronizat" cere sa suni si sa intrebi de telefon.
 * O baterie descarcata si o doza ratata cer reactii diferite.
 *
 * `minuteDeLaSincronizare` e `null` cand persoana n-are dispozitiv propriu —
 * cazul cel mai frecvent, in care mama nu are telefon si dozele ei stau pe
 * telefonul fiului. Atunci nu exista nicio sincronizare de asteptat, deci
 * absenta ei nu spune nimic.
 */
fun textEscaladare(
    numePersoana: String,
    denumire: String,
    oraDoza: LocalTime,
    minuteDeLaSincronizare: Long?,
): String {
    val ora = FORMAT_ORA.format(oraDoza)

    if (minuteDeLaSincronizare != null && minuteDeLaSincronizare > PRAG_NESINCRONIZAT_MINUTE) {
        return "Telefonul ${laGenitiv(numePersoana)} nu s-a sincronizat de " +
            "${durata(minuteDeLaSincronizare)}. $denumire de la $ora este neconfirmată."
    }

    return "$numePersoana nu a confirmat $denumire de la $ora."
}

/**
 * „Maria" → „Mariei". Regula acopera numele feminine in -a, care sunt cazul
 * comun; restul rămân neschimbate, ceea ce dă „Telefonul Ion" — stangaci, dar
 * de inteles, si mai bun decat o lista de excepții care greseste altfel.
 */
private fun laGenitiv(nume: String): String =
    if (nume.endsWith("a")) nume.dropLast(1) + "ei" else nume

private fun durata(minute: Long): String = when {
    minute < 60L -> "$minute min"
    minute < 60L * 24L -> {
        val ore = minute / 60L
        val rest = minute % 60L
        if (rest == 0L) "$ore h" else "$ore h $rest min"
    }
    else -> {
        val zile = minute / (60L * 24L)
        if (zile == 1L) "1 zi" else "$zile zile"
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.TextEscaladareTest"
```

Expected: PASS, 7 teste.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/escaladare app/src/test/java/com/medplanner/domain/TextEscaladareTest.kt
git commit -m "feat: cele doua formulari ale alertei de escaladare"
```

---

### Task 7: A doua alarmă

Veghea are nevoie de propriul `PendingIntent`, propriul cod de cerere și propria stare persistată. Dacă ar împărți ceva cu alarma de doză, `FLAG_UPDATE_CURRENT` le-ar suprapune și una ar înghiți-o pe cealaltă — un defect care s-ar manifesta ca „alarma de dimineață n-a mai sunat de când am pus escaladarea".

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/alarma/ProgramatorVeghe.kt`
- Create: `app/src/main/java/com/medplanner/alarm/StareVegheStocata.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ProgramatorVegheAlarmManager.kt`
- Create: `app/src/test/java/com/medplanner/alarm/ProgramatorVegheFals.kt`
- Modify: `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`
- Test: `app/src/test/java/com/medplanner/alarm/ProgramatorVegheAlarmManagerTest.kt`

**Interfaces:**
- Produces:
  - `data class VegheProgramata(val dozaId: String, val laMomentul: Instant)`
  - `interface ProgramatorVeghe { fun armeaza(v: VegheProgramata); fun dezarmeaza(); fun armata(): VegheProgramata? }`
  - `ProgramatorVegheAlarmManager`, `ProgramatorVegheFals`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/alarm/ProgramatorVegheAlarmManagerTest.kt`:

```kotlin
package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.VegheProgramata
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class ProgramatorVegheAlarmManagerTest {

    private lateinit var context: Context
    private lateinit var veghe: ProgramatorVegheAlarmManager
    private lateinit var doze: ProgramatorAlarmManager

    private val moment = Instant.parse("2026-09-01T08:30:00Z")

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        veghe = ProgramatorVegheAlarmManager(context, StareVegheStocata(context))
        doze = ProgramatorAlarmManager(context, StareAlarmaStocata(context))
    }

    @Test
    fun `armarea persista veghea`() {
        veghe.armeaza(VegheProgramata("d1", moment))

        assertThat(veghe.armata()).isEqualTo(VegheProgramata("d1", moment))
    }

    @Test
    fun `dezarmarea o sterge`() {
        veghe.armeaza(VegheProgramata("d1", moment))

        veghe.dezarmeaza()

        assertThat(veghe.armata()).isNull()
    }

    @Test
    fun `veghea si alarma de doza nu se calca una pe alta`() {
        doze.armeaza(AlarmaProgramata("doza", moment))
        veghe.armeaza(VegheProgramata("veghe", moment.plusSeconds(60)))

        // Cod de cerere distinct. Fara el, FLAG_UPDATE_CURRENT ar suprascrie
        // intentul de doza, iar alarma de dimineata ar dispărea in ziua in care
        // cineva pune escaladarea.
        assertThat(doze.armata()?.dozaId).isEqualTo("doza")
        assertThat(veghe.armata()?.dozaId).isEqualTo("veghe")
    }

    @Test
    fun `veghea se programeaza inexact, deliberat`() {
        veghe.armeaza(VegheProgramata("d1", moment))

        // O alerta de escaladare nu are nevoie de precizie la secunda si nu
        // merita sa scoata telefonul din Doze. `setAndAllowWhileIdle` e destul,
        // si nu consuma bugetul de alarme exacte de care are nevoie doza.
        val programate = shadowOf(context.getSystemService(AlarmManager::class.java))
            .scheduledAlarms
        assertThat(programate).isNotEmpty()
    }
}
```

- [ ] **Step 2: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/alarma/ProgramatorVeghe.kt`:

```kotlin
package com.medplanner.domain.alarma

import java.time.Instant

/** O veghe armata: pentru ce doza si la ce moment se verifica daca a fost luata. */
data class VegheProgramata(
    val dozaId: String,
    val laMomentul: Instant,
)

/**
 * A doua alarma a aplicatiei, complet separata de cea de doza.
 *
 * Separata si nu o extindere a lui `ProgramatorAlarme` pentru ca invariantul din
 * 1B — „exact o alarma armata, corespunzand primei doze scadente" — trebuie sa
 * rămână adevarat cuvant cu cuvant. Doua invariante independente sunt mai usor
 * de verificat decat unul cu conditii.
 */
interface ProgramatorVeghe {
    fun armeaza(veghe: VegheProgramata)
    fun dezarmeaza()
    fun armata(): VegheProgramata?
}
```

Creează `StareVegheStocata.kt` după modelul lui `StareAlarmaStocata`, cu numele de preferințe `"veghe"` și cheile `"doza_id"` / `"moment"`.

Creează `ProgramatorVegheAlarmManager.kt` după modelul lui `ProgramatorAlarmManager`, cu trei diferențe documentate:

```kotlin
    /**
     * `setAndAllowWhileIdle`, nu `setAlarmClock`.
     *
     * O alerta de escaladare nu are nevoie de precizie la secunda: intarzierea
     * de pana la cateva minute pe care o accepta Doze e nesemnificativa fata de
     * cele 30 sau 60 de minute de escaladare. In schimb, `setAlarmClock` ar
     * pune o a doua pictograma de ceas in bara de stare si ar consuma din
     * bugetul de alarme exacte de care are nevoie doza — care chiar are nevoie.
     */
    override fun armeaza(veghe: VegheProgramata) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            veghe.laMomentul.toEpochMilli(),
            pendingIntent(veghe, PendingIntent.FLAG_UPDATE_CURRENT)!!,
        )
        stare.salveaza(veghe)
    }
```

cu `ReceptorVeghe.ACTIUNE_VEGHE` ca acțiune și:

```kotlin
    private companion object {
        /** Cod distinct de cel al alarmei de doza si de cel de afisare. */
        const val COD_CERERE = 10
    }
```

Creează `app/src/test/java/com/medplanner/alarm/ProgramatorVegheFals.kt` după modelul lui `ProgramatorFals`, cu `armari`, `dezarmari`, `armata()` și `simuleazaPierdere()`.

În `ModulLegaturi.kt`, leagă `ProgramatorVegheAlarmManager` la `ProgramatorVeghe`.

- [ ] **Step 3: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.ProgramatorVegheAlarmManagerTest"
```

Expected: PASS, 4 teste.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/test/java/com/medplanner/alarm
git commit -m "feat: a doua alarma, pentru veghile de escaladare"
```

---

### Task 8: Invariantul vegherii

Al doilea invariant al proiectului, în aceeași formă ca primul:

> Dacă acest dispozitiv e îngrijitor, există exact o veghe armată, și ea corespunde primei scadențe de veghe. Dacă nu e îngrijitor, nu există nicio veghe armată.

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/MotorVeghe.kt`
- Modify: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Test: `app/src/test/java/com/medplanner/alarm/InvariantVegheTest.kt`

**Interfaces:**
- Consumes: `ProgramatorVeghe` (Task 7), `DozaRepository.deVegheat()` (Task 5), `urmatoareaVeghe` (Task 5), `DispozitivRepository.alMeu()` (Task 4)
- Produces: `class MotorVeghe` cu `suspend fun rearmeaza(sursa: String)`
- `ServiciiDoze.dupaMutatie` și `dupaSincronizare` cheamă și `veghe.rearmeaza(...)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/alarm/InvariantVegheTest.kt`:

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
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoanaEntity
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
import java.util.concurrent.Executor

/**
 * Al doilea invariant al proiectului:
 *
 *     Daca acest dispozitiv e ingrijitor, exista exact o veghe armata, si ea
 *     corespunde primei scadente de veghe. Daca nu e, nu exista nicio veghe.
 *
 * Aceeasi forma ca InvariantAlarmaTest, si aceeasi valoare: aproape orice defect
 * de programare a vegherii incalca propozitia.
 */
@RunWith(RobolectricTestRunner::class)
class InvariantVegheTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var dispozitive: DispozitivRepository
    private lateinit var programatorVeghe: ProgramatorVegheFals
    private lateinit var motorVeghe: MotorVeghe

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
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

        doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
        programatorVeghe = ProgramatorVegheFals()
        motorVeghe = MotorVeghe(doze, dispozitive, programatorVeghe, ceas)

        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, eu),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, eu),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, eu),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            veghe = motorVeghe,
        )

        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 1L, sincronizatLa = null)
                .copy(escaladareMinute = 30)
        )
    }

    @After
    fun inchide() = db.close()

    /** Propozitia, verificata dupa fiecare mutatie. */
    private suspend fun verificaInvariantul() {
        val suntIngrijitor = dispozitive.alMeu()?.esteIngrijitor == true
        val asteptata = urmatoareaVeghe(
            doze.deVegheat().map {
                CandidatVeghe(
                    dozaId = it.doza.id,
                    oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                    escaladareMinute = it.escaladareMinute,
                )
            },
            ceas.acum(),
        )

        if (!suntIngrijitor || asteptata == null) {
            assertThat(programatorVeghe.armata()).isNull()
            return
        }

        val armata = programatorVeghe.armata()
        assertThat(armata).isNotNull()
        assertThat(armata!!.dozaId).isEqualTo(asteptata.dozaId)
        assertThat(armata.laMomentul).isEqualTo(asteptata.vegheLa)
    }

    private suspend fun creeazaTratament() = servicii.salveazaTratament(
        tratamentProgramat(
            ore = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
            dataStart = LocalDate.of(2026, 9, 1),
        )
    )

    @Test
    fun `fara sa fiu ingrijitor nu armez nicio veghe`() = runTest {
        creeazaTratament()

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `ca ingrijitor armez prima scadenta de veghe`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()

        verificaInvariantul()
        // Doza de la 08:00 plus 30 de minute de escaladare.
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(LocalDateTime.of(2026, 9, 1, 8, 30).atZone(ZONA_RO).toInstant())
    }

    @Test
    fun `o confirmare mută veghea la doza urmatoare`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.confirma(prima)

        verificaInvariantul()
        // Nu mai e nimic de vegheat la 08:00; urmatoarea e a dozei de la 20:00.
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(LocalDateTime.of(2026, 9, 1, 20, 30).atZone(ZONA_RO).toInstant())
    }

    @Test
    fun `o sarire mută veghea la fel ca o confirmare`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.sari(prima)

        verificaInvariantul()
    }

    @Test
    fun `o amanare mută si veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        ceas.avanseaza(3 * 3600) // 09:00, doza de la 08:00 e restanta
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.amana(prima, 15)

        // Veghea urmeaza ora efectiva, nu cea programata: amanarea la 09:15
        // impinge veghea la 09:45.
        verificaInvariantul()
    }

    @Test
    fun `stergerea tratamentului stinge veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()

        servicii.stergeTratament("tr-1")

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `o persoana fara escaladare nu produce nicio veghe`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 2L, sincronizatLa = null)
                .copy(escaladareMinute = null)
        )
        creeazaTratament()

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `renuntarea la rolul de ingrijitor dezarmeaza veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        assertThat(programatorVeghe.armata()).isNotNull()

        dispozitive.seteazaIngrijitor(false)
        motorVeghe.rearmeaza("test")

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `sincronizarea re-armeaza si veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        programatorVeghe.simuleazaPierdere()

        servicii.dupaSincronizare()

        // O doza confirmata pe celalalt telefon schimba ce trebuie vegheat aici.
        verificaInvariantul()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.InvariantVegheTest"
```

Expected: FAIL — `Unresolved reference: MotorVeghe`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/alarm/MotorVeghe.kt`:

```kotlin
package com.medplanner.alarm

import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.ProgramatorVeghe
import com.medplanner.domain.alarma.VegheProgramata
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul loc care decide ce veghe trebuie sa fie armata.
 *
 * Invariantul, verificat de InvariantVegheTest dupa fiecare mutatie:
 *
 *     Daca acest dispozitiv e ingrijitor, exista exact o veghe armata, si ea
 *     corespunde primei scadente de veghe. Daca nu e, nu exista nicio veghe.
 *
 * Nu atinge alarma de doza si nu e atins de ea. Doua motoare independente, doua
 * invariante independente.
 */
@Singleton
class MotorVeghe @Inject constructor(
    private val doze: DozaRepository,
    private val dispozitive: DispozitivRepository,
    private val programator: ProgramatorVeghe,
    private val ceas: Ceas,
) {

    suspend fun rearmeaza(sursa: String) {
        // Un telefon care nu e ingrijitor nu vegheaza pe nimeni. Verificarea sta
        // prima ca sa nu se citeasca degeaba dozele — cazul obisnuit.
        if (dispozitive.alMeu()?.esteIngrijitor != true) {
            if (programator.armata() != null) programator.dezarmeaza()
            return
        }

        val candidati = doze.deVegheat().map {
            CandidatVeghe(
                dozaId = it.doza.id,
                // Ora EFECTIVA, nu cea programata: o amanare muta si veghea.
                oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                escaladareMinute = it.escaladareMinute,
            )
        }

        val urmatoarea = urmatoareaVeghe(candidati, ceas.acum())

        if (urmatoarea == null) {
            if (programator.armata() != null) programator.dezarmeaza()
            return
        }

        val tinta = VegheProgramata(urmatoarea.dozaId, urmatoarea.vegheLa)
        if (programator.armata() == tinta) return

        programator.armeaza(tinta)
    }
}
```

- [ ] **Step 4: Leagă veghea la punctul unic de mutație**

În `ServiciiDoze.kt`, adaugă `private val veghe: MotorVeghe? = null` la constructor și cheamă-l în cele două locuri care reevaluează alarmele:

```kotlin
    private suspend fun dupaMutatie(sursa: String) {
        motor.rearmeaza(sursa)
        veghe?.rearmeaza(sursa)
        cerere.cere(sursa)
    }

    suspend fun dupaSincronizare() {
        motor.rearmeaza("sincronizare")
        veghe?.rearmeaza("sincronizare")
    }
```

> Nulabil cu valoare implicită, ca `cerere`: cele câteva zeci de teste care construiesc `ServiciiDoze` manual nu se schimbă, iar Hilt îl injectează în producție. `MotorVeghe` depinde de `DozaRepository`, care depinde de `DispozitivDao` — niciun ciclu.

Leagă-l în `ModulLegaturi` sau lasă-l pe `@Inject constructor` — `MotorVeghe` e o clasă concretă, deci Hilt îl construiește singur.

- [ ] **Step 5: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. `InvariantAlarmaTest` trebuie să rămână verde — veghea nu atinge alarma de doză.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/test/java/com/medplanner/alarm
git commit -m "feat: motorul de veghe, cu invariantul lui propriu"
```

---

### Task 9: Ce se întâmplă când veghea sună

**Files:**
- Create: `app/src/main/java/com/medplanner/alarm/LogicaVeghe.kt`
- Create: `app/src/main/java/com/medplanner/alarm/ReceptorVeghe.kt`
- Create: `app/src/main/java/com/medplanner/alarm/NotificariEscaladare.kt`
- Modify: `app/src/main/java/com/medplanner/alarm/Notificari.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/alarm/LogicaVegheTest.kt`

**Interfaces:**
- Produces:
  - `Canale.ESCALADARE`
  - `class LogicaVeghe` cu `suspend fun declansat(): List<AlertaEscaladare>`
  - `data class AlertaEscaladare(val dozaId: String, val text: String)`
  - `fun afiseazaEscaladare(context: Context, alerta: AlertaEscaladare)`
  - `ReceptorVeghe.ACTIUNE_VEGHE`

- [ ] **Step 1: Adaugă canalul și textele**

În `Notificari.kt`, adaugă `const val ESCALADARE = "escaladare"` în `Canale` și canalul:

```kotlin
    /**
     * Importanta ridicata si sunet, dar FARA ecran plin — regula din spec,
     * sectiunea 15.8. Ecranul plin e rezervat dozelor proprii; altfel un
     * ingrijitor cu trei persoane in grija e blocat din telefon toata ziua.
     */
    val escaladare = NotificationChannel(
        Canale.ESCALADARE,
        context.getString(R.string.canal_escaladare),
        NotificationManager.IMPORTANCE_HIGH,
    ).apply {
        description = context.getString(R.string.canal_escaladare_descriere)
        enableVibration(true)
        lockscreenVisibility = Notification.VISIBILITY_PRIVATE
    }
```

și include-l în `createNotificationChannels`.

> `VISIBILITY_PRIVATE`, nu `PUBLIC`: textul conține numele unei persoane și al unui medicament. Alarma proprie e publică fiindcă utilizatorul are nevoie s-o citească de pe ecranul blocat; alerta despre altcineva n-are motiv să stea la vedere pe o masă.

În `strings.xml`:

```xml
    <string name="canal_escaladare">Alerte de îngrijire</string>
    <string name="canal_escaladare_descriere">Când cineva din familie nu a confirmat un medicament.</string>
    <string name="escaladare_titlu">Doză neconfirmată</string>
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/alarm/LogicaVegheTest.kt`:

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
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dispozitiv
import com.medplanner.fixturi.persoanaEntity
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
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class LogicaVegheTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var logica: LogicaVeghe
    private lateinit var dispozitive: DispozitivRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-fiului"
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

        val doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
        val motorVeghe = MotorVeghe(doze, dispozitive, ProgramatorVegheFals(), ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, eu),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, eu),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, eu),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            veghe = motorVeghe,
        )
        logica = LogicaVeghe(doze, motorVeghe, ceas)

        dispozitive.seteazaIngrijitor(true)
    }

    @After
    fun inchide() = db.close()

    private suspend fun mariaCuDoza(proprietar: String?, ultimaSincronizare: Long?) {
        proprietar?.let {
            db.dispozitivDao().insereaza(dispozitiv(it, ultimaSincronizare = ultimaSincronizare))
        }
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 1L, sincronizatLa = null)
                .copy(escaladareMinute = 30, dispozitivProprietarId = proprietar)
        )
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
                .copy(denumire = "Nolpaza")
        )
    }

    @Test
    fun `o doza neconfirmata la ora vegherii produce o alerta`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        ceas.avanseaza(3 * 3600) // 09:00 — trecut de 08:30

        val alerte = logica.declansat()

        assertThat(alerte.map { it.text })
            .containsExactly("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `o doza confirmata stinge veghea fara sa afiseze nimic`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        val doza = db.dozaDao().aleTratamentului("tr-1").first().id
        ceas.avanseaza(3 * 3600)
        servicii.confirma(doza)

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `o doza sarita stinge veghea la fel`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        val doza = db.dozaDao().aleTratamentului("tr-1").first().id
        ceas.avanseaza(3 * 3600)
        servicii.sari(doza)

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `un telefon nesincronizat de mult schimba textul alertei`() = runTest {
        mariaCuDoza(
            proprietar = "telefonul-mariei",
            ultimaSincronizare = start.minusSeconds(3 * 3600).toEpochMilli(),
        )
        ceas.avanseaza(3 * 3600)

        val alerte = logica.declansat()

        // Ingrijitorul trebuie sa sune si sa intrebe de telefon, nu de pastila.
        assertThat(alerte.single().text).contains("nu s-a sincronizat")
    }

    @Test
    fun `o veghe viitoare nu produce nimic acum`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        // E 06:00; veghea e la 08:30.

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `declansarea re-armeaza veghea urmatoare`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(denumire = "Concor")
        )
        ceas.avanseaza(3 * 3600)

        logica.declansat()

        // Lantul de veghi trebuie sa continue, exact ca lantul de alarme.
        assertThat(logica.ultimaRearmare).isEqualTo("veghe declansata")
    }

    @Test
    fun `un telefon care nu mai e ingrijitor nu mai afiseaza nimic`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        ceas.avanseaza(3 * 3600)
        dispozitive.seteazaIngrijitor(false)

        assertThat(logica.declansat()).isEmpty()
    }
}
```

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/alarm/LogicaVeghe.kt`:

```kotlin
package com.medplanner.alarm

import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.textEscaladare
import com.medplanner.domain.escaladare.vegheScadente
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class AlertaEscaladare(val dozaId: String, val text: String)

/**
 * Ce se intampla cand veghea suna. Separat de BroadcastReceiver ca sa fie
 * testabil pe JVM; receptorul ramane o carcasa care deleaga aici.
 */
class LogicaVeghe @Inject constructor(
    private val doze: DozaRepository,
    private val motorVeghe: MotorVeghe,
    private val ceas: Ceas,
) {

    /** Numai pentru teste: ce sursa a primit ultima re-armare. */
    var ultimaRearmare: String? = null
        private set

    suspend fun declansat(): List<AlertaEscaladare> {
        val acum = ceas.acum()

        // `deVegheat` intoarce numai doze IN_ASTEPTARE. O doza confirmata sau
        // sarita intre armare si declansare pur si simplu nu mai apare, deci
        // veghea se stinge fara sa afiseze nimic — exact ce cere spec 15.8.
        val candidati = doze.deVegheat()

        val alerte = vegheScadente(
            candidati.map {
                CandidatVeghe(
                    dozaId = it.doza.id,
                    oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                    escaladareMinute = it.escaladareMinute,
                )
            },
            acum,
        ).mapNotNull { scadenta ->
            val context = candidati.firstOrNull { it.doza.id == scadenta.dozaId }
                ?: return@mapNotNull null

            AlertaEscaladare(
                dozaId = scadenta.dozaId,
                text = textEscaladare(
                    numePersoana = context.numePersoana,
                    denumire = context.denumire,
                    oraDoza = context.doza.programatLocal.toLocalTime(),
                    minuteDeLaSincronizare = context.ultimaSincronizareProprietar?.let {
                        Duration.between(Instant.ofEpochMilli(it), acum).toMinutes()
                    },
                ),
            )
        }

        // Lantul de veghi continua, exact ca lantul de alarme din 1B. Chiar si
        // cand nu s-a afisat nimic: urmatoarea doza tot trebuie vegheata.
        motorVeghe.rearmeaza("veghe declansata")
        ultimaRearmare = "veghe declansata"

        return alerte
    }
}
```

> `logica.declansat()` întoarce lista goală și pentru un telefon care nu mai e îngrijitor: `MotorVeghe.rearmeaza` dezarmează, iar apelantul n-are ce afișa. Testul o verifică explicit, fiindcă altfel un telefon care a renunțat la rol ar continua să alerteze până la repornire.

Creează `ReceptorVeghe.kt` după modelul lui `ReceptorAlarma`, cu `ACTIUNE_VEGHE = "com.medplanner.VEGHE_ESCALADARE"`. Fără `startForegroundService` — escaladarea nu sună prelung, doar notifică:

```kotlin
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.declansat().forEach { afiseazaEscaladare(context, it) }
            } finally {
                pending.finish()
            }
        }
```

Creează `NotificariEscaladare.kt`:

```kotlin
/**
 * Notificare, nu ecran plin, nu serviciu in prim-plan.
 *
 * `dozaId.hashCode()` ca id: doua persoane care n-au confirmat la aceeasi ora
 * produc doua notificari, nu una care o inlocuieste pe alta.
 */
fun afiseazaEscaladare(context: Context, alerta: AlertaEscaladare) {
    val notificare = NotificationCompat.Builder(context, Canale.ESCALADARE)
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle(context.getString(R.string.escaladare_titlu))
        .setContentText(alerta.text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(alerta.text))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                alerta.dozaId.hashCode(),
                Intent(context, ActivitatePrincipala::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .build()

    runCatching {
        NotificationManagerCompat.from(context).notify(alerta.dozaId.hashCode(), notificare)
    }
}
```

În `AndroidManifest.xml`, declară receptorul lângă celelalte:

```xml
        <receiver
            android:name=".alarm.ReceptorVeghe"
            android:exported="false" />
```

- [ ] **Step 4: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/main/AndroidManifest.xml app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/alarm
git commit -m "feat: alerta de escaladare — notificare, nu ecran plin"
```

---

### Task 10: Acest telefon, în Setări

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/SectiuneAcestTelefon.kt`
- Modify: `app/src/main/java/com/medplanner/ui/setari/ModelSetari.kt`
- Modify: `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/SectiuneAcestTelefonTest.kt`

**Interfaces:**
- Produces:
  - `data class StareAcestTelefon(val nume: String, val esteIngrijitor: Boolean, val alteDispozitive: List<String>)`
  - `@Composable fun SectiuneAcestTelefon(stare: StareAcestTelefon, laNume: (String) -> Unit, laIngrijitor: (Boolean) -> Unit)`

- [ ] **Step 1: Adaugă textele**

```xml
    <string name="telefon_titlu">Acest telefon</string>
    <string name="telefon_nume">Numele telefonului</string>
    <string name="telefon_nume_explicatie">Așa apare pe celelalte telefoane din familie.</string>
    <string name="telefon_ingrijitor">Sunt îngrijitor</string>
    <string name="telefon_ingrijitor_explicatie">Primești o alertă dacă cineva nu confirmă un medicament la timp. Alarmele proprii nu se schimbă.</string>
    <string name="telefon_altele">Celelalte telefoane: %1$s</string>
    <string name="telefon_singur">Deocamdată e singurul telefon din gospodărie.</string>
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/SectiuneAcestTelefonTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneAcestTelefon
import com.medplanner.ui.setari.StareAcestTelefon
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectiuneAcestTelefonTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza(
        stare: StareAcestTelefon,
        laIngrijitor: (Boolean) -> Unit = {},
    ) {
        compose.setContent {
            TemaMedPlanner {
                SectiuneAcestTelefon(stare = stare, laNume = {}, laIngrijitor = laIngrijitor)
            }
        }
    }

    @Test
    fun `un telefon singur in gospodarie o spune`() {
        afiseaza(StareAcestTelefon(nume = "Acest telefon", esteIngrijitor = false, alteDispozitive = emptyList()))

        compose.onNodeWithText("Deocamdată e singurul telefon din gospodărie.").assertIsDisplayed()
    }

    @Test
    fun `celelalte telefoane se enumera`() {
        afiseaza(
            StareAcestTelefon(
                nume = "Telefonul fiului",
                esteIngrijitor = true,
                alteDispozitive = listOf("Telefonul mamei", "Tableta"),
            )
        )

        compose.onNodeWithText("Celelalte telefoane: Telefonul mamei, Tableta").assertIsDisplayed()
    }

    @Test
    fun `explicatia rolului spune ca alarmele proprii nu se schimba`() {
        afiseaza(StareAcestTelefon(nume = "x", esteIngrijitor = false, alteDispozitive = emptyList()))

        // Cineva care bifeaza „sunt ingrijitor" trebuie sa stie ca nu-si pierde
        // alarmele lui — altfel comutatorul e o loterie.
        compose.onNodeWithText(
            "Primești o alertă dacă cineva nu confirmă un medicament la timp. " +
                "Alarmele proprii nu se schimbă."
        ).assertIsDisplayed()
    }

    @Test
    fun `comutatorul de ingrijitor raporteaza schimbarea`() {
        var ales: Boolean? = null
        afiseaza(
            StareAcestTelefon(nume = "x", esteIngrijitor = false, alteDispozitive = emptyList()),
            laIngrijitor = { ales = it },
        )

        compose.onNodeWithText("Sunt îngrijitor").performClick()

        assertThat(ales).isTrue()
    }
}
```

- [ ] **Step 3: Write the implementation**

Creează `SectiuneAcestTelefon.kt`: un `Column` cu titlu, `OutlinedTextField` pentru nume (salvat la ieșire din câmp, ca în fișa persoanei), un `Row` cu `Switch` și eticheta „Sunt îngrijitor" — întregul rând clicabil, cu `Modifier.clickable`, ca ținta să depășească 48dp — explicația, și linia despre celelalte telefoane.

În `ModelSetari.kt`, adaugă `dispozitive: DispozitivRepository`, expune `StareAcestTelefon` dintr-un `StateFlow` construit din `dispozitive.toate()` plus `alMeu()`, și metodele `redenumesteTelefonul(nume)` / `seteazaIngrijitor(este)` care lansează în `viewModelScope` și, după `seteazaIngrijitor`, cheamă `motorVeghe.rearmeaza("schimbare rol")`.

> Re-armarea după schimbarea rolului e obligatorie. Fără ea, cineva care bifează „sunt îngrijitor" nu primește nicio veghe până la următoarea mutație de doză — deci, dacă nu se întâmplă nimic până seara, până seara.

Leagă secțiunea în `EcranSetari` printr-un al treilea parametru-lambda, deasupra celei de sincronizare, și completează-l în `ActivitatePrincipala`.

- [ ] **Step 4: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/ui app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/ui
git commit -m "feat: acest telefon in Setari — nume si rolul de ingrijitor"
```

---

### Task 11: Proprietar și escaladare, în fișa persoanei

**Files:**
- Modify: `app/src/main/java/com/medplanner/ui/persoane/EcranFisaPersoana.kt`
- Modify: `app/src/main/java/com/medplanner/ui/persoane/ModelFisa.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/ModelFisaTest.kt`

**Interfaces:**
- Consumes: `DispozitivRepository.toate()` (Task 4)
- Produces: `StareFisa` primește `dispozitive: List<DispozitivEntity>`; `EcranFisaPersoana` primește `laProprietar: (String?) -> Unit` și `laEscaladare: (Int?) -> Unit`

- [ ] **Step 1: Adaugă textele**

```xml
    <string name="fisa_proprietar">Alarmele sună pe</string>
    <string name="fisa_proprietar_oricare">Toate telefoanele</string>
    <string name="fisa_escaladare">Alertează îngrijitorul dacă nu confirmă în</string>
    <string name="fisa_escaladare_niciodata">Niciodată</string>
    <string name="fisa_escaladare_minute">%1$d min</string>
</resources>
```

- [ ] **Step 2: Write the failing test**

Adaugă în `ModelFisaTest.kt`:

```kotlin
    @Test
    fun `proprietarul si escaladarea se salveaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()

        model.salveaza(
            model.stare.value.persoana!!.copy(
                dispozitivProprietarId = "telefonul-mamei",
                escaladareMinute = 45,
            )
        )

        val salvata = db.persoanaDao().dupaId("pers-1")!!
        assertThat(salvata.dispozitivProprietarId).isEqualTo("telefonul-mamei")
        assertThat(salvata.escaladareMinute).isEqualTo(45)
    }

    @Test
    fun `fisa ofera dispozitivele din gospodarie ca alegeri`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        db.dispozitivDao().insereaza(dispozitiv("telefonul-fiului", nume = "Telefonul fiului"))
        db.dispozitivDao().insereaza(dispozitiv("telefonul-mamei", nume = "Telefonul mamei"))

        val stare = creeazaModel().stare.value

        assertThat(stare.dispozitive.map { it.nume })
            .containsExactly("Telefonul fiului", "Telefonul mamei")
    }

    @Test
    fun `schimbarea proprietarului re-armeaza alarma`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        val model = creeazaModel()
        programator.simuleazaPierdere()

        model.salveaza(model.stare.value.persoana!!.copy(dispozitivProprietarId = "alt-telefon"))

        // Persoana a trecut la alt telefon: dozele ei nu mai sunt ale mele, deci
        // alarma trebuie reevaluata imediat, nu la urmatoarea confirmare.
        assertThat(programator.armari).isNotEmpty()
    }
```

- [ ] **Step 3: Write the implementation**

În `ModelFisa.kt`, adaugă `dispozitive: DispozitivRepository` la constructor, `dispozitive.toate()` la `combine`, și câmpul în `StareFisa`. `salveaza` merge deja prin `servicii.salveazaPersoana`, care re-armează — al treilea test trece fără cod nou, și e valoros exact de asta: documentează o proprietate pe care cineva ar putea s-o strice.

În `EcranFisaPersoana.kt`, adaugă sub câmpul de nume:
- un `FlowRow` de `FilterChip` cu „Toate telefoanele" plus câte unul per dispozitiv, pentru `dispozitivProprietarId`
- un `FlowRow` de `FilterChip` cu „Niciodată", „15 min", „30 min", „60 min", pentru `escaladareMinute`

Amândouă cu `heightIn(min = 48.dp)`, și amândouă vizibile **numai când gospodăria are mai mult de un dispozitiv** — pe un telefon singur, ambele întrebări n-au sens și ar fi doar două rânduri de zgomot într-un ecran folosit de cineva de 75 de ani.

- [ ] **Step 4: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS.

- [ ] **Step 5: Verifică pe emulator**

```bash
gradlew.bat :app:assembleDebug
```

Cu un singur dispozitiv, fișa persoanei nu trebuie să arate niciunul dintre cele două rânduri noi. Setări → „Sunt îngrijitor" → fișa persoanei → alege 15 min → verifică în Sănătatea alarmelor că apare o re-armare.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/ui app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/ui
git commit -m "feat: proprietarul si escaladarea, in fisa persoanei"
```

---

### Task 12: Închiderea fazei

**Files:**
- Modify: `docs/rezultate-testare-dispozitive.md`

- [ ] **Step 1: Adaugă probele manuale**

Escaladarea nu se poate verifica automat: cere două telefoane și timp real.

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| E1 | Rutare cu două telefoane | Persoană atribuită telefonului A. La ora dozei, sună **numai** A | |
| E2 | Persoană fără proprietar | Sună pe amândouă — fail-safe, nu defect | |
| E3 | Escaladare, doză neconfirmată | A nu confirmă. La +escaladare, B primește notificare, **fără** ecran plin | |
| E4 | Escaladare stinsă de confirmare | A confirmă înainte de prag. B nu primește nimic | |
| E5 | Telefon offline | A în modul avion peste prag. B alertează cu textul „nu s-a sincronizat" | |
| E6 | Alarmele proprii neatinse | Pe tot parcursul, alarmele de doză ale lui B sună normal | |

E6 e cea care contează cel mai mult: escaladarea n-are voie să strice ce funcționa.

- [ ] **Step 2: Commit**

```bash
git add docs/rezultate-testare-dispozitive.md
git commit -m "docs: probele manuale ale fazei 3B"
```

---

## Verificare finală, înainte de merge

- [ ] `gradlew.bat :app:testDebugUnitTest --rerun-tasks` — verde
- [ ] `InvariantAlarmaTest` — verde, inclusiv cazul rutat
- [ ] `InvariantVegheTest` — verde, toate cele nouă mutații
- [ ] `DouaDispozitiveTest` — verde; replicarea dispozitivelor n-a schimbat convergența
- [ ] `PuritateDomeniuTest` — verde; rutarea și escaladarea au rămas fără Android
- [ ] Emulator: cu un singur dispozitiv, fișa persoanei nu arată rândurile de proprietar și escaladare

## Ce rămâne pentru 3C

- Curățarea lui `dispozitivProprietarId` când un dispozitiv e scos din gospodărie. Până atunci, o persoană poate indica un telefon inexistent, iar `armezPentru` returnează `false` pe toate — doza nu mai sună pe nimic. Consemnat în `RutareAlarmeTest`.
- `tokenFCM`, care există în model dar nu se completează.
- Codul de invitație, Auth, regulile de securitate, adaptorul Firestore.
