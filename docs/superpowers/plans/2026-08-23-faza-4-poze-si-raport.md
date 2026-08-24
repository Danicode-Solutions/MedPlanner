# MedPlanner Faza 4 — Poze și raport

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cine se trezește la 3 dimineața vede poza cutiei, nu doar numele scris pe ecran. Și cine merge la control pleacă cu o hârtie pe care medicul o poate citi.

**Architecture:** Pozele stau în stocarea internă a aplicației, redimensionate înainte de salvare — regula de dimensiune e cerință de produs, nu optimizare. Raportul se construiește ca HTML pur, testabil pe șir, și abia apoi trece prin `WebView` ca să devină PDF. Ambele merg complet local; sincronizarea pozelor așteaptă 3C.

**Tech Stack:** Kotlin · `BitmapFactory` · `ActivityResultContracts` · `FileProvider` · `PrintDocumentAdapter` · Jetpack Compose · Robolectric

**Spec:** [docs/superpowers/specs/2026-08-23-medplanner-design.md](../specs/2026-08-23-medplanner-design.md) — secțiunile 9.2 și 9.3

**Planuri precedente:** [1A](2026-08-23-faza-1a-fundatie-si-domeniu.md), [1B](2026-08-23-faza-1b-motorul-de-alarme.md), [1C](2026-08-23-faza-1c-interfata.md), [Faza 2](2026-08-23-faza-2-memorie.md), [3A](2026-08-23-faza-3a-replicare-offline.md), [3B](2026-08-23-faza-3b-rutare-si-escaladare.md) — livrate, 489 de teste

---

## De ce poza contează

Din spec §9.3: *„utilitatea reală fiind identificarea cutiei corecte dintre mai multe similare."*

Nu e o înfrumusețare a listei. Cineva de 75 de ani, trezit la 3 dimineața, cu patru cutii albe pe noptieră, are nevoie să vadă **care**. De asta poza apare mare pe ecranul de alarmă, și de asta task-ul acela nu e opțional.

## Ce așteaptă 3C

Sincronizarea pozelor prin Firebase Storage. Până atunci pozele sunt strict locale — se replică prin backup, nu prin rețea. `pozaCale` se sincronizează deja ca orice câmp de tratament, ceea ce înseamnă că **al doilea telefon primește o cale către un fișier pe care nu-l are**. Task 5 tratează cazul explicit: fără fișier, se afișează textul, nu un chenar gol.

## Global Constraints

- **Redimensionarea nu e optimizare, e cerință.** Maximum 1280px pe latura lungă, JPEG calitate 80, înainte de salvare (§9.3). Fără ea, 40 de tratamente înseamnă peste 150 MB de arhivă, iar backup-ul — funcția care există ca să salveze datele — devine cea care le face imposibil de salvat.
- **Nicio permisiune nouă.** Captura merge prin intentul camerei de sistem sau `PickVisualMedia`; niciuna nu cere permisiuni. `FileProvider` acoperă și ieșirea camerei, și trimiterea PDF-ului.
- **Pozele stau în stocarea internă**, `filesDir/photos/<uuid>.jpg`, inaccesibilă altor aplicații fără root — aceeași promisiune ca datele (§10).
- **O poză lipsă nu strică niciun ecran.** Fișierul poate lipsi: venit prin sincronizare fără conținut, șters de utilizator din afara aplicației, sau pierdut la o restaurare parțială. Fiecare loc care afișează o poză trebuie să arate ceva sensibil fără ea.
- **HTML-ul raportului escapează tot ce vine de la utilizator.** Un medicament numit `Aspirin <100mg>` nu are voie să rupă tabelul, iar `&` e cel mai frecvent caracter care o face.
- **Raportul nu inventează date.** Aceleași surse ca ecranul de Istoric — aceeași `statisticiDin`, același `istoric`. Două calcule diferite ale aderenței, unul pe ecran și unul pe hârtia dusă la medic, ar fi mai rău decât niciun raport.
- **Nicio migrare de bază de date.** `Tratament.pozaCale` și `TratamentEntity.pozaCale` există din faza 1A, nefolosite până acum. Versiunea schemei rămâne 2, iar `MigrareTest` nu se atinge.
- `Instant.now()` nu se apelează nicăieri. Se folosește `Ceas`.
- Pachetul `com.medplanner.domain` rămâne fără importuri `android.*` / `androidx.*`.
- Textele vizibile stau în `strings.xml`, în română. Raportul e în română, cu diacritice — motivul pentru care ruta HTML a fost aleasă în locul desenării pe `Canvas`.
- Testele rulează pe JVM. Ce nu se poate testa acolo — randarea `WebView`, dialogul camerei — se consemnează în matricea manuală.

---

## Structura de fișiere

```
app/src/main/java/com/medplanner/
├── domain/
│   ├── poze/Redimensionare.kt            Task 1   ce dimensiuni, pur
│   └── raport/
│       ├── RaportMedic.kt                Task 8   ce contine raportul, pur
│       └── HtmlRaport.kt                 Task 9   HTML-ul, pur si escapat
├── data/
│   ├── poze/
│   │   ├── StocarePoze.kt                Task 2   salvare, citire, stergere
│   │   └── CuratatorPoze.kt              Task 7   fisierele nereferite
│   └── backup/ArhivaBackup.kt            Task 6   pozele intra in arhiva
├── alarm/PregatireAlarma.kt              Task 5   randul poarta si poza
└── ui/
    ├── comun/AlegePoza.kt                Task 3   camera sau galerie
    ├── comun/MiniaturaPoza.kt            Task 4
    ├── tratament/EcranAsistent.kt        Task 3   poza in pasul 1
    ├── persoane/EcranFisaPersoana.kt     Task 4   miniatura in card
    ├── alarma/EcranAlarma.kt             Task 5   ⭐ poza mare
    └── istoric/
        ├── EcranIstoric.kt               Task 12  butonul de raport
        └── GenerarePdf.kt                Task 10-11 PrintDocumentAdapter, ACTION_SEND
```

Teste:

```
app/src/test/java/com/medplanner/
├── domain/
│   ├── RedimensionareTest.kt             Task 1
│   ├── RaportMedicTest.kt                Task 8   ⭐ aceleasi cifre ca ecranul
│   └── HtmlRaportTest.kt                 Task 9   ⭐ escaparea
├── data/
│   ├── StocarePozeTest.kt                Task 2
│   ├── PozeInArhivaTest.kt               Task 6
│   └── CuratatorPozeTest.kt              Task 7
└── ui/
    ├── EcranAlarmaPozaTest.kt            Task 5
    └── MiniaturaPozaTest.kt              Task 4
```

---

# Partea A — Pozele

### Task 1: Ce dimensiuni, exact

Regula din spec are două jumătăți: latura lungă la 1280, și calitatea JPEG 80. Prima e aritmetică și merită să fie pură — e locul unde o greșeală face pozele fie ilizibile, fie enorme.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/poze/Redimensionare.kt`
- Test: `app/src/test/java/com/medplanner/domain/RedimensionareTest.kt`

**Interfaces:**
- Produces:
  - `data class Dimensiuni(val latime: Int, val inaltime: Int)`
  - `fun dimensiuniTinta(sursa: Dimensiuni, maxLaturaLunga: Int = MAX_LATURA): Dimensiuni`
  - `fun esantionare(sursa: Dimensiuni, tinta: Dimensiuni): Int`
  - `const val MAX_LATURA = 1280`, `const val CALITATE_JPEG = 80`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/domain/RedimensionareTest.kt`:

```kotlin
package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.poze.Dimensiuni
import com.medplanner.domain.poze.dimensiuniTinta
import com.medplanner.domain.poze.esantionare
import org.junit.Test

class RedimensionareTest {

    @Test
    fun `o poza mai mica decat limita ramane neatinsa`() {
        val sursa = Dimensiuni(800, 600)

        // Nu marim niciodata: o poza mica marita e doar o poza mica, mai grea.
        assertThat(dimensiuniTinta(sursa, maxLaturaLunga = 1280)).isEqualTo(sursa)
    }

    @Test
    fun `o poza lata se micsoreaza pe latime, cu proportia pastrata`() {
        val tinta = dimensiuniTinta(Dimensiuni(4000, 3000), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(1280)
        assertThat(tinta.inaltime).isEqualTo(960)
    }

    @Test
    fun `o poza inalta se micsoreaza pe inaltime`() {
        // Poza facuta cu telefonul tinut vertical — cazul obisnuit.
        val tinta = dimensiuniTinta(Dimensiuni(3000, 4000), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(960)
        assertThat(tinta.inaltime).isEqualTo(1280)
    }

    @Test
    fun `o poza patrata ramane patrata`() {
        assertThat(dimensiuniTinta(Dimensiuni(2000, 2000), maxLaturaLunga = 1280))
            .isEqualTo(Dimensiuni(1280, 1280))
    }

    @Test
    fun `latura scurta nu ajunge niciodata zero`() {
        // O poza panoramica extrema: 8000x100. Impartita naiv, inaltimea ar
        // deveni 16 dupa rotunjire in jos — dar niciodata 0, care ar face
        // createScaledBitmap sa arunce.
        val tinta = dimensiuniTinta(Dimensiuni(8000, 100), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(1280)
        assertThat(tinta.inaltime).isAtLeast(1)
    }

    @Test
    fun `esantionarea e o putere a lui doi`() {
        // BitmapFactory rotunjeste inSampleSize in jos la o putere a lui doi;
        // daca o calculam noi altfel, obtinem alta dimensiune decat cea ceruta.
        listOf(1, 2, 4, 8).forEach { asteptat ->
            val sursa = Dimensiuni(1280 * asteptat, 960 * asteptat)
            assertThat(esantionare(sursa, Dimensiuni(1280, 960))).isEqualTo(asteptat)
        }
    }

    @Test
    fun `esantionarea nu coboara sub unu`() {
        // Sursa deja mai mica decat tinta: nu are sens sa esantionam.
        assertThat(esantionare(Dimensiuni(400, 300), Dimensiuni(1280, 960))).isEqualTo(1)
    }

    @Test
    fun `esantionarea nu sare peste tinta`() {
        // 3000/1280 = 2.34. Esantionarea cu 4 ar da 750px — sub tinta, deci
        // poza ar iesi mai mica si mai neclara decat s-a cerut.
        assertThat(esantionare(Dimensiuni(3000, 2250), Dimensiuni(1280, 960))).isEqualTo(2)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.RedimensionareTest"
```

Expected: FAIL — `Unresolved reference: poze`.

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/domain/poze/Redimensionare.kt`:

```kotlin
package com.medplanner.domain.poze

/**
 * Regula din spec, sectiunea 9.3: maximum 1280px pe latura lunga, JPEG 80.
 *
 * Nu e o optimizare. Fara ea, 40 de tratamente inseamna peste 150 MB de arhiva,
 * iar backup-ul — functia care exista ca sa salveze datele — devine cea care le
 * face imposibil de salvat.
 */
const val MAX_LATURA = 1280
const val CALITATE_JPEG = 80

data class Dimensiuni(val latime: Int, val inaltime: Int)

/**
 * Cat de mare devine poza dupa micsorare, cu proportia pastrata.
 *
 * O poza deja mai mica ramane neatinsa: marita, ar fi doar o poza mica si grea.
 */
fun dimensiuniTinta(sursa: Dimensiuni, maxLaturaLunga: Int = MAX_LATURA): Dimensiuni {
    val laturaLunga = maxOf(sursa.latime, sursa.inaltime)
    if (laturaLunga <= maxLaturaLunga) return sursa

    val factor = maxLaturaLunga.toDouble() / laturaLunga

    // `coerceAtLeast(1)`: o poza panoramica extrema ar da zero dupa rotunjire,
    // iar createScaledBitmap arunca pe zero.
    return Dimensiuni(
        latime = (sursa.latime * factor).toInt().coerceAtLeast(1),
        inaltime = (sursa.inaltime * factor).toInt().coerceAtLeast(1),
    )
}

/**
 * `inSampleSize` pentru decodarea economica.
 *
 * BitmapFactory rotunjeste valoarea in jos la o putere a lui doi, deci o
 * calculam la fel — altfel citim in memorie mai mult decat credem. Se opreste
 * INAINTE de a coborî sub tinta: o esantionare prea mare ar da o poza mai mica
 * si mai neclara decat s-a cerut, iar scalarea ulterioara n-o poate repara.
 */
fun esantionare(sursa: Dimensiuni, tinta: Dimensiuni): Int {
    var esantion = 1
    while (
        sursa.latime / (esantion * 2) >= tinta.latime &&
        sursa.inaltime / (esantion * 2) >= tinta.inaltime
    ) {
        esantion *= 2
    }
    return esantion
}
```

- [ ] **Step 4: Run test to verify it passes**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.RedimensionareTest"
```

Expected: PASS, 8 teste.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/medplanner/domain/poze app/src/test/java/com/medplanner/domain/RedimensionareTest.kt
git commit -m "feat: regula de dimensiune a pozelor, pura"
```

---

### Task 2: Unde stau pozele

**Files:**
- Create: `app/src/main/java/com/medplanner/data/poze/StocarePoze.kt`
- Test: `app/src/test/java/com/medplanner/data/StocarePozeTest.kt`

**Interfaces:**
- Consumes: `dimensiuniTinta`, `esantionare`, `CALITATE_JPEG` (Task 1)
- Produces:
  - `class StocarePoze` cu `suspend fun salveaza(intrare: InputStream): String?`, `fun fisier(cale: String): File`, `fun exista(cale: String): Boolean`, `fun sterge(cale: String)`, `suspend fun toateCaile(): List<String>`, `val folder: File`

> `sterge` nu e `suspend`, iar `toateCaile` este — invers față de ce ar sugera numele. Motivul e locul de apel: ștergerea vine dintr-un buton, unde un `File.delete()` de sub o milisecundă nu justifică o corutină; enumerarea vine din arhivare și din curățător, care sunt deja pe `Dispatchers.IO` și pot ajunge la zeci de fișiere.

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/StocarePozeTest.kt`:

```kotlin
package com.medplanner.data

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.poze.StocarePoze
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class StocarePozeTest {

    private lateinit var stocare: StocarePoze

    @Before
    fun pregateste() {
        stocare = StocarePoze(ApplicationProvider.getApplicationContext<Context>())
    }

    /** JPEG real, generat in memorie, ca decodarea sa aiba ce decoda. */
    private fun jpeg(latime: Int, inaltime: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(latime, inaltime, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            .toByteArray()
    }

    @Test
    fun `salvarea intoarce o cale si scrie un fisier`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())

        assertThat(cale).isNotNull()
        assertThat(stocare.exista(cale!!)).isTrue()
        assertThat(stocare.fisier(cale).length()).isGreaterThan(0L)
    }

    @Test
    fun `doua salvari dau doua fisiere distincte`() = runTest {
        val prima = stocare.salveaza(jpeg(400, 300).inputStream())
        val adoua = stocare.salveaza(jpeg(400, 300).inputStream())

        assertThat(prima).isNotEqualTo(adoua)
        assertThat(stocare.toateCaile()).hasSize(2)
    }

    @Test
    fun `o poza mare se micsoreaza la salvare`() = runTest {
        val cale = stocare.salveaza(jpeg(4000, 3000).inputStream())!!

        val decodata = android.graphics.BitmapFactory.decodeFile(stocare.fisier(cale).path)
        assertThat(maxOf(decodata.width, decodata.height)).isAtMost(1280)
    }

    @Test
    fun `o poza mica ramane la dimensiunea ei`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())!!

        val decodata = android.graphics.BitmapFactory.decodeFile(stocare.fisier(cale).path)
        assertThat(decodata.width).isEqualTo(400)
        assertThat(decodata.height).isEqualTo(300)
    }

    @Test
    fun `un flux care nu e imagine nu darama nimic`() = runTest {
        // Utilizatorul poate alege orice fisier din selectorul de sistem.
        val cale = stocare.salveaza("nu sunt o poza".toByteArray().inputStream())

        assertThat(cale).isNull()
        assertThat(stocare.toateCaile()).isEmpty()
    }

    @Test
    fun `stergerea scoate fisierul`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())!!

        stocare.sterge(cale)

        assertThat(stocare.exista(cale)).isFalse()
    }

    @Test
    fun `stergerea unui fisier inexistent nu arunca`() = runTest {
        stocare.sterge("photos/nu-exista.jpg")
    }

    @Test
    fun `o cale care iese din folder e refuzata`() = runTest {
        // Calea vine din baza, care vine din sincronizare, care vine de pe alt
        // telefon. Nu e input de incredere.
        assertThat(stocare.exista("../../../etc/passwd")).isFalse()
    }
}
```

