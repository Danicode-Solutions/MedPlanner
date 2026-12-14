# Publicarea MedPlanner pe Google Play — ghid pas cu pas

Scris pe 12 decembrie 2026, pentru versiunea 0.2.1 (`versionCode 3`); completat pe 13 decembrie 2026 cu donațiile din versiunea 0.3.0 (`versionCode 4`), în secțiunea 11, și pe 14 decembrie 2026 cu ordinea tuturor pașilor (secțiunea 0), textele produselor, mesajul pentru testeri, depanarea (12) și banii (13). Google schimbă des numele butoanelor din Play Console; mai jos apar numele în română și, între paranteze, în engleză, ca să le găsești în oricare limbă.

## 0. Toți pașii, în ordine (de la zero la publicare, cu versiunea 0.3.0)

Lista de mai jos e ordinea. **Cifra din paranteză de la capătul fiecărui pas, de exemplu (3) sau (4.4), este secțiunea din acest fișier, mai jos, unde găsești răspunsul exact la fiecare câmp și textele de lipit.** Lista singură nu ajunge: pentru fiecare pas deschizi secțiunea lui. Dacă nu ai urcat încă 0.2.1, urci direct 0.3.0: are tot ce avea 0.2.1, plus donațiile. Toate textele de copiat sunt în `texte/` (vezi tabelul de mai jos); nimic nu se scrie din memorie.

**Ce ai nevoie la îndemână înainte să începi**

- Datele firmei Danicode Solutions: denumirea exactă, CUI (și codul de TVA, dacă firma e plătitoare), adresa sediului (nu căsuță poștală), un telefon pe care îl poți face public.
- IBAN-ul și codul BIC/SWIFT al contului firmei, cu titularul scris exact ca la bancă. Contul trebuie să fie în România, ca țara din profilul de plăți.
- Fișierul cheii de semnare (`.jks`) și cele două parole ale lui. Calea și aliasul sunt în `keystore.properties` (rândurile `storeFile` și `keyAlias`).
- Un cont YouTube, pentru clipul declarației de alarmă (`D:\Proiecte\MedPlannerVideo\out\declaratie-alarma.mp4`).
- Un telefon Android cu Magazin Play, logat cu contul tău Google, pentru testul donațiilor.
- Doar pentru cont personal: adresele de Gmail a 14–15 testeri care au telefon Android.

**A. Pregătiri în cont (o singură dată)**

1. Verifici tipul contului: Play Console > Setări > Detaliile contului de dezvoltator. Cont de organizație: sari peste etapa F (testul închis cu 12 testeri). Cont personal creat după 13 noiembrie 2023: etapa F e obligatorie (1.3).
2. Faci profilul de plăți pe firma Danicode Solutions și adaugi contul bancar; verificarea contului bancar durează câteva zile, deci începe cu el (11.1).
3. Completezi declarația de comerciant la nivel de cont: **da, sunt comerciant**; adresa și telefonul firmei devin publice. Mai târziu o confirmi și pentru aplicație (6).
4. Deschizi linkul politicii de confidențialitate într-o fereastră privată și verifici că se vede fără cont GitHub (4.1).

**B. Pachetul**

5. Construiești AAB-ul 0.3.0 (`versionCode 4`) cu `bundleRelease` și îl găsești în `app\build\outputs\bundle\release\app-release.aab` (2).

**C. Aplicația și paginile ei**

6. Creezi aplicația: numele din `texte/titlu.txt`, română, Aplicație, **Gratuită**, cele două bife (secțiunea 3, „Creezi aplicația”).
7. Completezi Conținutul aplicației: 11 formulare, fiecare cu răspunsul scris în secțiunile 4.1–4.11, plus confirmarea statutului de comerciant pentru aplicație (secțiunea 6). Aici nu se lipesc texte lungi, doar se aleg răspunsuri; singurul text e URL-ul politicii, din 4.1. La evaluarea conținutului (4.4), „cumpărături digitale în aplicație” = **Da**. La Siguranța datelor (4.7) răspunsul rămâne **Nu**.
8. Completezi pagina din magazin (secțiunea 5): numele din `texte/titlu.txt`, descrierea scurtă din `texte/descriere-scurta.txt`, descrierea completă din `texte/descriere-completa.txt`, iconița, imaginea de prezentare și cele 8 capturi din `imagini/`. Apoi setările magazinului (secțiunea 6: categoria Medicină, e-mailul `contact@danicode.com`, site-ul) și țările (secțiunea 7: toate).

**D. Prima versiune, pe testare internă**

9. Testare internă > Creează o versiune (8.1). La prima versiune: întâi cheia de semnare cu PEPK (1.1), apoi încarci AAB-ul. Notele: dacă 0.3.0 e prima versiune urcată, lipești ambele blocuri din `texte/note-versiune.txt` (rândul despre donație și blocul „Prima versiune pe Google Play”); altfel doar primul rând.
10. Completezi declarațiile de permisiuni care apar după încărcare: serviciul în prim-plan, cu linkul YouTube nelistat al clipului, și intențiile pe tot ecranul (4.12).
11. Adaugi testerii interni (contul tău și al cui vrei) și trimiți versiunea. Ajunge la testeri în câteva minute.

**E. Donațiile, testate pe telefonul tău**

