# MedPlanner — Design

**Data:** 2026-08-23
**Stare:** aprobat pentru planificare
**Autor:** design colaborativ (brainstorming)

---

## 1. Context și scop

Aplicație mobilă pentru gestionarea tratamentelor medicamentoase într-o familie. Un îngrijitor administrează tratamentele mai multor persoane de pe propriul telefon: definește medicamentele și programul de administrare, primește alarme la ora fiecărei doze și confirmă că doza a fost luată.

Problema reală pe care o rezolvă: în perioade dificile (boală, tratamente multiple, mai multe persoane în îngrijire) memoria nu mai este o metodă de încredere pentru a ține evidența dozelor.

**Criteriul de succes nu este numărul de funcționalități, ci fiabilitatea alarmei.** O aplicație cu ecrane frumoase care ratează o doză pe săptămână este mai rea decât inutilă, pentru că creează o falsă senzație de siguranță. Toate deciziile de arhitectură din acest document sunt subordonate acestui criteriu.

---

## 2. Decizii de produs stabilite

| Subiect | Decizie |
|---|---|
| Topologie | Un singur telefon în faza 1, sincronizare între telefoane în faza 3. Modelul de date din faza 1 conține de la început toate câmpurile necesare sincronizării, astfel încât faza 3 să fie pur aditivă (vezi secțiunea 15). |
| Furnizor de sincronizare | Firebase — Firestore, Auth, FCM. Regiune `europe-west`. |
| Rutarea alarmelor | Alarma sună pe telefonul persoanei vizate; dacă doza nu e confirmată în N minute, se alertează îngrijitorul. |
| Comportamentul alarmei | Ecran plin cu sunet, cu amânare de 15 sau 30 de minute. |
| Doze neconfirmate | Rămân în starea „în așteptare" pe termen nelimitat, până la confirmare manuală. Nu expiră automat. |
| Alerte către îngrijitor | Faza 3, odată cu sincronizarea. Implementate ca alarme locale de veghe, nu ca notificări push. |
| Tipuri de program | Ore fixe zilnic, la fiecare N ore, anumite zile din săptămână, la nevoie (fără alarmă). |
| Relația cu masa | Se specifică per tratament. |
| Durată și stoc | Ambele urmărite. |
| Extra-uri în domeniul de aplicare | Backup/restaurare în fișier, raport pentru medic, poză la cutia medicamentului, fișă de persoană (alergii, diagnostic, medic). |
| Platformă | Android în faza 1; iOS estimat în 6–12 luni. |
| Stack | Kotlin nativ. |
| Structură | Un singur modul Gradle (monolit), cu pachete stratificate în interior. |
| Distribuție | APK semnat, instalat direct pe telefoanele din familie. Fără Google Play. |

---

## 3. Domeniul de aplicare

### Inclus

Persoane cu fișă medicală simplă. Tratamente cu cele trei tipuri de program. Generarea dozelor. Motorul de alarme cu ecran plin. Confirmare, amânare, marcare ca sărită, confirmare retroactivă. Urmărirea stocului. Istoric și aderență. Backup și restaurare. Raport PDF pentru medic. Poze la cutii. Configurare ghidată a permisiunilor și auto-test.

### Exclus explicit din v1

Sincronizare între dispozitive, conturi de utilizator și orice apel de rețea — amânate în faza 3, detaliate în secțiunea 15. Alerte către un al doilea telefon. Bază de date de medicamente sau verificare de interacțiuni medicamentoase. Integrare cu farmacii sau rețete electronice. Widget pe ecranul principal. Suport iOS. Localizare în alte limbi decât româna.

**Notă privind interacțiunile medicamentoase:** aplicația nu oferă și nu va oferi consiliere medicală. Este un instrument de evidență și memorie, nu un consultant. Această limită este deliberată.

---

## 4. Stack tehnic

- **Limbaj:** Kotlin
- **minSdk:** 26 (Android 8.0) — acoperă practic tot parcul de telefoane relevant și oferă `java.time` nativ, fără desugaring
- **targetSdk:** 36
- **UI:** Jetpack Compose, Material 3
- **Persistență:** Room (SQLite)
- **Asincron:** Coroutines + Flow
- **Programare în fundal:** AlarmManager (alarme exacte) + WorkManager (întreținere și supraveghere)
- **Injecție de dependențe:** Hilt — necesară pentru a injecta repository-uri în BroadcastReceiver-e și Worker-e
- **Dată și oră:** `java.time` (`LocalDate`, `LocalTime`, `LocalDateTime`, `ZonedDateTime`, `ZoneId`)
- **PDF:** HTML generat intern, convertit prin `PrintManager` + `WebView.createPrintDocumentAdapter`
- **Teste:** JUnit + Truth (domeniu, pe JVM), Room in-memory + `TestListenableWorkerBuilder` (instrumentat)

### Structura de pachete

Un singur modul Gradle, dar cu straturi impuse prin convenție și verificate la review:

```
com.medplanner
├── domain/     Entități, enumerări, reguli de dozare, calculul ocurențelor.
│               Kotlin pur — niciun import android.* sau androidx.*
├── data/       Room (entități DB, DAO, migrări), repository-uri, mapare domeniu <-> DB
├── alarm/      AlarmScheduler, BroadcastReceiver-e, foreground service, Worker-e
├── ui/         Compose: ecrane, ViewModel-uri, componente comune, tema
└── util/       Formatare text, redimensionare imagini, generare HTML
```

Regula pachetului `domain` (fără dependențe Android) are un scop practic imediat: testele de logică rulează pe JVM în secunde, fără emulator. Beneficiul secundar — un strat portabil dacă apare iOS — este bine-venit, dar nu este motivul principal.

---

## 5. Model de date

**Câmpuri comune tuturor entităților sincronizabile** (`Persoana`, `Tratament`, `Doza`, `MiscareStoc`). Sunt gratuite în faza 1 și imposibil de retrofitat curat în faza 3:

| Câmp | Tip | Rol |
|---|---|---|
| `id` | UUID (text) | generat local, fără coliziuni între dispozitive |
| `gospodarieId` | UUID (text) | domeniul de partajare; constantă în faza 1 |
| `creatLa` | Long | epoch milisecunde |
| `modificatLa` | Long | baza pentru „ultima scriere câștigă" |
| `dispozitivOrigine` | String | identificator de instalare al dispozitivului care a scris ultimul |
| `sters` | Boolean | **ștergere logică, niciodată fizică** — o ștergere fizică nu se poate propaga, celălalt dispozitiv nu are de unde ști că rândul a existat |
| `sincronizatLa` | Long? | outbox: dacă e `null` sau mai mic decât `modificatLa`, rândul așteaptă să fie împins |