- [ ] **Step 2: Write the implementation**

Creează `app/src/main/java/com/medplanner/data/poze/StocarePoze.kt`:

```kotlin
package com.medplanner.data.poze

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.medplanner.domain.poze.CALITATE_JPEG
import com.medplanner.domain.poze.Dimensiuni
import com.medplanner.domain.poze.dimensiuniTinta
import com.medplanner.domain.poze.esantionare
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pozele cutiilor, in stocarea interna a aplicatiei.
 *
 * `filesDir/photos/<uuid>.jpg` — inaccesibil altor aplicatii fara root, aceeasi
 * promisiune ca datele din spec, sectiunea 10.
 */
@Singleton
class StocarePoze @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val folder: File by lazy { File(context.filesDir, "photos").apply { mkdirs() } }

    /**
     * Salveaza redimensionat si intoarce calea relativa, sau `null` daca fluxul
     * nu era o imagine.
     *
     * `null` si nu o exceptie: utilizatorul poate alege orice fisier din
     * selectorul de sistem, iar un PDF ales din greseala nu e o eroare de
     * program, e o alegere gresita care merita un mesaj, nu o prabusire.
     */
    suspend fun salveaza(sursa: InputStream): String? = withContext(Dispatchers.IO) {
        val octeti = runCatching { sursa.readBytes() }.getOrNull() ?: return@withContext null

        // Prima trecere citeste doar dimensiunile, fara sa aloce pixelii.
        val masuri = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(octeti, 0, octeti.size, masuri)
        if (masuri.outWidth <= 0 || masuri.outHeight <= 0) return@withContext null

        val originale = Dimensiuni(masuri.outWidth, masuri.outHeight)
        val tinta = dimensiuniTinta(originale)

        val optiuni = BitmapFactory.Options().apply {
            inSampleSize = esantionare(originale, tinta)
        }
        val decodata = BitmapFactory.decodeByteArray(octeti, 0, octeti.size, optiuni)
            ?: return@withContext null

        val scalata = if (decodata.width == tinta.latime && decodata.height == tinta.inaltime) {
            decodata
        } else {
            Bitmap.createScaledBitmap(decodata, tinta.latime, tinta.inaltime, true)
        }

        val nume = "${UUID.randomUUID()}.jpg"
        val fisier = File(folder, nume)
        runCatching {
            fisier.outputStream().use { scalata.compress(Bitmap.CompressFormat.JPEG, CALITATE_JPEG, it) }
        }.getOrElse { return@withContext null }

        "$SUBFOLDER/$nume"
    }

    /**
     * Fisierul unei cai relative.
     *
     * Calea vine din baza, care vine din sincronizare, care vine de pe alt
     * telefon — nu e input de incredere. De aceea se reconstruieste din numele
     * simplu, nu se concateneaza.
     */
    fun fisier(cale: String): File = File(folder, File(cale).name)

    fun exista(cale: String): Boolean {
        val fisier = fisier(cale)
        return fisier.exists() && fisier.parentFile == folder
    }

    fun sterge(cale: String) {
        runCatching { fisier(cale).delete() }
    }

    suspend fun toateCaile(): List<String> = withContext(Dispatchers.IO) {
        folder.listFiles()?.map { "$SUBFOLDER/${it.name}" } ?: emptyList()
    }

    companion object {
        const val SUBFOLDER = "photos"
    }
}
```

- [ ] **Step 3: Run tests**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.StocarePozeTest"
```

Expected: PASS, 8 teste.

> Dacă Robolectric returnează bitmapuri „goale" pentru care `compress` scrie zero octeți, adaugă `@Config(qualifiers = "xhdpi")` sau folosește `ShadowBitmapFactory.setAllowInvalidImageData(false)`. Nu renunța la testul de micșorare — e singurul care verifică regula ce ține arhiva sub control.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/medplanner/data/poze app/src/test/java/com/medplanner/data/StocarePozeTest.kt
git commit -m "feat: stocarea pozelor, redimensionate inainte de scriere"
```

---

### Task 3: Cum ajunge poza acolo

Cameră sau galerie, fără nicio permisiune nouă. `FileProvider` intră aici pentru că intentul camerei are nevoie de un URI în care să scrie — și tot el va servi trimiterea PDF-ului în Task 11.

**Files:**
- Create: `app/src/main/res/xml/cai_fisiere.xml`
- Create: `app/src/main/java/com/medplanner/ui/comun/AlegePoza.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/medplanner/ui/tratament/StareAsistent.kt`
- Modify: `app/src/main/java/com/medplanner/ui/tratament/ModelAsistent.kt`
- Modify: `app/src/main/java/com/medplanner/ui/tratament/EcranAsistent.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Produces:
  - `@Composable fun AlegePoza(pozaCale: String?, laPozaNoua: (Uri) -> Unit, laStergere: () -> Unit)`
  - `StareAsistent.pozaCale: String?`
  - `ModelAsistent.puneImagine(uri: Uri)`, `.stergePoza()`

- [ ] **Step 1: Declară FileProvider**

Creează `app/src/main/res/xml/cai_fisiere.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <!-- Iesirea camerei. Fisierul se scrie temporar aici, apoi se redimensioneaza
         si se muta in photos/ — camera scrie originalul de cativa MB, care nu are
         ce cauta permanent pe telefon. -->
    <cache-path name="capturi" path="capturi/" />

    <!-- Rapoartele PDF, pentru ACTION_SEND. -->
    <cache-path name="rapoarte" path="rapoarte/" />
</paths>
```

În `AndroidManifest.xml`, în `<application>`:

```xml
        <!-- Pentru iesirea camerei si pentru trimiterea raportului. Nicio
             permisiune de stocare: FileProvider acorda acces punctual, per URI. -->
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fisiere"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/cai_fisiere" />
        </provider>
```

- [ ] **Step 2: Adaugă textele**

```xml
    <string name="poza_titlu">Poza cutiei</string>
    <string name="poza_explicatie">Se vede mare pe ecranul de alarmă. Ajută la găsirea cutiei corecte dintre mai multe asemănătoare.</string>
    <string name="poza_fa">Fă o poză</string>
    <string name="poza_alege">Alege din galerie</string>
    <string name="poza_sterge">Șterge poza</string>
    <string name="poza_lipsa">Poza nu e pe acest telefon.</string>
```

- [ ] **Step 3: Write the implementation**

Creează `app/src/main/java/com/medplanner/ui/comun/AlegePoza.kt`. Un `Column` cu titlu, explicație, miniatura curentă dacă există, și două butoane:

```kotlin
    val fisierCaptura = remember {
        File(context.cacheDir, "capturi").apply { mkdirs() }
            .let { File(it, "captura.jpg") }
    }
    val uriCaptura = remember {
        FileProvider.getUriForFile(context, "${context.packageName}.fisiere", fisierCaptura)
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { reusit ->
        if (reusit) laPozaNoua(uriCaptura)
    }

    val galerie = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(laPozaNoua) }