12. Creezi și activezi produsele `donatie_10`, `donatie_25`, `donatie_50`, cu textele din `texte/produse.txt` (11.3).
13. Verifici că ești tester de licență; contul proprietar este din oficiu, alte conturi le adaugi tu (11.4).
14. Pe telefon, instalezi MedPlanner **din Play**, prin linkul de testare internă (un APK instalat de mână nu poate face plăți), cu contul de tester de licență. Verifici, în ordine:
    - pe Azi apare la capătul listei „Susține MedPlanner cu o donație”; atingerea duce în Setări, la card, cu trei butoane „Donează …”;
    - cardul de test „aprobă mereu”: apare „Mulțumim pentru susținere!” și rândul „Ai susținut MedPlanner. Mulțumim!”; linkul de pe Azi dispare;
    - aceeași sumă se poate dona imediat din nou;
    - cardul „refuză mereu”: „Plata nu s-a făcut. Poți încerca din nou.”;
    - cardul lent: „Plata e în așteptare…”, apoi mulțumirea după confirmare, chiar dacă între timp închizi aplicația și o redeschizi din iconiță;
    - aprobi o plată și imediat închizi aplicația din lista de aplicații recente, înainte să apară mulțumirea; o redeschizi: apare mulțumirea;
    - cu TalkBack pornit, mesajul „Mulțumim” e citit singur;
    - alarmele sună în continuare normal (o doză de probă peste câteva minute).

    Dacă ceva nu merge, întâi secțiunea 12 (depanare). Dacă plata nu merge din cauză că MedPlanner nu are internet, nu publici: îmi spui și decidem.

**F. Testul închis (doar pentru cont personal, vezi pasul 1)**

15. Promovezi aceeași versiune în Testare închisă, cu cel puțin 12 testeri (ideal 14–15), înscriși continuu 14 zile. Le trimiți mesajul din `texte/mesaj-testeri.txt` (8.2).
16. După cele 14 zile, ceri accesul la producție (8.3).

**G. Producția**

17. Producție > Creează o versiune nouă, cu același AAB din bibliotecă, apoi trimiți spre examinare; poți alege publicarea gestionată (8.4).
18. După aprobare: actualizez în README rândurile care spun că nu există versiune pe Google Play și, când îmi dai adresa, pun linkul Ko-fi pe GitHub. Banii și contabilitatea: secțiunea 13.

**Cât durează, aproximativ**

| Etapă | Durată |
|---|---|
| Verificarea contului bancar (depunerea de test) | 2–5 zile lucrătoare |
| Recenzia primei versiuni pe testare internă | de la câteva minute la 1–2 zile |
| Produsele, după activare, până apar în aplicație | de la câteva minute la câteva ore |
| Testul închis (doar cont personal) | 14 zile, plus câteva zile pentru răspunsul la cererea de producție |
| Recenzia de producție a unei aplicații noi de sănătate | de la câteva zile la peste o săptămână |

## Ce e în folderul acesta

| Fișier | La ce folosește |
|---|---|
| `texte/titlu.txt` | Numele aplicației în magazin (30/30 caractere) |
| `texte/descriere-scurta.txt` | Descrierea scurtă (76/80) |
| `texte/descriere-completa.txt` | Descrierea completă (2636/4000) |
| `texte/produse.txt` | ID-ul, numele, descrierea și opțiunea de cumpărare pentru cele trei donații (11.3) |
| `texte/mesaj-testeri.txt` | Mesajul de trimis testerilor închiși, cu pașii lor (8.2) |
| `texte/note-versiune.txt` | Ce e nou în versiune: notele 0.3.0 (93/500) deasupra, apoi cele 0.2.1 (267/500), separate printr-un rând gol. La fiecare versiune lipești doar blocul ei |
| `imagini/iconita-512.png` | Iconița din magazin, 512 x 512 |
| `imagini/imagine-prezentare-1024x500.png` | Imaginea de prezentare (feature graphic) |
| `imagini/telefon-1-…` până la `telefon-8-…` | Cele 8 capturi de telefon, 1080 x 1920, în ordinea în care se urcă |
| `../politica-confidentialitate.md` | Politica de confidențialitate (RO + EN), cerută de Google |

Clipul pentru declarația de alarmă (pasul 4.12) e în `D:\Proiecte\MedPlannerVideo\out\declaratie-alarma.mp4`. Imaginile se refac cu `node D:/Proiecte/MedPlannerVideo/magazin/genereaza.mjs`.

## 1. Ce e decis și ce verifici înainte

### 1.1 Cheia de semnare: cheia ta existentă (decis 12 decembrie 2026)

La prima versiune, Play Console te întreabă cine semnează aplicația pentru utilizatori. Alegerea nu se mai poate schimba pentru instalările existente. Am ales **cheia ta existentă**, cea cu care sunt semnate versiunile din GitHub: aceeași aplicație oriunde ar fi instalată, iar un utilizator trece de la GitHub la Play fără să-și piardă datele. (Varianta implicită, o cheie nouă generată de Google, i-ar fi obligat pe cei cu versiunea din GitHub să dezinstaleze și să restaureze din backup.)

Pașii, la prima versiune (pasul 8.1 sau 8.2), înainte de încărcarea AAB-ului:

1. Pe pagina versiunii, la **Semnarea aplicațiilor de către Google Play** (Play App Signing), apeși **Alege cheia de semnare** (Choose signing key) > **Folosește o altă cheie** (Use a different key) > **Exportă și încarcă o cheie dintr-un depozit Java** (Export and upload a key from Java keystore). Dacă nu apare la versiune, o găsești în **Testează și lansează > Configurare > Integritatea aplicației** (Test and release > Setup > App integrity).
2. Descarci de acolo **unealta PEPK** (`pepk.jar`) și **cheia publică de criptare** (`encryption_public_key.pem`), în același folder, de exemplu `D:\Chei\pepk\`.
3. Play Console îți afișează comanda exactă; o copiezi de acolo. Arată ca mai jos, cu Java din Android Studio. Calea fișierului cheii și aliasul le iei din `keystore.properties` (rândurile `storeFile` și `keyAlias`; calea din `storeFile` e relativă la folderul `app`):

   ```powershell
   & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -jar D:\Chei\pepk\pepk.jar --keystore=<calea fișierului .jks> --alias=<keyAlias> --output=D:\Chei\pepk\cheie-criptata.zip --include-cert --rsa-aes-encryption --encryption-key-path=D:\Chei\pepk\encryption_public_key.pem
   ```

   Unealta îți cere parola depozitului și parola cheii; le tastezi tu, nu le pune în comandă.
4. Încarci `cheie-criptata.zip` în Play Console și salvezi.
5. La întrebarea despre **cheia de încărcare** (upload key) folosești aceeași cheie: AAB-ul din pasul 2 e deja semnat cu ea, deci nu mai e nimic de făcut.

Păstrează fișierul cheii și parolele în două locuri sigure, în afara calculatorului. Google are de acum o copie a cheii de semnare, deci Play merge mai departe și dacă o pierzi tu; versiunile din GitHub însă nu se mai pot actualiza fără ea.

### 1.2 Fără `USE_EXACT_ALARM` (făcut în versiunea 0.2.1)

Google permite `USE_EXACT_ALARM` doar aplicațiilor de tip ceas deșteptător, cronometru sau calendar, așa că am scos-o din manifest. A rămas `SCHEDULE_EXACT_ALARM`, care nu cere formular la recenzie.

Ce înseamnă pentru utilizator: pe Android 14+, după instalare, alarmele exacte sunt oprite până le pornește el din ecranul de configurare, la pasul „Alarme exacte” (marcat „De făcut”). Până atunci alarma se armează cât de exact permite telefonul: exact, dacă aplicația e scutită de optimizarea bateriei, altfel cu o întârziere de până la o oră. În clipa în care omul dă permisiunea, aplicația re-armează alarma ca alarmă de ceas, fără alt pas. Pe Android 12 și 13 permisiunea e dată la instalare.

Am găsit și reparat la proba pe emulator (Android 14) o problemă care exista și în 0.2.0: fără această permisiune, butonul „Pornește proba” din configurare închidea aplicația, iar armarea unei doze putea eșua la fel. Acum nu mai crapă.

### 1.3 Tipul contului de dezvoltator

- **Cont personal creat după 13 noiembrie 2023**: înainte de publicarea pentru toată lumea, Google cere un **test închis cu cel puțin 12 testeri, înscriși continuu 14 zile**. Abia apoi poți cere acces la producție (pasul 8.3).
- **Cont de organizație** (cu număr D-U-N-S) sau cont personal mai vechi: poți publica direct în producție, după recenzie.

Verifici în Play Console > Setări > Detaliile contului de dezvoltator (Account details).

## 2. Construiești pachetul pentru Play

Google primește doar **AAB** (Android App Bundle), nu APK. În PowerShell:

```powershell
& D:\Proiecte\MedPlanner\gradlew.bat -p D:\Proiecte\MedPlanner bundleRelease
```

Fișierul iese în `D:\Proiecte\MedPlanner\app\build\outputs\bundle\release\app-release.aab`, semnat cu cheia din `keystore.properties`. Probat pe 12 decembrie 2026: construirea trece, iar `jarsigner -verify` confirmă semnătura.

La fiecare versiune nouă urcată în Play, `versionCode` din `app/build.gradle.kts` trebuie să crească (Play refuză un număr folosit deja).

## 3. Creezi aplicația

Play Console > **Toate aplicațiile (All apps) > Creează o aplicație (Create app)**:

| Câmp | Ce completezi |
|---|---|
| Numele aplicației | conținutul din `texte/titlu.txt` |
| Limba prestabilită | **Română – ro-RO** |
| Aplicație sau joc | **Aplicație (App)** |
| Gratuită sau contra cost | **Gratuită (Free)** — atenție, o aplicație gratuită nu mai poate deveni cu plată. Donațiile din 0.3.0 sunt achiziții în aplicație (secțiunea 11), nu preț, deci aplicația rămâne gratuită |
| Declarații | bifezi ambele: respectarea Politicilor programului pentru dezvoltatori și legile SUA privind exportul |

Apeși **Creează aplicația**. Ajungi în tabloul de bord (Dashboard), care are o listă „Configurează aplicația” (Set up your app). Iei pe rând secțiunile de mai jos.

## 4. Conținutul aplicației (App content)

Le găsești în **Politică și programe > Conținutul aplicației** (Policy and programs > App content). Fiecare secțiune se salvează separat.

### 4.1 Politica de confidențialitate (Privacy policy)

URL:

```
https://github.com/Danicode-Solutions/MedPlanner/blob/main/docs/politica-confidentialitate.md
```

Adresa de contact din politică e `contact@danicode.com`, iar fișierul e publicat pe `main`. Înainte să pui URL-ul, deschide-l într-o fereastră privată: pagina trebuie să se vadă fără cont GitHub.

### 4.2 Accesul la aplicație (App access)

Bifezi **Toate funcțiile sunt disponibile fără acces special** (All functionality is available without special access). MedPlanner nu are cont și nici parolă.

### 4.3 Reclame (Ads)

**Nu, aplicația mea nu conține reclame** (No, my app does not contain ads).

### 4.4 Evaluarea conținutului (Content rating)

Pornești chestionarul (Start questionnaire):

1. Adresa de e-mail pentru certificatul de evaluare: a ta.
2. Categoria: **Toate celelalte tipuri de aplicații** (All Other App Types). Nu e joc, nu e rețea socială, nu e magazin sau streaming.
3. La toate întrebările răspunzi **Nu**:
   - violență, frică, conținut sexual, limbaj vulgar, umor grosolan: Nu;
   - substanțe controlate (droguri ilegale, alcool, tutun): **Nu** — medicamentele obișnuite nu intră aici;
   - jocuri de noroc: Nu;
   - utilizatorii pot comunica sau schimba conținut între ei: Nu;
   - aplicația arată locația utilizatorului altor persoane: Nu;
   - cumpărături digitale în aplicație: **Nu** la 0.2.1; din 0.3.0 aplicația are donații, deci răspunsul devine **Da**. Reiei chestionarul și verifici rezultatul înainte să urci 0.3.0;
   - acces nerestricționat la internet / browser: Nu.
4. Salvezi, apoi **Trimite** (Submit). Rezultatul așteptat: PEGI 3, ESRB Everyone, adică pentru toate vârstele.

### 4.5 Publicul țintă și conținutul (Target audience and content)

- Grupele de vârstă: bifezi doar **18 ani și peste** (18 and over). Aplicația e pentru adulți care gestionează tratamente; o grupă de sub 13 ani ar aduce regulile pentru aplicații de copii.
- „Pagina ar putea atrage copiii, fără intenție?” (Could your store listing unintentionally appeal to children?): **Nu**.

### 4.6 Aplicații de știri (News apps)

**Nu**.

### 4.7 Siguranța datelor (Data safety)

Prima întrebare: **Aplicația colectează sau trimite vreunul dintre tipurile de date cerute?** (Does your app collect or share any of the required user data types?) → **Nu**.

De ce e corect, dacă te întreabă cineva:

- Aplicația nu are permisiunea `INTERNET` (verificat în manifestul final al versiunii release). Din 0.3.0 biblioteca Google Play Billing aduce ea însăși această permisiune, iar noi o scoatem explicit din manifest (`tools:node="remove"`, cu un test care o păzește). Există `ACCESS_NETWORK_STATE`, venită de la WorkManager: ea doar citește dacă telefonul are rețea și nu poate trimite date. Datele stau în baza ei de date de pe telefon; Google numește „colectare” doar datele trimise de pe telefon.
- Din 0.3.0, donațiile: plata e între om și aplicația Magazin Play, nu trece prin MedPlanner. Aplicația primește doar confirmarea plății și ține pe telefon faptul că ai donat. Biblioteca Billing aduce și componente de telemetrie Google (`datatransport`, `play-services-base`); fără `INTERNET` în MedPlanner ele nu pot trimite nimic. În plus, canalul de trimitere al jurnalului `datatransport` este scos din manifest (înregistrarea backend-ului CCT, cu `tools:node="remove"`, păzită de un test), ca să nu mai păstreze evenimente și să reîncerce în fundal.
- Raportul PDF pleacă doar când utilizatorul apasă „Raport pentru medic” și alege singur aplicația și destinatarul. Google exceptează explicit transferurile pornite de utilizator, pe care acesta se așteaptă să le facă.
- Backup-ul e un fișier scris unde alege utilizatorul; aplicația nu-l trimite nicăieri.

Formularul se încheie cu rezumatul „Nu se colectează date” / „Nu se partajează date”. Trimiți.

Răspunsul rămâne „nu colectează date” și după 0.3.0. Dacă Google cere totuși, la verificare, „Istoric achiziții” (Purchase history), se declară: **colectat, nepartajat, opțional, pentru funcționalitatea aplicației**. În acest caz trebuie actualizată și politica de confidențialitate (`docs/politica-confidentialitate.md`), care acum spune că nu se colectează date; altfel declarația și politica s-ar contrazice.

### 4.8 Aplicații guvernamentale (Government apps)

**Nu**.

### 4.9 Funcții financiare (Financial features)

**Aplicația mea nu oferă funcții financiare** (My app doesn't provide any financial features).

### 4.10 Aplicații de sănătate (Health apps)

Din lista de funcții bifezi doar, la secțiunea Medical: **Gestionarea medicației și a tratamentului** (Medication and Treatment Management). Google o descrie ca aplicații pentru programul medicamentelor, inclusiv mementouri.

Nu bifezi „Aplicații care sunt dispozitive medicale” (Medical Device Apps): MedPlanner nu e dispozitiv medical și nu e reglementat ca atare.

### 4.11 ID-ul de publicitate (Advertising ID)

„Aplicația folosește ID-ul de publicitate?” → **Nu**.

### 4.12 Declarațiile de permisiuni

Apar abia după ce încarci primul AAB (pasul 8.1), fiindcă Google citește permisiunile din pachet. Le găsești tot în Conținutul aplicației sau ca avertisment pe pagina versiunii. Google le citește în engleză, deci textele de mai jos sunt în engleză.

**a) Serviciu în prim-plan (Foreground service permissions)**

Tipul: **Special use**. Câmpurile:

Descrierea funcției (description):

```
MedPlanner is a medication alarm app. When a dose is due, the alarm set with AlarmManager.setAlarmClock() starts this foreground service. The service plays the alarm sound, vibrates and shows a full-screen alarm over the lock screen with a photo of the medicine box, so the user takes the right medicine on time. It runs only while an alarm is ringing and stops as soon as the user taps "Am luat" (Taken), "Amână" (Snooze) or "Sar peste" (Skip), or after the ringing time set in the app.
```

Impactul dacă sistemul o amână sau o întrerupe (user impact if deferred / interrupted):

```
The alarm would not ring, or would stop ringing, and the user could miss or delay a medication dose. This is the core function of the app.
```

Linkul spre video (video link): urci `D:\Proiecte\MedPlannerVideo\out\declaratie-alarma.mp4` pe YouTube ca **Nelistat** (Unlisted) și pui linkul. Clipul are 36 de secunde: telefon blocat la 07:59, alarma pe tot ecranul la 08:00 cu poza cutiei, „Am luat”, apoi ecranul Azi cu doza bifată.

**b) Intenții pe tot ecranul (Full-screen intent)**

Alegi că funcția principală a aplicației este **setarea alarmelor** (alarm). Dacă Google nu acceptă, aplicația nu se strică: pe Android 14+ pasul „Ecran plin” din configurare îi cere utilizatorului permisiunea.

**c) Alarme exacte (Exact alarm)**

Nu apare: versiunea 0.2.1 nu mai are `USE_EXACT_ALARM` (vezi 1.2), iar `SCHEDULE_EXACT_ALARM` nu cere declarație.

**d) Scutirea de optimizarea bateriei** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)

Nu are formular. Politica Google o permite când funcția principală ar suferi fără ea; la MedPlanner alarma e funcția principală, iar pasul e explicat în aplicație. Dacă Google o contestă, soluția e o modificare mică: butonul deschide ecranul general de baterie (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`), care nu cere permisiunea.

