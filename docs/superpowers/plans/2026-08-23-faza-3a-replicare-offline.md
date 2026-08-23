# MedPlanner Faza 3A — Replicarea, fără rețea

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Două baze de date locale converg la aceeași stare după orice combinație de editări offline, fără ca vreo linie de cod din motorul de alarme să știe că sincronizarea există.

**Architecture:** Room rămâne sursa de adevăr. Replicarea e un strat deasupra: un outbox (rândurile nesincronizate), un cursor (până unde s-a citit), o fuziune pură care decide câștigătorul, și un transport abstract. Firestore vine abia în 3C, ca o implementare a acelei interfețe — tot ce se construiește aici se testează cu un transport fals, pe JVM, exact cum cere specificația §15.10.

**Tech Stack:** Kotlin · Room (migrare 1→2) · WorkManager · Hilt · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md) — secțiunea 15, în special 15.1, 15.4, 15.5, 15.6, 15.10

**Planuri precedente:** [1A](2026-08-23-faza-1a-fundatie-si-domeniu.md), [1B](2026-08-23-faza-1b-motorul-de-alarme.md), [1C](2026-08-23-faza-1c-interfata.md), [Faza 2](2026-08-23-faza-2-memorie.md) — livrate, 354 de teste

---

## De ce se poate construi asta fără Firebase

Principiul 15.1 nu e o preferință de arhitectură, e ce face faza posibilă: dacă Firestore ar fi baza de date a aplicației, nimic din ce urmează n-ar fi testabil fără rețea, iar o alarmă n-ar mai suna în modul avion. Pentru că e doar un strat de replicare, întreaga logică de convergență se scrie și se verifică pe JVM, cu două instanțe Room în memorie.

Ce **nu** intră în 3A, fiindcă are nevoie de proiectul Firebase: adaptorul Firestore, Auth, codul de invitație, FCM, regulile de securitate. Toate în 3C.

Ce nu intră pentru că e altă temă: rutarea alarmelor per persoană și escaladarea către îngrijitor (§15.7, §15.8) — faza 3B.

## Global Constraints

- **Motorul de alarme nu află niciodată de sincronizare.** `MotorAlarme`, `LogicaDeclansare`, `LogicaPaza` rămân neatinse. Singura legătură e o re-armare apelată **după** ce modificările remote au fost scrise, prin `ServiciiDoze` — același punct unic de mutație ca tot restul aplicației.
- **Starea alarmelor nu se replică.** Se replică rânduri de date. Fiecare dispozitiv își calculează singur ce armează, din propriul Room (§15.1.3).
- **Cursorul avansează numai după commit.** Cursorul stă într-un rând Room și se scrie în **aceeași tranzacție** cu modificările pe care le confirmă. Un cursor în `SharedPreferences` ar putea avansa peste o tranzacție eșuată și ar pierde definitiv modificări.
- **Fuziunea e pură.** Trăiește în `com.medplanner.domain.sincronizare`, fără `android.*` / `androidx.*` (verificat de `PuritateDomeniuTest`). Decide un câștigător între două rânduri; nu scrie nimic, nu știe de Room.
- **O confirmare nu se pierde.** Regula din §15.6: `LUATA` bate `IN_ASTEPTARE` indiferent de marcajul de timp. Pastila a fost înghițită; un fapt din lumea reală nu dispare din cauza unui ceas nesincronizat.
- **Se sincronizează doar dozele din ultimele 30 de zile plus toate cele în așteptare**, oricât de vechi (§15.4). Fără limita asta, colecția crește nelimitat fără ca nimeni s-o consulte.
- **Nu se sincronizează:** jurnalul de evenimente de alarmă (diagnostic strict local), setările de dispozitiv, pozele.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`, injectat.
- Migrarea de bază de date se scrie cu SQL copiat din schema generată de Room, nu scris de mână după memorie. Pașii o spun explicit.
- Testele rulează pe JVM. Room sub Robolectric (`sdk=34`). Fără emulator, fără rețea.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── domain/sincronizare/
│   ├── RandSincronizabil.kt              Task 3   ce trebuie sa stie fuziunea despre un rand
│   └── Fuziune.kt                        Task 3-4 cine castiga, pur, fara Room
├── data/
│   ├── db/
│   │   ├── MedPlannerDatabase.kt         Task 1   versiunea 2 + migrarea
│   │   ├── Migrari.kt                    Task 1
│   │   ├── entitate/
│   │   │   ├── GospodarieEntity.kt       Task 1
│   │   │   ├── DispozitivEntity.kt       Task 1
│   │   │   └── StareSincronizareEntity.kt Task 1  cursorul, in Room, nu in prefs
│   │   └── dao/
│   │       ├── GospodarieDao.kt          Task 1
│   │       ├── DispozitivDao.kt          Task 1
│   │       ├── StareSincronizareDao.kt   Task 1
│   │       ├── PersoanaDao.kt            Task 2   + outbox
│   │       ├── TratamentDao.kt           Task 2   + outbox
│   │       ├── DozaDao.kt                Task 2,5 + outbox, + fereastra de 30 de zile
│   │       └── MiscareStocDao.kt         Task 2   + outbox
│   └── sincronizare/
│       ├── LotSincronizare.kt            Task 6   ce trece prin transport
│       ├── TransportSincronizare.kt      Task 6   interfata; Firestore o implementeaza in 3C
│       ├── Outbox.kt                     Task 2   ce e de trimis
│       ├── AplicatorRemote.kt            Task 7   fuziune + scriere + cursor, o tranzactie
│       ├── Sincronizator.kt              Task 8   runda completa
│       └── LucratorSincronizare.kt       Task 9   declansatoarele
└── ui/setari/
    └── SectiuneSincronizare.kt           Task 11  ce vede utilizatorul despre sincronizare
```

Teste:

```
app/src/test/java/com/medplanner/
├── domain/FuziuneTest.kt                 Task 3-4 ⭐ regula generala si exceptia dozei
├── data/
│   ├── MigrareBazaTest.kt                Task 1   datele vechi supravietuiesc
│   ├── OutboxTest.kt                     Task 2
│   ├── FereastraSincronizareTest.kt      Task 5
│   ├── AplicatorRemoteTest.kt            Task 7   inclusiv cursorul care nu avanseaza
│   ├── SincronizatorTest.kt              Task 8
│   └── DouaDispozitiveTest.kt            Task 10  ⭐ cele cinci scenarii din spec 15.10
└── ui/SectiuneSincronizareTest.kt        Task 11
```

---

### Task 1: Gospodărie, dispozitive, cursor — și migrarea

Trei entități noi și prima migrare de bază de date a proiectului. Migrarea e locul unde se pierd date medicale, deci SQL-ul se copiază din schema pe care o generează Room, nu se scrie din memorie.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/db/entitate/GospodarieEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/DispozitivEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/entitate/StareSincronizareEntity.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/GospodarieDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/DispozitivDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/dao/StareSincronizareDao.kt`
- Create: `app/src/main/java/com/medplanner/data/db/Migrari.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/MedPlannerDatabase.kt`
- Modify: `app/src/main/java/com/medplanner/data/di/ModulDate.kt`
- Modify: `app/src/main/java/com/medplanner/data/backup/FormatBackup.kt`
- Modify: `app/src/test/java/com/medplanner/ConfidentialitateTest.kt`
- Test: `app/src/test/java/com/medplanner/data/MigrareBazaTest.kt`

**Interfaces:**
- Produces:
  - `GospodarieEntity(id, nume, creatDe, creatLa, modificatLa, dispozitivOrigine, sters, sincronizatLa)`
  - `DispozitivEntity(id, gospodarieId, nume, tokenFCM, esteIngrijitor, ultimaSincronizare, ultimulSemnDeViata, creatLa, modificatLa, dispozitivOrigine, sters, sincronizatLa)`
  - `StareSincronizareEntity(id: String, cursor: Long, ultimaRunda: Long?)` cu `RAND_UNIC = "unic"`
  - `MIGRARE_1_2: Migration`
  - `GospodarieDao`, `DispozitivDao`, `StareSincronizareDao`

- [ ] **Step 1: Scrie entitățile**

Creează `app/src/main/java/com/medplanner/data/db/entitate/GospodarieEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Gospodaria — unitatea de izolare a datelor. Un dispozitiv apartine exact
 * uneia, iar regulile de securitate din 3C nu lasa pe nimeni sa citeasca in
 * afara ei.
 */