Curățarea fizică a rândurilor șterse logic se face abia după ce toate dispozitivele gospodăriei au confirmat sincronizarea peste marcajul respectiv. În faza 1, unde există un singur dispozitiv, curățarea se poate face după 90 de zile.

### 5.1 Persoana

| Câmp | Tip | Note |
|---|---|---|
| `id` | UUID | |
| `nume` | String | |
| `dataNasterii` | LocalDate? | opțional |
| `culoare` | Int | culoare de identificare în liste |
| `initiala` | String | derivată din nume, editabilă |
| `note` | String | text liber: alergii, diagnostic, observații |
| `medicNume` | String? | |
| `medicTelefon` | String? | buton de apelare în fișă |
| `activa` | Boolean | persoanele inactive se arhivează, nu se șterg |
| `dispozitivProprietarId` | String? | telefonul pe care sună alarmele acestei persoane. `null` = sună pe dispozitivul care a creat persoana. Ignorat cât timp există un singur dispozitiv. |
| `escaladareMinute` | Int? | după câte minute de la ora dozei se alertează îngrijitorul. `null` = fără escaladare. |

### 5.2 Tratament

| Câmp | Tip | Note |
|---|---|---|
| `id` | UUID | |
| `persoanaId` | UUID | |
| `denumire` | String | numele medicamentului |
| `doza` | String | text liber: „1 pastilă", „5 ml", „10 picături" |
| `forma` | FormaMedicament | |
| `pozaCale` | String? | cale relativă în stocarea internă |
| `note` | String? | |
| `relatieMasa` | RelatieMasa | |
| `dataStart` | LocalDate | |
| `tipTerminare` | TipTerminare | |
| `dataStop` | LocalDate? | folosit dacă `tipTerminare = LA_DATA` |
| `numarZile` | Int? | folosit dacă `tipTerminare = DUPA_N_ZILE` |
| `tipProgram` | TipProgram | |
| `ore` | List\<LocalTime\> | pentru `PROGRAMAT` |
| `tiparZile` | TiparZile | pentru `PROGRAMAT` |
| `zileSaptamana` | Set\<DayOfWeek\> | pentru `tiparZile = ZILE_SAPTAMANA` |
| `intervalZile` | Int? | pentru `tiparZile = LA_N_ZILE` |
| `oraAncora` | LocalTime? | pentru `INTERVAL` |
| `intervalOre` | Int? | pentru `INTERVAL` |
| `intervalMinimMinute` | Int? | pentru `LA_NEVOIE` |
| `maximZilnic` | Int? | pentru `LA_NEVOIE` |
| `stocCurent` | Double? | unități rămase |
| `unitatePeDoza` | Double | implicit 1.0; permite jumătăți de pastilă |
| `pragZile` | Int? | avertizare când stocul acoperă mai puțin de atâtea zile |
| `activ` | Boolean | |

### 5.3 Doza

Randurile sunt **materializate**, nu calculate la afișare. Motivul: dozele neconfirmate rămân în așteptare pe termen nelimitat, ceea ce este stare persistentă și nu poate fi derivată dintr-o formulă.

| Câmp | Tip | Note |
|---|---|---|
| `id` | UUID | |
| `tratamentId` | UUID | |
| `persoanaId` | UUID | denormalizat, pentru interogări pe ecranul Azi |
| `programatLa` | Long | moment absolut, epoch milisecunde |
| `programatLocal` | LocalDateTime | ora locală intenționată, pentru afișare și diagnostic |
| `stare` | StareDoza | |
| `amanatPanaLa` | Long? | dacă e setat, doza este amânată |
| `numarAmanari` | Int | |
| `declansatLa` | Long? | când a sunat efectiv alarma; `null` = nu a sunat niciodată |
| `confirmatLa` | Long? | |
| `nota` | String? | |

**Index unic pe `(tratamentId, programatLa)`** — regenerarea trebuie să fie idempotentă.

Starea „amânată" **nu** este o stare separată. O doză amânată este `IN_ASTEPTARE` cu `amanatPanaLa` setat. Astfel există o singură sursă de adevăr pentru „ce mai e de făcut".

### 5.4 MiscareStoc

| Câmp | Tip | Note |
|---|---|---|
| `id` | UUID | |
| `tratamentId` | UUID | |
| `delta` | Double | negativ la consum, pozitiv la adăugarea unei cutii |
| `motiv` | MotivStoc | `DOZA`, `APROVIZIONARE`, `CORECTIE` |
| `dozaId` | UUID? | dacă motivul este `DOZA` |
| `laData` | Long | |

Registru, nu doar un număr, pentru ca discrepanțele față de realitate să fie explicabile.

### 5.5 EvenimentAlarma

Jurnal de diagnostic. Fără el, „nu a sunat alarma" este nedepanabil.

| Câmp | Tip | Note |
|---|---|---|
| `id` | UUID | |
| `dozaId` | UUID? | |
| `tip` | TipEvenimentAlarma | `ARMATA`, `DECLANSATA`, `RATATA_REPARATA`, `REPROGRAMATA`, `PORNIRE_SISTEM`, `SCHIMBARE_FUS` |
| `plannedAt` | Long? | ora pentru care era programată |
| `actualAt` | Long | ora reală a evenimentului |
| `deltaMs` | Long? | întârzierea |
| `sursa` | String | ce componentă a generat evenimentul |

Jurnalul se păstrează 30 de zile, apoi se curăță automat.

### 5.6 Enumerări

```kotlin
enum class FormaMedicament { PASTILA, CAPSULA, SIROP, PICATURI, INJECTIE, PLASTURE, INHALATOR, ALTA }
enum class RelatieMasa { INDIFERENT, INAINTE_MASA, IN_TIMPUL_MESEI, DUPA_MASA, PE_STOMACUL_GOL }
enum class TipProgram { PROGRAMAT, INTERVAL, LA_NEVOIE }
enum class TiparZile { ZILNIC, ZILE_SAPTAMANA, LA_N_ZILE }
enum class TipTerminare { FARA_TERMEN, LA_DATA, DUPA_N_ZILE }
enum class StareDoza { IN_ASTEPTARE, LUATA, SARITA }
enum class MotivStoc { DOZA, APROVIZIONARE, CORECTIE }
```