## 5. Pagina din magazin (Main store listing)

**Creștere > Prezența în magazin > Pagina principală din magazin** (Grow users > Store presence > Main store listing).

| Câmp | Ce pui |
|---|---|
| Numele aplicației | `texte/titlu.txt` |
| Descriere scurtă | `texte/descriere-scurta.txt` |
| Descriere completă | `texte/descriere-completa.txt` |
| Pictograma aplicației | `imagini/iconita-512.png` |
| Imaginea de prezentare | `imagini/imagine-prezentare-1024x500.png` |
| Videoclip (opțional) | linkul YouTube al filmului de prezentare, dacă e public sau nelistat |
| Capturi de ecran pentru telefon | `imagini/telefon-1-alarma.png` … `telefon-8-configurare.png`, în ordine |
| Tabletă, Chromebook, ceas | le lași goale (nu sunt obligatorii) |

Copierea textelor: deschizi fișierul `.txt`, Ctrl+A, Ctrl+C. Nu le copia din acest ghid: aici nu sunt.

Ce arată capturile, în ordine: alarma pe ecran plin cu poza cutiei; ecranul Azi; orele din asistent; rezumatul tratamentului; poza cutiei; fișa persoanei cu stocul; istoricul cu raportul; configurarea alarmelor. Primele trei se văd fără derulare, deci alarma e prima.

