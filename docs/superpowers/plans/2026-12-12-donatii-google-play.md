# Donații prin Google Play — plan de implementare

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Card „Susține MedPlanner” în Setări, cu donații de 10, 25 și 50 de lei prin Google Play Billing. Donația nu deblochează nimic.

**Architecture:**
- Un adaptor subțire (`ClientPlay`) ascunde `BillingClient`.
- Logica (`Donatii`, `@Singleton`) deține consumarea, starea cardului și memoria „a susținut”. Se testează cu un client fals.
- UI-ul (`SectiuneDonatii` + `ModelDonatii`) doar observă și trimite comenzi.
- Plățile rămase neconsumate se finalizează la fiecare deschidere a `ActivitatePrincipala`.

**Tech Stack:** Kotlin, Compose Material3, Hilt, coroutines, `com.android.billingclient:billing-ktx` 9.x, Robolectric + Truth + compose-ui-test.

**Spec:** `docs/superpowers/specs/2026-12-12-donatii-google-play-design.md` (aprobat 12.12.2026). Executorii citesc specul și planul.

## Global Constraints

- ID-urile produselor, fixe: `donatie_10`, `donatie_25`, `donatie_50`, afișate în această ordine.
- Pe butoane apare prețul primit de la Google Play (`formattedPrice`), nu un text fix.
- Manifestul final (debug și release) NU conține `android.permission.INTERNET` și nici `android.permission.ACCESS_NETWORK_STATE`. Biblioteca 9.1.0 trage `com.google.android.datatransport:transport-backend-cct` (telemetrie Google), `play-services-base` și `play-services-location`; acestea pot aduce permisiunile, iar ele se scot.
- Niciun apel de plăți din `alarm/`, receptoare sau lucrători. Nimic din `donatii/` nu aruncă excepții spre apelant; doar `CancellationException` trece mai departe.
- Versiunea: `versionCode = 4`, `versionName = "0.3.0"`.
- Textele UI exacte, cu diacritice, scrise direct în compozabil (ca în `EcranSetari`):
  - titlu: `Susține MedPlanner`
  - fix: `MedPlanner e gratuit și fără reclame. Dacă îți e de folos, poți susține dezvoltarea cu o donație prin Google Play. Donația nu deblochează nimic.`
  - se verifică: `Se verifică Google Play…`
  - indisponibil: `Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon.`
  - în așteptare: `Plata e în așteptare. Când se confirmă, îți mulțumim aici.`
  - mulțumim: `Mulțumim pentru susținere!`
  - eroare: `Plata nu s-a făcut. Poți încerca din nou.`
  - permanent: `Ai susținut MedPlanner. Mulțumim!`
  - buton de închidere a mesajului: `Închide`
- Comentariile din cod sunt în română, fără diacritice, ca în restul proiectului.
- Commit-urile NU au linia `Co-Authored-By`.

## Review Focus

1. Aceeași plată sosește din ascultător și din verificarea de la pornire, aproape simultan. Se consumă o singură dată, „a susținut” se salvează, nu apare eroare. Testul e în Task 2.
2. Plata se termină cu procesul mort sau cu Setările închise. Verificarea de la deschiderea aplicației o consumă. Testul e în Task 2.
3. Prima versiune 0.3.0, înainte să existe produsele în Console, sau un telefon fără Magazin Play. Cardul ajunge în „Indisponibil”, nu rămâne blocat în „Se verifică” și nu se închide aplicația. Testele sunt în Task 2 și Task 4.
4. Plata în așteptare devine plătită mai târziu: nu se consumă cât e în așteptare, se consumă după. Testul e în Task 2.
5. Play răspunde `ITEM_ALREADY_OWNED` la o nouă donație, pentru că o plată veche a rămas neconsumată. Plata veche se finalizează, iar omul poate dona din nou. Testul e în Task 2.

---

### Task 1: Dependența, permisiunile, versiunea

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts` (dependența; `versionCode`/`versionName` la liniile 40-41)
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/medplanner/PermisiuniManifestTest.kt`

**Interfaces:**
- Produces: `libs.billing.ktx` disponibil pentru `implementation`.

- [ ] **Step 1: Scrie testul de permisiuni**