```

cu butoanele:

```kotlin
        Button(onClick = { camera.launch(uriCaptura) }, …) { Text(stringResource(R.string.poza_fa)) }
        OutlinedButton(
            onClick = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            …
        ) { Text(stringResource(R.string.poza_alege)) }
```

Butonul de ștergere apare numai când există o poză, cu `heightIn(min = 48.dp)` ca toate celelalte.

> `TakePicture` întoarce doar `Boolean`, nu un URI: fișierul e cel pe care i l-am dat. De asta avem nevoie de `FileProvider` — un `File` obișnuit nu poate fi partajat cu aplicația camerei pe Android 7+.

- [ ] **Step 4: Leagă în asistent**

În `StareAsistent`, adaugă `val pozaCale: String? = null` la Pasul 1, și include-l în conversia spre `Tratament` (`pozaCale = stare.pozaCale`).

În `ModelAsistent`:

```kotlin
    /**
     * Salvarea se face imediat, nu la finalul asistentului.
     *
     * Daca utilizatorul abandoneaza, ramane un fisier nereferit — pe care
     * CuratatorPoze il sterge la urmatoarea pornire. Alternativa, tinerea
     * pozei in memorie pana la salvare, ar pierde-o la prima rotire a
     * ecranului sau la prima omorare a procesului.
     */
    fun puneImagine(uri: Uri) = viewModelScope.launch {
        val cale = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stocare.salveaza(it) }
        }.getOrNull()

        _stare.value = _stare.value.copy(pozaCale = cale)
        if (cale == null) _eroarePoza.value = "Fișierul ales nu e o imagine."
    }
```

În `EcranAsistent`, la pasul 1, sub câmpurile de denumire și doză, pune `AlegePoza(...)`.

- [ ] **Step 5: Rulează suita și verifică pe emulator**

```bash
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:assembleDebug
```

Pe emulator: asistent nou → pasul 1 → „Alege din galerie" → o imagine → miniatura apare. Camera pe emulator dă o imagine sintetică, ceea ce e suficient ca să verifici traseul.

- [ ] **Step 6: Commit**

```bash
git add app/src/main app/src/test
git commit -m "feat: poza cutiei in asistentul de tratament"
```

---

### Task 4: Miniatura

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/comun/MiniaturaPoza.kt`
- Modify: `app/src/main/java/com/medplanner/ui/persoane/EcranFisaPersoana.kt`
- Test: `app/src/test/java/com/medplanner/ui/MiniaturaPozaTest.kt`

**Interfaces:**
- Produces: `@Composable fun MiniaturaPoza(cale: String?, descriere: String, dimensiune: Int = 48)`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/MiniaturaPozaTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.medplanner.ui.comun.MiniaturaPoza
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MiniaturaPozaTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `fara cale nu se deseneaza nimic`() {
        compose.setContent { TemaMedPlanner { MiniaturaPoza(cale = null, descriere = "Nolpaza") } }

        compose.onNodeWithContentDescription("Nolpaza").assertDoesNotExist()
    }

    @Test
    fun `o cale catre un fisier inexistent nu lasa un chenar gol`() {
        compose.setContent {
            TemaMedPlanner { MiniaturaPoza(cale = "photos/nu-exista.jpg", descriere = "Nolpaza") }
        }

        // Calea poate veni prin sincronizare de pe alt telefon, fara fisier.
        // Un chenar gol ar arata a defect; absenta arata a lipsa, ceea ce e.
        compose.onNodeWithContentDescription("Nolpaza").assertDoesNotExist()
    }
}
```

- [ ] **Step 2: Write the implementation**

`MiniaturaPoza` citește fișierul prin `StocarePoze` obținut dintr-un `EntryPoint` (compozabilul nu are ViewModel), decodează cu `BitmapFactory` într-un `remember(cale)`, și desenează cu `Image(bitmap.asImageBitmap(), …)` cu `contentDescription = descriere` și `ContentScale.Crop`, în `clip(RoundedCornerShape(8.dp))`.

Când fișierul lipsește sau decodarea eșuează, **nu desenează nimic** — nici chenar, nici pictogramă de eroare.

În `EcranFisaPersoana`, în `CardTratament`, pune miniatura la începutul rândului, înaintea denumirii.

- [ ] **Step 3: Run tests, then commit**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.MiniaturaPozaTest"
git add app/src/main app/src/test
git commit -m "feat: miniatura pozei in fisa persoanei"
```

---

### Task 5: Poza mare, pe ecranul de alarmă

Motivul pentru care funcția asta există. Din spec §9.3: identificarea cutiei corecte dintre mai multe similare, de către cineva pe jumătate treaz.

**Files:**
- Modify: `app/src/main/java/com/medplanner/alarm/PregatireAlarma.kt`
- Modify: `app/src/main/java/com/medplanner/ui/alarma/EcranAlarma.kt`
- Modify: `app/src/test/java/com/medplanner/ui/AccesibilitateTest.kt`
- Test: `app/src/test/java/com/medplanner/ui/EcranAlarmaPozaTest.kt`

**Interfaces:**
- Produces:
  - `data class RandAlarma(val text: String, val pozaCale: String?)`
  - `ContinutAlarma.randuri: List<RandAlarma>` — înlocuiește `List<String>`

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/ui/EcranAlarmaPozaTest.kt`:

```kotlin
package com.medplanner.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.medplanner.alarm.ContinutAlarma
import com.medplanner.alarm.RandAlarma
import com.medplanner.ui.alarma.EcranAlarma
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EcranAlarmaPozaTest {

    @get:Rule val compose = createComposeRule()

    private fun afiseaza(randuri: List<RandAlarma>) {
        compose.setContent {
            TemaMedPlanner {
                EcranAlarma(
                    continut = ContinutAlarma(
                        dozaIds = randuri.indices.map { "d$it" },
                        titlu = "Este ora medicamentului",
                        randuri = randuri,
                    ),
                    amanari = listOf(15, 30),
                    laAmLuatTot = {},
                    laAmanare = {},
                    laSarPeste = {},
                    laConfirmareIndividuala = {},
                )
            }
        }
    }

    @Test
    fun `textul ramane acolo si fara poza`() {
        afiseaza(listOf(RandAlarma("Maria — Nolpaza, 1 pastilă", pozaCale = null)))

        compose.onNodeWithText("Maria — Nolpaza, 1 pastilă").assertIsDisplayed()
    }

    @Test
    fun `o poza care lipseste de pe telefon nu ascunde textul`() {
        afiseaza(listOf(RandAlarma("Maria — Nolpaza", pozaCale = "photos/nu-exista.jpg")))

        // Cazul care va apărea la sincronizare, in 3C: calea se replica, fisierul
        // nu. Textul e informatia esentiala si nu are voie sa dispara.
        compose.onNodeWithText("Maria — Nolpaza").assertIsDisplayed()
    }

    @Test
    fun `doua medicamente au fiecare randul lui`() {
        afiseaza(
            listOf(
                RandAlarma("Maria — Nolpaza", pozaCale = null),
                RandAlarma("Maria — Concor", pozaCale = null),
            )
        )

        compose.onNodeWithText("Maria — Nolpaza").assertIsDisplayed()
        compose.onNodeWithText("Maria — Concor").assertIsDisplayed()
    }
}
```

- [ ] **Step 2: Write the implementation**

În `PregatireAlarma.kt`, introdu tipul și schimbă construcția:

```kotlin
/**
 * Un rand de pe ecranul de alarma: ce scrie si, daca exista, poza cutiei.
 *
 * Un tip in loc de doua liste paralele — la doua liste, o desincronizare intre
 * ele ar pune poza gresita langa medicamentul gresit, iar asta e exact opusul
 * scopului pentru care exista poza.
 */