## 6. Setările magazinului (Store settings)

**Creștere > Prezența în magazin > Setările magazinului**:

- Categoria aplicației: **Aplicație**, categoria **Medicină** (Medical).
- Etichete (Tags): alegi din lista Google până la 5 dintre cele mai apropiate de mementouri pentru medicamente și urmărirea tratamentului.
- Adresa de e-mail: `contact@danicode.com` (obligatorie, **apare public** pe pagina aplicației; e aceeași din politica de confidențialitate).
- Site web: `https://github.com/Danicode-Solutions/MedPlanner`
- Telefon: opțional în această pagină a setărilor magazinului, dar **nu și pentru declarația de comerciant de mai jos**: cu răspunsul „da, sunt comerciant”, telefonul firmei se arată public oricum.

În Uniunea Europeană, Google cere și declarația de **comerciant** (trader status, Digital Services Act). Contul e pe firma Danicode Solutions, iar răspunsul e **da, sunt comerciant** (decis 12 decembrie 2026). Adresa și telefonul firmei apar public pe pagina aplicației, pe lângă e-mailul de mai sus. Se face în două locuri:

1. La nivel de cont: **Gestionează contul > Detaliile contului > Despre tine** (Manage account > Account details > About you). Completezi denumirea firmei, adresa, telefonul și e-mailul publice.
2. Pentru aplicație: **Politică și programe > Conținutul aplicației** (App content), unde confirmi statutul de comerciant pentru MedPlanner.

Google cere declarația pentru toate conturile active până la 1 februarie 2027; fără ea, actualizările aplicației se blochează.

## 7. Țări și preț