```kotlin
@RunWith(RobolectricTestRunner::class)
class PermisiuniManifestTest {
    @Test
    fun `aplicatia nu cere acces la internet si nici starea retelei`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val cerute = info.requestedPermissions.orEmpty().toList()
        assertThat(cerute).doesNotContain(Manifest.permission.INTERNET)
        assertThat(cerute).doesNotContain(Manifest.permission.ACCESS_NETWORK_STATE)
    }
}
```

- [ ] **Step 2:** Rulează `.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.PermisiuniManifestTest"`. Rezultatul așteptat: PASS, pentru că încă nu există biblioteca.
- [ ] **Step 3:** Adaugă în `libs.versions.toml` `billing = "9.1.0"`. Folosește cea mai nouă versiune stabilă 9.x din https://developer.android.com/google/play/billing/release-notes, dacă e mai nouă. Adaugă și `billing-ktx = { group = "com.android.billingclient", name = "billing-ktx", version.ref = "billing" }`. În `app/build.gradle.kts` pune `implementation(libs.billing.ktx)`, cu un comentariu de o linie: donațiile, vezi specul.
- [ ] **Step 4:** Rulează din nou testul de la Step 2.
  - Dacă pică, testul vede manifestul combinat. Treci la Step 5.
  - Dacă trece, deschide manifestul combinat de debug, sub `app/build/intermediates/merged_manifest*/debug/`. Dacă acolo NU apare `INTERNET`, testul e valid și biblioteca nu aduce permisiunea. Dacă apare, Robolectric nu vede manifestul combinat. Atunci înlocuiește testul cu o verificare a fișierului combinat și notează asta în raport.
- [ ] **Step 5:** În `AndroidManifest.xml` adaugă `xmlns:tools="http://schemas.android.com/tools"` pe `<manifest>`. Adaugă și `<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />`, plus același lucru pentru `ACCESS_NETWORK_STATE`. Pune deasupra un comentariu: aplicația promite public „fără internet”; biblioteca de plăți vorbește cu Magazin Play prin IPC, nu prin rețea; permisiunile vin din dependențele de telemetrie; specul donațiilor.
- [ ] **Step 6:** Schimbă `versionCode = 4` și `versionName = "0.3.0"`.
- [ ] **Step 7:** Rulează testul (PASS) și `.\gradlew.bat :app:assembleDebug` (BUILD SUCCESSFUL).
- [ ] **Step 8:** Commit: `feat: biblioteca Google Play Billing, fara permisiuni de retea (0.3.0)`.

### Task 2: Logica donațiilor

**Files:**
- Create: `app/src/main/java/com/medplanner/donatii/ClientPlay.kt` (interfața și tipurile ei)
- Create: `app/src/main/java/com/medplanner/donatii/MemorieDonatii.kt`
- Create: `app/src/main/java/com/medplanner/donatii/Donatii.kt`
- Create: `app/src/main/java/com/medplanner/data/di/ScopAplicatie.kt` (calificator și provider)
- Test: `app/src/test/java/com/medplanner/donatii/DonatiiTest.kt`
- Test: `app/src/test/java/com/medplanner/donatii/ClientPlayFals.kt`

**Interfaces:**
- Produces (în `com.medplanner.donatii`):