**Rafinare la implementare.** În stratul de domeniu, programul și terminarea sunt tipuri sigilate (`Program.Programat` / `Program.Interval` / `Program.LaNevoie`, respectiv `Terminare.FaraTermen` / `LaData` / `DupaNZile`), pentru că un program invalid nu trebuie să poată exista în memorie. `TipProgram` și `TipTerminare` rămân exclusiv discriminatori de persistență, în stratul de date, folosiți pentru aplatizarea în coloane SQLite — SQLite nu are tipuri sumă. Tabelele de mai sus descriu forma din bază, nu forma din domeniu.

---

## 6. Reguli de dozare

### 6.1 Generarea ocurențelor

Orizont: **14 zile** înainte de momentul curent.

**Data de terminare** este o valoare derivată, nu un câmp: pentru `FARA_TERMEN` este nedefinită (infinit), pentru `LA_DATA` este `dataStop`, iar pentru `DUPA_N_ZILE` este `dataStart + numarZile - 1`. Toate regulile de mai jos se referă la această valoare derivată.

Generatorul rulează la: pornirea aplicației, o dată pe zi printr-un Worker, la orice modificare de tratament, la pornirea telefonului, la schimbarea fusului orar sau a orei sistemului.

**Program `PROGRAMAT`:** pentru fiecare zi din intervalul `[max(azi, dataStart), min(orizont, dataTerminare)]` care se potrivește cu tiparul de zile, se generează câte o ocurență pentru fiecare oră din listă.

- `ZILNIC` — toate zilele.
- `ZILE_SAPTAMANA` — doar zilele din mulțime.
- `LA_N_ZILE` — zilele pentru care `(zi - dataStart) % intervalZile == 0`.

**Program `INTERVAL`:** ancora este `dataStart` la `oraAncora`. Ocurența `k` este la `ancora + k × intervalOre`, cât timp rezultatul este în orizont și înainte de data de terminare.

Orele sunt **stricte față de ancoră**, nu recalculate din ultima confirmare. Un tratament „la fiecare 8 ore de la 06:00" înseamnă permanent 06:00 / 14:00 / 22:00, indiferent când s-a confirmat efectiv. Motivația: la antibiotice intervalul constant este scopul terapeutic, iar orele care alunecă zilnic devin imprevizibile pentru pacient.

**Program `LA_NEVOIE`:** nu se generează nicio ocurență în avans. Dozele apar în istoric doar prin apăsarea butonului „Am luat acum", care creează un rând `Doza` cu `stare = LUATA` și cu `programatLa = confirmatLa = momentul apăsării`. Aceste rânduri nu intră niciodată în interogarea „următoarea doză scadentă", pentru că nu sunt `IN_ASTEPTARE`.

### 6.2 Regenerarea la editarea tratamentului

Invariant critic, cu test dedicat:

> La regenerare se șterg **exclusiv** ocurențele cu `stare = IN_ASTEPTARE` și `programatLa > acum`. Tot ce are `programatLa <= acum` rămâne neatins, indiferent de stare.

Istoricul confirmat nu se rescrie niciodată. Restanțele nu dispar când editezi un tratament.

### 6.3 Ora de vara și fusurile orare

Orele se stochează ca **oră locală** (`LocalTime`), nu ca moment absolut. Momentul absolut se calculează la generare, cu fusul curent al dispozitivului.

Principiul este simplu: **ora configurată de utilizator este ora la care sună alarma, indiferent ce face ceasul sistemului.** Telefonul își schimbă singur ora la trecerea sezonieră; aplicația doar recalculează momentele absolute ale dozelor viitoare, astfel încât „ora 08:00" să rămână ora 08:00 pe noul ofset.

Recalcularea este obligatorie, nu opțională: dozele sunt materializate cu momentul absolut (`programatLa`, epoch milisecunde) calculat sub ofsetul vechi. Fără regenerare la `TIME_SET` și `TIMEZONE_CHANGED`, alarmele ar suna cu o oră decalat timp de șase luni.

Cazuri limită, rezolvate de comportamentul implicit `java.time`:

- **Ora inexistentă** la trecerea la ora de vară (în România, 03:00–03:59 nu există în ultima duminică din martie): momentul se deplasează înainte cu o oră. O doză de la 03:30 se administrează la 04:30, o singură dată pe an.
- **Ora dublată** la trecerea la ora de iarnă (03:00–03:59 apare de două ori): se folosește prima apariție, adică ofsetul anterior. Doza se administrează o singură dată.
- **Schimbarea fusului orar** (călătorie): dozele viitoare neconfirmate se regenerează cu noul fus. Doza de dimineață rămâne „dimineața" la noua locație, nu se deplasează cu diferența de fus. Aceasta este interpretarea corectă pentru administrarea medicamentelor.

### 6.4 Stoc

La confirmarea unei doze se înregistrează o mișcare de `-unitatePeDoza`.

Consumul mediu zilnic se calculează din program: pentru `PROGRAMAT`, numărul de ore pe zi înmulțit cu frecvența tiparului de zile; pentru `INTERVAL`, `24 / intervalOre`. Pentru `LA_NEVOIE` nu se calculează prag, deoarece consumul este imprevizibil.

Avertizarea de stoc se emite când `stocCurent / consumMediuZilnic < pragZile`, **cel mult o dată pe zi per tratament**, ca notificare separată de alarme.

---

## 7. Motorul de alarme

Cinci straturi, fiecare acoperind un mod de eșec al celorlalte.

### Strat 1 — Programare: `setAlarmClock()`, o singură alarmă, înlănțuită

Se folosește `AlarmManager.setAlarmClock()`, nu `setExactAndAllowWhileIdle()`.

Motivul: `setAlarmClock` este singura variantă care iese complet din Doze fără limitare de frecvență. `setExactAndAllowWhileIdle` este gâtuită la aproximativ o declanșare la 9 minute în Doze adânc, ceea ce transformă o alarmă de 08:00 într-una de 08:07. `setAlarmClock` afișează și pictograma de ceas în bara de stare, ceea ce oferă o confirmare vizuală permanentă că sistemul cunoaște următoarea doză.

**Se ține armată o singură alarmă la un moment dat**, corespunzătoare primei doze scadente din întreaga bază, indiferent de persoană. La declanșare se armează următoarea.