data class RandAlarma(val text: String, val pozaCale: String?)
```

`randuri` devine `List<RandAlarma>`, iar `buildString` se mută în `RandAlarma(text = …, pozaCale = tratament?.pozaCale)`.

În `EcranAlarma`, în `Card`-ul fiecărui rând, deasupra textului:

```kotlin
                Column(modifier = Modifier.padding(16.dp)) {
                    // Mare, nu miniatura. Cineva pe jumatate treaz, la 3
                    // dimineata, cu patru cutii albe pe noptiera, trebuie sa vada
                    // CARE. O miniatura de 48dp n-ar ajuta cu nimic acolo.
                    PozaMare(rand.pozaCale, rand.text)

                    Row(…) { /* textul si butonul, ca acum */ }
                }
```

`PozaMare` e `MiniaturaPoza` cu `Modifier.fillMaxWidth().heightIn(max = 220.dp)` și `ContentScale.Fit` — și, ca și ea, nu desenează nimic când fișierul lipsește.

Actualizează `AccesibilitateTest`, unde `EcranAlarma` primește `randuri = listOf("…")`, la `listOf(RandAlarma("…", null))`.

- [ ] **Step 3: Run tests, then commit**

```bash
gradlew.bat :app:testDebugUnitTest
git add app/src/main app/src/test
git commit -m "feat: poza cutiei, mare, pe ecranul de alarma"
```

---

### Task 6: Pozele intră în arhivă

Folderul `poze/` există gol în zip din faza 2, pus acolo exact pentru momentul ăsta. Acum se umple.

**Files:**
- Modify: `app/src/main/java/com/medplanner/data/backup/ArhivaBackup.kt`
- Test: `app/src/test/java/com/medplanner/data/PozeInArhivaTest.kt`

**Interfaces:**
- Consumes: `StocarePoze` (Task 2)
- Produces: `ArhivaBackup` primește `poze: StocarePoze`; `scrie` include fișierele, `restaureaza` le extrage

- [ ] **Step 1: Write the failing test**

Creează `app/src/test/java/com/medplanner/data/PozeInArhivaTest.kt`, cu aceeași structură ca `ArhivaScriereTest`, plus:

```kotlin
    @Test
    fun `pozele intra in arhiva`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!

        val nume = intrariDin(scrieArhiva())

        assertThat(nume).contains(cale)
    }

    @Test
    fun `restaurarea aduce pozele inapoi`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        val octeti = scrieArhiva()
        poze.sterge(cale)
        assertThat(poze.exista(cale)).isFalse()

        arhiva.restaureaza(octeti.inputStream())

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `restaurarea sterge pozele care nu sunt in arhiva`() = runTest {
        val octeti = scrieArhiva() // arhiva goala de poze
        val intrusa = poze.salveaza(jpeg(400, 300).inputStream())!!

        arhiva.restaureaza(octeti.inputStream())

        // Restaurarea inlocuieste, nu fuzioneaza — aceeasi regula ca la randuri.
        // O poza ramasa in urma ar fi un fisier fara niciun tratament care s-o
        // refere, adica gunoi pe care nimeni nu l-ar gasi vreodata.
        assertThat(poze.exista(intrusa)).isFalse()
    }

    @Test
    fun `o arhiva veche, fara poze, nu sterge nimic din greseala`() = runTest {
        // Arhivele scrise inainte de faza 4 au folderul poze/ gol. Ele NU trebuie
        // sa stearga pozele existente: utilizatorul restaureaza date, nu renunta
        // la poze.
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        val vecheFaraPoze = arhivaFaraFolderDePoze()

        arhiva.restaureaza(vecheFaraPoze.inputStream())

        assertThat(poze.exista(cale)).isTrue()
    }