```kotlin
data class ProdusDonatie(val id: String, val pret: String)
enum class StarePlata { PLATITA, IN_ASTEPTARE, ALTA }
data class PlataPlay(val token: String, val produse: List<String>, val stare: StarePlata)
enum class RezultatConsumare { REUSIT, DEJA_CONSUMAT, ESUAT }

sealed interface EvenimentPlata {
    data class Plati(val plati: List<PlataPlay>) : EvenimentPlata
    data object Anulata : EvenimentPlata
    data object Eroare : EvenimentPlata
    /** Play a refuzat plata fiindca exista una mai veche, neconsumata (ITEM_ALREADY_OWNED). */
    data object PlataVecheNeconsumata : EvenimentPlata
}

interface ClientPlay {
    val evenimente: Flow<EvenimentPlata>
    /** Sigur la apeluri simultane. false = Google Play nu e disponibil. */
    suspend fun conecteaza(): Boolean
    /** Goala la orice eroare. */
    suspend fun produse(iduri: List<String>): List<ProdusDonatie>
    /** null la orice eroare. */
    suspend fun platiExistente(): List<PlataPlay>?
    suspend fun consuma(token: String): RezultatConsumare
    /** false daca fluxul de plata nu s-a putut deschide. */
    fun lanseaza(activitate: Activity, idProdus: String): Boolean
}

enum class Disponibilitate { SE_VERIFICA, DISPONIBIL, INDISPONIBIL }
enum class MesajDonatie { MULTUMIM, IN_ASTEPTARE, EROARE }
data class StareDonatii(
    val disponibilitate: Disponibilitate = Disponibilitate.SE_VERIFICA,
    val produse: List<ProdusDonatie> = emptyList(),
    val aSustinut: Boolean = false,
    val mesaj: MesajDonatie? = null,
)

@Singleton class MemorieDonatii @Inject constructor(@ApplicationContext context: Context) {
    var aSustinut: Boolean // SharedPreferences "donatii", cheia "a_sustinut", implicit false
}

@Singleton class Donatii @Inject constructor(
    private val client: ClientPlay,
    private val memorie: MemorieDonatii,
    @ScopAplicatie private val scop: CoroutineScope,
) {
    val stare: StateFlow<StareDonatii>          // aSustinut initial = memorie.aSustinut
    suspend fun pregateste()                     // conectare, produse, apoi finalizeazaPlatiExistente()
    suspend fun finalizeazaPlatiExistente()
    fun doneaza(activitate: Activity, idProdus: String)
    fun inchideMesajul()                         // mesaj = null
    companion object { val ID_URI = listOf("donatie_10", "donatie_25", "donatie_50") }
}
```