**Producție > Țări / regiuni** (Production > Countries / regions): **toate țările**. Aplicația e doar în română, dar românii din Italia, Spania, Germania sau Marea Britanie au telefoane din țara în care trăiesc și altfel n-ar găsi-o. Poți restrânge oricând.

Prețul: gratuit (ales la pasul 3).

## 8. Testare și publicare

### 8.1 Testare internă (opțional, dar util)

**Testare > Testare internă > Creează o versiune** (Testing > Internal testing > Create new release):

1. Dacă e prima versiune: întâi cheia de semnare, pașii de la 1.1. Apoi încarci `app-release.aab`.
2. Numele versiunii: se completează singur (`3 (0.2.1)`); îl poți lăsa.
3. Notele versiunii: din `texte/note-versiune.txt`, între etichetele `<ro-RO>` și `</ro-RO>` pe care Play le pune singur.
4. Testerii: o listă de e-mailuri (conturi Google), până la 100. Le trimiți linkul de înscriere.

Testarea internă ajunge la testeri în câteva minute și îți arată pe un telefon real exact ce va primi lumea, inclusiv ecranul de configurare a permisiunilor.

### 8.2 Test închis — obligatoriu pentru cont personal nou

**Testare > Testare închisă** (Closed testing): creezi un canal, încarci același AAB (sau promovezi versiunea din testarea internă), adaugi lista de testeri. Pe pagina testului, în fila **Testeri**, copiezi linkul de înscriere și îl pui în mesajul din `texte/mesaj-testeri.txt`, pe care îl trimiți fiecărui tester.

- Ai nevoie de **cel puțin 12 testeri**, înscriși **continuu 14 zile** în momentul în care ceri accesul la producție. Ca să ai rezervă, ia 14–15 oameni.
- Fiecare tester: deschide linkul de înscriere, apasă „Devino tester”, instalează din Play și ține aplicația instalată toată perioada. Cine se retrage înainte de 14 zile nu mai contează.
- Testul deschis (open testing) **nu** se socotește.
- Cere-le să folosească aplicația de-adevăratelea (un tratament real sau de probă, o alarmă care sună) și să-ți scrie ce nu înțeleg. Google întreabă exact asta la pasul următor.

Testul închis trece și el prin recenzie (de regulă câteva zile), deci toate secțiunile de la pașii 4–6 trebuie completate înainte.

### 8.3 Cererea de acces la producție

După cele 14 zile apare pe tabloul de bord **Solicită acces la producție** (Apply for production). Răspunsuri de pornire, de adaptat la ce s-a întâmplat în test:

- Cum ai găsit testerii: *familie, prieteni și cunoscuți care au grijă de tratamentele părinților.*
- Cât de ușor a fost: *ușor; le-am trimis linkul de înscriere.*
- Ce feedback ai primit și ce ai schimbat: *scrii ce ți-au spus și ce ai reparat; dacă n-ai schimbat nimic, spui de ce.*
- Publicul țintă: *adulți din România și diaspora care gestionează tratamentele lor sau ale familiei, adesea copii adulți care au grijă de părinți în vârstă.*
- Ce valoare aduce: *alarme care sună sigur la ora dozei, cu poza cutiei, istoric și raport pentru medic; fără cont, fără reclame, datele rămân pe telefon.*
- Câte instalări estimezi în primul an: *o estimare cinstită, de exemplu sub 1.000.*

Răspunsul vine de obicei în câteva zile. Dacă e refuzat, testul închis repornește cu aceiași testeri.

### 8.4 Versiunea de producție

**Producție > Creează o versiune nouă** (Production > Create new release): alegi AAB-ul din bibliotecă (nu trebuie reîncărcat), aceleași note, apoi **Trimite spre examinare** (Send for review). Prima recenzie a unei aplicații noi de sănătate poate dura de la câteva zile la peste o săptămână. Poți alege „publicare gestionată” (Managed publishing) ca să apeși tu butonul de lansare după aprobare.

## 9. După publicare

- La fiecare actualizare: `versionCode` + 1, `versionName` nou, `bundleRelease`, versiune nouă în Play cu note.
- Pe GitHub merge în continuare APK-ul: `assembleRelease` îl semnează cu aceeași cheie ca versiunea din Play (vezi 1.1), deci cine are una o poate actualiza cu cealaltă. Ține același `versionCode` pe ambele.
- Raportul de pre-lansare (Pre-launch report) rulează aplicația pe telefoane Google; avertismentele despre permisiuni neacordate sunt normale aici.
- Dacă adaugi sincronizarea prin Firebase (faza 3C): aplicația va avea internet, deci se schimbă Siguranța datelor (4.7) și politica de confidențialitate, **înainte** de versiunea respectivă.

## 10. Capcane cunoscute