```

unde `arhivaFaraFolderDePoze()` construiește un zip care conține doar `date.json`, fără nicio intrare `poze/`.

> Ultimele două teste par să se contrazică și nu se contrazic. Distincția e între **arhivă care conține folderul `poze/`** — deci știe despre poze și declară că nu are niciuna — și **arhivă care nu-l conține deloc**, scrisă de o versiune care nu știa de poze. Prima înlocuiește, a doua nu atinge nimic.

- [ ] **Step 2: Write the implementation**

În `scrie`, după intrarea folderului:

```kotlin
            zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
            zip.closeEntry()

            poze.toateCaile().forEach { cale ->
                val fisier = poze.fisier(cale)
                if (!fisier.exists()) return@forEach
                zip.putNextEntry(ZipEntry(cale))
                fisier.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
```

În `restaureaza`, citirea zip-ului trebuie să adune **și** pozele, nu doar `date.json`. Înlocuiește `citesteJson` cu o trecere care întoarce amândouă:

```kotlin
    private data class ContinutArhiva(
        val json: String?,
        val poze: Map<String, ByteArray>,
        /**
         * Fals pentru arhivele scrise inainte de faza 4. Ele nu declara nimic
         * despre poze, deci restaurarea nu are voie sa le stearga pe cele
         * existente — utilizatorul restaureaza date, nu renunta la poze.
         */
        val declaraPoze: Boolean,
    )
```

iar aplicarea, după tranzacția de bază:

```kotlin
        if (continutArhiva.declaraPoze) {
            poze.folder.listFiles()?.forEach { it.delete() }
            continutArhiva.poze.forEach { (cale, octeti) ->
                runCatching { poze.fisier(cale).writeBytes(octeti) }
            }
        }
```

> Scrierea pozelor stă **în afara** tranzacției Room, fiindcă fișierele nu participă la ea. Ordinea e deliberată: întâi rândurile, apoi fișierele. O restaurare întreruptă între ele lasă tratamente cu poze lipsă — neplăcut, dar recuperabil; ordinea inversă ar lăsa fișiere fără nimic care să le refere, adică gunoi invizibil.

- [ ] **Step 3: Run tests, then commit**

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.data.*"
git add app/src/main app/src/test
git commit -m "feat: pozele intra in arhiva de backup"
```

---

### Task 7: Fișierele pe care nu le mai referă nimeni

Fiecare poză înlocuită, fiecare asistent abandonat la mijloc, lasă un fișier în urmă. Nu multe, dar permanent.

**Files:**
- Create: `app/src/main/java/com/medplanner/data/poze/CuratatorPoze.kt`
- Modify: `app/src/main/java/com/medplanner/aplicatie/ServiciiDoze.kt`
- Test: `app/src/test/java/com/medplanner/data/CuratatorPozeTest.kt`

**Interfaces:**
- Produces: `class CuratatorPoze` cu `suspend fun curata(): Int`

- [ ] **Step 1: Write the failing test**

```kotlin
    @Test
    fun `o poza referita de un tratament ramane`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        db.tratamentDao().insereaza(tratamentEntity(id = "tr-1", pozaCale = cale))

        curatator.curata()

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `o poza pe care n-o refera nimeni se sterge`() = runTest {
        val orfana = poze.salveaza(jpeg(400, 300).inputStream())!!

        assertThat(curatator.curata()).isEqualTo(1)
        assertThat(poze.exista(orfana)).isFalse()
    }

    @Test
    fun `o poza referita de un tratament sters LOGIC ramane`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        db.tratamentDao().insereaza(tratamentEntity(id = "tr-1", pozaCale = cale, sters = true))

        // Stergerea logica se poate anula printr-o editare de pe celalalt telefon
        // (regula din spec 15.6). O poza stearsa acum n-ar mai putea reveni.
        curatator.curata()

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `curatarea unui folder gol nu face nimic`() = runTest {
        assertThat(curatator.curata()).isEqualTo(0)
    }
```

- [ ] **Step 2: Write the implementation**

```kotlin
/**
 * Sterge fisierele pe care nu le refera niciun tratament.
 *
 * Fiecare poza inlocuita si fiecare asistent abandonat la mijloc lasa un fisier
 * in urma. Nu multe, dar permanent.
 *
 * Se uita la tratamentele INCLUSIV cele sterse logic: o stergere se poate anula
 * printr-o editare venita de pe celalalt telefon (spec 15.6), iar o poza stearsa
 * intre timp n-ar mai putea reveni.
 */
@Singleton
class CuratatorPoze @Inject constructor(
    private val tratamente: TratamentDao,
    private val poze: StocarePoze,
) {

    suspend fun curata(): Int {
        val folosite = tratamente.toateInclusivSterse()
            .mapNotNull { it.pozaCale }
            .map { File(it).name }
            .toSet()

        var sterse = 0
        poze.folder.listFiles()?.forEach { fisier ->
            if (fisier.name !in folosite) {
                if (runCatching { fisier.delete() }.getOrDefault(false)) sterse++
            }
        }
        return sterse
    }
}
```

- [ ] **Step 3: Cheamă-l la pornire**

În `ServiciiDoze.laPornire`, după regenerare:

```kotlin
        // Ieftin: cateva zeci de fisiere, o data la pornire. Aici si nu intr-un
        // Worker separat, ca sa nu existe inca o piesa in miscare pentru un
        // lucru care dureaza milisecunde.
        runCatching { curatator?.curata() }
```

cu `private val curatator: CuratatorPoze? = null` la constructor — nulabil cu implicit, ca `veghe` și `cerere`, ca testele existente să nu se schimbe.

- [ ] **Step 4: Run tests, then commit**

```bash
gradlew.bat :app:testDebugUnitTest
git add app/src/main app/src/test
git commit -m "feat: curatarea pozelor pe care nu le mai refera nimeni"
```

---

# Partea B — Raportul pentru medic

### Task 8: Ce scrie în raport

Pur, în domeniu, și — important — **din aceleași funcții ca ecranul de Istoric**. Două calcule diferite ale aderenței, unul pe ecran și unul pe hârtia dusă la medic, ar fi mai rău decât niciun raport.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/raport/RaportMedic.kt`
- Test: `app/src/test/java/com/medplanner/domain/RaportMedicTest.kt`

**Interfaces:**
- Consumes: `IntrareIstoric`, `statisticiDin`, `aderentaDin`, `DozaInIstoric` (faza 2)
- Produces:
  - `data class AntetRaport(val numePersoana: String, val dataNasterii: LocalDate?, val medicNume: String?, val de: LocalDate, val panaLa: LocalDate, val generatLa: LocalDate)`
  - `data class TratamentInRaport(val denumire: String, val doza: String, val descriere: String)`
  - `data class AderentaMedicament(val denumire: String, val luate: Int, val trecute: Int, val procent: Double?)`
  - `data class IntrareRaport(val zi: LocalDate, val ora: LocalTime, val denumire: String, val stare: StareDoza, val confirmatLaOra: LocalTime?)`
  - `data class RaportMedic(antet, tratamente, statistici, aderentaPeMedicament, jurnal)`
  - `fun construiesteRaport(antet, tratamente, intrari: List<IntrareIstoric>, acum: Instant, zona: ZoneId): RaportMedic`

- [ ] **Step 1: Write the failing test**

Testele care contează:

```kotlin
    @Test
    fun `statisticile raportului sunt cele ale ecranului de istoric`() {
        val intrari = listOf(/* … */)

        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        // Aceeasi functie, nu o a doua implementare: doua procente diferite —
        // unul pe ecran, altul pe hartia dusa la medic — ar fi mai rau decat
        // niciun raport.
        assertThat(raport.statistici).isEqualTo(statisticiDin(intrari, acum))
    }

    @Test
    fun `aderenta se sparge pe medicament`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 3, StareDoza.LUATA),
        )

        val peMedicament = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)
            .aderentaPeMedicament

        assertThat(peMedicament.single { it.denumire == "Nolpaza" }.procent)
            .isWithin(0.001).of(0.5)
        assertThat(peMedicament.single { it.denumire == "Concor" }.procent)
            .isWithin(0.001).of(1.0)
    }

    @Test
    fun `medicamentele apar in ordine alfabetica`() {
        // Ordinea din baza n-are voie sa schimbe ordinea de pe hartie de la o
        // generare la alta — medicul compara doua rapoarte succesive.
        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        assertThat(raport.aderentaPeMedicament.map { it.denumire })
            .isInOrder()
    }

    @Test
    fun `jurnalul e cronologic, cel mai vechi primul`() {
        // Invers decat pe ecran: hartia se citeste de sus in jos, ca o poveste.
        val jurnal = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO).jurnal

        assertThat(jurnal.map { it.zi to it.ora }).isInOrder()
    }

    @Test
    fun `dozele viitoare nu intra in jurnal`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 2, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = -2, StareDoza.IN_ASTEPTARE),
        )

        // Un raport pentru medic descrie ce s-a intamplat, nu ce urmeaza.
        assertThat(construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO).jurnal)
            .hasSize(1)
    }

    @Test
    fun `un medicament fara nicio doza trecuta are procent necunoscut, nu zero`() {
        val intrari = listOf(intrare("Nolpaza", cuOreInUrma = -5, StareDoza.IN_ASTEPTARE))

        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        assertThat(raport.aderentaPeMedicament).isEmpty()
    }

    @Test
    fun `un raport gol e valid, nu o exceptie`() {
        val raport = construiesteRaport(antet, emptyList(), emptyList(), acum, ZONA_RO)

        assertThat(raport.jurnal).isEmpty()
        assertThat(raport.statistici).isEqualTo(StatisticiIstoric.GOALA)
    }
```

- [ ] **Step 2: Write the implementation, run, commit**

`construiesteRaport` filtrează intrările trecute, convertește fiecare la `IntrareRaport` cu `atZone(zona)`, sortează cronologic, grupează pe denumire pentru aderență (folosind `aderentaDin` peste `DozaInIstoric`), și cheamă `statisticiDin` pentru cifrele globale.

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.RaportMedicTest"
git add app/src/main/java/com/medplanner/domain/raport app/src/test/java/com/medplanner/domain/RaportMedicTest.kt
git commit -m "feat: continutul raportului pentru medic, din aceleasi surse ca ecranul"
```

---

### Task 9: HTML-ul

Pur, testabil pe șir, și cu escapare — un medicament numit `Aspirin <100mg> & Co` n-are voie să rupă tabelul.

**Files:**
- Create: `app/src/main/java/com/medplanner/domain/raport/HtmlRaport.kt`
- Test: `app/src/test/java/com/medplanner/domain/HtmlRaportTest.kt`

**Interfaces:**
- Produces: `fun htmlRaport(raport: RaportMedic): String`

- [ ] **Step 1: Write the failing test**