- `ScopAplicatie`: calificator `@Qualifier @Retention(BINARY) annotation class ScopAplicatie`, plus un `@Module @InstallIn(SingletonComponent::class) object` cu `@Provides @Singleton @ScopAplicatie fun scop(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
- `Donatii`, în `init`: `scop.launch { client.evenimente.collect { laEveniment(it) } }`.

- [ ] **Step 1: Clientul fals** (`ClientPlayFals`, în test):
  - `evenimente = MutableSharedFlow<EvenimentPlata>()`;
  - câmpuri `var` publice: `conectat`, `produseDisponibile`, `platiExistenteRaspuns: List<PlataPlay>?`, `rezultatConsumare: RezultatConsumare = REUSIT`, `lansareReusita = true`;
  - înregistrări: `consumari: MutableList<String>`, `lansari: MutableList<String>`;
  - o funcție `suspend fun emite(e: EvenimentPlata)`.
- [ ] **Step 2: Testele care pică.** Folosește Robolectric, `runTest`, scopul `backgroundScope` pentru `Donatii`, iar `MemorieDonatii` pe `ApplicationProvider.getApplicationContext()`. Creează-l printr-un helper `donatii()`. După fiecare `emite`, apelează `advanceUntilIdle()`.
  - `fara Google Play cardul e indisponibil`: `conectat=false`, apoi `pregateste()`. Rezultat: `disponibilitate == INDISPONIBIL`.
  - `fara produse create in Console cardul e indisponibil`: `produseDisponibile = emptyList()`. Rezultat: `INDISPONIBIL`.
  - `produsele apar in ordinea 10 25 50 cu pretul de la Play`: fals-ul întoarce `donatie_50, donatie_10, donatie_25` cu prețurile `"50,00 lei"`, `"10,00 lei"`, `"25,00 lei"`. Rezultat: `produse.map { it.id } == ID_URI`, `produse[0].pret == "10,00 lei"`, `DISPONIBIL`.
  - `plata reusita se consuma si apare multumirea`: `emite(Plati(listOf(PlataPlay("t1", listOf("donatie_25"), PLATITA))))`. Rezultat: `consumari == ["t1"]`, `aSustinut == true`, `memorie.aSustinut == true`, `mesaj == MULTUMIM`.
  - `plata in asteptare nu se consuma`: plată `IN_ASTEPTARE`. Rezultat: `consumari` goală, `mesaj == IN_ASTEPTARE`, `aSustinut == false`.
  - `plata in asteptare confirmata ulterior se consuma`: întâi `IN_ASTEPTARE`, apoi aceeași plată `PLATITA`. Rezultat: `consumari == ["t1"]`, `mesaj == MULTUMIM`.
  - `plata ramasa neconsumata e finalizata la pornire`: `platiExistenteRaspuns` cu o plată `PLATITA`, apoi `finalizeazaPlatiExistente()`. Rezultat: consumată, `aSustinut == true`.
  - `aceeasi plata venita de doua ori se consuma o singura data`: aceeași plată `PLATITA` vine prin `emite` și prin `platiExistenteRaspuns`; se apelează `finalizeazaPlatiExistente()` și se emite de două ori. Rezultat: `consumari == ["t1"]`.
  - `consumarea esuata nu marcheaza sustinerea si se reia`: `rezultatConsumare = ESUAT`, apoi `emite`. Rezultat: `aSustinut == false`, `mesaj != MULTUMIM`. Apoi `rezultatConsumare = REUSIT` și `finalizeazaPlatiExistente()` cu aceeași plată. Rezultat: `aSustinut == true`.
  - `deja consumata se trateaza ca reusita`: `DEJA_CONSUMAT`. Rezultat: `aSustinut == true`.
  - `anularea nu arata eroare`: `emite(Anulata)`. Rezultat: `mesaj == null`.
  - `eroarea din fluxul de plata arata mesajul de eroare`: `emite(Eroare)`. Rezultat: `mesaj == EROARE`.
  - `plata veche neconsumata semnalata de Play se finalizeaza`: `platiExistenteRaspuns` cu `PLATITA`, apoi `emite(PlataVecheNeconsumata)`. Rezultat: consumată, `mesaj == MULTUMIM`.
  - `plata pentru un produs necunoscut nu se consuma`: produsul `"alt_produs"`. Rezultat: `consumari` goală.
  - `asteptarea dispare cand plata nu mai e in asteptare`: întâi `IN_ASTEPTARE` prin `emite`, apoi `platiExistenteRaspuns = emptyList()` și `finalizeazaPlatiExistente()`. Rezultat: `mesaj == null`.
  - `lansarea esuata arata eroare`: `lansareReusita = false`, apoi `doneaza(activitate, "donatie_10")`. Rezultat: `mesaj == EROARE`. Activitatea se obține cu `Robolectric.buildActivity(ComponentActivity::class.java).setup().get()`.
  - `doneaza trimite id-ul ales`: `lansari == ["donatie_10"]`.
  - `sustinerea salvata ramane dupa repornire`: după o plată consumată, un `Donatii` nou, cu un `MemorieDonatii` nou pe același context. Rezultat: `stare.value.aSustinut == true`.
  - `inchiderea mesajului il sterge`: după `MULTUMIM`, `inchideMesajul()`. Rezultat: `mesaj == null`.
  - `o exceptie din client nu ajunge la apelant`: un fals care aruncă `IllegalStateException` din `platiExistente()`. `finalizeazaPlatiExistente()` nu aruncă, iar starea rămâne neschimbată.
- [ ] **Step 3:** Rulează `.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.donatii.*"`. Rezultatul așteptat: FAIL la compilare.
- [ ] **Step 4: Implementează.** Tipurile și semnăturile sunt cele de mai sus. Procesarea plăților e partea delicată și se scrie exact așa:

```kotlin
private val mutex = Mutex()
private val consumate = mutableSetOf<String>()

/**
 * @param listaCompleta true cand lista vine din platiExistente(): atunci lipsa
 * unei plati in asteptare inseamna ca nu mai e in asteptare.
 */
private suspend fun proceseaza(plati: List<PlataPlay>, listaCompleta: Boolean) = mutex.withLock {
    val aleNoastre = plati.filter { plata -> plata.produse.any { it in ID_URI } }
    var multumim = false
    for (plata in aleNoastre) {
        if (plata.stare != StarePlata.PLATITA || plata.token in consumate) continue
        when (client.consuma(plata.token)) {
            RezultatConsumare.REUSIT, RezultatConsumare.DEJA_CONSUMAT -> {
                consumate += plata.token
                multumim = true
            }
            // Ramane neconsumata; o reia verificarea de la urmatoarea deschidere.
            RezultatConsumare.ESUAT -> Unit
        }
    }
    val inAsteptare = aleNoastre.any { it.stare == StarePlata.IN_ASTEPTARE }
    if (multumim) memorie.aSustinut = true
    _stare.update { s ->
        val mesaj = when {
            multumim -> MesajDonatie.MULTUMIM
            inAsteptare -> MesajDonatie.IN_ASTEPTARE
            listaCompleta && s.mesaj == MesajDonatie.IN_ASTEPTARE -> null
            else -> s.mesaj
        }
        s.copy(aSustinut = s.aSustinut || multumim, mesaj = mesaj)
    }
}
```

  Restul:
  - `pregateste()`:
    - fără conectare: `INDISPONIBIL`;
    - altfel ia produsele, le ordonează după `ID_URI` (`mapNotNull`) și pune `DISPONIBIL` dacă lista nu e goală, altfel `INDISPONIBIL`;
    - apoi `finalizeazaPlatiExistente()`.
  - `finalizeazaPlatiExistente()`: conectare, apoi `platiExistente()`. La `null` iese; altfel `proceseaza(lista, listaCompleta = true)`.
  - `laEveniment`:
    - `Plati`: `proceseaza(..., false)`;
    - `Anulata`: nimic;
    - `Eroare`: `mesaj = EROARE`;
    - `PlataVecheNeconsumata`: `finalizeazaPlatiExistente()`.
  - `doneaza`: dacă `lanseaza` întoarce `false`, `mesaj = EROARE`.
  - Fiecare funcție publică și `laEveniment` prind `Exception`, cu excepția `CancellationException`, care se aruncă mai departe.
  - Mesajul „Mulțumim” stă în singleton până la `inchideMesajul()` sau până moare procesul. Dacă omul deschide Setările mai târziu, în același proces, îl vede. E o abatere mică de la spec; se notează în spec la Task 5.
- [ ] **Step 5:** Rulează testele de la Step 3. Rezultatul așteptat: PASS.
- [ ] **Step 6:** Commit: `feat: logica donatiilor (consumare o singura data, plati in asteptare, memorie)`.

### Task 3: Adaptorul Google Play și legăturile Hilt

**Files:**
- Create: `app/src/main/java/com/medplanner/donatii/ClientPlayGoogle.kt`
- Modify: `app/src/main/java/com/medplanner/data/di/ModulLegaturi.kt` (adaugă `@Binds @Singleton abstract fun clientPlay(implementare: ClientPlayGoogle): ClientPlay`)

**Interfaces:**
- Consumes: `ClientPlay` și tipurile din Task 2.
- Produces: `@Singleton class ClientPlayGoogle @Inject constructor(@ApplicationContext context: Context) : ClientPlay`.

Nu are teste unitare: e un strat subțire peste Google, iar logica e testată în Task 2. Se verifică prin compilare și prin testul pe pista din Play. Corespondențele de mai jos sunt cele care contează. API-ul exact se verifică pe versiunea din Task 1, pentru că 8.x a schimbat `queryProductDetails` și ofertele unice.