- **Nu șterge și nu pierde cheia.** Fiind și cheie de încărcare, fără ea nu mai urci versiuni în Play până nu ți-o resetează Google (durează câteva zile), iar pe GitHub nu mai poți publica deloc actualizări.
- **Numele pachetului `com.medplanner` e definitiv** după primul upload. Am verificat pe 12 decembrie 2026: nu există altă aplicație cu acest nume în Play.
- **Capturile nu pot fi 1080 x 2400**: Google cere ca latura mare să fie cel mult dublul celei mici. De aceea sunt pe 1080 x 1920, cu telefonul încadrat.
- **Textul din capturi și descriere spune doar ce face aplicația azi.** Sincronizarea între telefoane nu e activă, deci nu apare nicăieri; dacă o pui în texte înainte să meargă, e „funcție înșelătoare” pentru Google.
- **Pagini de memorie de 16 KB.** Pachetul conține o bibliotecă nativă mică, venită din Compose (`libandroidx.graphics.path.so`). Versiunea folosită (Compose BOM 2025.06.01) e compatibilă cu cerința Google pentru Android 15+. Dacă la încărcare Play Console afișează totuși un avertisment despre 16 KB, soluția e actualizarea Compose BOM.
- **Politica de confidențialitate trebuie să fie online** înainte de trimiterea spre recenzie; un link care dă 404 duce la respingere.

## 11. Donații (de la versiunea 0.3.0)

Versiunea 0.3.0 (`versionCode 4`) adaugă în Setări cardul „Susține MedPlanner”, cu trei donații: 10, 25 și 50 de lei. Donația nu deblochează nimic. Trece prin Google Play Billing, fiindcă politica de plăți Google nu lasă aplicația să trimită oamenii la altă metodă de plată. Design: `docs/superpowers/specs/2026-12-12-donatii-google-play-design.md`.

### 11.1 Profilul de plăți

Fără profil de plăți nu poți crea produse cu preț. Doar proprietarul contului de dezvoltator îl poate face.

1. Play Console > **Gestionează contul > Setările aplicațiilor Play > Setări de monetizare > Profil de plăți** (Manage account > Play apps settings > Monetization settings > Payments profile). În unele conturi apare direct ca **Setări > Profil de plăți**. Apeși **Creează profilul de plăți**.
2. Tipul: **Companie** (Business). Denumirea legală exactă a firmei, adresa sediului (nu se acceptă căsuță poștală), persoana de contact. **Țara aleasă aici nu se mai poate schimba**: România.
3. Informațiile publice: site-ul (`https://github.com/Danicode-Solutions/MedPlanner`) și e-mailul de suport (`contact@danicode.com`).
4. Informațiile fiscale: CUI și, dacă firma e plătitoare de TVA, codul de TVA (cu prefixul RO).
5. Contul bancar, în același profil, la **Setări de plată** (Payment settings) > **Adaugă metodă de plată**: IBAN, BIC/SWIFT, titularul scris exact ca la bancă. Contul trebuie să fie din România.
6. Verificarea contului bancar: în câteva zile Google trimite o sumă mică în cont. Când o vezi în extras, introduci suma exactă în Play Console. Dacă Google nu poate face depunerea de test, cere un extras de cont sau o adeverință de la bancă, pe care o încarci.

Profilul se leagă singur de contul de dezvoltator. Până nu e gata profilul, pagina de produse nu te lasă să creezi produse cu preț.

### 11.2 Ordinea

1. Profilul de plăți și declarația de comerciant (secțiunea 6), în Play Console.
2. Urci 0.3.0 pe o pistă de testare. Produsele se pot crea abia după ce există o versiune cu Billing (permisiunea `com.android.vending.BILLING` din manifest), fiindcă abia atunci Play Console le activează.
3. Creezi produsele (11.3).
4. Testezi cu testerii de licență (11.4).
5. Promovezi în producție.

### 11.3 Cele trei produse

Textele de copiat, pentru toate trei, sunt în `texte/produse.txt`. ID-ul se scrie exact așa, fiindcă e fix în cod și nu se mai poate schimba sau refolosi după creare:

| ID produs | Nume | Preț în România |
|---|---|---|
| `donatie_10` | Donație 10 lei | 10 RON |
| `donatie_25` | Donație 25 lei | 25 RON |
| `donatie_50` | Donație 50 lei | 50 RON |

Pentru fiecare produs, pe rând:

1. Play Console, în aplicația MedPlanner > **Monetizare cu Play > Produse > Produse unice** (Monetize with Play > Products > One-time products) > **Creează un produs unic** (Create one-time product). În consolele mai vechi meniul se numește **Produse în aplicație** (In-app products).
2. **ID produs**, **Nume**, **Descriere**: din `texte/produse.txt`. Etichetele (tags) și iconița sunt opționale; le lași goale.
3. **Setări de taxe și conformitate** (Tax and compliance): lași valorile implicite.
4. **Opțiuni de cumpărare** (Purchase options) > **Adaugă opțiune de cumpărare**: ID `cumparare`, tip **Cumpărare** (Buy), nu Închiriere (Rent). O singură opțiune de cumpărare și **nicio ofertă** (offer): aplicația ia prețul din prima opțiune de cumpărare.
5. **Disponibilitate și prețuri**: toate țările; prețul pentru România (10, 25 sau 50 RON), apoi lași Google să convertească prețurile pentru celelalte țări (Update exchange rates / setezi prețul și aplici conversia pentru toate țările).
6. Salvezi și apeși **Activează** (Activate), atât la opțiunea de cumpărare, cât și la produs, dacă ți-l cere separat.

La final, cele trei produse apar în listă cu starea **Activ** (Active). Prețurile pentru alte țări le convertește Google; aplicația arată prețul primit de la Google Play, deci apare moneda corectă. Aplicația consumă plata imediat după ce reușește, ca omul să poată dona din nou aceeași sumă; o plată neconsumată e rambursată automat de Google după 3 zile.