```kotlin
    @Test
    fun `numele si perioada apar in antet`() {
        val html = htmlRaport(raport(numePersoana = "Maria Popescu"))

        assertThat(html).contains("Maria Popescu")
        assertThat(html).contains("1 septembrie 2026")
    }

    @Test
    fun `un ampersand din denumire nu rupe documentul`() {
        val html = htmlRaport(raport(denumire = "Paracetamol & Codeină"))

        assertThat(html).contains("Paracetamol &amp; Codeină")
        assertThat(html).doesNotContain("Paracetamol & Codeină")
    }

    @Test
    fun `parantezele unghiulare se escapeaza`() {
        val html = htmlRaport(raport(denumire = "Aspirin <100mg>"))

        // Fara escapare, restul tabelului ar disparea intr-o eticheta inexistenta.
        assertThat(html).contains("Aspirin &lt;100mg&gt;")
    }

    @Test
    fun `ampersandul se escapeaza primul, nu de doua ori`() {
        val html = htmlRaport(raport(denumire = "a < b & c"))

        // Ordinea gresita ar produce „&amp;lt;" — vizibil ca atare pe hartie.
        assertThat(html).contains("a &lt; b &amp; c")
        assertThat(html).doesNotContain("&amp;lt;")
    }

    @Test
    fun `documentul declara UTF-8`() {
        // Diacriticele sunt motivul pentru care spec alege ruta HTML in locul
        // desenarii pe Canvas. Fara declaratie, WebView poate ghici altceva.
        assertThat(htmlRaport(raport())).contains("charset=\"utf-8\"")
    }

    @Test
    fun `un raport gol produce un document valid, cu o explicatie`() {
        val html = htmlRaport(raportGol())

        assertThat(html).contains("<html")
        assertThat(html).contains("Nu există doze în perioada aleasă.")
    }

    @Test
    fun `avertismentul medical apare pe hartie`() {
        // Aceeasi propozitie ca in Setari. Hartia ajunge la un medic, care
        // trebuie sa stie ce citeste: o evidenta tinuta de pacient, nu un
        // document clinic.
        assertThat(htmlRaport(raport()))
            .contains("nu oferă consiliere medicală")
    }

    @Test
    fun `starile dozelor se scriu in cuvinte, nu ca enum`() {
        val html = htmlRaport(raport(stare = StareDoza.IN_ASTEPTARE))

        assertThat(html).doesNotContain("IN_ASTEPTARE")
        assertThat(html).contains("Neconfirmat")
    }
```

- [ ] **Step 2: Write the implementation, run, commit**

`htmlRaport` produce un document cu `<style>` inline (fără resurse externe — `WebView` nu are rețea aici), antet, tabelul de tratamente, tabelul de aderență, jurnalul, și avertismentul.

```kotlin
/**
 * Escapare, in ordinea care conteaza.
 *
 * `&` primul: daca ar veni dupa `<`, ar transforma „&lt;" deja produs in
 * „&amp;lt;", care se vede ca atare pe hartie.
 */
private fun esc(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
```

```bash
gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.domain.HtmlRaportTest"
git add app/src/main/java/com/medplanner/domain/raport app/src/test/java/com/medplanner/domain/HtmlRaportTest.kt
git commit -m "feat: HTML-ul raportului, escapat"
```

---

### Task 10: HTML → PDF

Partea delicată a fazei. Spec §9.2 cere și `PrintManager`, și distribuire prin `ACTION_SEND` — care se bat cap în cap dacă lași dialogul de imprimare să salveze unde vrea utilizatorul, fiindcă nu mai știi calea fișierului.

**Traseul evident nu se compilează.** Ideea firească — iei `PrintDocumentAdapter`-ul de la `WebView.createPrintDocumentAdapter` și îl conduci tu, cu un descriptor spre fișierul tău — e imposibilă: `PrintDocumentAdapter.LayoutResultCallback` și `WriteResultCallback` au constructori vizibili doar în pachetul `android.print`, deci nu pot fi subclasate din `com.medplanner`. Adaptorul poate fi condus exclusiv de sistem.

Ce rămâne: randezi HTML-ul într-un `WebView`, îl măsori la lățime A4, și îl desenezi pe canvasul fiecărei pagini dintr-un `PdfDocument`. Ruta HTML se păstrează pentru motivul ei original — `WebView` rezolvă tabelele, fonturile și diacriticele; noi rezolvăm doar tăierea în pagini.

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/istoric/GenerarePdf.kt`

**Interfaces:**
- Produces: `suspend fun genereazaPdf(context: Context, html: String, numeFisier: String): File?`

- [ ] **Step 1: Write the implementation**

```kotlin
/**
 * HTML → PDF, fara dialogul de imprimare.
 *
 * Avem nevoie de calea fisierului ca sa-l putem trimite mai departe prin
 * ACTION_SEND. Dialogul PrintManager n-ar spune-o niciodata: utilizatorul alege
 * acolo unde salveaza, iar noi ramanem fara nimic in mana.
 *
 * Traseul evident — `WebView.createPrintDocumentAdapter` condus de noi — nu se
 * poate compila. `PrintDocumentAdapter.LayoutResultCallback` si
 * `WriteResultCallback` au constructori vizibili doar in pachetul
 * `android.print`, deci adaptorul poate fi condus exclusiv de sistem. Ramane
 * desenarea WebView-ului deja randat pe canvasul fiecarei pagini.
 *
 * Ruta HTML si nu desenarea textului de mana: WebView-ul rezolva tabelele,
 * fonturile si diacriticele. Noi rezolvam doar taierea in pagini. Vezi spec,
 * sectiunea 9.2.
 *
 * Ruleaza pe firul principal — WebView nu exista in afara lui.
 */