- [ ] **Step 1: Implementează.**
  - **Clientul:** `BillingClient.newBuilder(context).setListener(...).enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())`, plus `.enableAutoServiceReconnection()` dacă există în versiune. Totul se construiește leneș, la primul apel.
  - **`conecteaza()`:**
    - întoarce `true` dacă `isReady`;
    - altfel `startConnection` în `suspendCancellableCoroutine`, cu reluare o singură dată (`onBillingServiceDisconnected` poate veni după);
    - `OK` înseamnă `true`, orice altceva `false`;
    - un `Mutex` în jurul conectării, pentru că `pregateste()` și verificarea de la pornire pot veni simultan.
  - **`produse(iduri)`:**
    - `QueryProductDetailsParams` cu `ProductType.INAPP` pentru fiecare ID;
    - prețul se ia din oferta unică a produsului (`formattedPrice`);
    - `ProductDetails` se păstrează într-o hartă după ID, pentru `lanseaza`;
    - la orice cod diferit de `OK`, listă goală.
  - **`platiExistente()`:** `queryPurchasesAsync(QueryPurchasesParams ... INAPP)`. La `OK` întoarce lista mapată, altfel `null`.
  - **Maparea unei plăți:**
    - `PlataPlay(purchase.purchaseToken, purchase.products, stare)`;
    - `PURCHASED` → `PLATITA`, `PENDING` → `IN_ASTEPTARE`, restul → `ALTA`.
  - **`consuma(token)`:** `consumePurchase(ConsumeParams...)`.
    - `OK` → `REUSIT`;
    - `ITEM_NOT_OWNED` → `DEJA_CONSUMAT`;
    - restul → `ESUAT`.
  - **`lanseaza(activitate, id)`:** fără `ProductDetails` în hartă întoarce `false`. Altfel `launchBillingFlow(...)`, iar rezultatul e `responseCode == OK`.
  - **Ascultătorul** emite prin `MutableSharedFlow(extraBufferCapacity = 8)` cu `tryEmit`:
    - `OK` cu plăți → `Plati(mapate)`;
    - `USER_CANCELED` → `Anulata`;
    - `ITEM_ALREADY_OWNED` → `PlataVecheNeconsumata`;
    - restul → `Eroare`.
  - **Erorile:** orice excepție din bibliotecă e prinsă și transformată în rezultatul „eroare” al funcției respective.
- [ ] **Step 2:** Adaugă legătura în `ModulLegaturi`.
- [ ] **Step 3:** Rulează `.\gradlew.bat :app:assembleDebug` (BUILD SUCCESSFUL) și `.\gradlew.bat :app:testDebugUnitTest` (toate trec).
- [ ] **Step 4:** Commit: `feat: adaptorul Google Play Billing pentru donatii`.

### Task 4: Cardul din Setări și legarea în aplicație

**Files:**
- Create: `app/src/main/java/com/medplanner/ui/setari/SectiuneDonatii.kt`
- Create: `app/src/main/java/com/medplanner/ui/setari/ModelDonatii.kt`
- Modify: `app/src/main/java/com/medplanner/ui/setari/EcranSetari.kt` (parametru nou, apelat imediat înainte de `TitluSectiune("Despre")`)
- Modify: `app/src/main/java/com/medplanner/ui/ActivitatePrincipala.kt` (legarea secțiunii și verificarea din `onCreate`)
- Test: `app/src/test/java/com/medplanner/ui/SectiuneDonatiiTest.kt`

**Interfaces:**
- Consumes: `Donatii`, `StareDonatii`, `Disponibilitate`, `MesajDonatie`, `ProdusDonatie` din Task 2.
- Produces:
  - `@Composable fun SectiuneDonatii(stare: StareDonatii, laDonatie: (String) -> Unit, laInchidereMesaj: () -> Unit)`. Include `TitluSectiune("Susține MedPlanner")` și `CardMp`.
  - `@HiltViewModel class ModelDonatii @Inject constructor(private val donatii: Donatii) : ViewModel()`:
    - `val stare: StateFlow<StareDonatii>`;
    - în `init`: `viewModelScope.launch { donatii.pregateste() }`;
    - `fun doneaza(activitate: Activity, idProdus: String)`;
    - `fun inchideMesajul()`.
  - Parametrul nou în `EcranSetari`: `sectiuneDonatii: @Composable () -> Unit`.

- [ ] **Step 1: Testele de UI care pică.** Tiparul e cel din `SectiuneBackupTest`: `createComposeRule`, `TemaMedPlanner`. Folosește textele exacte din Global Constraints.
  - `se verifica Google Play`: starea implicită. Rezultat: textul „Se verifică Google Play…” afișat. Nu apar butoane de preț.
  - `disponibil apar cele trei preturi in ordine`: produsele `10,00 lei`, `25,00 lei`, `50,00 lei` sunt afișate. Click pe `25,00 lei` trimite la `laDonatie` valoarea `donatie_25`.
  - `indisponibil explica de ce si nu are butoane`: textul de indisponibil e afișat. `10,00 lei` nu există, chiar dacă `produse` nu e goală.
  - `plata in asteptare arata mesajul`.
  - `multumirea se poate inchide`: `mesaj = MULTUMIM`. „Mulțumim pentru susținere!” e afișat. Click pe „Închide” apelează `laInchidereMesaj`.
  - `eroarea se poate inchide`: la fel, cu textul de eroare.
  - `randul permanent apare dupa sustinere`: `aSustinut = true`. „Ai susținut MedPlanner. Mulțumim!” e afișat.
  - `textul fix apare in orice stare`: textul fix e afișat, cel puțin în starea `INDISPONIBIL`.