### 11.4 Testeri de licență și carduri de test

Testerii de licență plătesc cu carduri de test, deci donațiile lor nu costă nimic.

- **Contul proprietar** al contului de dezvoltator este tester de licență din oficiu; nu trebuie adăugat.
- **Alte conturi** (de exemplu al unui membru al familiei): Play Console > **Gestionează contul > Setările aplicațiilor Play > Setări de monetizare > Testarea licențelor** (Manage account > Play apps settings > Monetization settings > License testing); în consolele mai vechi: **Setări > Testarea licențelor**. Alegi sau creezi o listă de e-mailuri, adaugi contul, salvezi. Contul trebuie să fie și în lista de testeri a pistei pe care e versiunea (testare internă).

Pe telefon, contul de tester trebuie să fie **contul principal din Magazin Play** (cel selectat în colțul din dreapta sus al Magazinului Play), iar MedPlanner trebuie instalat din Play, prin linkul testării interne. La plată, Google arată cardurile de test:

| Card de test | Ce face | Ce verifici |
|---|---|---|
| „aprobă mereu” (always approves) | Plata reușește | „Mulțumim pentru susținere!” și rândul „Ai susținut MedPlanner. Mulțumim!” |
| „refuză mereu” (always declines) | Plata e refuzată | „Plata nu s-a făcut. Poți încerca din nou.” |
| cel lent (slow test card) | Plata rămâne în așteptare, apoi se aprobă sau se respinge | „Plata e în așteptare…”, apoi mulțumirea după confirmare |

Testul cu plata adevărată se poate face doar după ce 0.3.0 e urcat în Play și produsele sunt active. Dacă plata nu merge fără `INTERNET` în MedPlanner, nu se publică; se întreabă ownerul.

### 11.5 Eticheta din magazin

Eticheta **Conține achiziții în aplicație** (Contains in-app purchases) apare automat pe pagina din magazin, după ce există produse active. Nu o setezi tu.

### 11.6 Banii

Din 10 lei rămân cam 7, după TVA și comisionul Google. Cifra exactă pentru fiecare sumă o vezi în Play Console, în rapoartele financiare.

### 11.7 Manifestul versiunii 0.3.0

După ce adaugi o bibliotecă, verifici manifestul final al variantei release. Biblioteca Billing aduce `INTERNET`, iar manifestul o scoate explicit (`tools:node="remove"`; un test unitar verifică asta). `ACCESS_NETWORK_STATE` rămâne: era deja în 0.2.1, adusă de WorkManager, iar Android 14+ o cere pentru lucrul în fundal cu condiții de rețea. Ea doar citește dacă telefonul are rețea și nu poate trimite date.

## 12. Depanare: când ceva nu merge

| Ce vezi | Ce verifici, în ordine |
|---|---|
| Cardul din Setări spune „Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon.” | 1. MedPlanner e instalat din Play, prin linkul de testare, nu ca APK de pe GitHub sau din Android Studio. 2. Cele trei produse sunt **Active**. 3. Au trecut câteva ore de la activare. 4. Versiunea de pe telefon are același `versionCode` ca cea din Play (4). 5. Contul principal din Magazin Play e în lista de testeri a pistei. |
| La plată, Google spune că articolul nu poate fi cumpărat sau că versiunea nu e configurată pentru facturare | Versiunea de pe telefon nu e cea din Play (alt `versionCode` sau altă semnătură). O dezinstalezi și o instalezi din linkul de testare. |
| La plată apare cardul tău real, nu cardurile de test | Contul principal din Magazin Play nu e tester de licență. Schimbi contul în Magazin Play sau îl adaugi (11.4). Dacă plătești așa, plata e reală. |
| „Plata e în așteptare…” nu dispare | Plată cu cardul de test lent sau cu o metodă amânată. Se rezolvă singură când Google o confirmă sau o anulează; apoi deschizi aplicația. |
| Play Console nu te lasă să creezi produse | Profilul de plăți nu e gata (11.1) sau nu există încă o versiune 0.3.0 trimisă pe o pistă de testare (pasul 9). |
| Recenzia respinge versiunea | Citești motivul din e-mail și din Inbox-ul Play Console. Motivele cele mai probabile și soluțiile lor sunt la 4.12 (permisiuni) și 10 (capcane). |

## 13. Banii și contabilitatea

- **Cât rămâne:** din fiecare donație Google oprește TVA-ul și comisionul de 15%; din 10 lei rămân cam 7 (11.6).
- **Când vin banii:** Google plătește lunar, în contul bancar din profilul de plăți (11.1). Încasările unei luni vin în jurul datei de 15 a lunii următoare, dacă suma trece de pragul minim de plată.
- **TVA-ul cumpărătorilor:** pentru cumpărătorii din UE, Google stabilește, încasează și plătește TVA-ul. Firma primește suma rămasă.
- **Rapoartele:** Play Console > **Descarcă rapoarte > Financiare** (Download reports > Financial). Lunar descarci raportul de încasări și îl dai contabilului.
- **Contabilitatea firmei:** cum se înregistrează încasările de la Google și comisionul lui (documente, TVA pentru serviciul Google) hotărăște contabilul; Google nu emite facturi pe numele cumpărătorilor.
- **Rambursări:** un cumpărător poate cere rambursare de la Google. Donația nu deblochează nimic, deci aplicația nu are nimic de retras.