@Serializable
@Entity(tableName = "gospodarii")
data class GospodarieEntity(
    @PrimaryKey val id: String,
    val nume: String,
    val creatDe: String,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

Creează `app/src/main/java/com/medplanner/data/db/entitate/DispozitivEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Un telefon din gospodarie.
 *
 * `ultimulSemnDeViata` e ce face diferenta, in faza 3B, intre „Maria nu a
 * confirmat" si „telefonul Mariei nu s-a sincronizat de trei ore". O baterie
 * descarcata si o doza ratata cer reactii diferite.
 */
@Serializable
@Entity(tableName = "dispozitive", indices = [Index("gospodarieId")])
data class DispozitivEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val nume: String,
    val tokenFCM: String?,
    val esteIngrijitor: Boolean,
    val ultimaSincronizare: Long?,
    val ultimulSemnDeViata: Long?,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
```

Creează `app/src/main/java/com/medplanner/data/db/entitate/StareSincronizareEntity.kt`:

```kotlin
package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cursorul de extragere, strict local — nu se replica niciodata.
 *
 * Sta in Room, nu in SharedPreferences, ca sa poata fi scris in ACEEASI
 * tranzactie cu modificarile pe care le confirma. Un cursor din afara
 * tranzactiei poate avansa peste o aplicare esuata, iar modificarile sarite
 * astfel nu se mai cer niciodata — pierdere tacuta si permanenta.
 */
@Entity(tableName = "stare_sincronizare")
data class StareSincronizareEntity(
    @PrimaryKey val id: String,
    val cursor: Long,
    val ultimaRunda: Long?,
) {
    companion object {
        const val RAND_UNIC = "unic"
    }
}
```

- [ ] **Step 2: Scrie DAO-urile**

Creează `app/src/main/java/com/medplanner/data/db/dao/GospodarieDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.GospodarieEntity

@Dao
interface GospodarieDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(gospodarie: GospodarieEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(gospodarii: List<GospodarieEntity>)

    @Query("SELECT * FROM gospodarii WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): GospodarieEntity?

    @Query("SELECT * FROM gospodarii")
    suspend fun toateInclusivSterse(): List<GospodarieEntity>

    @Query("DELETE FROM gospodarii")
    suspend fun stergeTot()
}
```

Creează `app/src/main/java/com/medplanner/data/db/dao/DispozitivDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.DispozitivEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DispozitivDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(dispozitiv: DispozitivEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(dispozitive: List<DispozitivEntity>)

    @Query("SELECT * FROM dispozitive WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): DispozitivEntity?

    @Query("SELECT * FROM dispozitive WHERE sters = 0 ORDER BY nume")
    fun toate(): Flow<List<DispozitivEntity>>

    @Query("SELECT * FROM dispozitive")
    suspend fun toateInclusivSterse(): List<DispozitivEntity>

    @Query("DELETE FROM dispozitive")
    suspend fun stergeTot()
}
```

Creează `app/src/main/java/com/medplanner/data/db/dao/StareSincronizareDao.kt`:

```kotlin
package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.StareSincronizareEntity

@Dao
interface StareSincronizareDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun scrie(stare: StareSincronizareEntity)

    @Query("SELECT * FROM stare_sincronizare WHERE id = :id")
    suspend fun citeste(id: String = StareSincronizareEntity.RAND_UNIC): StareSincronizareEntity?

    /** Zero inseamna „n-am citit niciodata nimic", nu „am citit tot". */
    suspend fun cursor(): Long = citeste()?.cursor ?: 0L
}
```

- [ ] **Step 3: Ridică versiunea bazei și generează schema nouă**

În `app/src/main/java/com/medplanner/data/db/MedPlannerDatabase.kt`, adaugă cele trei entități la listă, ridică `version = 2`, și adaugă cele trei DAO-uri:

```kotlin
@Database(
    entities = [
        PersoanaEntity::class,
        TratamentEntity::class,
        DozaEntity::class,
        MiscareStocEntity::class,
        EvenimentAlarmaEntity::class,
        GospodarieEntity::class,
        DispozitivEntity::class,
        StareSincronizareEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Convertoare::class)
abstract class MedPlannerDatabase : RoomDatabase() {
    abstract fun persoanaDao(): PersoanaDao
    abstract fun tratamentDao(): TratamentDao
    abstract fun dozaDao(): DozaDao
    abstract fun miscareStocDao(): MiscareStocDao
    abstract fun evenimentAlarmaDao(): EvenimentAlarmaDao
    abstract fun gospodarieDao(): GospodarieDao
    abstract fun dispozitivDao(): DispozitivDao
    abstract fun stareSincronizareDao(): StareSincronizareDao
}
```

cu importurile pentru entitățile și DAO-urile noi.

Rulează compilarea, ca Room să genereze schema versiunii 2:

```bash
gradlew.bat :app:kspDebugKotlin
```

**Așteptat:** apare `app/schemas/com.medplanner.data.db.MedPlannerDatabase/2.json`.

- [ ] **Step 4: Scrie migrarea din SQL-ul generat**

Deschide `app/schemas/com.medplanner.data.db.MedPlannerDatabase/2.json` și caută, pentru fiecare dintre cele trei tabele noi, câmpul `createSql`. Copiază-l **exact**, înlocuind doar `${TABLE_NAME}` cu numele tabelei.

Creează `app/src/main/java/com/medplanner/data/db/Migrari.kt`:

```kotlin
package com.medplanner.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 1 → 2: gospodarii, dispozitive si cursorul de sincronizare.
 *
 * Nicio tabela existenta nu se atinge. Datele medicale de dinainte de
 * sincronizare trec neschimbate — asta verifica MigrareBazaTest.
 *
 * SQL-ul e copiat din `schemas/…/2.json`, nu scris de mana: Room valideaza
 * schema rezultata la deschidere, iar o virgula in plus intr-un CREATE TABLE
 * scris din memorie se manifesta ca o baza care refuza sa se deschida, pe
 * telefonul cuiva, dupa o actualizare.
 */
val MIGRARE_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // ÎNLOCUIEȘTE cele trei instrucțiuni de mai jos cu `createSql` din 2.json.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `gospodarii` (" +
                "`id` TEXT NOT NULL, `nume` TEXT NOT NULL, `creatDe` TEXT NOT NULL, " +
                "`creatLa` INTEGER NOT NULL, `modificatLa` INTEGER NOT NULL, " +
                "`dispozitivOrigine` TEXT NOT NULL, `sters` INTEGER NOT NULL, " +
                "`sincronizatLa` INTEGER, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dispozitive` (" +
                "`id` TEXT NOT NULL, `gospodarieId` TEXT NOT NULL, `nume` TEXT NOT NULL, " +
                "`tokenFCM` TEXT, `esteIngrijitor` INTEGER NOT NULL, " +
                "`ultimaSincronizare` INTEGER, `ultimulSemnDeViata` INTEGER, " +
                "`creatLa` INTEGER NOT NULL, `modificatLa` INTEGER NOT NULL, " +
                "`dispozitivOrigine` TEXT NOT NULL, `sters` INTEGER NOT NULL, " +
                "`sincronizatLa` INTEGER, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_dispozitive_gospodarieId` " +
                "ON `dispozitive` (`gospodarieId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stare_sincronizare` (" +
                "`id` TEXT NOT NULL, `cursor` INTEGER NOT NULL, `ultimaRunda` INTEGER, " +
                "PRIMARY KEY(`id`))"
        )
    }
}
```

În `app/src/main/java/com/medplanner/data/di/ModulDate.kt`, înregistrează migrarea:

```kotlin
    @Provides
    @Singleton
    fun baza(@ApplicationContext context: Context): MedPlannerDatabase =
        Room.databaseBuilder(context, MedPlannerDatabase::class.java, "medplanner.db")
            // Fara fallbackToDestructiveMigration. O migrare lipsa trebuie sa
            // strice build-ul de test, nu baza de date a cuiva.
            .addMigrations(MIGRARE_1_2)
            .build()

    @Provides fun gospodarieDao(baza: MedPlannerDatabase): GospodarieDao = baza.gospodarieDao()
    @Provides fun dispozitivDao(baza: MedPlannerDatabase): DispozitivDao = baza.dispozitivDao()
    @Provides fun stareSincronizareDao(baza: MedPlannerDatabase): StareSincronizareDao =
        baza.stareSincronizareDao()
```

cu importurile corespunzătoare.

- [ ] **Step 5: Adaugă dependința de testare a migrărilor**

În `gradle/libs.versions.toml`, la `[libraries]`:

```toml
androidx-room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }
```

În `app/build.gradle.kts`, la `dependencies`:

```kotlin
    testImplementation(libs.androidx.room.testing)
```

- [ ] **Step 6: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/MigrareBazaTest.kt`:

```kotlin
package com.medplanner.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MIGRARE_1_2
import com.medplanner.data.db.MedPlannerDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * O migrare e locul unde se pierd date medicale.
 *
 * Testul scrie o persoana si un tratament in schema veche, migreaza, si verifica
 * ca amandoua sunt acolo dupa. Fara el, „am adaugat doar niste tabele noi" e o
 * presupunere, nu un fapt.
 */
@RunWith(RobolectricTestRunner::class)
class MigrareBazaTest {

    private val numeBaza = "test-migrare.db"

    @get:Rule
    val ajutor = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MedPlannerDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun `datele existente supravietuiesc migrarii de la 1 la 2`() {
        ajutor.createDatabase(numeBaza, 1).use { veche ->
            veche.execSQL(
                """
                INSERT INTO persoane (id, gospodarieId, nume, dataNasterii, culoare, initiala,
                    note, medicNume, medicTelefon, activa, dispozitivProprietarId,
                    escaladareMinute, creatLa, modificatLa, dispozitivOrigine, sters, sincronizatLa)
                VALUES ('p1', 'g1', 'Maria', NULL, -16777216, 'M', '', NULL, NULL, 1, NULL,
                    NULL, 1, 2, 'd1', 0, NULL)
                """.trimIndent()
            )
        }

        val noua = ajutor.runMigrationsAndValidate(numeBaza, 2, true, MIGRARE_1_2)

        noua.query("SELECT nume FROM persoane WHERE id = 'p1'").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("Maria")
        }
    }

    @Test
    fun `tabelele noi exista dupa migrare`() {
        ajutor.createDatabase(numeBaza, 1).close()

        val noua = ajutor.runMigrationsAndValidate(numeBaza, 2, true, MIGRARE_1_2)

        listOf("gospodarii", "dispozitive", "stare_sincronizare").forEach { tabela ->
            noua.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tabela),
            ).use { cursor ->
                assertThat(cursor.moveToFirst()).isTrue()
            }
        }
    }
}
```

> Dacă `MigrationTestHelper` nu pornește sub Robolectric (versiunea de `room-testing` se schimbă des în privința asta), **nu renunța la verificare** — înlocuiește-o cu un test echivalent: deschide o bază pe disc cu `Room.databaseBuilder(...).addMigrations(MIGRARE_1_2)`, scrie o persoană, închide, redeschide, verifică că e acolo. Pierde validarea schemei, dar păstrează întrebarea care contează: supraviețuiesc datele?

- [ ] **Step 7: Run test to verify it fails, then passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.MigrareBazaTest"
```

Prima rulare, înainte de a copia `createSql` corect, poate pica la `runMigrationsAndValidate` cu un mesaj de forma „Migration didn't properly handle: dispozitive". Asta e exact ce trebuie să facă testul: SQL-ul scris de mână nu se potrivește cu schema. Copiază `createSql` din `2.json` și repetă.

- [ ] **Step 8: Ridică versiunea arhivei de backup**

Testul `versiunea arhivei o urmeaza pe cea a bazei de date` din `ConfidentialitateTest` pică acum, și are dreptate.

În `app/src/main/java/com/medplanner/data/backup/FormatBackup.kt`:

```kotlin
    /** Urmeaza versiunea bazei de date. Ridicata la 2 odata cu migrarea din faza 3A. */
    const val VERSIUNE_CURENTA = 2
```

În `app/src/test/java/com/medplanner/ConfidentialitateTest.kt`, actualizează așteptarea la `2`.

> Formatul JSON al arhivei **nu se schimbă**: gospodăriile și dispozitivele nu intră în backup. O gospodărie restaurată pe alt telefon ar duce două instalări să creadă că sunt același dispozitiv. Un fișier scris cu versiunea 1 rămâne citibil, pentru că `decodeaza` refuză doar versiunile mai **mari** decât cea curentă.

- [ ] **Step 9: Rulează suita întreagă**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Testele existente care construiesc baza in-memory nu au nevoie de migrare — `inMemoryDatabaseBuilder` creează direct schema curentă.

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner app/schemas gradle/libs.versions.toml app/build.gradle.kts
git commit -m "feat: gospodarii, dispozitive si cursorul de sincronizare, cu migrare"
```

---

### Task 2: Outbox

Ce e de trimis: rândurile modificate local de la ultima confirmare. Interogarea din §15.5, aplicată pe fiecare tabelă replicată.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/PersoanaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/TratamentDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/dao/MiscareStocDao.kt`
- Create: `app/src/main/java/com/medplanner/data/sincronizare/Outbox.kt`
- Test: `app/src/test/java/com/medplanner/data/OutboxTest.kt`

**Interfaces:**
- Produces:
  - `<Dao>.deTrimis(): List<Entity>` pe toate cele patru DAO-uri
  - `<Dao>.marcheazaSincronizate(ids: List<String>, laMomentul: Long)` pe toate patru
  - `class Outbox` cu `suspend fun aduna(): LotSincronizare` și `suspend fun confirma(lot: LotSincronizare)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/OutboxTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.Outbox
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
class OutboxTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox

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
            ceas = ceas,
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scriePersoana(id: String, modificatLa: Long, sincronizatLa: Long?) {
        db.persoanaDao().insereaza(
            persoanaEntity(id = id, modificatLa = modificatLa, sincronizatLa = sincronizatLa)
        )
    }

    @Test
    fun `un rand nesincronizat niciodata e de trimis`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)

        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand modificat dupa ultima sincronizare e de trimis`() = runTest {
        scriePersoana("p1", modificatLa = 200L, sincronizatLa = 100L)

        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand deja sincronizat nu se retrimite`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = 100L)

        assertThat(outbox.aduna().persoane).isEmpty()
    }

    @Test
    fun `randurile sterse logic se trimit, ca stergerea sa ajunga si dincolo`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", modificatLa = 100L, sincronizatLa = null, sters = true)
        )

        // O stergere care nu se replica inseamna un rand care reapare la
        // urmatoarea runda, trimis inapoi de celalalt telefon.
        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `confirmarea marcheaza randurile si le scoate din outbox`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)
        val lot = outbox.aduna()

        outbox.confirma(lot)

        assertThat(outbox.aduna().persoane).isEmpty()
    }

    @Test
    fun `o modificare intre adunare si confirmare nu se pierde`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)
        val lot = outbox.aduna()

        // Utilizatorul editeaza in timp ce lotul e pe drum.
        scriePersoana("p1", modificatLa = 300L, sincronizatLa = null)
        ceas.avanseaza(1)
        outbox.confirma(lot)

        // Confirmarea marcheaza cu momentul adunarii, nu cu „acum": altfel
        // editarea de la 300 ar fi declarata trimisa fara sa fi fost.
        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }
}
```

Adaugă în `app/src/test/java/com/medplanner/fixturi/Fixturi.kt` constructorul de entitate folosit mai sus:

```kotlin
fun persoanaEntity(
    id: String,
    nume: String = "Maria",
    modificatLa: Long,
    sincronizatLa: Long?,
    sters: Boolean = false,
    gospodarieId: String = GOSPODARIE,
    dispozitivOrigine: String = DISPOZITIV,
): PersoanaEntity = PersoanaEntity(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = null,
    culoare = -16777216,
    initiala = nume.take(1).uppercase(),
    note = "",
    medicNume = null,
    medicTelefon = null,
    activa = true,
    dispozitivProprietarId = null,
    escaladareMinute = null,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)
```

cu importul `com.medplanner.data.db.entitate.PersoanaEntity`.

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.OutboxTest"
```

Expected: FAIL — `Unresolved reference: Outbox`.

- [ ] **Step 3: Adaugă interogările în DAO-uri**

În `PersoanaDao.kt`:

```kotlin
    /**
     * Outbox-ul: ce s-a schimbat local de la ultima confirmare.
     *
     * Randurile sterse logic intra si ele — o stergere care nu se replica
     * inseamna un rand care reapare, trimis inapoi de celalalt telefon.
     */
    @Query("SELECT * FROM persoane WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<PersoanaEntity>

    @Query("UPDATE persoane SET sincronizatLa = :laMomentul WHERE id IN (:ids)")
    suspend fun marcheazaSincronizate(ids: List<String>, laMomentul: Long)
```

Aceleași două metode în `TratamentDao.kt` (tabela `tratamente`, tipul `TratamentEntity`) și în `MiscareStocDao.kt` (tabela `miscari_stoc`, tipul `MiscareStocEntity`).

În `DozaDao.kt` la fel, dar interogarea de trimitere primește fereastra din Task 5 — deocamdată scrie-o simplu:

```kotlin
    @Query("SELECT * FROM doze WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<DozaEntity>

    @Query("UPDATE doze SET sincronizatLa = :laMomentul WHERE id IN (:ids)")
    suspend fun marcheazaSincronizate(ids: List<String>, laMomentul: Long)
```

- [ ] **Step 4: Scrie `LotSincronizare` și `Outbox`**

Creează `app/src/main/java/com/medplanner/data/sincronizare/LotSincronizare.kt`:

```kotlin
package com.medplanner.data.sincronizare

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity

/**
 * Un pachet de randuri care trece prin transport, in oricare directie.
 *
 * `pana` e momentul la care lotul a fost adunat. Confirmarea marcheaza
 * `sincronizatLa` cu aceasta valoare, nu cu „acum": o editare facuta intre
 * adunare si confirmare ar fi altfel declarata trimisa fara sa fi fost.
 */
data class LotSincronizare(
    val persoane: List<PersoanaEntity> = emptyList(),
    val tratamente: List<TratamentEntity> = emptyList(),
    val doze: List<DozaEntity> = emptyList(),
    val miscariStoc: List<MiscareStocEntity> = emptyList(),
    val pana: Long = 0L,
    /**
     * Pana unde a citit transportul, in secventa LUI, nu in `modificatLa`.
     *
     * Un cursor calculat din `modificatLa` pierde randuri: cand un telefon
     * retrimite o confirmare veche care a castigat fuziunea, marcajul ei e mai
     * mic decat cursorul celuilalt, deci nu ajunge niciodata. Firestore
     * numeroteaza scrierile cu `updateTime`; transportul fals face la fel, cu un
     * contor. Se completeaza doar la extragere.
     */
    val cursorNou: Long = 0L,
) {
    val esteGol: Boolean
        get() = persoane.isEmpty() && tratamente.isEmpty() &&
            doze.isEmpty() && miscariStoc.isEmpty()

    val numarRanduri: Int
        get() = persoane.size + tratamente.size + doze.size + miscariStoc.size
}
```

Creează `app/src/main/java/com/medplanner/data/sincronizare/Outbox.kt`:

```kotlin
package com.medplanner.data.sincronizare

import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.domain.Ceas
import javax.inject.Inject
import javax.inject.Singleton

/** Ce e de trimis, si marcarea a ce a plecat. */
@Singleton
class Outbox @Inject constructor(
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val ceas: Ceas,
) {

    suspend fun aduna(): LotSincronizare = LotSincronizare(
        persoane = persoane.deTrimis(),
        tratamente = tratamente.deTrimis(),
        doze = doze.deTrimis(),
        miscariStoc = miscari.deTrimis(),
        pana = ceas.acum().toEpochMilli(),
    )

    /**
     * Marcheaza cu momentul ADUNARII lotului, nu cu momentul confirmarii.
     *
     * Intre cele doua, utilizatorul poate edita. `sincronizatLa = pana` lasa
     * conditia `sincronizatLa < modificatLa` adevarata pentru acea editare,
     * deci randul ramane in outbox si pleaca la runda urmatoare.
     */
    suspend fun confirma(lot: LotSincronizare) {
        if (lot.persoane.isNotEmpty()) {
            persoane.marcheazaSincronizate(lot.persoane.map { it.id }, lot.pana)
        }
        if (lot.tratamente.isNotEmpty()) {
            tratamente.marcheazaSincronizate(lot.tratamente.map { it.id }, lot.pana)
        }
        if (lot.doze.isNotEmpty()) {
            doze.marcheazaSincronizate(lot.doze.map { it.id }, lot.pana)
        }
        if (lot.miscariStoc.isNotEmpty()) {
            miscari.marcheazaSincronizate(lot.miscariStoc.map { it.id }, lot.pana)
        }
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.OutboxTest"
```

Expected: PASS, 6 teste.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner
git commit -m "feat: outbox-ul, cu marcare la momentul adunarii"
```

---

### Task 3: Fuziunea — regula generală

Cine câștigă între două versiuni ale aceluiași rând. Pur, în `domain`, fără Room: e logica pe care trebuie s-o pot rula de o mie de ori într-o secundă, în orice combinație, ca să am încredere că două telefoane ajung la aceeași stare.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/sincronizare/RandSincronizabil.kt`
- Create: `app/src/main/java/com/medplanner/domain/sincronizare/Fuziune.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/PersoanaEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/TratamentEntity.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/MiscareStocEntity.kt`
- Test: `app/src/test/java/com/medplanner/domain/FuziuneTest.kt`

**Interfaces:**
- Produces:
  - `interface RandSincronizabil { val id: String; val modificatLa: Long; val dispozitivOrigine: String }`
  - `fun <T : RandSincronizabil> castigator(local: T?, remote: T?): T?`
  - `PersoanaEntity`, `TratamentEntity`, `MiscareStocEntity` implementează `RandSincronizabil`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/FuziuneTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.sincronizare.RandSincronizabil
import com.medplanner.domain.sincronizare.castigator
import org.junit.Test

class FuziuneTest {

    private data class Rand(
        override val id: String = "r1",
        override val modificatLa: Long,
        override val dispozitivOrigine: String,
    ) : RandSincronizabil

    @Test
    fun `randul mai nou castiga`() {
        val vechi = Rand(modificatLa = 100, dispozitivOrigine = "a")
        val nou = Rand(modificatLa = 200, dispozitivOrigine = "b")

        assertThat(castigator(local = vechi, remote = nou)).isEqualTo(nou)
        assertThat(castigator(local = nou, remote = vechi)).isEqualTo(nou)
    }

    @Test
    fun `un rand care lipseste local se preia`() {
        val remote = Rand(modificatLa = 100, dispozitivOrigine = "b")

        assertThat(castigator(local = null, remote = remote)).isEqualTo(remote)
    }

    @Test
    fun `un rand care lipseste remote se pastreaza`() {
        val local = Rand(modificatLa = 100, dispozitivOrigine = "a")

        assertThat(castigator(local = local, remote = null)).isEqualTo(local)
    }

    @Test
    fun `la marcaj de timp egal castiga dispozitivul mai mic lexicografic`() {
        val a = Rand(modificatLa = 100, dispozitivOrigine = "aaa")
        val b = Rand(modificatLa = 100, dispozitivOrigine = "bbb")

        // Arbitrar, dar determinist: ambele telefoane trebuie sa aleaga la fel,
        // altfel se cearta la nesfarsit, fiecare retrimitand versiunea lui.
        assertThat(castigator(local = a, remote = b)).isEqualTo(a)
        assertThat(castigator(local = b, remote = a)).isEqualTo(a)
    }

    @Test
    fun `fuziunea e comutativa pentru orice pereche`() {
        val exemple = listOf(
            Rand(modificatLa = 1, dispozitivOrigine = "a"),
            Rand(modificatLa = 1, dispozitivOrigine = "b"),
            Rand(modificatLa = 2, dispozitivOrigine = "a"),
            Rand(modificatLa = 2, dispozitivOrigine = "b"),
        )

        // Proprietatea de care depinde convergenta: rezultatul nu depinde de care
        // telefon face fuziunea.
        exemple.forEach { x ->
            exemple.forEach { y ->
                assertThat(castigator(x, y)).isEqualTo(castigator(y, x))
            }
        }
    }