- [ ] **Step 2:** Rulează `.\gradlew.bat :app:testDebugUnitTest --tests "com.medplanner.ui.SectiuneDonatiiTest"`. Rezultatul așteptat: FAIL la compilare.
- [ ] **Step 3: Implementează `SectiuneDonatii`.** Folosește componentele din `ui/comun`: `TitluSectiune`, `CardMp`, `ButonSecundar` pentru prețuri, `ButonText` pentru „Închide”.
  - Ordinea: textul fix, rândul permanent (dacă există), apoi zona de stare (butoane, „se verifică” sau „indisponibil”), apoi mesajul.
  - În „se verifică” nu se desenează butoane.
- [ ] **Step 4: Implementează `ModelDonatii`.** Activitatea nu se păstrează în model; se trimite doar la apel.
- [ ] **Step 5: `EcranSetari`.** Adaugă parametrul și apelează `sectiuneDonatii()` imediat înainte de „Despre”.
- [ ] **Step 6: `ActivitatePrincipala`.**
  - Adaugă `@Inject lateinit var donatii: Donatii`.
  - În `onCreate`, după configurarea existentă: `lifecycleScope.launch { donatii.finalizeazaPlatiExistente() }`. Pune un comentariu: o plată neconsumată e rambursată de Google după 3 zile; vezi specul.
  - În `composable(Destinatie.SETARI.ruta)` treci `sectiuneDonatii`:

```kotlin
sectiuneDonatii = {
    val modelDonatii: ModelDonatii = hiltViewModel()
    val stareDonatii by modelDonatii.stare.collectAsState()
    SectiuneDonatii(
        stare = stareDonatii,
        laDonatie = { id -> modelDonatii.doneaza(this@ActivitatePrincipala, id) },
        laInchidereMesaj = modelDonatii::inchideMesajul,
    )
},
```

- [ ] **Step 7:** Rulează `.\gradlew.bat :app:testDebugUnitTest` (toate trec) și `.\gradlew.bat :app:assembleDebug`.
- [ ] **Step 8:** Commit: `feat: cardul Sustine MedPlanner in Setari`.

### Task 5: Documentele

**Files:**
- Modify: `docs/politica-confidentialitate.md`
- Modify: `docs/google-play/ghid-google-play.md`
- Modify: `docs/google-play/texte/descriere-completa.txt`
- Modify: `docs/google-play/texte/note-versiune.txt`
- Modify: `docs/superpowers/specs/2026-08-23-medplanner-design.md`
- Modify: `docs/superpowers/specs/2026-12-12-donatii-google-play-design.md`
- Modify (doar dacă ownerul alege excepția de licență): `LICENSE`/`README.md`

- [ ] **Step 1: Politica de confidențialitate (RO și EN).**
  - Adaugă o secțiune „Donații” / „Donations”:
    - donația e opțională și trece prin Google Play, după regulile și politica Google;
    - MedPlanner nu vede datele cardului;
    - aplicația primește doar confirmarea plății și ține pe telefon faptul că ai donat;
    - MedPlanner nu are acces la internet nici cu donațiile, pentru că plata o face aplicația Magazin Play.
  - Corectează propoziția „Nu există cont, reclame, statistici de utilizare sau servicii terțe” și echivalentul ei în engleză. Rămâne fără cont, reclame și statistici, dar se spune că plățile pentru donații le face Google Play.
  - Actualizează data la ambele limbi.