suspend fun genereazaPdf(context: Context, html: String, numeFisier: String): File? =
    withContext(Dispatchers.Main) {
        val folder = File(context.cacheDir, "rapoarte").apply { mkdirs() }
        val fisier = File(folder, numeFisier)

        val webView = WebView(context)

        // Asteptam randarea: un WebView neincarcat deseneaza o pagina alba, iar
        // esecul ar fi tacut — un PDF valid, gol, trimis medicului.
        val incarcat: Boolean = suspendCancellableCoroutine { continuare ->
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    if (continuare.isActive) continuare.resume(true)
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        }
        if (!incarcat) return@withContext null

        val latimeUtila = LATIME_PAGINA - 2 * MARGINE
        val inaltimeUtila = INALTIME_PAGINA - 2 * MARGINE

        // Latime fixa, inaltime cat iese: asa aflam cate pagini trebuie.
        webView.measure(
            View.MeasureSpec.makeMeasureSpec(latimeUtila, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        webView.layout(0, 0, latimeUtila, webView.measuredHeight)

        val inaltimeContinut = webView.measuredHeight
        if (inaltimeContinut <= 0) return@withContext null

        val document = PdfDocument()
        val numarPagini = ceil(inaltimeContinut.toDouble() / inaltimeUtila)
            .toInt()
            .coerceAtLeast(1)

        val scris = runCatching {
            for (index in 0 until numarPagini) {
                val pagina = document.startPage(
                    PdfDocument.PageInfo.Builder(LATIME_PAGINA, INALTIME_PAGINA, index + 1).create()
                )

                // Clip inainte de translatare: fara el, inceputul paginii
                // urmatoare s-ar desena in marginea de jos a acesteia.
                pagina.canvas.save()
                pagina.canvas.clipRect(
                    MARGINE,
                    MARGINE,
                    LATIME_PAGINA - MARGINE,
                    INALTIME_PAGINA - MARGINE,
                )
                pagina.canvas.translate(
                    MARGINE.toFloat(),
                    (MARGINE - index * inaltimeUtila).toFloat(),
                )
                webView.draw(pagina.canvas)
                pagina.canvas.restore()

                document.finishPage(pagina)
            }
            FileOutputStream(fisier).use { document.writeTo(it) }
        }.isSuccess

        document.close()

        if (scris && fisier.length() > 0) fisier else null
    }
```

cu constantele, în capul fișierului:

```kotlin
/** A4 in puncte PostScript, 72 pe inch — unitatea in care masoara PdfDocument. */
private const val LATIME_PAGINA = 595
private const val INALTIME_PAGINA = 842

/** Jumatate de inch de jur imprejur. Sub atat, imprimantele taie din text. */
private const val MARGINE = 36
```

> **Nu există test JVM pentru asta.** `WebView` nu randează sub Robolectric, deci un test ar verifica doar că funcția întoarce `null` — ceea ce nu spune nimic. Partea verificabilă e HTML-ul, acoperit în Task 9; generarea PDF intră în matricea manuală ca probele R1 și R2.
>
> Tăierea în pagini e compromisul acestei rute: un rând de tabel prins exact pe hotar se taie în două. `page-break-inside: avoid` din CSS nu ajută — el vorbește cu paginatorul de imprimare, iar noi desenăm direct. Dacă la proba R1 se vede urât, leacul e o marjă mai generoasă în HTML, nu o schimbare de arhitectură.

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/medplanner/ui/istoric/GenerarePdf.kt
git commit -m "feat: HTML in PDF, desenat pagina cu pagina"
```

---

### Task 11: Trimiterea

**Files:**
- Modify: `app/src/main/java/com/medplanner/ui/istoric/GenerarePdf.kt`

**Interfaces:**
- Produces: `fun trimitePdf(context: Context, fisier: File)`

- [ ] **Step 1: Write the implementation**

```kotlin
/**
 * Deschide selectorul de aplicatii pentru trimitere.
 *
 * FLAG_GRANT_READ_URI_PERMISSION: fara el, aplicatia care primeste URI-ul nu-l
 * poate citi, iar utilizatorul vede un mesaj de eroare in Gmail, nu in
 * MedPlanner — genul de defect pe care nimeni nu-l raporteaza inapoi.
 */
fun trimitePdf(context: Context, fisier: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fisiere", fisier)

    val trimitere = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.raport_subiect))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    runCatching {
        context.startActivity(
            Intent.createChooser(trimitere, context.getString(R.string.raport_trimite))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/medplanner/ui/istoric/GenerarePdf.kt
git commit -m "feat: trimiterea raportului prin FileProvider"
```

---

### Task 12: Butonul

Ecranul de Istoric are deja persoana și intervalul selectate — exact filtrele de care are nevoie raportul. Un al doilea ecran care să le ceară din nou ar fi muncă în plus pentru toată lumea.

**Files:**
- Modify: `app/src/main/java/com/medplanner/ui/istoric/ModelIstoric.kt`
- Modify: `app/src/main/java/com/medplanner/ui/istoric/EcranIstoric.kt`
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/medplanner/ui/EcranIstoricTest.kt`

**Interfaces:**
- Produces:
  - `ModelIstoric.construiesteRaport(): RaportMedic?` — `null` când nu e aleasă o persoană
  - `EcranIstoric` primește `laRaport: (() -> Unit)?`
  - `internal fun numeRaport(nume: String, zi: LocalDate): String`

- [ ] **Step 1: Adaugă textele**

```xml
    <string name="raport_buton">Raport pentru medic</string>
    <string name="raport_alege_persoana">Alege o persoană ca să poți genera raportul.</string>
    <string name="raport_se_pregateste">Pregătesc raportul…</string>
    <string name="raport_esuat">Nu am putut pregăti raportul.</string>
    <string name="raport_subiect">Raport MedPlanner</string>
    <string name="raport_trimite">Trimite raportul</string>
```

- [ ] **Step 2: Write the failing test**

În `EcranIstoricTest`:

```kotlin
    @Test
    fun `butonul de raport apare cand e aleasa o persoana`() {
        // … EcranIstoric cu persoanaFiltrata = "pers-1", laRaport = {}
        compose.onNodeWithText("Raport pentru medic").assertExists()
    }

    @Test
    fun `fara persoana aleasa butonul spune ce lipseste`() {
        // … persoanaFiltrata = null
        // Un raport „pentru toata lumea" n-are sens la medic: fiecare pacient
        // are propria hartie.
        compose.onNodeWithText("Alege o persoană ca să poți genera raportul.").assertExists()
    }
```

Și, pentru numele fișierului:

```kotlin
    @Test
    fun `numele fisierului poarta persoana si data, in forma sortabila`() {
        assertThat(numeRaport("Maria Popescu", LocalDate.of(2026, 9, 1)))
            .isEqualTo("medplanner-maria-popescu-2026-09-01.pdf")
    }

    @Test
    fun `diacriticele si spatiile din nume nu ajung in numele fisierului`() {
        // Un nume de fisier cu „ș" sau spatii supravietuieste pe Android, dar se
        // sparge la primul client de e-mail mai vechi care il primeste.
        assertThat(numeRaport("Ștefan Ionescu", LocalDate.of(2026, 9, 1)))
            .isEqualTo("medplanner-stefan-ionescu-2026-09-01.pdf")
    }
```

- [ ] **Step 3: Write the implementation**

`numeRaport` normalizează: minuscule, diacriticele înlocuite (`ș`→`s`, `ț`→`t`, `ă`→`a`, `â`→`a`, `î`→`i`), tot ce nu e literă sau cifră devine `-`, cratimele multiple se strâng.

În `ModelIstoric`, `construiesteRaport()` adună antetul din persoana filtrată, tratamentele ei, și intrările deja încărcate — apoi cheamă funcția pură din Task 8.

În `EcranIstoric`, sub cardul de statistici: butonul când `persoanaFiltrata != null`, altfel linia care spune ce lipsește.

În `ActivitatePrincipala`, `laRaport` face lanțul: `construiesteRaport()` → `htmlRaport(...)` → `genereazaPdf(...)` → `trimitePdf(...)`, cu un indicator de lucru în timpul generării și un mesaj la eșec.

- [ ] **Step 4: Run tests, then commit**

```bash
gradlew.bat :app:testDebugUnitTest
git add app/src/main app/src/test
git commit -m "feat: butonul de raport, in ecranul de istoric"
```

---

### Task 13: Închiderea fazei

- [ ] **Step 1: Rulează suita de la zero**

```bash
gradlew.bat :app:testDebugUnitTest --rerun-tasks
gradlew.bat :app:assembleDebug
```

- [ ] **Step 2: Adaugă probele manuale**

În `docs/rezultate-testare-dispozitive.md`:

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| F1 | Poză cu camera | Asistent → „Fă o poză" → miniatura apare în fișă | |
| F2 | Poză din galerie | Aceeași, prin selector. Fără prompt de permisiuni | |
| F3 | Dimensiunea fișierului | `adb shell ls -l /data/data/com.medplanner/files/photos/` — sub ~200 KB | |
| F4 | **Poza pe alarmă** | Alarmă cu poză: cutia se vede mare, peste ecranul blocat | |
| F5 | Poza în backup | Arhivă cu poze, `pm clear`, restaurare — poza revine | |
| R1 | PDF generat | Istoric → persoană → „Raport pentru medic" — PDF-ul se deschide | |
| R2 | Diacritice în PDF | „Ștefan", „ă", „î" se văd corect, nu ca pătrate | |
| R3 | Trimiterea | Selectorul se deschide, fișierul ajunge în Gmail/Drive | |

**F4 e proba care justifică jumătate din fază** — ce se vede pe ecran la 3 dimineața. **R2 e cea care poate să pice tăcut**: un PDF cu pătrate în loc de diacritice arată bine pe telefon și prost la imprimantă.

- [ ] **Step 3: Commit**

```bash
git add docs/rezultate-testare-dispozitive.md
git commit -m "docs: probele manuale ale fazei 4"
```

---

## Verificare finală, înainte de merge

- [ ] `gradlew.bat :app:testDebugUnitTest --rerun-tasks` — verde
- [ ] `InvariantAlarmaTest` și `InvariantVegheTest` — verzi; pozele n-au atins niciun motor
- [ ] `PuritateDomeniuTest` — verde; `poze` și `raport` au rămas fără Android
- [ ] Emulator: F1–F5 și R1–R3
- [ ] O poză, apoi backup, apoi `pm clear`, apoi restaurare — poza revine
- [ ] Un tratament fără poză arată exact ca înainte, peste tot

## Ce rămâne după faza 4

- **Sincronizarea pozelor prin Firebase Storage** — după 3C. `pozaCale` se replică deja; fișierul nu. Până atunci, al doilea telefon arată textul, ceea ce e corect și verificat.
- **3C** — Firestore, Auth, invitație, FCM, regulile de securitate.
- **iOS** — după ce Androidul e folosit de cineva timp de câteva luni.