    @Test
    fun `doua randuri nule dau null`() {
        assertThat(castigator<Rand>(local = null, remote = null)).isNull()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.FuziuneTest"
```

Expected: FAIL — `Unresolved reference: sincronizare`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/sincronizare/RandSincronizabil.kt`:

```kotlin
package com.medplanner.domain.sincronizare

/**
 * Ce trebuie sa stie fuziunea despre un rand, indiferent ce fel de rand e.
 *
 * Entitatile Room o implementeaza. Fuziunea nu stie de Room si nu are nevoie:
 * asa se poate rula de o mie de ori intr-o secunda, in orice combinatie.
 */
interface RandSincronizabil {
    val id: String
    val modificatLa: Long
    val dispozitivOrigine: String
}
```

Creează `app/src/main/java/com/medplanner/domain/sincronizare/Fuziune.kt`:

```kotlin
package com.medplanner.domain.sincronizare

/**
 * Ultima scriere castiga, dupa `modificatLa`.
 *
 * La egalitate perfecta departajeaza `dispozitivOrigine`, cel mai mic
 * lexicografic. Alegerea e arbitrara, dar trebuie sa fie DETERMINISTA:
 * daca fiecare telefon ar alege altfel, si-ar retrimite la nesfarsit versiunea
 * proprie, iar cele doua baze n-ar converge niciodata.
 *
 * Functia e comutativa — `castigator(a, b) == castigator(b, a)` — si asta e
 * proprietatea de care depinde convergenta. Testul o verifica pe toate perechile.
 */
fun <T : RandSincronizabil> castigator(local: T?, remote: T?): T? {
    if (local == null) return remote
    if (remote == null) return local

    if (local.modificatLa != remote.modificatLa) {
        return if (local.modificatLa > remote.modificatLa) local else remote
    }

    return if (local.dispozitivOrigine <= remote.dispozitivOrigine) local else remote
}
```

- [ ] **Step 4: Fă entitățile să implementeze interfața**

În `PersoanaEntity.kt`, `TratamentEntity.kt` și `MiscareStocEntity.kt`, adaugă `: RandSincronizabil` la declarația clasei, importul `com.medplanner.domain.sincronizare.RandSincronizabil`, și `override` pe cele trei câmpuri. Pentru `PersoanaEntity`:

```kotlin
data class PersoanaEntity(
    @PrimaryKey override val id: String,
    val gospodarieId: String,
    // …
    override val modificatLa: Long,
    override val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
) : RandSincronizabil
```

Analog pentru celelalte două. `DozaEntity` primește interfața ei proprie în Task 4 — n-o atinge acum.

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.FuziuneTest"
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.PuritateDomeniuTest"
```

Expected: PASS. Al doilea confirmă că `domain` a rămas curat de Android.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/sincronizare app/src/main/java/com/medplanner/data/db/entitate app/src/test/java/com/medplanner/domain/FuziuneTest.kt
git commit -m "feat: fuziunea, regula generala"
```

---

### Task 4: Fuziunea dozelor — excepția care contează

Regula generală ar pierde confirmări. Din spec §15.6:

> O confirmare bate o stare în așteptare, indiferent de marcajul de timp.

Telefonul A spune `LUATA` la 08:05, telefonul B spune `IN_ASTEPTARE` modificat la 08:07. Ultima scriere ar da `IN_ASTEPTARE`, iar aplicația ar suna din nou pentru o pastilă deja înghițită. Un fapt din lumea reală nu se pierde din cauza unui ceas nesincronizat.

**Files:**
- Modify: `app/src/main/java/com/medplanner/domain/sincronizare/RandSincronizabil.kt`
- Modify: `app/src/main/java/com/medplanner/domain/sincronizare/Fuziune.kt`
- Modify: `app/src/main/java/com/medplanner/data/db/entitate/DozaEntity.kt`
- Test: `app/src/test/java/com/medplanner/domain/FuziuneTest.kt`

**Interfaces:**
- Consumes: `RandSincronizabil`, `castigator` (Task 3), `StareDoza` (existent)
- Produces:
  - `interface DozaSincronizabila : RandSincronizabil { val stare: StareDoza; val confirmatLa: Long? }`
  - `fun <T : DozaSincronizabila> castigatorDoza(local: T?, remote: T?): T?`
  - `DozaEntity` implementează `DozaSincronizabila`

- [ ] **Step 1: Write the failing test**

Adaugă în `app/src/test/java/com/medplanner/domain/FuziuneTest.kt` importurile

```kotlin
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.sincronizare.DozaSincronizabila
import com.medplanner.domain.sincronizare.castigatorDoza
```

și, în clasă, tipul ajutător plus testele:

```kotlin
    private data class RandDoza(
        override val id: String = "d1",
        override val modificatLa: Long,
        override val dispozitivOrigine: String = "a",
        override val stare: StareDoza,
        override val confirmatLa: Long? = null,
    ) : DozaSincronizabila

    @Test
    fun `o confirmare bate o stare in asteptare mai noua`() {
        val luata = RandDoza(modificatLa = 8_05, stare = StareDoza.LUATA, confirmatLa = 8_05)
        val inAsteptare = RandDoza(modificatLa = 8_07, stare = StareDoza.IN_ASTEPTARE)

        // Pastila a fost inghitita. Un ceas nesincronizat nu sterge un fapt din
        // lumea reala — si nici nu suna din nou pentru o doza deja luata.
        assertThat(castigatorDoza(local = inAsteptare, remote = luata)).isEqualTo(luata)
        assertThat(castigatorDoza(local = luata, remote = inAsteptare)).isEqualTo(luata)
    }

    @Test
    fun `o sarire bate o stare in asteptare mai noua`() {
        val sarita = RandDoza(modificatLa = 100, stare = StareDoza.SARITA)
        val inAsteptare = RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE)

        assertThat(castigatorDoza(local = inAsteptare, remote = sarita)).isEqualTo(sarita)
    }

    @Test
    fun `o confirmare bate o sarire mai noua`() {
        val luata = RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 100)
        val sarita = RandDoza(modificatLa = 200, stare = StareDoza.SARITA)

        // Precedenta din spec: LUATA > SARITA > IN_ASTEPTARE.
        assertThat(castigatorDoza(local = sarita, remote = luata)).isEqualTo(luata)
    }

    @Test
    fun `intre doua confirmari castiga cea mai devreme`() {
        val devreme = RandDoza(
            modificatLa = 500,
            dispozitivOrigine = "b",
            stare = StareDoza.LUATA,
            confirmatLa = 100,
        )
        val tarziu = RandDoza(
            modificatLa = 200,
            dispozitivOrigine = "a",
            stare = StareDoza.LUATA,
            confirmatLa = 300,
        )

        // Momentul luarii e faptul; momentul scrierii in baza e doar contabilitate.
        assertThat(castigatorDoza(local = tarziu, remote = devreme)).isEqualTo(devreme)
        assertThat(castigatorDoza(local = devreme, remote = tarziu)).isEqualTo(devreme)
    }

    @Test
    fun `la aceeasi stare fara confirmare se aplica regula generala`() {
        val vechi = RandDoza(modificatLa = 100, stare = StareDoza.IN_ASTEPTARE)
        val nou = RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE)

        assertThat(castigatorDoza(local = vechi, remote = nou)).isEqualTo(nou)
    }

    @Test
    fun `fuziunea dozelor e comutativa pentru orice pereche`() {
        val exemple = listOf(
            RandDoza(modificatLa = 100, stare = StareDoza.IN_ASTEPTARE),
            RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE, dispozitivOrigine = "b"),
            RandDoza(modificatLa = 100, stare = StareDoza.SARITA),
            RandDoza(modificatLa = 300, stare = StareDoza.SARITA, dispozitivOrigine = "b"),
            RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 50),
            RandDoza(modificatLa = 400, stare = StareDoza.LUATA, confirmatLa = 90, dispozitivOrigine = "b"),
        )

        exemple.forEach { x ->
            exemple.forEach { y ->
                assertThat(castigatorDoza(x, y)).isEqualTo(castigatorDoza(y, x))
            }
        }
    }

    @Test
    fun `o doza care lipseste de o parte se preia de cealalta`() {
        val doza = RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 100)

        assertThat(castigatorDoza(local = null, remote = doza)).isEqualTo(doza)
        assertThat(castigatorDoza(local = doza, remote = null)).isEqualTo(doza)
    }
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.FuziuneTest"
```

Expected: FAIL — `Unresolved reference: castigatorDoza`.

- [ ] **Step 3: Write the implementation**

În `RandSincronizabil.kt`, adaugă:

```kotlin
import com.medplanner.domain.model.StareDoza

/**
 * O doza are o regula de fuziune proprie, pentru ca starea ei descrie un fapt
 * din lumea reala, nu doar continutul unui camp.
 */
interface DozaSincronizabila : RandSincronizabil {
    val stare: StareDoza
    val confirmatLa: Long?
}
```

În `Fuziune.kt`, adaugă:

```kotlin
import com.medplanner.domain.model.StareDoza

/**
 * Precedenta din spec, sectiunea 15.6: LUATA > SARITA > IN_ASTEPTARE.
 *
 * O stare mai „hotarata" spune ceva ce s-a intamplat; una in asteptare spune
 * doar ca nu s-a intamplat inca nimic — si absenta unei informatii nu are voie
 * sa stearga o informatie.
 */
private fun precedenta(stare: StareDoza): Int = when (stare) {
    StareDoza.LUATA -> 2
    StareDoza.SARITA -> 1
    StareDoza.IN_ASTEPTARE -> 0
}

/**
 * Fuziunea dozelor: starea bate marcajul de timp.
 *
 * Daca telefonul A spune LUATA la 08:05 si B spune IN_ASTEPTARE modificat la
 * 08:07, rezultatul e LUATA. Cu regula generala, aplicatia ar suna din nou
 * pentru o pastila deja inghitita.
 *
 * Intre doua confirmari castiga `confirmatLa` mai devreme: momentul luarii e
 * faptul, momentul scrierii in baza e doar contabilitate.
 */
fun <T : DozaSincronizabila> castigatorDoza(local: T?, remote: T?): T? {
    if (local == null) return remote
    if (remote == null) return local

    val precedentaLocala = precedenta(local.stare)
    val precedentaRemote = precedenta(remote.stare)
    if (precedentaLocala != precedentaRemote) {
        return if (precedentaLocala > precedentaRemote) local else remote
    }

    if (local.stare == StareDoza.LUATA) {
        val confirmatLocal = local.confirmatLa
        val confirmatRemote = remote.confirmatLa
        if (confirmatLocal != null && confirmatRemote != null && confirmatLocal != confirmatRemote) {
            return if (confirmatLocal < confirmatRemote) local else remote
        }
    }

    return castigator(local, remote)
}
```

- [ ] **Step 4: Fă `DozaEntity` să implementeze interfața**

În `DozaEntity.kt`, adaugă importul `com.medplanner.domain.sincronizare.DozaSincronizabila`, `: DozaSincronizabila` la declarație, și `override` pe `id`, `stare`, `confirmatLa`, `modificatLa`, `dispozitivOrigine`.

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS, suita întreagă.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/sincronizare app/src/main/java/com/medplanner/data/db/entitate/DozaEntity.kt app/src/test/java/com/medplanner/domain/FuziuneTest.kt
git commit -m "feat: fuziunea dozelor — o confirmare nu se pierde niciodata"
```

---

### Task 5: Fereastra de sincronizare a dozelor

Din §15.4: se replică dozele din ultimele 30 de zile plus **toate** cele în așteptare, oricât de vechi. Fără limită, colecția crește nelimitat și consumă cotă de citiri pentru date pe care nimeni nu le deschide de pe al doilea telefon.

Restanțele scapă de limită deliberat: o doză neconfirmată de acum două luni e încă o decizie de luat, nu istorie.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/db/dao/DozaDao.kt`
- Modify: `app/src/main/java/com/medplanner/data/sincronizare/Outbox.kt`
- Test: `app/src/test/java/com/medplanner/data/FereastraSincronizareTest.kt`

**Interfaces:**
- Produces:
  - `DozaDao.deTrimisInFereastra(de: Long): List<DozaEntity>` — înlocuiește `deTrimis()`
  - `ZILE_FEREASTRA_SINCRONIZARE = 30L` în `Outbox`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/FereastraSincronizareTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dozaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class FereastraSincronizareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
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
            ceas = ceas,
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scrieDoza(id: String, cuZileInUrma: Long, stare: StareDoza) {
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = id,
                    programatLa = start.minus(Duration.ofDays(cuZileInUrma)).toEpochMilli(),
                    stare = stare,
                )
            )
        )
    }

    @Test
    fun `o doza recenta se trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 5, stare = StareDoza.LUATA)

        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza veche si rezolvata nu se mai trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.LUATA)

        // Nimeni nu consulta de pe al doilea telefon dozele de acum doua luni.
        assertThat(outbox.aduna().doze).isEmpty()
    }

    @Test
    fun `o restanta veche se trimite oricum`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.IN_ASTEPTARE)

        // O doza neconfirmata de acum doua luni e inca o decizie de luat, nu
        // istorie. Ea apare in restante pe ambele telefoane.
        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza veche si sarita nu se mai trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.SARITA)

        assertThat(outbox.aduna().doze).isEmpty()
    }

    @Test
    fun `limita e la exact 30 de zile`() = runTest {
        scrieDoza("inauntru", cuZileInUrma = 29, stare = StareDoza.LUATA)
        scrieDoza("afara", cuZileInUrma = 31, stare = StareDoza.LUATA)

        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("inauntru")
    }
}
```

Adaugă în `Fixturi.kt` constructorul de entitate:

```kotlin
fun dozaEntity(
    id: String,
    programatLa: Long,
    stare: StareDoza = StareDoza.IN_ASTEPTARE,
    confirmatLa: Long? = null,
    modificatLa: Long = 1L,
    sincronizatLa: Long? = null,
    tratamentId: String = "tr-1",
    persoanaId: String = "pers-1",
    dispozitivOrigine: String = DISPOZITIV,
): DozaEntity = DozaEntity(
    id = id,
    gospodarieId = GOSPODARIE,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = programatLa,
    programatLocal = LocalDateTime.ofInstant(Instant.ofEpochMilli(programatLa), ZONA_RO),
    stare = stare,
    amanatPanaLa = null,
    numarAmanari = 0,
    declansatLa = null,
    confirmatLa = confirmatLa,
    nota = null,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = false,
    sincronizatLa = sincronizatLa,
)
```

cu importul `com.medplanner.data.db.entitate.DozaEntity`.

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.FereastraSincronizareTest"
```

Expected: FAIL — dozele vechi apar în outbox.

- [ ] **Step 3: Write the implementation**

În `DozaDao.kt`, înlocuiește `deTrimis()` cu:

```kotlin
    /**
     * Outbox-ul dozelor, cu fereastra din spec, sectiunea 15.4.
     *
     * Ultimele 30 de zile, plus TOATE dozele in asteptare, oricat de vechi:
     * o doza neconfirmata de acum doua luni e inca o decizie de luat, nu
     * istorie, si trebuie sa apara in restante pe ambele telefoane.
     */
    @Query(
        """
        SELECT * FROM doze
        WHERE (sincronizatLa IS NULL OR sincronizatLa < modificatLa)
          AND (programatLa >= :de OR stare = 'IN_ASTEPTARE')
        """
    )
    suspend fun deTrimisInFereastra(de: Long): List<DozaEntity>
```

În `Outbox.kt`:

```kotlin
    suspend fun aduna(): LotSincronizare {
        val acum = ceas.acum()
        return LotSincronizare(
            persoane = persoane.deTrimis(),
            tratamente = tratamente.deTrimis(),
            doze = doze.deTrimisInFereastra(
                acum.minus(Duration.ofDays(ZILE_FEREASTRA_SINCRONIZARE)).toEpochMilli()
            ),
            miscariStoc = miscari.deTrimis(),
            pana = acum.toEpochMilli(),
        )
    }

    companion object {
        /**
         * Fara limita, colectia de doze creste nelimitat si consuma cota de
         * citiri pentru date pe care nimeni nu le deschide de pe al doilea
         * telefon.
         */
        const val ZILE_FEREASTRA_SINCRONIZARE = 30L
    }
```

cu importul `java.time.Duration`.

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.*"
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner
git commit -m "feat: fereastra de sincronizare — 30 de zile plus toate restantele"
```

---

### Task 6: Transportul, abstract