- [ ] **Step 2: Ghidul Google Play.**
  - Secțiunea despre comerciant: „da”, pe firma Danicode Solutions; apar public adresa și telefonul firmei.
  - Secțiune nouă „Donații (de la versiunea 0.3.0)”:
    - profilul de plăți (cont bancar, date fiscale);
    - crearea celor 3 produse (Monetizare > Produse > Produse în aplicație), cu ID-urile și prețurile 10/25/50 RON;
    - ordinea: produsele se pot crea abia după urcarea unei versiuni cu Billing;
    - testerii de licență și cardurile de test („aprobă mereu”, „refuză mereu”, cel lent pentru plata în așteptare);
    - eticheta „Conține achiziții în aplicație” apare automat;
    - bani: din 10 lei rămân cam 7, după TVA și comisionul Google; cifra exactă e în Play Console.
  - Data safety: răspunsul rămâne „nu colectează date”. Motivul se scrie în ghid: aplicația nu are permisiunea de internet, deci nu poate trimite nimic, iar plata e între om și Magazin Play. Adaugă o notă: dacă Google cere la verificare „Istoric achiziții”, se declară „colectat, nepartajat, opțional, pentru funcționalitatea aplicației”.
  - Rândul despre manifestul fără `INTERNET` menționează și scoaterea explicită a permisiunilor aduse de bibliotecă.
- [ ] **Step 3:** În `descriere-completa.txt`, după „• Fără cont, fără reclame, fără abonament.”, adaugă „• Donații opționale prin Google Play; nu deblochează nimic.” Rândul „Aplicația nu are acces la internet...” rămâne.
- [ ] **Step 4:** În `note-versiune.txt`, adaugă notele pentru 0.3.0 deasupra celor de 0.2.1, cu marcajele de limbă existente în fișier: „Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.”
- [ ] **Step 5: Specurile.**
  - În specul principal, o secțiune scurtă „Donații”, cu trimitere la specul donațiilor.
  - În specul donațiilor, la „Cine consumă plata”, înlocuiește propoziția despre mesajul pierdut. Mesajul „Mulțumim” rămâne până la închidere sau până se oprește aplicația, deci poate apărea și la o deschidere ulterioară a Setărilor.
- [ ] **Step 6: Excepția de licență** (decizie owner 2026-12-13: GPLv3 rămâne și primește o permisiune suplimentară). Fișierul `LICENSE`, adică textul GPL, nu se modifică.
  - În `README.md`, la secțiunea despre licență (dacă nu există, creeaz-o la final, cu titlul „Licență”), adaugă:
    - o propoziție în română: „MedPlanner e publicat sub GPLv3, cu o permisiune suplimentară care permite combinarea cu biblioteca de plăți Google Play, folosită pentru donații.”
    - textul exact de mai jos, în engleză.
  - Adaugă același text și în `NOTICE` (fișier nou, în rădăcină), ca să fie găsit fără README.

```
Additional permission under GNU GPL version 3 section 7

If you modify this Program, or any covered work, by linking or combining it
with the Google Play Billing Library and the libraries it depends on (or
modified versions of those libraries), containing parts covered by the terms
of the Android Software Development Kit License Agreement, the licensors of
this Program grant you additional permission to convey the resulting work.
```
- [ ] **Step 7:** Commit: `docs: donatiile in politica de confidentialitate, ghidul Play si specuri`.

### Task 6: Verificarea finală

- [ ] **Step 1:** `.\gradlew.bat :app:testDebugUnitTest`: toate testele trec.
- [ ] **Step 2:** `.\gradlew.bat :app:bundleRelease`, apoi deschide manifestul combinat de release, sub `app/build/intermediates/merged_manifest*/release/`.
  - Așteptat: `com.android.vending.BILLING` prezent; `INTERNET` și `ACCESS_NETWORK_STATE` absente; `versionCode="4"`, `versionName="0.3.0"`.
  - Notează orice altă permisiune nouă adusă de bibliotecă.
- [ ] **Step 3:** `jarsigner -verify` pe AAB: „jar verified”.
- [ ] **Step 4:** Pe emulator, deschide Setări. Cardul ajunge în „Indisponibil” (produsele nu există încă în Console) sau în „Disponibil”, dacă emulatorul are Play și produsele există. Nu rămâne în „Se verifică” și aplicația nu se închide. Alarmele se armează ca înainte (`dumpsys alarm`).