Motivația pentru o singură alarmă: Android limitează numărul de alarme per aplicație (500 pe versiunile recente), iar o singură alarmă înseamnă o singură stare de reparat atunci când sistemul o pierde.

**Ora efectivă** a unei doze este `amanatPanaLa ?: programatLa`. Interogarea pentru „următoarea doză scadentă" este minimul acestei valori peste toate dozele `IN_ASTEPTARE`.

**Re-armarea se declanșează după fiecare eveniment care poate schimba următoarea doză:** declanșarea unei alarme, confirmarea, amânarea, marcarea ca sărită, crearea/editarea/ștergerea unui tratament, pornirea telefonului, actualizarea aplicației, schimbarea orei sau a fusului, deschiderea aplicației, trecerea câinelui de pază și — din faza 3 — aplicarea unui set de modificări primite de la alt dispozitiv.

**Permisiuni:** doar `SCHEDULE_EXACT_ALARM` (din versiunea 0.2.1, decizie 12 decembrie 2026, pentru publicarea pe Google Play). `USE_EXACT_ALARM` s-ar fi acordat automat, dar Play o permite doar aplicațiilor de tip ceas sau calendar. Pe Android 14+ `SCHEDULE_EXACT_ALARM` nu e acordată la instalare: ecranul de configurare îl trimite pe utilizator la `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`. Până atunci alarma se armează cât de bine se poate (`ArmareAlarma.kt`: de ceas cu permisiune, exactă dacă aplicația e scutită de optimizarea bateriei, altfel inexactă, cu întârziere de până la o oră), fără să arunce `SecurityException`. La acordare, `ReceptorSistem` prinde `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` și re-armează ca alarmă de ceas. La retragere, Android anulează alarma de ceas; `ProgramatorAlarmManager.armata()` o raportează ca lipsă și o repune prima deschidere a aplicației sau, dacă omul nu o deschide, câinele de pază (la cel mult 30 de minute).

### Strat 2 — Receptoare de sistem

| Acțiune | Reacție |
|---|---|
| `BOOT_COMPLETED` | Regenerare ocurențe + re-armare. Alarmele AlarmManager se pierd la repornire. |
| `MY_PACKAGE_REPLACED` | Re-armare după actualizarea APK-ului. |
| `TIMEZONE_CHANGED` | Regenerare ocurențe viitoare + re-armare. |
| `TIME_SET` | Regenerare + re-armare. |
| `DATE_CHANGED` | Extindere orizont + re-armare. |

**Limitare acceptată explicit:** baza de date stă în stocare criptată cu credențiale și nu este accesibilă înainte de prima deblocare a telefonului. Dacă telefonul repornește noaptea și nimeni nu îl deblochează, prima alarmă vine după deblocare. Alternativa — Direct Boot cu o a doua bază de date necriptată — nu justifică complexitatea și înseamnă date medicale în clar.

### Strat 3 — Câinele de pază

`PeriodicWorkRequest` la 30 de minute. Verifică trei condiții:

1. Există o alarmă armată?
2. Corespunde ea primei doze scadente?
3. Există doze cu ora efectivă trecută și `declansatLa == null`?

Orice nepotrivire se repară și se înregistrează în jurnalul de alarme ca `RATATA_REPARATA`.

Acesta este stratul care acoperă cazul în care producătorul telefonului a oprit procesul aplicației și a curățat alarmele — comportament întâlnit pe Xiaomi, Huawei, Oppo, Vivo și ocazional Samsung. WorkManager nu este nici el imun, dar cele două mecanisme cad rareori simultan.

### Strat 4 — Experiența de sunare

La declanșare, `BroadcastReceiver`-ul pornește un foreground service de tip `specialUse`, cu subtipul declarat `medication_alarm`. Tipul `shortService` ar fi mai puțin intruziv, dar are un plafon de aproximativ 3 minute, iar durata de sunare implicită este 5. Distribuția prin APK face inutilă justificarea cerută de Google Play pentru `specialUse`.

Serviciul:

- Redă sunetul pe `STREAM_ALARM`, cu `AudioAttributes` având `USAGE_ALARM`. Astfel volumul urmează volumul de alarmă al telefonului, nu volumul media sau al soneriei.
- Postează o notificare pe un canal cu `IMPORTANCE_HIGH`, `CATEGORY_ALARM`, vibrație, și `fullScreenIntent` către ecranul de alarmă.
- Ecranul de alarmă este o `Activity` cu `setShowWhenLocked(true)`, `setTurnScreenOn(true)` și `KeyguardManager.requestDismissKeyguard`.

**Două verificări obligatorii la configurarea inițială**, fără de care ecranul plin nu apare deloc pe Android 14+:

- `NotificationManager.canUseFullScreenIntent()` — dacă e fals, se deschide `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.
- Acces la politica „Nu deranjați" (`ACCESS_NOTIFICATION_POLICY`), necesar pentru ca alarma să treacă peste modul silențios.

**Durata de sunare:** implicit 5 minute, configurabilă. După expirare sunetul se oprește și rămâne o notificare persistentă. Doza rămâne în așteptare. Fără această limită, o alarmă la ora 3 noaptea sună până la descărcarea bateriei.

**Doze simultane:** două sau mai multe doze cu aceeași oră efectivă produc **un singur** ecran de alarmă care le listează pe toate, cu bifă individuală și acțiune „Am luat tot". Alarme suprapuse care se calcă în sunet sunt un mod de eșec real.

**Acțiuni disponibile:** Am luat / Amână 15 minute / Amână 30 de minute / Sar peste. Acțiunile sunt disponibile atât pe ecranul plin, cât și ca butoane în notificare.

**Amânările nu sunt limitate ca număr.** Amânarea de 30 de minute oferă deja utilizatorului controlul asupra frecvenței, iar o limită impusă ar transforma o doză importantă într-o notificare tăcută exact când persoana are cea mai mare nevoie de insistență. Câmpul `numarAmanari` se păstrează în model, dar exclusiv ca informație de diagnostic: un medicament amânat sistematic de 4–5 ori indică o oră prost aleasă, iar acest lucru apare în statisticile din ecranul Istoric.

### Strat 5 — Configurarea inițială și auto-testul

Un flux reluabil oricând din Setări:

1. **Scutire de la optimizarea bateriei** — `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
2. **Autostart / aplicații protejate** — ecran cu instrucțiuni per producător (Xiaomi/MIUI, Huawei/EMUI, Oppo/ColorOS, Vivo/FuntouchOS, Samsung/OneUI), cu intent-uri directe către ecranele proprietare acolo unde sunt cunoscute și instrucțiuni ilustrate acolo unde nu sunt. **Nicio permisiune Android nu acoperă acest reglaj**, iar el este cauza cea mai frecventă a alarmelor ratate.
3. **Permisiuni de notificare, ecran plin și DND.**
4. **Buton de auto-test** — programează o alarmă peste 60 de secunde și una peste 15 minute, cu instrucțiunea de a stinge ecranul și a lăsa telefonul neatins. Rezultatele apar în jurnalul de sănătate.