Aceeași mișcare ca `ProgramatorAlarme` în 1B: o interfață subțire, un fals pentru teste, iar implementarea reală vine mai târziu. Firestore intră în 3C ca a doua implementare, fără ca nimic din ce s-a construit până aici să se schimbe.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/sincronizare/TransportSincronizare.kt`
- Create: `app/src/test/java/com/medplanner/data/TransportFals.kt`

**Interfaces:**
- Produces:
  - `interface TransportSincronizare { suspend fun impinge(lot: LotSincronizare); suspend fun extrage(dupaCursor: Long): LotSincronizare }`
  - `class TransportFals : TransportSincronizare` cu `val impinse: MutableList<LotSincronizare>`, `var deExtras: LotSincronizare`, `var esueazaLaImpingere: Boolean`

- [ ] **Step 1: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/sincronizare/TransportSincronizare.kt`:

```kotlin
package com.medplanner.data.sincronizare

/**
 * Cum ajung randurile de la un telefon la altul.
 *
 * Interfata e tot ce cunoaste restul aplicatiei despre sincronizare. Firestore
 * intra in faza 3C ca implementare; pana atunci, un fals lipeste doua baze in
 * memorie si toata logica de convergenta se verifica pe JVM, fara retea.
 */
interface TransportSincronizare {

    /** Trimite randurile modificate local. */
    suspend fun impinge(lot: LotSincronizare)

    /** Aduce randurile schimbate de altcineva dupa `dupaCursor`. */
    suspend fun extrage(dupaCursor: Long): LotSincronizare
}
```

Creează `app/src/test/java/com/medplanner/data/TransportFals.kt`:

```kotlin
package com.medplanner.data

import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.TransportSincronizare

/**
 * Transport in memorie, pentru testarea unui singur dispozitiv.
 *
 * Retine ce s-a impins, ca testele sa poata verifica nu doar starea finala, ci
 * si ca nu s-a trimis inutil. `esueazaLa…` simuleaza reteaua care cade la
 * mijlocul unei runde.
 *
 * Pentru testul cu doua dispozitive exista `CloudFals` (Task 10), care leaga
 * doua baze si atribuie secvente ca Firestore.
 */
class TransportFals : TransportSincronizare {

    val impinse = mutableListOf<LotSincronizare>()
    var deExtras: LotSincronizare = LotSincronizare()
    var esueazaLaImpingere = false
    var esueazaLaExtragere = false

    override suspend fun impinge(lot: LotSincronizare) {
        if (esueazaLaImpingere) error("retea cazuta la impingere")
        impinse += lot
    }

    override suspend fun extrage(dupaCursor: Long): LotSincronizare {
        if (esueazaLaExtragere) error("retea cazuta la extragere")
        return deExtras
    }
}
```

> `extrage` ignoră `dupaCursor` deliberat: testele de aici pun exact lotul pe care vor să-l vadă aplicat. Filtrarea după cursor e responsabilitatea transportului real, verificată în Task 10 cu `CloudFals`.

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/medplanner/data/sincronizare app/src/test/java/com/medplanner/data/TransportFals.kt
git commit -m "feat: interfata de transport pentru sincronizare, cu un fals pentru teste"
```

---

### Task 7: Aplicarea unui lot remote

Aici e locul unde se pierd modificări dacă e greșit. Fuziunea, scrierea și avansarea cursorului se fac într-o **singură tranzacție**: dacă orice pas cade, nimic nu s-a întâmplat și lotul se cere din nou. Un cursor care avansează peste o aplicare eșuată pierde definitiv modificările sărite — nimeni nu le mai cere vreodată.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/sincronizare/AplicatorRemote.kt`
- Test: `app/src/test/java/com/medplanner/data/AplicatorRemoteTest.kt`

**Interfaces:**
- Consumes: `castigator`, `castigatorDoza` (Task 3-4), `LotSincronizare` (Task 2), `StareSincronizareDao` (Task 1)
- Produces:
  - `data class RaportAplicare(val scrise: Int, val respinse: Int, val aAtinsDoze: Boolean)`
  - `class AplicatorRemote` cu `suspend fun aplica(lot: LotSincronizare): RaportAplicare`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/AplicatorRemoteTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.dozaEntity
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class AplicatorRemoteTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var aplicator: AplicatorRemote

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        aplicator = AplicatorRemote(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            stare = db.stareSincronizareDao(),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `un rand nou remote se scrie local`() = runTest {
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)

        aplicator.aplica(LotSincronizare(persoane = listOf(remote)))

        assertThat(db.persoanaDao().dupaId("p1")?.nume).isEqualTo("Maria")
    }

    @Test
    fun `un rand remote mai vechi nu suprascrie localul`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = null)
        )
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)

        val raport = aplicator.aplica(LotSincronizare(persoane = listOf(remote)))

        assertThat(db.persoanaDao().dupaId("p1")?.nume).isEqualTo("Ioana")
        assertThat(raport.respinse).isEqualTo(1)
    }

    @Test
    fun `un rand aplicat nu se retrimite inapoi`() = runTest {
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = null)

        aplicator.aplica(LotSincronizare(persoane = listOf(remote)))

        // Scris cu sincronizatLa = modificatLa: altfel ar aparea in outbox si ar
        // fi trimis inapoi celui de la care tocmai a venit, la nesfarsit.
        val local = db.persoanaDao().dupaId("p1")!!
        assertThat(local.sincronizatLa).isEqualTo(local.modificatLa)
        assertThat(db.persoanaDao().deTrimis()).isEmpty()
    }

    @Test
    fun `un rand local mai nou ramane in outbox, ca sa plece dincolo`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = null)
        )

        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100))
            )
        )

        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `o confirmare remote bate o stare in asteptare locala mai noua`() = runTest {
        db.dozaDao().insereaza(
            listOf(dozaEntity(id = "d1", programatLa = 1000, stare = StareDoza.IN_ASTEPTARE, modificatLa = 200))
        )
        val remote = dozaEntity(
            id = "d1",
            programatLa = 1000,
            stare = StareDoza.LUATA,
            confirmatLa = 1100,
            modificatLa = 100,
        )

        aplicator.aplica(LotSincronizare(doze = listOf(remote)))

        assertThat(db.dozaDao().dupaId("d1")?.stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `raportul spune daca s-au atins doze`() = runTest {
        val faraDoze = aplicator.aplica(
            LotSincronizare(persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)))
        )
        val cuDoze = aplicator.aplica(
            LotSincronizare(doze = listOf(dozaEntity(id = "d1", programatLa = 1000)))
        )

        // Sincronizatorul re-armeaza alarma doar cand e cazul.
        assertThat(faraDoze.aAtinsDoze).isFalse()
        assertThat(cuDoze.aAtinsDoze).isTrue()
    }

    @Test
    fun `cursorul ia valoarea data de transport, nu marcajul randurilor`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
                cursorNou = 7L,
            )
        )

        // Un cursor calculat din `modificatLa` ar pierde randurile retrimise:
        // marcajul unei confirmari vechi e mai mic decat cursorul celuilalt
        // telefon, deci n-ar ajunge niciodata acolo.
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(7L)
    }

    @Test
    fun `un lot gol nu misca cursorul`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
                cursorNou = 5L,
            )
        )

        aplicator.aplica(LotSincronizare())

        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(5L)
    }

    @Test
    fun `un rand local care castiga se remarcheaza pentru retrimitere`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = 200)
        )

        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(
                    persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)
                ),
                cursorNou = 3L,
            )
        )

        // Localul era deja marcat ca trimis, deci n-ar mai fi plecat niciodata.
        // Fara remarcare, celalalt telefon ramane cu versiunea pierzatoare pe veci.
        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand identic nu se remarcheaza, ca sa nu bucleze la infinit`() = runTest {
        val rand = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 200, sincronizatLa = 200)
        db.persoanaDao().insereaza(rand)

        aplicator.aplica(LotSincronizare(persoane = listOf(rand), cursorNou = 3L))

        // Doua randuri identice: fuziunea nu are ce alege, dar nici n-are ce
        // corecta. Remarcarea neconditionata ar trimite randul inainte si inapoi
        // intre telefoane la fiecare runda, pentru totdeauna.
        assertThat(db.persoanaDao().deTrimis()).isEmpty()
    }

    @Test
    fun `o aplicare care esueaza la mijloc nu avanseaza cursorul si nu scrie nimic`() = runTest {
        // Indexul unic (tratamentId, programatLa) refuza a doua doza.
        val lot = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
            doze = listOf(
                dozaEntity(id = "d1", programatLa = 1000, modificatLa = 500),
                dozaEntity(id = "d2", programatLa = 1000, modificatLa = 500),
            ),
        )

        runCatching { aplicator.aplica(lot) }

        // Totul sau nimic. Un cursor avansat peste o aplicare esuata pierde
        // definitiv modificarile sarite — nimeni nu le mai cere vreodata.
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(0L)
        assertThat(db.persoanaDao().dupaId("p1")).isNull()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.AplicatorRemoteTest"
```

Expected: FAIL — `Unresolved reference: AplicatorRemote`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/sincronizare/AplicatorRemote.kt`:

```kotlin
package com.medplanner.data.sincronizare

import androidx.room.withTransaction
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.StareSincronizareDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.db.entitate.StareSincronizareEntity
import com.medplanner.domain.sincronizare.castigator
import com.medplanner.domain.sincronizare.castigatorDoza
import javax.inject.Inject
import javax.inject.Singleton

data class RaportAplicare(
    val scrise: Int,
    val respinse: Int,
    /** Sincronizatorul re-armeaza alarma numai cand e cazul. */
    val aAtinsDoze: Boolean,
)

/**
 * Fuzioneaza un lot remote in baza locala.
 *
 * Totul se intampla intr-o singura tranzactie, inclusiv avansarea cursorului.
 * Daca orice pas cade, nimic nu s-a intamplat si lotul se cere din nou. Un
 * cursor avansat peste o aplicare esuata pierde definitiv modificarile sarite.
 */