Auto-testul rămâne permanent în aplicație, nu doar la prima pornire: se rulează din nou după orice actualizare majoră de sistem.

### Ecranul de sănătate a alarmelor

Din jurnalul `EvenimentAlarma`, pe ultimele 7 zile: câte alarme au sunat la timp, câte cu întârziere și cu cât, câte nu au sunat deloc și au fost recuperate de câinele de pază.

Scopul este detectarea timpurie: dacă un telefon a început să omoare aplicația, acest ecran o arată înainte ca o doză importantă să fie ratată.

### Abstractizare pentru testare

`AlarmScheduler` este o interfață cu o implementare reală (AlarmManager) și una falsă (teste). Invariantul central se verifică prin implementarea falsă (vezi secțiunea 10).

---

## 8. Interfața cu utilizatorul

**Arhitectură:** Compose + ViewModel + StateFlow, alimentat de `Flow`-uri Room. Consecință practică: confirmarea unei doze din butonul notificării actualizează instantaneu ecranul Azi, fără reîmprospătare manuală și fără a doua sursă de adevăr.

**Navigație:** bară inferioară cu patru file — Azi, Persoane, Istoric, Setări.

### 8.1 Azi

Cronologia zilei pentru toate persoanele, grupată pe ore.

- **Restanțe** — secțiune în partea de sus, cu dozele a căror oră a trecut și care nu au fost confirmate, oricât de vechi. Include o acțiune în masă: selectarea unui interval și marcarea tuturor ca sărite, cu confirmare.
- **Cronologia zilei** — rânduri cu pastila de culoare și inițiala persoanei, denumirea, doza, eticheta de masă, ora, starea.
- **Filtrare** — rând de chip-uri pentru restrângerea la o singură persoană.
- **La nevoie** — secțiune separată pentru tratamentele fără alarmă, fiecare cu buton „Am luat acum". Dacă intervalul minim nu a trecut, aplicația afișează cât mai este de așteptat și permite forțarea printr-o confirmare suplimentară. Nu se blochează administrarea.

### 8.2 Confirmarea unei doze

Panou de jos (bottom sheet): Am luat (acum) / Am luat la altă oră (selector de oră, pentru bifare retroactivă onestă) / Amână / Sar peste / notă liberă.

Confirmarea scade stocul și scrie în registrul de mișcări.

### 8.3 Persoane

Listă cu rezumat per persoană: doze azi, luate, restante. Apăsarea deschide **fișa persoanei** — date personale, note libere (alergii, diagnostic), medic curant cu buton de apelare, tratamente active și oprite, aderență pe ultimele 30 de zile.

### 8.4 Asistent de adăugare/editare tratament

Cinci pași, pentru că programul se ramifică în trei direcții și un formular unic ar fi ilizibil:

1. **Persoană și medicament** — cine, denumire, doză (text liber), formă, poză la cutie.
2. **Program** — se alege tipul, apoi ecranul se adaptează: ore fixe cu listă de ore și tipar de zile; interval cu oră de start și număr de ore; la nevoie cu interval minim și maxim zilnic.
3. **Perioadă și relația cu masa** — dată de start, terminare, etichetă de masă.
4. **Stoc** — unități disponibile, consum pe doză, prag de avertizare. Pas care poate fi sărit.
5. **Rezumat cu previzualizare** — o frază în limbaj natural („1 pastilă, la fiecare 8 ore, timp de 7 zile, după masă") plus **următoarele 5 doze cu dată și oră exactă**.

Pasul 5 este cea mai valoroasă componentă a asistentului. Greșelile de configurare sunt mai frecvente decât greșelile de cod în acest domeniu, iar previzualizarea le expune înainte de salvare.

### 8.5 Istoric și aderență

Selectare persoană și interval. Listă cronologică (luat la oră, luat cu întârziere, sărit, în așteptare) plus statistici: procent de aderență, întârziere medie, medicamentul cel mai frecvent ratat.

Ultima statistică este cea acționabilă: un medicament ratat sistematic la 22:00 indică o oră greșit aleasă, nu o problemă de disciplină.

### 8.6 Setări

Configurare inițială reluabilă, sănătatea alarmelor, durate implicite de amânare, durata de sunare, sunetul de alarmă, backup și restaurare, persoane arhivate.

### 8.7 Accesibilitate — constrângere, nu opțiune

Utilizatorul final poate avea 75 de ani și vedere slabă.

- Ținte de atingere de minimum 48dp.
- Respectarea scalei de font a sistemului până la 200% fără ruperea layout-ului.
- Contrast verificat pentru text și pictograme.
- **Nicio informație transmisă exclusiv prin culoare** — pastila persoanei poartă și inițiala, stările de doză au și pictogramă, nu doar verde/roșu.

Aplicația este în limba română. Toate textele stau în `strings.xml` de la început, astfel încât o localizare ulterioară să fie o zi de lucru, nu o rescriere.

---

## 9. Funcționalități suplimentare

### 9.1 Backup și restaurare

Arhivă `.zip` conținând datele ca JSON și folderul cu poze. Salvarea și încărcarea se fac prin Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`), fără nicio permisiune de stocare.

Formatul arhivei include folderul de poze de la prima versiune, chiar dacă pozele se implementează abia în faza 3. Folderul rămâne gol până atunci. Astfel un backup făcut în faza 2 se restaurează fără tratamente speciale după actualizare.

Fișierul poartă un număr de versiune de schemă, pentru ca un backup făcut azi să fie citibil după migrări viitoare de bază de date.

**Restaurarea înlocuiește întregul conținut**, cu avertisment explicit. Fuziunea a două baze fără sincronizare reală produce dubluri și doze fantomă; este exclusă din v1.

Opțional: copie automată săptămânală într-un folder ales o singură dată (URI persistat + WorkManager).

`android:allowBackup="false"`. Altfel Android trimite automat baza de date cu informații medicale în Google Drive-ul contului, fără o decizie explicită a utilizatorului. Exportul manual păstrează această decizie la utilizator.

### 9.2 Raport pentru medic

Se generează HTML intern, convertit în PDF prin `PrintManager` cu `WebView.createPrintDocumentAdapter`. Alternativa nativă `PdfDocument` cu desenare pe `Canvas` presupune poziționarea manuală a fiecărei linii de text; ruta HTML oferă tabele, paginare și diacritice corecte fără efort.

Conținut: antet cu persoana, intervalul și data generării; tratamentele active în perioadă cu doză și program; tabel de aderență per medicament; jurnal cronologic; rezumatul dozelor ratate.

Distribuire prin `FileProvider` + `ACTION_SEND`.

### 9.3 Poze la cutii

Captură prin intentul camerei de sistem sau prin `PickVisualMedia` — niciuna nu necesită permisiuni.

Imaginea se **redimensionează la maximum 1280px pe latura lungă și se comprimă JPEG la calitate 80** înainte de salvare în stocarea internă a aplicației (`filesDir/photos/<uuid>.jpg`). Fără această regulă, 40 de tratamente înseamnă peste 150 MB de backup.

Poza apare ca miniatură în liste și, mai important, **la dimensiune mare pe ecranul de alarmă** — utilitatea reală fiind identificarea cutiei corecte dintre mai multe similare.

### 9.4 Fișă de persoană

Câmpuri de text fără logică suplimentară. Incluse în faza 1 tocmai pentru că sunt aproape gratuite.

### 9.5 Donații (versiunea 0.3.0)

Din Setări, omul poate susține aplicația cu o donație de 10, 25 sau 50 de lei, prin Google Play Billing. Donația e opțională și nu deblochează nimic; aplicația rămâne gratuită, fără reclame și fără cont. Plata o face aplicația Magazin Play, iar MedPlanner rămâne fără permisiunea `INTERNET` (biblioteca de plăți o aduce, iar manifestul o scoate explicit). Codul de plăți nu se atinge de motorul de alarme. Design complet: `2026-12-12-donatii-google-play-design.md`.

---

## 10. Confidențialitate

Aplicația declară permisiunea `INTERNET` de la început, pentru că sincronizarea între telefoane este planificată pe termen scurt (vezi secțiunea 15) și retragerea ulterioară a unei restricții auto-impuse ar însemna oricum o modificare de manifest.

Notă: de la 0.3.0 manifestul final nu are `INTERNET`: biblioteca de plăți o aduce, iar aplicația o scoate explicit (vezi §9.5). Se repune doar prin decizia ownerului, odată cu actualizarea politicii de confidențialitate (de exemplu, pentru sincronizare).

Angajamente concrete:

- **În faza 1 aplicația nu efectuează niciun apel de rețea.** Fără `INTERNET`, sistemul nici nu i-ar permite. Verificabil în manifestul final și prin monitorizarea traficului la testare.
- **Motorul de alarme nu depinde niciodată de rețea.** Nici în faza de sincronizare. O alarmă trebuie să sune pe un telefon în avion, fără SIM, cu Wi-Fi oprit. Aceasta este o constrângere de arhitectură, nu o preferință.
- **Datele rămân în stocarea internă a aplicației**, inaccesibilă altor aplicații fără root.
- **Raportarea automată de erori rămâne dezactivată** în faza 1. Erorile se diagnostichează din jurnalul local, exportabil din Setări. Dacă se adaugă ulterior, va fi cu consimțământ explicit și fără conținut de date medicale în rapoarte.

Când intră sincronizarea, deciziile privind locul de stocare al datelor și furnizorul se documentează în secțiunea 15.

---

## 11. Strategia de testare

### 11.1 Teste automate — logica de domeniu (JVM, fără emulator)

Aceasta este zona în care se aplică dezvoltarea ghidată de teste.

- Generarea ocurențelor pentru toate cele trei tipuri de program și toate tiparele de zile.
- Trecerea la ora de vară și la ora de iarnă; comportamentul documentat în 6.3 este verificat, nu presupus.
- Schimbarea fusului orar.
- **Regenerarea la editarea tratamentului:** dozele viitoare în așteptare se regenerează, cele confirmate și cele din trecut rămân neatinse. Test dedicat, invariant critic.
- Aritmetica registrului de stoc și calculul pragului de avertizare.
- Garda de interval minim la tratamentele „la nevoie".
- Terminarea tratamentului prin cele trei modalități.

### 11.2 Invariantul central al motorului de alarme

Un singur enunț, verificat după **fiecare** mutație posibilă (confirmare, amânare, marcare ca sărită, creare/editare/ștergere de tratament, pornire, schimbare de fus, trecerea câinelui de pază):

> Există exact o alarmă armată, iar ea corespunde primei doze scadente.

Se testează prin implementarea falsă de `AlarmScheduler`. Aproape orice defect de programare încalcă acest enunț, ceea ce face testul disproporționat de valoros față de costul lui.

### 11.3 Teste instrumentate

DAO-urile Room pe bază în memorie. Câinele de pază cu `TestListenableWorkerBuilder`. Receptoarele de broadcast cu intent-uri sintetice.

### 11.4 Testare manuală pe dispozitiv — obligatorie

Fiabilitatea alarmelor pe Android nu se demonstrează cu teste unitare. Matricea minimă, rulată pe fiecare telefon din familie înainte de a te baza pe aplicație:

1. **Doze forțat.** Cu ecranul stins:
   ```bash
   adb shell dumpsys deviceidle force-idle
   ```
   Se verifică declanșarea alarmei la ora corectă.
2. **Repornire** cu o alarmă programată în viitorul apropiat.
3. **Actualizare de APK** peste versiunea instalată, cu alarmă programată.
4. **Schimbare manuală a fusului orar.**
5. **Mutarea datei sistemului** peste o trecere la ora de vară și una la ora de iarnă.
6. **O noapte reală** — telefon neatins, ecran stins, alarmă la ora 3 dimineața.
7. **Rularea auto-testului din aplicație** și verificarea jurnalului de sănătate.

Rezultatele se consemnează per model de telefon. Un model care eșuează repetat la punctele 1 sau 6 necesită reglaje suplimentare de autostart.

---

## 12. Ordinea de construcție

### Faza 1 — Nucleul fiabil

Domeniu și reguli de dozare. Room și repository-uri. Motorul de alarme complet, cu toate cele cinci straturi. Ecranul Azi și confirmarea. Persoane cu fișă. Asistentul de tratament în cinci pași. Configurarea de permisiuni și auto-testul. Jurnalul și ecranul de sănătate a alarmelor.

Rezultat: aplicația își face treaba de bază și merită încrederea.

### Faza 2 — Memorie

Istoric și aderență. Backup și restaurare.

Backup-ul vine **înainte** de sincronizare, deliberat: un defect în stratul de sincronizare poate corupe date pe ambele telefoane simultan, iar în acel moment vrei să ai deja un punct de restaurare pe care te poți baza.

### Faza 3 — Sincronizare

Firebase, gospodărie și dispozitive, stratul de replicare, rutarea alarmelor per persoană, escaladarea către îngrijitor. Detaliat în secțiunea 15.

### Faza 4 — Suplimentare

Poze la cutii. Raport PDF pentru medic. Sincronizarea pozelor prin Firebase Storage.

### Ulterior

Suport iOS.

Toate cele patru funcționalități suplimentare cerute sunt în domeniul de aplicare. Ordonarea după nucleu are o singură rațiune: un raport PDF îngrijit peste alarme care nu sună nu ajută pe nimeni.

Fazele 2 și 3 pot fi inversate fără cost de refactorizare — nu se ating între ele. Argumentul pentru ordinea de mai sus este cel al punctului de restaurare; dacă sincronizarea devine urgentă, se poate lua prima.

---

## 13. Riscuri

**Reglajele proprietare ale producătorilor de telefoane.** Nu pot fi rezolvate din cod, doar ghidate și detectate. Răspunsul designului este ecranul de sănătate a alarmelor, care semnalează problema devreme, în locul unei promisiuni că totul funcționează.

**Acumularea de restanțe.** Dozele care rămân în așteptare pe termen nelimitat produc un istoric care se umple. Acțiunea în masă este paleativul. Dacă în practică devine deranjant, se adaugă o fereastră de expirare configurabilă.

**Ecranul plin pe Android 14+.** Depinde de o permisiune care poate fi refuzată sau revocată. Configurarea inițială o verifică, dar aplicația trebuie să se comporte corect și fără ea, degradând la notificare persistentă cu sunet.

**Absența raportării automate de erori în faza 1.** Compensare: jurnal local de erori vizibil în Setări și exportabil.

**Migrările de bază de date.** Backup-urile vechi trebuie să rămână restaurabile. Versiunea de schemă în fișierul de export și migrări Room testate sunt obligatorii de la prima versiune, nu adăugate ulterior.

**Sincronizarea poate corupe date pe ambele telefoane simultan.** Este singurul defect din tot sistemul cu rază de acțiune dublă. Atenuări: backup implementat înainte de sincronizare, ștergere exclusiv logică, reguli de conflict deterministe și testate pe JVM cu două instanțe simulate, și un jurnal local de sincronizare care arată ce a modificat celălalt dispozitiv și când.

**Dependența de Firebase.** Date medicale pe infrastructura Google, chiar dacă în regiune europeană, și migrare dificilă ulterior. Atenuare parțială: Room rămâne sursa de adevăr locală și fiecare telefon are setul complet de date, deci un export complet este posibil oricând, fără server.

---

## 14. Decizii amânate conștient

Următoarele au fost discutate și amânate; sunt consemnate pentru a nu fi redeschise din reflex:

- **Orele meselor per persoană** ca declanșator de program („mic dejun + 30 min"). Mai expresiv, dar adaugă un tip de program și o sursă de eroare când persoana mănâncă la altă oră. Relația cu masa rămâne etichetă informativă.
- **Interval care alunecă după doza reală** (în loc de strict față de ancoră). Se poate adăuga ca opțiune per tratament dacă apare nevoia.
- **Widget pe ecranul principal.**
- **Kotlin Multiplatform.** Structura monolit a fost aleasă deliberat; stratificarea pe pachete păstrează opțiunea deschisă la un cost viitor de refactorizare, nu de rescriere.
- **Limitarea numărului de amânări.** Respinsă explicit: amânarea de 30 de minute oferă deja controlul necesar, iar o limită ar tăia insistența exact când e cel mai necesară.
- **Criptare la nivel de câmp pentru notele medicale** înainte de încărcarea în Firestore. Ar face notele libere ilizibile pentru furnizor, dar și necăutabile, iar cheia ar trebui transportată între telefoane. Reevaluat după faza 3, dacă notele ajung să conțină informații sensibile în practică.
- **Sincronizarea pozelor.** Amânată în faza 4, prin Firebase Storage. Până atunci pozele rămân locale pe dispozitivul care le-a făcut.

---

## 15. Sincronizare între telefoane (faza 3)

### 15.1 Principii care nu se negociază

1. **Room rămâne sursa de adevăr locală.** Firestore este un strat de replicare, nu baza de date a aplicației. Motivul: motorul de alarme trebuie să rămână testabil pe JVM, fără Firebase, și să funcționeze identic cu rețeaua oprită.
2. **Motorul de alarme nu atinge niciodată Firestore.** Nici indirect. O alarmă trebuie să sune pe un telefon în modul avion.
3. **Starea alarmelor nu se sincronizează.** Fiecare dispozitiv își calculează singur ce alarmă armează, din propriul Room. Se replică date, nu programări.
4. **FCM grăbește sincronizarea, nu declanșează alarme.** Un mesaj FCM provoacă o extragere imediată de date. Alarma rămâne întotdeauna `AlarmManager` local, pentru că FCM nu garantează livrarea la timp în Doze.

### 15.2 Furnizor

Firebase: **Firestore** (persistență offline activată), **Firebase Auth**, **FCM**.

Regiunea Firestore se alege `europe-west` la crearea proiectului. **Este permanentă** — nu se poate schimba ulterior fără migrarea manuală a tuturor datelor.

### 15.3 Gospodărie și dispozitive

`Gospodarie` — `id`, `nume`, `creatDe`, `creatLa`.

`Dispozitiv` — `id` (identificator de instalare), `gospodarieId`, `nume` („telefonul lui tata"), `tokenFCM`, `esteIngrijitor` (Boolean), `ultimaSincronizare`, `ultimulSemnDeViata`.

**Autentificare:** cont Firebase Auth per dispozitiv (e-mail și parolă). Primul dispozitiv creează gospodăria; celelalte intră cu un **cod de invitație de 6 cifre, valabil 15 minute**, generat din aplicație.

**Reguli de securitate Firestore:** un utilizator citește și scrie exclusiv documentele aflate sub gospodăria din care face parte. Apartenența se ține într-un document separat, scris doar prin schimbul de cod de invitație.

### 15.4 Structura în Firestore

```
gospodarii/{gid}
gospodarii/{gid}/dispozitive/{did}
gospodarii/{gid}/persoane/{id}
gospodarii/{gid}/tratamente/{id}
gospodarii/{gid}/doze/{id}
gospodarii/{gid}/miscariStoc/{id}
```

**Se sincronizează doar dozele din ultimele 30 de zile plus toate dozele aflate în așteptare, indiferent de vechime.** Istoricul mai vechi rămâne local pe fiecare dispozitiv. Fără această limitare, colecția de doze crește nelimitat și consumă cota de citiri fără niciun beneficiu — nimeni nu consultă de pe al doilea telefon dozele de acum opt luni.

**Nu se sincronizează:** jurnalul de evenimente de alarmă (diagnostic strict local), setările de dispozitiv, pozele (faza 4).

### 15.5 Stratul de replicare

**Împingere.** Outbox-ul este interogarea `sincronizatLa IS NULL OR sincronizatLa < modificatLa`. Rândurile se trimit în scrieri grupate, apoi se marchează `sincronizatLa`.

**Extragere.** Ascultători Firestore pe colecțiile gospodăriei, filtrați după `modificatLa > ultimulCursor`. Modificările se aplică în Room într-o singură tranzacție, iar cursorul avansează abia după commit.

**Declanșatoare:** modificare locală (cu temporizare de ~2 secunde, ca o editare în rafală să producă o singură rundă), deschiderea aplicației, reconectarea la rețea (`Worker` cu constrângere `NetworkType.CONNECTED`), mesaj FCM, și un `Worker` periodic la 15 minute ca plasă de siguranță.

**După fiecare aplicare de modificări remote care ating dozele, se re-armează alarma locală.** Aceasta este o intrare în plus în lista de re-armare din secțiunea 7.

### 15.6 Rezolvarea conflictelor

**Regula generală:** ultima scriere câștigă, după `modificatLa`. La egalitate perfectă, departajarea se face după `dispozitivOrigine`, identificatorul mai mic lexicografic — arbitrar, dar determinist pe ambele dispozitive.

**Excepția care contează, pentru `Doza`:**

> O confirmare bate o stare în așteptare, indiferent de marcajul de timp.

Dacă telefonul A spune `LUATA` la 08:05 și telefonul B spune `IN_ASTEPTARE` modificat la 08:07, rezultatul este `LUATA`. Pastila a fost înghițită; un fapt din lumea reală nu se pierde din cauza unui ceas nesincronizat.

Ordinea de precedență pentru `Doza`: `LUATA` > `SARITA` > `IN_ASTEPTARE`. Între două stări `LUATA`, câștigă `confirmatLa` mai devreme.

**Ștergerea logică** urmează regula generală: `sters = true` cu `modificatLa` mai nou câștigă, dar și invers — o editare ulterioară unei ștergeri readuce rândul, ceea ce este corect (cineva a șters din greșeală și celălalt a continuat să lucreze pe el).

### 15.7 Rutarea alarmelor

Fiecare dispozitiv armează alarme **numai** pentru persoanele al căror `dispozitivProprietarId` este el. Dacă gospodăria are un singur dispozitiv, acesta armează pentru toate persoanele.

### 15.8 Escaladarea către îngrijitor

Implementată **fără server**, ca alarmă locală de veghe.

Pentru fiecare doză a unei persoane cu `escaladareMinute` setat, dispozitivele marcate `esteIngrijitor` armează o alarmă de veghe la `oraEfectiva + escaladareMinute`. La declanșare, verifică starea locală sincronizată a dozei:

- `LUATA` sau `SARITA` → nu se afișează nimic, veghea se stinge.
- `IN_ASTEPTARE` → se afișează o alertă de îngrijire, distinctă vizual și sonor de o alarmă de doză proprie: *„Maria nu a confirmat Nolpaza de la 08:00."*

**Cazul telefonului offline.** Dacă telefonul persoanei nu s-a sincronizat, îngrijitorul nu are informația și **alertează totuși** — comportament corect, pentru că într-adevăr nu se știe dacă doza a fost luată. Textul alertei distinge însă cele două situații:

- *„Maria nu a confirmat Nolpaza de la 08:00."*
- *„Telefonul Mariei nu s-a sincronizat de 3 ore. Nolpaza de la 08:00 este neconfirmată."*

A doua formulare îi spune îngrijitorului să sune, nu să se alarmeze — o baterie descărcată și o doză ratată cer reacții diferite.

Alerta de escaladare **nu** folosește ecran plin. Este notificare cu sunet, importanță ridicată. Ecranul plin este rezervat dozelor proprii; altfel îngrijitorul cu trei persoane în grijă este blocat din telefon toată ziua.

### 15.9 Confidențialitate în faza de sincronizare

Datele medicale ajung pe infrastructura Google, în regiune europeană. Pentru uz personal și familial acest lucru este acceptat explicit prin acest document.

Măsuri: regiune europeană, reguli de securitate care izolează strict gospodăriile, autentificare obligatorie, și limitarea sincronizării la datele efectiv necesare celuilalt telefon (secțiunea 15.4).

Criptarea la nivel de câmp a notelor libere este consemnată în secțiunea 14 ca decizie amânată.

### 15.10 Testare a sincronizării

**Pe JVM, fără rețea** — două instanțe Room în memorie și o implementare falsă de transport. Scenarii obligatorii:

1. Ambele dispozitive offline editează același tratament; la reconectare rezultatul este identic pe ambele.
2. Dispozitivul A confirmă doza în timp ce B o marchează ca sărită; rezultatul este `LUATA` pe ambele.
3. A șterge un tratament, B îl editează; se verifică regula din 15.6.
4. Aplicarea unei modificări remote re-armează corect alarma locală.
5. Sincronizare parțială întreruptă la mijloc — cursorul nu avansează, nu se pierd modificări.

**Integrare** — emulatorul local Firestore.

**Manual, pe două telefoane reale** — un telefon în modul avion pentru câteva ore, apoi reconectare; se verifică atât convergența datelor, cât și faptul că alarmele au sunat normal pe ambele în tot acest timp.