@Singleton
class AplicatorRemote @Inject constructor(
    private val baza: MedPlannerDatabase,
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val stare: StareSincronizareDao,
) {

    suspend fun aplica(lot: LotSincronizare): RaportAplicare {
        if (lot.esteGol) {
            return RaportAplicare(scrise = 0, respinse = 0, aAtinsDoze = false)
        }

        var scrise = 0
        var respinse = 0
        var aAtinsDoze = false

        baza.withTransaction {
            lot.persoane.forEach { remote ->
                val local = persoane.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        persoane.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null && local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        persoane.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.tratamente.forEach { remote ->
                val local = tratamente.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        tratamente.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null && local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        tratamente.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.doze.forEach { remote ->
                val local = doze.dupaIdInclusivSters(remote.id)
                when {
                    castigatorDoza(local, remote) === remote -> {
                        doze.insereaza(listOf(remote.copy(sincronizatLa = remote.modificatLa)))
                        scrise++
                        aAtinsDoze = true
                    }
                    local != null && local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        doze.insereaza(listOf(local.copy(sincronizatLa = null)))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.miscariStoc.forEach { remote ->
                val local = miscari.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        miscari.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null && local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        miscari.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            // In aceeasi tranzactie, deliberat. Valoarea vine de la transport:
            // vezi comentariul de pe `LotSincronizare.cursorNou`.
            if (lot.cursorNou > 0L) {
                stare.scrie(
                    StareSincronizareEntity(
                        id = StareSincronizareEntity.RAND_UNIC,
                        cursor = maxOf(stare.cursor(), lot.cursorNou),
                        ultimaRunda = lot.pana.takeIf { it > 0L },
                    )
                )
            }
        }

        return RaportAplicare(scrise, respinse, aAtinsDoze)
    }
}
```

> Ramura din mijloc — `local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null)` — e cea care face convergența să se închidă, și merită citită de două ori.
>
> Un rând local care câștigă fuziunea era deja marcat ca trimis, deci n-ar mai pleca niciodată; celălalt telefon ar rămâne cu versiunea pierzătoare pentru totdeauna. Remarcarea îl repune în outbox.
>
> Dar remarcarea necondiționată ar trimite rândurile **identice** înainte și înapoi la fiecare rundă, la nesfârșit: A primește propriul rând, „nu câștigă remote", remarchează, retrimite, B la fel. Comparația ignoră `sincronizatLa` fiindcă e contabilitate locală, nu conținut.

- [ ] **Step 4: Adaugă interogările „inclusiv șterse" lipsă**

Fuziunea trebuie să vadă și rândurile șterse logic: altfel o ștergere locală ar arăta ca absență, iar rândul remote ar fi rescris de fiecare dată.

`TratamentDao` are deja `dupaIdInclusivSters`. Adaugă echivalentul în `PersoanaDao`, `DozaDao` și `MiscareStocDao`:

```kotlin
    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM persoane WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): PersoanaEntity?
```

analog pentru `doze` și `miscari_stoc`.

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.AplicatorRemoteTest"
```

Expected: PASS, 9 teste.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/data app/src/test/java/com/medplanner/data/AplicatorRemoteTest.kt
git commit -m "feat: aplicarea unui lot remote, cu cursorul in aceeasi tranzactie"
```

---

### Task 8: Sincronizatorul

Runda completă: împinge ce e local, extrage ce e nou, aplică, re-armează dacă s-au atins doze.

Re-armarea trece prin `ServiciiDoze`, ca orice altă mutație din aplicație. Este intrarea în plus din §15.5 la lista de re-armare din §7.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/sincronizare/Sincronizator.kt`
- Modify: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Test: `app/src/test/java/com/medplanner/data/SincronizatorTest.kt`

**Interfaces:**
- Consumes: `Outbox` (Task 2), `AplicatorRemote` (Task 7), `TransportSincronizare` (Task 6), `ServiciiDoze`
- Produces:
  - `data class RaportSincronizare(val trimise: Int, val primite: Int, val aplicate: Int, val esec: String?)`
  - `class Sincronizator` cu `suspend fun ruleaza(sursa: String): RaportSincronizare`
  - `ServiciiDoze.dupaSincronizare()`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/SincronizatorTest.kt`:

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
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.data.sincronizare.Sincronizator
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
class SincronizatorTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var transport: TransportFals
    private lateinit var sincronizator: Sincronizator
    private lateinit var programator: ProgramatorFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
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

        programator = ProgramatorFals()
        transport = TransportFals()
        val doze = DozaRepository(db.dozaDao(), ceas)
        val servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )

        sincronizator = Sincronizator(
            outbox = Outbox(db.persoanaDao(), db.tratamentDao(), db.dozaDao(), db.miscareStocDao(), ceas),
            aplicator = AplicatorRemote(
                baza = db,
                persoane = db.persoanaDao(),
                tratamente = db.tratamentDao(),
                doze = db.dozaDao(),
                miscari = db.miscareStocDao(),
                stare = db.stareSincronizareDao(),
            ),
            transport = transport,
            servicii = servicii,
            stare = db.stareSincronizareDao(),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `randurile locale nesincronizate se impinge`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))

        val raport = sincronizator.ruleaza("test")

        assertThat(transport.impinse).hasSize(1)
        assertThat(transport.impinse.single().persoane.map { it.id }).containsExactly("p1")
        assertThat(raport.trimise).isEqualTo(1)
    }

    @Test
    fun `nu se impinge nimic cand nu e nimic de trimis`() = runTest {
        sincronizator.ruleaza("test")

        // O runda goala nu trebuie sa coste o scriere in retea.
        assertThat(transport.impinse).isEmpty()
    }

    @Test
    fun `randurile extrase se aplica local`() = runTest {
        transport.deExtras = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p9", nume = "Ion", modificatLa = 100, sincronizatLa = 100))
        )

        sincronizator.ruleaza("test")

        assertThat(db.persoanaDao().dupaId("p9")?.nume).isEqualTo("Ion")
    }

    @Test
    fun `o doza venita din afara re-armeaza alarma`() = runTest {
        transport.deExtras = LotSincronizare(
            doze = listOf(
                dozaEntity(
                    id = "d1",
                    programatLa = start.plusSeconds(3600).toEpochMilli(),
                    modificatLa = 100,
                )
            )
        )

        sincronizator.ruleaza("test")

        // Intrarea in plus din spec 15.5 la lista de re-armare din 7: dozele s-au
        // schimbat sub picioarele motorului, deci alarma trebuie reevaluata.
        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
    }

    @Test
    fun `un lot fara doze nu re-armeaza degeaba`() = runTest {
        transport.deExtras = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p9", modificatLa = 100, sincronizatLa = 100))
        )

        sincronizator.ruleaza("test")

        assertThat(programator.armari).isEmpty()
    }

    @Test
    fun `o impingere esuata nu marcheaza randurile ca trimise`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))
        transport.esueazaLaImpingere = true

        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        // Randul ramane in outbox: altfel o cadere de retea ar sterge tacut o
        // modificare de pe celalalt telefon, pentru totdeauna.
        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `o extragere esuata nu misca cursorul`() = runTest {
        transport.esueazaLaExtragere = true

        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(0L)
    }

    @Test
    fun `un esec nu arunca, ci se raporteaza`() = runTest {
        transport.esueazaLaImpingere = true

        // Sincronizarea ruleaza dintr-un Worker de fundal. O exceptie aruncata
        // acolo devine o notificare de „aplicatia s-a oprit"; un raport devine o
        // linie in ecranul de stare.
        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).contains("impingere")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.SincronizatorTest"
```

Expected: FAIL — `Unresolved reference: Sincronizator`.

- [ ] **Step 3: Adaugă punctul de re-armare în `ServiciiDoze`**

În `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`, după `laSchimbareDeTimp`:

```kotlin
    /**
     * Dupa aplicarea unor modificari remote care ating dozele.
     *
     * Nu regenereaza: dozele se replica ele insele, nu se recalculeaza local din
     * tratamentul venit din afara. Doar alarma trebuie reevaluata.
     */
    suspend fun dupaSincronizare() {
        motor.rearmeaza("sincronizare")
    }
```

- [ ] **Step 4: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/sincronizare/Sincronizator.kt`:

```kotlin
package com.medplanner.data.sincronizare

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.dao.StareSincronizareDao
import javax.inject.Inject
import javax.inject.Singleton

data class RaportSincronizare(
    val trimise: Int = 0,
    val primite: Int = 0,
    val aplicate: Int = 0,
    /** `null` cand runda a mers. Textul e pentru ecranul de stare, nu pentru utilizator. */
    val esec: String? = null,
)

/**
 * O runda de sincronizare.
 *
 * Ordinea e impingere, apoi extragere: celalalt telefon vede modificarile
 * noastre cu o runda mai devreme. Corectitudinea nu depinde de ordine —
 * fuziunea decide la fel in ambele sensuri — dar viteza da.
 *
 * Nimic nu arunca. Sincronizarea ruleaza dintr-un Worker de fundal, iar o
 * exceptie acolo devine o notificare de „aplicatia s-a oprit". Un esec se
 * raporteaza si se reincearca la runda urmatoare.
 */
@Singleton
class Sincronizator @Inject constructor(
    private val outbox: Outbox,
    private val aplicator: AplicatorRemote,
    private val transport: TransportSincronizare,
    private val servicii: ServiciiDoze,
    private val stare: StareSincronizareDao,
) {

    suspend fun ruleaza(sursa: String): RaportSincronizare {
        var trimise = 0

        val deTrimis = runCatching { outbox.aduna() }
            .getOrElse { return RaportSincronizare(esec = "citirea outbox-ului: ${it.message}") }

        if (!deTrimis.esteGol) {
            val impingere = runCatching {
                transport.impinge(deTrimis)
                // Confirmarea vine DUPA impingerea reusita. Altfel o cadere de
                // retea ar sterge tacut o modificare, pentru totdeauna.
                outbox.confirma(deTrimis)
            }
            if (impingere.isFailure) {
                return RaportSincronizare(esec = "impingere: ${impingere.exceptionOrNull()?.message}")
            }
            trimise = deTrimis.numarRanduri
        }

        val primit = runCatching { transport.extrage(stare.cursor()) }
            .getOrElse { return RaportSincronizare(trimise = trimise, esec = "extragere: ${it.message}") }

        val raport = runCatching { aplicator.aplica(primit) }
            .getOrElse {
                return RaportSincronizare(
                    trimise = trimise,
                    primite = primit.numarRanduri,
                    esec = "aplicare: ${it.message}",
                )
            }

        if (raport.aAtinsDoze) {
            servicii.dupaSincronizare()
        }

        return RaportSincronizare(
            trimise = trimise,
            primite = primit.numarRanduri,
            aplicate = raport.scrise,
        )
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.SincronizatorTest"
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.alarm.InvariantAlarmaTest"
```

Expected: PASS. Al doilea confirmă că sincronizarea n-a rupt invariantul.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/test/java/com/medplanner/data/SincronizatorTest.kt
git commit -m "feat: sincronizatorul — o runda completa, care nu arunca niciodata"
```

---

### Task 9: Declanșatoarele

Din §15.5: modificare locală (cu temporizare de ~2 secunde, ca o editare în rafală să producă o singură rundă), deschiderea aplicației, reconectarea la rețea, și un `Worker` periodic la 15 minute ca plasă de siguranță. FCM vine în 3C.

Temporizarea nu se scrie de mână: `ExistingWorkPolicy.REPLACE` pe un nume unic, cu `setInitialDelay(2, SECONDS)`, o dă gratis — fiecare cerere nouă o înlocuiește pe cea care aștepta.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/sincronizare/CerereSincronizare.kt`
- Create: `app/src/main/java/com/medplanner/data/sincronizare/LucratorSincronizare.kt`
- Modify: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Modify: `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/java/com/medplanner/alarm/ReceptorSistem.kt`
- Test: `app/src/test/java/com/medplanner/data/CerereSincronizareTest.kt`

**Interfaces:**
- Produces:
  - `interface CerereSincronizare { fun cere(motiv: String) }` cu `CerereSincronizare.NIMIC`
  - `class CerereSincronizareWorkManager : CerereSincronizare`
  - `object Sincronizare` cu `programeaza(context)` și `acum(context, motiv)`
  - `ServiciiDoze` primește `cerere: CerereSincronizare = CerereSincronizare.NIMIC`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/CerereSincronizareTest.kt`:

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
import com.medplanner.data.sincronizare.CerereSincronizare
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

/** Cerere falsa: numara si retine motivele, ca sa se vada CE a declansat runda. */
private class CerereFalsa : CerereSincronizare {
    val motive = mutableListOf<String>()
    override fun cere(motiv: String) {
        motive += motiv
    }
}

@RunWith(RobolectricTestRunner::class)
class CerereSincronizareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var cerere: CerereFalsa

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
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

        cerere = CerereFalsa()
        val doze = DozaRepository(db.dozaDao(), ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            cerere = cerere,
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `salvarea unui tratament cere sincronizare`() = runTest {
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )

        assertThat(cerere.motive).contains("editare tratament")
    }

    @Test
    fun `confirmarea unei doze cere sincronizare`() = runTest {
        servicii.salveazaPersoana(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        ceas.avanseaza(3 * 3600)
        cerere.motive.clear()

        servicii.confirma(db.dozaDao().aleTratamentului("tr-1").first().id)

        // Confirmarea e informatia cea mai urgenta de dus pe celalalt telefon:
        // fara ea, ingrijitorul primeste o alerta pentru o pastila deja luata.
        assertThat(cerere.motive).contains("confirmare")
    }

    @Test
    fun `re-armarea de dupa sincronizare nu cere iar sincronizare`() = runTest {
        servicii.dupaSincronizare()

        // Altfel fiecare runda ar programa urmatoarea runda, la nesfarsit.
        assertThat(cerere.motive).isEmpty()
    }

    @Test
    fun `pornirea aplicatiei cere sincronizare`() = runTest {
        servicii.laPornire("pornire")

        assertThat(cerere.motive).contains("pornire")
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.CerereSincronizareTest"
```

Expected: FAIL — `Unresolved reference: CerereSincronizare`.

- [ ] **Step 3: Scrie interfața și lucrătorul**

Creează `app/src/main/java/com/medplanner/data/sincronizare/CerereSincronizare.kt`:

```kotlin
package com.medplanner.data.sincronizare

/**
 * „S-a schimbat ceva local, ar fi bine sa sincronizam."
 *
 * Interfata exista ca `ServiciiDoze` sa nu cunoasca WorkManager, si ca testele
 * sa nu aiba nevoie de el. Cererea e o sugestie, nu o garantie: daca telefonul
 * n-are retea, WorkManager asteapta.
 */
interface CerereSincronizare {

    fun cere(motiv: String)

    companion object {
        /** Pentru teste si pentru orice cale in care sincronizarea nu e pornita. */
        val NIMIC: CerereSincronizare = object : CerereSincronizare {
            override fun cere(motiv: String) = Unit
        }
    }
}
```

Creează `app/src/main/java/com/medplanner/data/sincronizare/LucratorSincronizare.kt`:

```kotlin
package com.medplanner.data.sincronizare

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PunctDeIntrareSincronizare {
    fun sincronizator(): Sincronizator
}

/**
 * Acelasi tipar ca LucratorPaza: EntryPoint in loc de @HiltWorker, ca sa nu fie
 * nevoie de androidx.hilt:hilt-work si de o Configuration.Provider proprie.
 */
class LucratorSincronizare(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sincronizator = EntryPointAccessors
            .fromApplication(applicationContext, PunctDeIntrareSincronizare::class.java)
            .sincronizator()

        val raport = sincronizator.ruleaza(inputData.getString(CHEIE_MOTIV) ?: "necunoscut")

        // `retry` si nu `failure`: WorkManager reia cu backoff, ceea ce e exact
        // ce trebuie facut cand reteaua a cazut la mijloc.
        return if (raport.esec == null) Result.success() else Result.retry()
    }

    companion object {
        const val CHEIE_MOTIV = "motiv"
    }
}

object Sincronizare {
    private const val PERIODIC = "sincronizare_periodica"
    private const val ACUM = "sincronizare_acum"

    private val doarCuRetea = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Plasa de siguranta: la 15 minute, cand exista retea. */
    fun programeaza(context: Context) {
        val cerere = PeriodicWorkRequestBuilder<LucratorSincronizare>(15, TimeUnit.MINUTES)
            .setConstraints(doarCuRetea)
            .setInputData(workDataOf(LucratorSincronizare.CHEIE_MOTIV to "periodic"))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, cerere)
    }

    /**
     * Runda imediata, cu doua secunde de asteptare.
     *
     * Temporizarea nu se scrie de mana: REPLACE pe un nume unic o da gratis —
     * fiecare cerere noua o inlocuieste pe cea care astepta, deci o editare in
     * rafala produce o singura runda, nu zece.
     */
    fun acum(context: Context, motiv: String) {
        val cerere = OneTimeWorkRequestBuilder<LucratorSincronizare>()
            .setConstraints(doarCuRetea)
            .setInitialDelay(2, TimeUnit.SECONDS)
            .setInputData(workDataOf(LucratorSincronizare.CHEIE_MOTIV to motiv))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(ACUM, ExistingWorkPolicy.REPLACE, cerere)
    }
}

@Singleton
class CerereSincronizareWorkManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : CerereSincronizare {

    // runCatching: WorkManager se initializeaza printr-un ContentProvider si nu
    // e garantat gata pe orice cale de apel. O sincronizare amanata nu are voie
    // sa opreasca o confirmare de doza.
    override fun cere(motiv: String) {
        runCatching { Sincronizare.acum(context, motiv) }
    }
}
```

- [ ] **Step 4: Leagă cererea în `ServiciiDoze`**

În `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`, adaugă parametrul la constructor:

```kotlin
    private val miscariStoc: MiscareStocDao,
    private val cerere: CerereSincronizare = CerereSincronizare.NIMIC,
) {
```

apoi introdu punctul unic și înlocuiește **fiecare** `motor.rearmeaza(x)` cu `dupaMutatie(x)`, cu o singură excepție notată mai jos:

```kotlin
    /**
     * Sfarsitul oricarei mutatii: reevalueaza alarma si sugereaza o runda de
     * sincronizare.
     *
     * Un singur loc, ca sa nu existe o cale de scriere care sa uite unul dintre
     * cele doua. `dupaSincronizare` NU trece pe aici — ar programa runda
     * urmatoare la fiecare runda, la nesfarsit.
     */
    private suspend fun dupaMutatie(sursa: String) {
        motor.rearmeaza(sursa)
        cerere.cere(sursa)
    }
```

`dupaSincronizare()` rămâne cu `motor.rearmeaza("sincronizare")` direct.

În `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt`, adaugă legătura:

```kotlin
    @Binds
    @Singleton
    abstract fun cerereSincronizare(impl: CerereSincronizareWorkManager): CerereSincronizare
```

- [ ] **Step 5: Programează lucrătorul acolo unde e programat și câinele de pază**

În `ActivitatePrincipala.onCreate`, lângă `Paza.programeaza(this)`:

```kotlin
        runCatching { Sincronizare.programeaza(this) }
```

În `ReceptorSistem`, la fel, unde se programează paza. Motivul e același documentat în `MedPlannerApp`: WorkManager se inițializează printr-un `ContentProvider` și nu e gata în `Application.onCreate`.

- [ ] **Step 6: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS. Testele existente care construiesc `ServiciiDoze` manual nu se schimbă — parametrul are valoare implicită.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/medplanner app/src/test/java/com/medplanner/data/CerereSincronizareTest.kt
git commit -m "feat: declansatoarele de sincronizare, cu temporizare prin REPLACE"
```

---

### Task 10: Două dispozitive

Testul care justifică toată faza. Două baze Room în memorie, un „cloud" fals care le leagă și numerotează scrierile ca Firestore, și cele cinci scenarii obligatorii din §15.10.

Dacă acest test trece, sincronizarea e corectă. Dacă nu, restul nu contează.

**Files:**
- Create: `app/src/test/java/com/medplanner/data/CloudFals.kt`
- Test: `app/src/test/java/com/medplanner/data/DouaDispozitiveTest.kt`

**Interfaces:**
- Consumes: tot ce s-a construit până acum
- Produces: `class CloudFals` cu `fun transport(): TransportSincronizare`

- [ ] **Step 1: Scrie cloud-ul fals**

Creează `app/src/test/java/com/medplanner/data/CloudFals.kt`:

```kotlin
package com.medplanner.data

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.TransportSincronizare

/**
 * Un Firestore in miniatura.
 *
 * Fiecare scriere primeste urmatoarea secventa, ca `updateTime`. Extragerea
 * intoarce tot ce are secventa mai mare decat cursorul cerut. Cloud-ul NU
 * fuzioneaza — ultima scriere primita ramane —, exact ca Firestore; convergenta
 * e treaba dispozitivelor.
 */
class CloudFals {

    private var secventa = 0L
    private val persoane = mutableMapOf<String, Pair<Long, PersoanaEntity>>()
    private val tratamente = mutableMapOf<String, Pair<Long, TratamentEntity>>()
    private val doze = mutableMapOf<String, Pair<Long, DozaEntity>>()
    private val miscari = mutableMapOf<String, Pair<Long, MiscareStocEntity>>()

    var offline = false

    fun transport(): TransportSincronizare = object : TransportSincronizare {

        override suspend fun impinge(lot: LotSincronizare) {
            if (offline) error("fara retea")
            lot.persoane.forEach { persoane[it.id] = ++secventa to it }
            lot.tratamente.forEach { tratamente[it.id] = ++secventa to it }
            lot.doze.forEach { doze[it.id] = ++secventa to it }
            lot.miscariStoc.forEach { miscari[it.id] = ++secventa to it }
        }

        override suspend fun extrage(dupaCursor: Long): LotSincronizare {
            if (offline) error("fara retea")

            val persoaneNoi = persoane.values.filter { it.first > dupaCursor }
            val tratamenteNoi = tratamente.values.filter { it.first > dupaCursor }
            val dozeNoi = doze.values.filter { it.first > dupaCursor }
            val miscariNoi = miscari.values.filter { it.first > dupaCursor }

            val maxim = (persoaneNoi + tratamenteNoi + dozeNoi + miscariNoi)
                .maxOfOrNull { it.first } ?: dupaCursor

            return LotSincronizare(
                persoane = persoaneNoi.map { it.second },
                tratamente = tratamenteNoi.map { it.second },
                doze = dozeNoi.map { it.second },
                miscariStoc = miscariNoi.map { it.second },
                cursorNou = maxim,
            )
        }
    }
}
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/DouaDispozitiveTest.kt`:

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
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.data.sincronizare.Sincronizator
import com.medplanner.domain.model.StareDoza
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class DouaDispozitiveTest {

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()

    private lateinit var cloud: CloudFals
    private lateinit var a: Telefon
    private lateinit var b: Telefon

    /** Un telefon complet: baza proprie, motor de alarme propriu, sincronizator propriu. */
    private inner class Telefon(nume: String, val cloud: CloudFals) {
        val ceas = CeasFix(start)
        val programator = ProgramatorFals()
        val db: MedPlannerDatabase
        val servicii: ServiciiDoze
        val sincronizator: Sincronizator

        init {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val direct = Executor { it.run() }
            db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryExecutor(direct)
                .setTransactionExecutor(direct)
                .build()

            val identitate = object : IdentitateDispozitiv {
                override val dispozitivId = nume
                override val gospodarieId = "gosp"
            }

            val doze = DozaRepository(db.dozaDao(), ceas)
            servicii = ServiciiDoze(
                doze = doze,
                tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
                persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
                regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
                motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
                ceas = ceas,
                miscariStoc = db.miscareStocDao(),
            )

            sincronizator = Sincronizator(
                outbox = Outbox(db.persoanaDao(), db.tratamentDao(), db.dozaDao(), db.miscareStocDao(), ceas),
                aplicator = AplicatorRemote(
                    baza = db,
                    persoane = db.persoanaDao(),
                    tratamente = db.tratamentDao(),
                    doze = db.dozaDao(),
                    miscari = db.miscareStocDao(),
                    stare = db.stareSincronizareDao(),
                ),
                transport = cloud.transport(),
                servicii = servicii,
                stare = db.stareSincronizareDao(),
            )
        }
    }

    @Before
    fun pregateste() {
        cloud = CloudFals()
        a = Telefon("aaa", cloud)
        b = Telefon("bbb", cloud)
    }

    @After
    fun inchide() {
        a.db.close()
        b.db.close()
    }

    /**
     * Runde alternate pana cand nu mai are nimeni nimic de spus.
     *
     * Trei treceri ajung pentru orice scenariu de aici: una ca sa plece
     * modificarile, una ca sa vina inapoi corectiile, una ca sa se aseze.
     */
    private suspend fun sincronizeazaPanaLaLiniste() {
        repeat(3) {
            a.sincronizator.ruleaza("test")
            b.sincronizator.ruleaza("test")
        }
    }

    private suspend fun stareaComuna(): Pair<List<String>, List<String>> =
        a.db.tratamentDao().toateActive().map { "${it.id}:${it.denumire}" }.sorted() to
            b.db.tratamentDao().toateActive().map { "${it.id}:${it.denumire}" }.sorted()

    /** Redenumeste tratamentul direct in baza, ocolind ceasul serviciilor. */
    private suspend fun Telefon.redenumeste(id: String, denumire: String, laMomentul: Long) {
        val existent = db.tratamentDao().dupaIdInclusivSters(id)!!
        db.tratamentDao().insereaza(
            existent.copy(denumire = denumire, modificatLa = laMomentul, sincronizatLa = null)
        )
    }

    @Test
    fun `scenariul 1 — ambele editeaza acelasi tratament offline si converg la reconectare`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()

        cloud.offline = true
        a.redenumeste("tr-1", "Nolpaza", laMomentul = start.toEpochMilli() + 60_000L)
        b.redenumeste("tr-1", "Concor", laMomentul = start.toEpochMilli() + 120_000L)

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Ultima scriere castiga, si castiga la fel pe amandoua. Care anume a
        // castigat conteaza mai putin decat faptul ca nu s-au despartit.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Concor")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Concor")
    }

    @Test
    fun `scenariul 1 bis — la marcaje egale converg tot, fara sa se certe`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()

        cloud.offline = true
        val acelasiMoment = start.toEpochMilli() + 60_000L
        a.redenumeste("tr-1", "Nolpaza", acelasiMoment)
        b.redenumeste("tr-1", "Concor", acelasiMoment)

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Departajarea dupa dispozitivOrigine: „aaa" < „bbb". Arbitrar, dar
        // identic pe ambele telefoane — altfel si-ar retrimite la nesfarsit
        // fiecare versiunea proprie.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
    }

    @Test
    fun `scenariul 2 — o confirmare bate o sarire, pe ambele telefoane`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()

        val dozaId = a.db.dozaDao().aleTratamentului("tr-1").first().id
        cloud.offline = true

        a.ceas.avanseaza(3 * 3600)
        a.servicii.confirma(dozaId)

        b.ceas.avanseaza(4 * 3600) // B decide mai tarziu, dar gresit
        b.servicii.sari(dozaId)

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Pastila a fost inghitita. Un ceas nesincronizat nu sterge faptul.
        assertThat(a.db.dozaDao().dupaId(dozaId)?.stare).isEqualTo(StareDoza.LUATA)
        assertThat(b.db.dozaDao().dupaId(dozaId)?.stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `scenariul 3 — o editare de dupa o stergere readuce randul, pe ambele`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()

        cloud.offline = true
        a.ceas.avanseaza(60)
        a.servicii.stergeTratament("tr-1")

        b.ceas.avanseaza(120) // B lucreaza mai tarziu pe el
        val alB = b.db.tratamentDao().dupaId("tr-1")!!
        b.db.tratamentDao().insereaza(
            alB.copy(
                denumire = "Nolpaza",
                modificatLa = b.ceas.acum().toEpochMilli(),
                sincronizatLa = null,
            )
        )

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Regula din spec 15.6: o editare ulterioara unei stergeri readuce randul.
        // Cineva a sters din greseala si celalalt a continuat sa lucreze pe el.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
    }

    @Test
    fun `scenariul 4 — o doza venita din afara re-armeaza alarma locala`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )

        assertThat(b.programator.armata()).isNull()

        sincronizeazaPanaLaLiniste()

        // B n-a facut nimic; a primit doze si si-a armat singur alarma din
        // propriul Room. Programarile nu se replica, datele da.
        val primaLaB = b.db.dozaDao().urmatoareaScadenta(b.ceas.acum().toEpochMilli())
        assertThat(primaLaB).isNotNull()
        assertThat(b.programator.armata()?.dozaId).isEqualTo(primaLaB!!.id)
    }

    @Test
    fun `scenariul 5 — o runda intrerupta nu pierde nimic si nu avanseaza cursorul`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )

        cloud.offline = true
        val raport = a.sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        assertThat(a.db.stareSincronizareDao().cursor()).isEqualTo(0L)
        // Nimic nu s-a marcat ca trimis, deci nimic nu s-a pierdut.
        assertThat(a.db.persoanaDao().deTrimis()).isNotEmpty()

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        assertThat(b.db.persoanaDao().dupaId("pers-1")?.nume).isEqualTo("Maria")
    }

    @Test
    fun `randurile identice nu circula la nesfarsit intre telefoane`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        sincronizeazaPanaLaLiniste()

        // Dupa ce totul s-a asezat, o runda in plus nu trebuie sa mai trimita nimic.
        val raport = a.sincronizator.ruleaza("test")

        assertThat(raport.trimise).isEqualTo(0)
    }

    @Test
    fun `starea finala e identica pe ambele telefoane`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(id = "tr-1", ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        b.ceas.avanseaza(10)
        sincronizeazaPanaLaLiniste()
        b.servicii.salveazaTratament(
            tratamentProgramat(id = "tr-2", ore = listOf(LocalTime.of(20, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()

        val (laA, laB) = stareaComuna()
        assertThat(laA).isEqualTo(laB)
        assertThat(laA).hasSize(2)
    }
}
```

> Editările din scenariile 1 și 3 se scriu direct prin DAO, nu prin `ServiciiDoze`, ca `modificatLa` să poată fi ales exact. Prin servicii, marcajul vine de la `Ceas` și n-ai cum să construiești o egalitate perfectă — cazul care verifică departajarea.

- [ ] **Step 3: Run test to verify it fails, then fix until green**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.DouaDispozitiveTest"
```

Aici e locul unde apar defectele reale de convergență. Când un scenariu pică, **nu ajusta testul** — testul spune ce trebuie să se întâmple, iar spec §15.6 spune de ce. Caută cauza în fuziune, în outbox sau în cursor.

- [ ] **Step 4: Commit**

```bash
git add app/src/test/java/com/medplanner/data
git commit -m "test: doua dispozitive converg — cele cinci scenarii din spec"
```

---

### Task 11: Ce vede utilizatorul

Sincronizarea care merge e invizibilă. Sincronizarea care nu merge trebuie să fie vizibilă, altfel cineva se bazează pe un al doilea telefon care nu s-a actualizat de trei zile.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/SectiuneSincronizare.kt`
- Create: `app/src/main/java/com/medplanner/ui/setari/ModelSincronizare.kt`
- Modify: `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/SectiuneSincronizareTest.kt`

**Interfaces:**
- Consumes: `Sincronizator`, `StareSincronizareDao`, `DispozitivDao`
- Produces:
  - `data class StareEcranSincronizare(val ultimaRunda: Long?, val deTrimis: Int, val dispozitive: Int, val esec: String?, val inLucru: Boolean)`
  - `internal fun textUltimaSincronizare(ultimaRunda: Long?, acum: Long): String`
  - `@Composable fun SectiuneSincronizare(stare: StareEcranSincronizare, laSincronizareAcum: () -> Unit)`

- [ ] **Step 1: Adaugă textele**

În `strings.xml`, înainte de `</resources>`:

```xml
    <string name="sincronizare_titlu">Sincronizare</string>
    <string name="sincronizare_explicatie">Datele se trimit între telefoanele din familie. Alarmele sună oricum, chiar și fără internet.</string>
    <string name="sincronizare_acum">Sincronizează acum</string>
    <string name="sincronizare_niciodata">Nu s-a sincronizat încă niciodată.</string>
    <string name="sincronizare_de_trimis">%1$d modificări așteaptă să plece.</string>
```

- [ ] **Step 2: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/SectiuneSincronizareTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.setari.SectiuneSincronizare
import com.medplanner.ui.setari.StareEcranSincronizare
import com.medplanner.ui.setari.textUltimaSincronizare
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectiuneSincronizareTest {

    @get:Rule val compose = createComposeRule()

    private val acum = 1_000_000_000L

    @Test
    fun `fara nicio runda se spune asta, nu se afiseaza o data falsa`() {
        assertThat(textUltimaSincronizare(null, acum))
            .isEqualTo("Nu s-a sincronizat încă niciodată.")
    }

    @Test
    fun `o sincronizare recenta se scrie in cuvinte`() {
        assertThat(textUltimaSincronizare(acum - 30_000L, acum))
            .isEqualTo("Sincronizat acum câteva secunde.")
    }

    @Test
    fun `o sincronizare de acum cateva minute se scrie in minute`() {
        assertThat(textUltimaSincronizare(acum - 5 * 60_000L, acum))
            .isEqualTo("Sincronizat acum 5 min.")
    }

    @Test
    fun `o sincronizare veche de ore se scrie in ore`() {
        assertThat(textUltimaSincronizare(acum - 3 * 3_600_000L, acum))
            .isEqualTo("Sincronizat acum 3 h.")
    }

    @Test
    fun `o sincronizare veche de zile se scrie in zile`() {
        assertThat(textUltimaSincronizare(acum - 2 * 86_400_000L, acum))
            .isEqualTo("Sincronizat acum 2 zile.")
    }

    @Test
    fun `modificarile care asteapta se numara pe ecran`() {
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(ultimaRunda = null, deTrimis = 3),
                    laSincronizareAcum = {},
                )
            }
        }

        compose.onNodeWithText("3 modificări așteaptă să plece.").assertIsDisplayed()
    }

    @Test
    fun `un esec se afiseaza cu semn text, nu doar cu culoare`() {
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(esec = "fără rețea"),
                    laSincronizareAcum = {},
                )
            }
        }

        compose.onNodeWithText("! Ultima încercare a eșuat: fără rețea").assertIsDisplayed()
    }

    @Test
    fun `butonul cere o runda`() {
        var cerut = false
        compose.setContent {
            TemaMedPlanner {
                SectiuneSincronizare(
                    stare = StareEcranSincronizare(),
                    laSincronizareAcum = { cerut = true },
                )
            }
        }

        compose.onNodeWithText("Sincronizează acum").performClick()

        assertThat(cerut).isTrue()
    }
}
```

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/setari/SectiuneSincronizare.kt`:

```kotlin
package com.medplanner.ui.setari

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.medplanner.R

data class StareEcranSincronizare(
    val ultimaRunda: Long? = null,
    val deTrimis: Int = 0,
    val dispozitive: Int = 1,
    val esec: String? = null,
    val inLucru: Boolean = false,
)

/**
 * „Acum trei ore" spune ceva; „1787509620891" nu spune nimic.
 *
 * Pragurile sunt grosiere deliberat: nimeni n-are nevoie de secunde, iar
 * intrebarea reala e „e proaspat sau nu".
 */
internal fun textUltimaSincronizare(ultimaRunda: Long?, acum: Long): String {
    if (ultimaRunda == null) return "Nu s-a sincronizat încă niciodată."

    val minute = (acum - ultimaRunda) / 60_000L
    return when {
        minute < 1L -> "Sincronizat acum câteva secunde."
        minute < 60L -> "Sincronizat acum $minute min."
        minute < 60L * 24L -> "Sincronizat acum ${minute / 60L} h."
        else -> "Sincronizat acum ${minute / (60L * 24L)} zile."
    }
}

@Composable
fun SectiuneSincronizare(
    stare: StareEcranSincronizare,
    laSincronizareAcum: () -> Unit,
    acum: Long = System.currentTimeMillis(),
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.sincronizare_titlu), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.sincronizare_explicatie),
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(
            text = textUltimaSincronizare(stare.ultimaRunda, acum),
            style = MaterialTheme.typography.bodyLarge,
        )

        if (stare.deTrimis > 0) {
            Text(
                text = stringResource(R.string.sincronizare_de_trimis, stare.deTrimis),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        stare.esec?.let {
            // Semn text, nu doar culoare — regula din spec, sectiunea 8.7.
            Text("! Ultima încercare a eșuat: $it", style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedButton(
            onClick = laSincronizareAcum,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.sincronizare_acum)) }
    }
}
```

Creează `ModelSincronizare.kt` după tiparul lui `ModelBackup`: expune `StareEcranSincronizare` dintr-un `StateFlow`, citind `StareSincronizareDao`, numărul de rânduri din outbox și numărul de dispozitive; `sincronizeazaAcum()` lansează `sincronizator.ruleaza("manual")` în `viewModelScope` și publică rezultatul.

Leagă secțiunea în `EcranSetari` printr-un al doilea parametru-lambda, `sectiuneSincronizare: @Composable () -> Unit`, lângă `sectiuneBackup`, și completează-l în `ActivitatePrincipala` la fel ca pe celălalt.

- [ ] **Step 4: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest
```

Expected: PASS.

- [ ] **Step 5: Verifică pe emulator**

```bash
gradlew.bat :app:assembleDebug
```

Setări → secțiunea Sincronizare. Fără transport real, „Sincronizează acum" raportează un eșec — corect, și exact ce trebuie să arate până în 3C.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/medplanner/ui app/src/main/res/values/strings.xml app/src/test/java/com/medplanner/ui/SectiuneSincronizareTest.kt
git commit -m "feat: starea sincronizarii in Setari"
```

---

## Verificare finală, înainte de merge

- [ ] `gradlew.bat :app:testDebugUnitTest --rerun-tasks` — verde
- [ ] `gradlew.bat :app:assembleDebug` — se construiește
- [ ] `DouaDispozitiveTest` — toate cele cinci scenarii, cu scenariul 1 rescris
- [ ] `InvariantAlarmaTest` — verde; sincronizarea nu ocolește motorul
- [ ] `PuritateDomeniuTest` — verde; fuziunea a rămas fără Android
- [ ] `MigrareBazaTest` — verde; datele dinainte de sincronizare supraviețuiesc
- [ ] Emulator: aplicația pornește pe o bază **migrată**, nu creată din nou — instalează versiunea de dinainte de 3A, adaugă o persoană, apoi instalează versiunea nouă peste ea

## Ce urmează

- **3B — Rutare și escaladare.** Alarme doar pentru persoanele proprii (§15.7), alarme de veghe pentru îngrijitor (§15.8), cu textul care distinge „nu a confirmat" de „telefonul nu s-a sincronizat de trei ore". Are nevoie de `ultimulSemnDeViata` din 3A.
- **3C — Firebase.** Adaptorul Firestore ca a doua implementare a lui `TransportSincronizare`, Auth, codul de invitație de șase cifre, regulile de securitate, FCM. Cere un proiect Firebase cu regiunea `europe-west`, care nu se mai poate schimba ulterior.
