# Publicarea MedPlanner pe Google Play — ghid complet, pas cu pas

Rescris pe 14 decembrie 2026, pentru versiunea 0.3.0 (`versionCode 4`), cu donații.

Cum îl folosești: faci pașii în ordine, de sus în jos. Fiecare pas are tot ce-ți trebuie: unde apeși, ce alegi și textul exact de lipit. Textele de lipit sunt în chenare gri: selectezi tot textul din chenar, Ctrl+C, apoi Ctrl+V în Play Console. Google schimbă des numele butoanelor, deci le scriu în română și, între paranteze, în engleză.

Dacă nu ai urcat încă versiunea 0.2.1, nu mai e nevoie: urci direct 0.3.0, care are tot ce avea 0.2.1, plus donațiile.

## Valorile care se repetă

| Ce | Valoarea |
|---|---|
| Numele aplicației | `MedPlanner: tratamente la timp` |
| Numele pachetului (package name) | `com.medplanner` |
| E-mailul public de contact | `contact@danicode.com` |
| Site-ul | `https://github.com/Danicode-Solutions/MedPlanner` |
| Politica de confidențialitate (URL) | `https://github.com/Danicode-Solutions/MedPlanner/blob/main/docs/politica-confidentialitate.md` |
| Firma | Danicode Solutions |
| Versiunea | 0.3.0, `versionCode 4` |

## Pasul 0. Ce ai nevoie la îndemână

Înainte să începi, pregătește:

- **Datele firmei:** denumirea exactă, CUI, codul de TVA (cu prefixul RO, dacă firma e plătitoare de TVA), adresa sediului (nu căsuță poștală), un număr de telefon pe care îl poți face public.
- **Contul bancar al firmei:** IBAN, cod BIC/SWIFT, titularul scris exact ca la bancă. Contul trebuie să fie în România.
- **Cheia de semnare:** fișierul `.jks` și cele două parole ale lui (parola depozitului și parola cheii). Calea fișierului și aliasul sunt în `D:\Proiecte\MedPlanner\keystore.properties`, la rândurile `storeFile` și `keyAlias` (calea din `storeFile` e relativă la folderul `D:\Proiecte\MedPlanner\app`).
- **Un cont YouTube**, pentru clipul cerut de Google la permisiunea de alarmă. Clipul e gata: `D:\Proiecte\MedPlannerVideo\out\declaratie-alarma.mp4`.
- **Un telefon Android** cu Magazin Play, logat cu contul tău Google, pentru testul donațiilor.
- **Doar dacă ai cont personal** (vezi pasul 1): adresele de Gmail a 14–15 oameni cu telefon Android, care să fie testeri 14 zile.

Imaginile pentru magazin sunt gata, în `D:\Proiecte\MedPlanner\docs\google-play\imagini\`.

---

# ETAPA A. Contul (o singură dată)

## Pasul 1. Verifici tipul contului de dezvoltator

Play Console > **Gestionează contul > Detaliile contului** (Manage account > Account details). În consolele mai vechi: **Setări > Detaliile contului de dezvoltator**.

Te uiți la tipul contului:

- **Organizație** (are număr D-U-N-S): după recenzie publici direct pentru toată lumea. Sari peste etapa F.
- **Personal, creat după 13 noiembrie 2023:** Google cere întâi un test închis cu cel puțin 12 testeri, înscriși 14 zile la rând. Etapa F e obligatorie.

## Pasul 2. Profilul de plăți și contul bancar

Fără profil de plăți nu poți crea donațiile. Verificarea contului bancar durează câteva zile, deci începe cu acest pas. Doar proprietarul contului de dezvoltator îl poate face.

1. Play Console > **Gestionează contul > Setările aplicațiilor Play > Setări de monetizare > Profil de plăți** (Manage account > Play apps settings > Monetization settings > Payments profile). În unele conturi apare ca **Setări > Profil de plăți**. Apeși **Creează profilul de plăți** (Create payments profile).
2. Tipul contului: **Companie** (Business).
3. Țara: **România**. Atenție: țara nu se mai poate schimba după creare.
4. Denumirea legală a firmei: exact ca în actele firmei. Adresa sediului. Persoana de contact: tu, cu telefonul și e-mailul tău.
5. Informațiile publice (dacă le cere): site-ul și e-mailul de suport:

   ```
   https://github.com/Danicode-Solutions/MedPlanner
   ```

   ```
   contact@danicode.com
   ```

6. Informațiile fiscale: CUI și, dacă firma e plătitoare de TVA, codul de TVA cu prefixul RO.
7. Contul bancar: în profilul de plăți, la **Setări de plată** (Payment settings) > **Adaugă metodă de plată** (Add payment method): IBAN, BIC/SWIFT, titularul exact ca la bancă.
8. Verificarea contului bancar: în 2–5 zile lucrătoare Google trimite o sumă mică în cont. Când o vezi în extras, intri din nou la metoda de plată și scrii suma exactă. Dacă Google nu poate face depunerea, îți cere un extras de cont sau o adeverință de la bancă, pe care o încarci.

Profilul se leagă singur de contul de dezvoltator.

## Pasul 3. Declarația de comerciant, la nivel de cont

Uniunea Europeană cere ca vânzătorii din aplicații să spună dacă sunt comercianți. Contul e pe firmă, deci răspunsul e **da** (decis pe 12 decembrie 2026). Google o cere tuturor conturilor până la 1 februarie 2027; fără ea, actualizările se blochează.

1. Play Console > **Gestionează contul > Detaliile contului > Despre tine** (Manage account > Account details > About you).
2. Statutul de comerciant (Trader status): **Sunt comerciant** (I am a trader).
3. Completezi datele care se arată public pe pagina aplicației: denumirea firmei, adresa, telefonul și e-mailul:

   ```
   contact@danicode.com
   ```

4. Salvezi. Adresa și telefonul firmei vor apărea pe pagina aplicației din magazin.

Pentru aplicație o mai confirmi o dată, la pasul 7.12.

## Pasul 4. Verifici că politica de confidențialitate se vede

Deschizi linkul de mai jos într-o fereastră privată a browserului (Ctrl+Shift+N în Chrome). Pagina trebuie să se vadă fără să fii logat în GitHub. Google respinge aplicația dacă linkul nu merge.

```
https://github.com/Danicode-Solutions/MedPlanner/blob/main/docs/politica-confidentialitate.md
```

---

# ETAPA B. Pachetul

## Pasul 5. Construiești pachetul pentru Play

Google primește doar AAB (Android App Bundle), nu APK. În PowerShell:

```powershell
& D:\Proiecte\MedPlanner\gradlew.bat -p D:\Proiecte\MedPlanner bundleRelease
```

Fișierul rezultat:

```
D:\Proiecte\MedPlanner\app\build\outputs\bundle\release\app-release.aab
```

E semnat cu cheia ta, din `keystore.properties`. Are `versionCode 4` și `versionName 0.3.0`. La fiecare versiune nouă urcată în Play, `versionCode` trebuie să crească; Play refuză un număr folosit deja.

---

# ETAPA C. Aplicația și pagina ei din magazin

## Pasul 6. Creezi aplicația

Play Console > **Toate aplicațiile > Creează o aplicație** (All apps > Create app).

| Câmp | Ce completezi |
|---|---|
| Numele aplicației (App name) | `MedPlanner: tratamente la timp` |
| Limba prestabilită (Default language) | **Română – ro-RO** |
| Aplicație sau joc (App or game) | **Aplicație** (App) |
| Gratuită sau contra cost (Free or paid) | **Gratuită** (Free). O aplicație gratuită nu mai poate deveni cu plată; donațiile sunt achiziții în aplicație, nu preț, deci aplicația rămâne gratuită |
| Numele pachetului (Package name), dacă ți-l cere | `com.medplanner`. Dacă formularul nu-l cere, Play îl ia singur din AAB la prima încărcare. Nu se mai poate schimba |
| Declarații (Declarations) | bifezi ambele: respectarea Politicilor programului pentru dezvoltatori și legile SUA privind exportul |

Apeși **Creează aplicația** (Create app). Ajungi în tabloul de bord (Dashboard).

## Pasul 7. Conținutul aplicației

Play Console, în aplicația MedPlanner > **Politică și programe > Conținutul aplicației** (Policy and programs > App content). Sunt mai multe formulare; fiecare se deschide, se completează și se salvează separat. Aici nu lipești texte lungi, doar alegi răspunsuri.

### 7.1 Politica de confidențialitate (Privacy policy)

Lipești:

```
https://github.com/Danicode-Solutions/MedPlanner/blob/main/docs/politica-confidentialitate.md
```

### 7.2 Accesul la aplicație (App access)

Alegi **Toate funcțiile sunt disponibile fără acces special** (All functionality is available without special access). MedPlanner nu are cont și nici parolă.

### 7.3 Reclame (Ads)

**Nu, aplicația mea nu conține reclame** (No, my app does not contain ads).

### 7.4 Evaluarea conținutului (Content rating)

Apeși **Începe chestionarul** (Start questionnaire).

1. E-mailul pentru certificat: e-mailul tău.
2. Categoria: **Toate celelalte tipuri de aplicații** (All Other App Types).
3. Răspunsurile:

| Întrebarea | Răspuns |
|---|---|
| Violență, frică, conținut sexual, limbaj vulgar, umor grosolan | Nu |
| Substanțe controlate (droguri ilegale, alcool, tutun) | **Nu**. Medicamentele obișnuite nu intră aici |
| Jocuri de noroc | Nu |
| Utilizatorii pot comunica sau schimba conținut între ei | Nu |
| Aplicația arată locația utilizatorului altor persoane | Nu |
| Cumpărături digitale în aplicație (digital purchases) | **Da** (donațiile) |
| Acces nerestricționat la internet / browser | Nu |

4. Salvezi, apoi **Trimite** (Submit). Rezultatul: PEGI 3 / ESRB Everyone, adică pentru toate vârstele.

### 7.5 Publicul țintă și conținutul (Target audience and content)

- Grupele de vârstă: bifezi doar **18 ani și peste** (18 and over).
- „Pagina ar putea atrage copiii fără intenție?” (Could your store listing unintentionally appeal to children?): **Nu**.

### 7.6 Aplicații de știri (News apps)

**Nu**.

### 7.7 Siguranța datelor (Data safety)

Prima întrebare, „Aplicația colectează sau trimite vreunul dintre tipurile de date cerute?” (Does your app collect or share any of the required user data types?): **Nu**.

Formularul se încheie cu „Nu se colectează date” / „Nu se partajează date”. Trimiți.

Dacă Google te întreabă de ce:

- MedPlanner nu are acces la internet: permisiunea `INTERNET` lipsește din aplicație (biblioteca de plăți o aduce, iar noi o scoatem, cu un test care verifică asta).
- Datele stau doar pe telefon. Google numește „colectare” doar datele trimise de pe telefon.
- Raportul PDF pleacă doar când omul apasă „Raport pentru medic” și alege singur aplicația și destinatarul; Google exceptează transferurile pornite de utilizator.
- Backup-ul e un fișier pus de om unde vrea el.
- Donația o face aplicația Magazin Play, nu MedPlanner; MedPlanner primește doar confirmarea.

Dacă Google cere totuși, la recenzie, să declari „Istoric achiziții” (Purchase history): declari **colectat, nepartajat, opțional, pentru funcționalitatea aplicației**, iar eu actualizez politica de confidențialitate, ca să nu se contrazică.

### 7.8 Aplicații guvernamentale (Government apps)

**Nu**.

### 7.9 Funcții financiare (Financial features)

**Aplicația mea nu oferă funcții financiare** (My app doesn't provide any financial features). Donațiile prin Google Play nu sunt funcții financiare.

### 7.10 Aplicații de sănătate (Health apps)

La secțiunea Medical bifezi doar **Gestionarea medicației și a tratamentului** (Medication and Treatment Management). Nu bifezi „Aplicații care sunt dispozitive medicale” (Medical Device Apps).

### 7.11 ID-ul de publicitate (Advertising ID)

„Aplicația folosește ID-ul de publicitate?”: **Nu**.

### 7.12 Statutul de comerciant pentru aplicație

Dacă formularul apare în listă (Trader status / statutul de comerciant): confirmi **comerciant**, cu datele firmei completate la pasul 3.

## Pasul 8. Pagina din magazin

Play Console > **Creștere > Prezența în magazin > Pagina principală din magazin** (Grow users > Store presence > Main store listing).

**Numele aplicației** (App name, 30 de caractere):

```
MedPlanner: tratamente la timp
```

**Descrierea scurtă** (Short description, 80 de caractere):

```
Alarme pentru medicamentele familiei, cu poza cutiei și raport pentru medic.
```

**Descrierea completă** (Full description, 2636 din 4000 de caractere):

```
MedPlanner te ajută să ții evidența tratamentelor tale și ale celor de care ai grijă: părinți, bunici, copii. Adaugi persoana, adaugi medicamentul, iar telefonul sună la ora fiecărei doze.

ALARMA, PARTEA CARE CONTEAZĂ
• Sună pe tot ecranul, cu sunet, și când telefonul e blocat.
• Arată poza cutiei de medicament, ca să o alegi pe cea potrivită dintre mai multe asemănătoare, chiar și noaptea.
• Răspunzi cu „Am luat”, „Amână 15 min”, „Amână 30 min” sau „Sar peste”.
• La prima pornire, aplicația te poartă prin setările telefonului de care depinde alarma: alarme exacte, notificări, ecran plin, „Nu deranjați”, optimizarea bateriei și pornirea automată, cu instrucțiuni pentru Samsung, Xiaomi, Huawei și alții.
• Ecranul „Sănătatea alarmelor” arată fiecare alarmă armată și declanșată, cu întârzierea ei, și are un auto-test.

TRATAMENTE PENTRU TOATĂ FAMILIA
• O fișă pentru fiecare persoană: alergii, diagnostic, observații și medicul curant, cu buton de apel.
• La ore fixe (în fiecare zi, în anumite zile sau la N zile), la fiecare N ore sau „la nevoie”, cu interval minim între doze și număr maxim pe zi.
• Relația cu masa: înainte, în timpul mesei, după masă sau pe stomacul gol.
• Durata: fără termen, până la o dată sau un număr de zile.
• Stocul de pastile scade la fiecare doză, iar aplicația te anunță din timp când medicamentul e pe terminate.
• Înainte să salvezi, vezi tratamentul spus în cuvinte simple și următoarele doze.

AZI
• Întâi dozele restante, apoi cronologia zilei.
• Confirmi o doză cu o atingere, o sari sau o bifezi mai târziu.
• Dozele neconfirmate nu dispar singure.

ISTORIC ȘI RAPORT PENTRU MEDIC
• Aderența pe 7, 30 sau 90 de zile, spusă în propoziții, pentru fiecare persoană.
• Un raport PDF pe care îl trimiți medicului prin e-mail sau prin aplicația de mesaje.

DATELE TALE RĂMÂN PE TELEFON
• Fără cont, fără reclame, fără abonament.
• Donații opționale prin Google Play; nu deblochează nimic.
• Aplicația nu are acces la internet. Nimic nu pleacă de pe telefon decât dacă trimiți tu un raport sau salvezi un backup. Singura excepție sunt donațiile: cardul din Setări cere prețurile de la Magazin Play, iar plata o face tot Magazin Play.
• Backup cu toate datele, inclusiv pozele, într-un fișier ales de tine, și restaurare din el.

GRATUIT, CU COD DESCHIS
MedPlanner este software liber, sub licența GNU GPL v3. Codul sursă: github.com/Danicode-Solutions/MedPlanner

IMPORTANT
MedPlanner este un instrument de evidență și memorie, nu un dispozitiv medical. Nu oferă sfaturi medicale și nu verifică interacțiunile dintre medicamente. Urmează întotdeauna indicațiile medicului și ale farmacistului.
```

**Imaginile**, toate din `D:\Proiecte\MedPlanner\docs\google-play\imagini\`:

| Câmp | Fișierul |
|---|---|
| Pictograma aplicației (App icon, 512 x 512) | `iconita-512.png` |
| Imaginea de prezentare (Feature graphic, 1024 x 500) | `imagine-prezentare-1024x500.png` |
| Capturi de ecran pentru telefon (Phone screenshots), în ordinea asta | `telefon-1-alarma.png`, `telefon-2-azi.png`, `telefon-3-asistent-ore.png`, `telefon-4-asistent-verifica.png`, `telefon-5-asistent-poza.png`, `telefon-6-fisa-stoc.png`, `telefon-7-istoric.png`, `telefon-8-configurare.png` |
| Tabletă, Chromebook, ceas | le lași goale |
| Videoclip (opțional) | linkul YouTube al filmului de prezentare, dacă vrei |

Salvezi.

## Pasul 9. Setările magazinului

Play Console > **Creștere > Prezența în magazin > Setările magazinului** (Store settings).

| Câmp | Ce completezi |
|---|---|
| Tipul | **Aplicație** (App) |
| Categoria | **Medicină** (Medical) |
| Etichete (Tags) | până la 5, alese din lista Google, cele mai apropiate de mementouri pentru medicamente și urmărirea tratamentului |
| E-mail (apare public) | `contact@danicode.com` |
| Site web | `https://github.com/Danicode-Solutions/MedPlanner` |
| Telefon | telefonul firmei (oricum apare public prin declarația de comerciant) |

## Pasul 10. Țări și preț

Play Console > **Producție > Țări / regiuni** (Production > Countries / regions): **toate țările**. Aplicația e în română, dar românii din Italia, Spania, Germania sau Marea Britanie au telefoane din țara în care trăiesc și altfel n-ar găsi-o. Prețul: gratuit (ales la pasul 6).

---

# ETAPA D. Prima versiune, pe testare internă

Testarea internă ajunge la testeri în câteva minute și îți arată pe telefonul tău exact ce va primi lumea. E și singurul loc în care poți testa donațiile înainte de publicare.

## Pasul 11. Creezi versiunea pe testare internă

Play Console > **Testează și lansează > Testare > Testare internă** (Test and release > Testing > Internal testing) > **Creează o versiune nouă** (Create new release).

### 11.1 Cheia de semnare (doar la prima versiune)

Play te întreabă cine semnează aplicația pentru utilizatori. Alegerea nu se mai poate schimba. Folosim **cheia ta existentă** (decis pe 12 decembrie 2026): aceeași cu care e semnat APK-ul de pe GitHub, ca cine trece de la GitHub la Play să nu-și piardă datele.

1. La **Semnarea aplicațiilor de către Google Play** (Play App Signing): **Alege cheia de semnare** (Choose signing key) > **Folosește o altă cheie** (Use a different key) > **Exportă și încarcă o cheie dintr-un depozit Java** (Export and upload a key from Java keystore). Dacă nu apare aici, e în **Testează și lansează > Configurare > Integritatea aplicației** (Setup > App integrity).
2. Descarci de acolo **unealta PEPK** (`pepk.jar`) și **cheia publică de criptare** (`encryption_public_key.pem`) în același folder, de exemplu `D:\Chei\pepk\`.
3. Play îți arată comanda exactă; o copiezi de acolo. Arată așa (înlocuiești `<calea fișierului .jks>` și `<keyAlias>` cu valorile din `keystore.properties`):

   ```powershell
   & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -jar D:\Chei\pepk\pepk.jar --keystore=<calea fișierului .jks> --alias=<keyAlias> --output=D:\Chei\pepk\cheie-criptata.zip --include-cert --rsa-aes-encryption --encryption-key-path=D:\Chei\pepk\encryption_public_key.pem
   ```

   Unealta îți cere cele două parole; le tastezi tu, nu le scrii în comandă.
4. Încarci `D:\Chei\pepk\cheie-criptata.zip` în Play și salvezi.
5. Cheia de încărcare (upload key) e aceeași; nu mai faci nimic.

Păstrează fișierul cheii și parolele în două locuri sigure, în afara calculatorului.

### 11.2 Pachetul și notele

1. Încarci (Upload) fișierul:

   ```
   D:\Proiecte\MedPlanner\app\build\outputs\bundle\release\app-release.aab
   ```

2. Numele versiunii (Release name): se completează singur cu `4 (0.3.0)`. Îl lași așa.
3. Notele versiunii (Release notes): Play pune singur etichetele `<ro-RO>` și `</ro-RO>`. Între ele lipești:

   - dacă **aceasta e prima versiune** pe care o urci în Play:

     ```
     Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.

     Prima versiune pe Google Play.
     • Alarme pe tot ecranul, cu poza cutiei, și pe telefonul blocat
     • Tratamente la ore fixe, la N ore sau la nevoie, pentru toată familia
     • Ecranul Azi, istoric cu aderența și raport PDF pentru medic
     • Backup și restaurare, inclusiv pozele
     ```

   - dacă ai urcat deja 0.2.1:

     ```
     Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.
     ```

4. Salvezi (Save). Nu trimiți încă; întâi pașii 11.3 și 12.

### 11.3 Testerii interni

În pagina testării interne, fila **Testeri** (Testers): **Creează o listă de e-mailuri** (Create email list), numele listei de exemplu `Interni`, adaugi Gmail-ul tău (și al cui mai vrei, până la 100). Salvezi. Linkul de înscriere (Copy link) îl folosești la pasul 16.

## Pasul 12. Declarațiile de permisiuni

După încărcarea AAB-ului, Play cere câteva declarații, fiindcă citește permisiunile din pachet. Apar ca avertisment pe pagina versiunii sau în **Conținutul aplicației**. Google le citește în engleză, deci textele sunt în engleză.

### 12.1 Clipul pe YouTube

1. Intri pe YouTube > **Creează > Încarcă videoclip** (Create > Upload video).
2. Alegi fișierul `D:\Proiecte\MedPlannerVideo\out\declaratie-alarma.mp4`.
3. Titlul, de exemplu `MedPlanner – alarm foreground service`. La „Este pentru copii?”: **Nu**.
4. Vizibilitatea: **Nelistat** (Unlisted). Publici și copiezi linkul.

Clipul are 36 de secunde: telefon blocat la 07:59, alarma pe tot ecranul la 08:00 cu poza cutiei, „Am luat”, apoi ecranul Azi cu doza bifată.

### 12.2 Serviciul în prim-plan (Foreground service permissions)

Tipul: **Special use**.

Descrierea funcției (Description):

```
MedPlanner is a medication alarm app. When a dose is due, the alarm set with AlarmManager.setAlarmClock() starts this foreground service. The service plays the alarm sound, vibrates and shows a full-screen alarm over the lock screen with a photo of the medicine box, so the user takes the right medicine on time. It runs only while an alarm is ringing and stops as soon as the user taps "Am luat" (Taken), "Amână" (Snooze) or "Sar peste" (Skip), or after the ringing time set in the app.
```

Impactul dacă sistemul o amână sau o întrerupe (User impact if deferred / interrupted):

```
The alarm would not ring, or would stop ringing, and the user could miss or delay a medication dose. This is the core function of the app.
```

Linkul spre video (Video link): linkul YouTube de la 12.1.

### 12.3 Intenții pe tot ecranul (Full-screen intent)

Funcția principală a aplicației: **setarea alarmelor** (Alarm). Dacă Google nu acceptă, aplicația nu se strică: pe Android 14+ pasul „Ecran plin” din configurare îi cere omului permisiunea.

### 12.4 Ce nu apare

- Alarme exacte: nu cere declarație (aplicația folosește `SCHEDULE_EXACT_ALARM`, nu `USE_EXACT_ALARM`).
- Scutirea de optimizarea bateriei: nu are formular.

## Pasul 13. Trimiți versiunea internă

Pe pagina versiunii: **Următorul** (Next) > verifici că nu sunt erori (avertismentele galbene se pot ignora) > **Salvează și publică** (Save and publish). Prima recenzie poate dura de la câteva minute la 1–2 zile. Poți merge mai departe cu pasul 14 cât aștepți.

---

# ETAPA E. Donațiile, testate pe telefonul tău

Cardul „Susține MedPlanner” din Setări are trei donații: 10, 25 și 50 de lei. Donația nu deblochează nimic. Produsele se pot crea abia după ce există pe o pistă de testare o versiune cu facturare (0.3.0, de la pasul 13) și după ce profilul de plăți (pasul 2) e gata.

## Pasul 14. Creezi cele trei produse

Play Console, în aplicația MedPlanner > **Monetizare cu Play > Produse > Produse unice** (Monetize with Play > Products > One-time products) > **Creează un produs unic** (Create one-time product). În consolele mai vechi meniul se numește **Produse în aplicație** (In-app products).

Faci de trei ori pașii de mai jos, câte o dată pentru fiecare produs. ID-urile se scriu exact așa: sunt fixe în cod și nu se mai pot schimba sau refolosi după creare.

### 14.1 Produsul de 10 lei

1. **ID produs** (Product ID):

   ```
   donatie_10
   ```

2. **Nume** (Name):

   ```
   Donație 10 lei
   ```

3. **Descriere** (Description):

   ```
   Susții dezvoltarea MedPlanner. Donația nu deblochează nimic: aplicația rămâne gratuită, fără reclame și fără cont.
   ```

4. Etichetele (Tags) și iconița: le lași goale.
5. **Setări de taxe și conformitate** (Tax and compliance): lași valorile implicite.
6. **Opțiuni de cumpărare** (Purchase options) > **Adaugă opțiune de cumpărare** (Add purchase option). ID-ul opțiunii:

   ```
   cumparare
   ```

   Tipul: **Cumpărare** (Buy), nu Închiriere (Rent). O singură opțiune și **nicio ofertă** (offer): aplicația ia prețul din prima opțiune de cumpărare.
7. **Disponibilitate și prețuri** (Availability and pricing): toate țările. Prețul pentru România: **10 RON**. Pentru celelalte țări lași Google să convertească prețul (butonul de conversie pentru toate țările, de exemplu „Update exchange rates”).
8. Salvezi și apeși **Activează** (Activate), la opțiunea de cumpărare și la produs, dacă ți-l cere separat.

### 14.2 Produsul de 25 de lei

La fel ca 14.1, cu aceste valori:

ID produs:

```
donatie_25
```

Nume:

```
Donație 25 lei
```

Descriere:

```
Susții dezvoltarea MedPlanner. Donația nu deblochează nimic: aplicația rămâne gratuită, fără reclame și fără cont.
```

ID-ul opțiunii de cumpărare:

```
cumparare
```

Tipul **Cumpărare** (Buy). Prețul pentru România: **25 RON**.

### 14.3 Produsul de 50 de lei

La fel ca 14.1, cu aceste valori:

ID produs:

```
donatie_50
```

Nume:

```
Donație 50 lei
```

Descriere:

```
Susții dezvoltarea MedPlanner. Donația nu deblochează nimic: aplicația rămâne gratuită, fără reclame și fără cont.
```

ID-ul opțiunii de cumpărare:

```
cumparare
```

Tipul **Cumpărare** (Buy). Prețul pentru România: **50 RON**.

La final, cele trei produse apar în listă cu starea **Activ** (Active). Până apar în aplicație pot trece de la câteva minute la câteva ore. Pe pagina din magazin apare singură eticheta „Conține achiziții în aplicație” (Contains in-app purchases); nu o setezi tu.

## Pasul 15. Testerii de licență

Testerii de licență plătesc cu carduri de test, deci donațiile lor nu costă nimic.

- **Contul tău** (proprietarul contului de dezvoltator) e tester de licență din oficiu. Nu-l adaugi.
- **Alt cont** (de exemplu al cuiva din familie): Play Console > **Gestionează contul > Setările aplicațiilor Play > Setări de monetizare > Testarea licențelor** (Manage account > Play apps settings > Monetization settings > License testing); în consolele mai vechi **Setări > Testarea licențelor**. Alegi sau creezi o listă de e-mailuri, adaugi contul, salvezi. Contul trebuie să fie și în lista testerilor interni (pasul 11.3).

## Pasul 16. Testezi donațiile pe telefon

1. Pe telefon, în Magazin Play, contul selectat (iconița din dreapta sus) trebuie să fie contul de tester.
2. Dacă ai MedPlanner instalat de pe GitHub sau din Android Studio, îl dezinstalezi. Atenție: se șterg datele din el; fă întâi un backup din aplicație dacă ai date reale.
3. Deschizi pe telefon linkul testării interne (pasul 11.3), apeși **Devino tester** (Become a tester), apoi **Descarcă din Google Play** și instalezi.
4. Deschizi MedPlanner > Setări > cardul „Susține MedPlanner”. Trebuie să vezi cele trei butoane cu prețurile.
5. Apeși o donație. La plată, Google îți arată cardurile de test. Le încerci pe toate trei:

| Card de test | Ce trebuie să vezi în aplicație |
|---|---|
| „Aprobă mereu” (Test card, always approves) | „Mulțumim pentru susținere!” și rândul „Ai susținut MedPlanner. Mulțumim!” |
| „Refuză mereu” (Test card, always declines) | „Plata nu s-a făcut. Poți încerca din nou.” |
| Cardul lent (Slow test card) | „Plata e în așteptare…”, apoi mulțumirea după ce Google o confirmă |

6. După prima donație reușită, linkul cu inimioară de pe ecranul Azi dispare.

Dacă ceva nu merge, te uiți la secțiunea „Când ceva nu merge”, de la sfârșit. Dacă plata nu merge din cauză că MedPlanner nu are internet, nu publici: îmi spui și decidem.

---

# ETAPA F. Testul închis (doar pentru cont personal)

Dacă la pasul 1 ai văzut cont de organizație, sari direct la pasul 19.

## Pasul 17. Pornești testul închis

1. Play Console > **Testează și lansează > Testare > Testare închisă** (Closed testing). Folosești canalul existent (de obicei „Closed testing - Alpha”) sau creezi unul.
2. **Creează o versiune nouă** (Create new release) > **Adaugă din bibliotecă** (Add from library) și alegi versiunea `4 (0.3.0)`, fără s-o mai încarci. Notele versiunii, între `<ro-RO>` și `</ro-RO>`:

   ```
   Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.

   Prima versiune pe Google Play.
   • Alarme pe tot ecranul, cu poza cutiei, și pe telefonul blocat
   • Tratamente la ore fixe, la N ore sau la nevoie, pentru toată familia
   • Ecranul Azi, istoric cu aderența și raport PDF pentru medic
   • Backup și restaurare, inclusiv pozele
   ```
3. Fila **Testeri** (Testers) > **Creează o listă de e-mailuri** (Create email list), de exemplu `Testeri inchis`, cu Gmail-urile celor 14–15 oameni. Salvezi.
4. Tot în fila Testeri, la **Cum se înscriu testerii** (How testers join your test), apeși **Copiază linkul** (Copy link).
5. Trimiți versiunea spre examinare. Testul închis trece și el prin recenzie, de obicei câteva zile.

## Pasul 18. Trimiți mesajul testerilor

Îl trimiți fiecăruia pe WhatsApp sau pe e-mail. Înlocuiești `[LINK]` cu linkul copiat la pasul 17.

```
Salut! Te rog să mă ajuți cu un test pentru MedPlanner, aplicația mea de alarme pentru medicamente. E gratuită, fără reclame și fără cont, iar datele rămân pe telefon.

Google cere ca aplicația să fie testată 14 zile la rând înainte să apară în magazin pentru toată lumea. Ce ai de făcut:

1. Deschide linkul de mai jos pe telefonul Android, cu același cont Google pe care îl folosești în Magazin Play:
[LINK]
2. Apasă „Devino tester”, apoi „Descarcă din Google Play” și instalează aplicația.
3. Las-o instalată cel puțin 14 zile. Dacă o dezinstalezi înainte, testul nu se mai socotește.
4. Folosește-o de-adevăratelea: adaugă o persoană și un tratament (poate fi și unul de probă, de exemplu o vitamină), lasă o alarmă să sune și bifează doza.
5. Scrie-mi ce nu ai înțeles sau ce nu a mers, chiar și lucruri mici. Îmi poți răspunde aici sau la contact@danicode.com.

Mulțumesc mult!
```

Reguli Google: cel puțin **12 testeri înscriși continuu 14 zile** în momentul în care ceri accesul la producție. Cine se retrage înainte nu mai contează, de aceea iei 14–15. Testul deschis (open testing) nu se socotește. Notează-ți ce îți scriu testerii: Google te întreabă la pasul următor.

## Pasul 19 (doar cont personal). Ceri accesul la producție

După cele 14 zile apare pe tabloul de bord **Solicită acces la producție** (Apply for production). Răspunsuri de pornire, pe care le adaptezi la ce s-a întâmplat în test:

| Întrebarea | Răspunsul |
|---|---|
| Cum ai găsit testerii | Familie, prieteni și cunoscuți care au grijă de tratamentele părinților. |
| Cât de ușor a fost să-i găsești | Ușor; le-am trimis linkul de înscriere. |
| Ce feedback ai primit și ce ai schimbat | Scrii ce ți-au spus și ce ai reparat; dacă n-ai schimbat nimic, spui de ce. |
| Publicul țintă | Adulți din România și diaspora care gestionează tratamentele lor sau ale familiei, adesea copii adulți care au grijă de părinți în vârstă. |
| Ce valoare aduce aplicația | Alarme care sună sigur la ora dozei, cu poza cutiei, istoric și raport pentru medic; fără cont, fără reclame, datele rămân pe telefon. |
| Câte instalări estimezi în primul an | O estimare cinstită, de exemplu sub 1.000. |

Răspunsul vine de obicei în câteva zile. Dacă e refuzat, testul închis repornește cu aceiași testeri.

---

# ETAPA G. Publicarea pentru toată lumea

## Pasul 20. Versiunea de producție

1. Play Console > **Testează și lansează > Producție** (Production) > **Creează o versiune nouă** (Create new release).
2. **Adaugă din bibliotecă** (Add from library): versiunea `4 (0.3.0)`; nu o mai încarci.
3. Notele versiunii, între `<ro-RO>` și `</ro-RO>`. Dacă e prima versiune publicată pentru toată lumea:

   ```
   Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.

   Prima versiune pe Google Play.
   • Alarme pe tot ecranul, cu poza cutiei, și pe telefonul blocat
   • Tratamente la ore fixe, la N ore sau la nevoie, pentru toată familia
   • Ecranul Azi, istoric cu aderența și raport PDF pentru medic
   • Backup și restaurare, inclusiv pozele
   ```

   Dacă 0.2.1 e deja publicată pentru toată lumea, doar primul rând:

   ```
   Poți susține MedPlanner cu o donație din Setări. Donația e opțională și nu deblochează nimic.
   ```

4. **Următorul** (Next) > **Trimite spre examinare** (Send for review).
5. Opțional: **Publicare gestionată** (Managed publishing), în **Prezentarea generală a publicării** (Publishing overview), dacă vrei să apeși tu butonul de lansare după aprobare.

Prima recenzie a unei aplicații noi de sănătate poate dura de la câteva zile la peste o săptămână.

## Pasul 21. După aprobare

- Îmi spui, iar eu actualizez în README rândurile care spun că nu există versiune pe Google Play.
- Când ai adresa Ko-fi, mi-o dai și pun linkul pe GitHub.

---

# Cât durează, aproximativ

| Etapă | Durată |
|---|---|
| Verificarea contului bancar (pasul 2) | 2–5 zile lucrătoare |
| Recenzia primei versiuni pe testare internă (pasul 13) | de la câteva minute la 1–2 zile |
| Produsele, după activare, până apar în aplicație (pasul 14) | de la câteva minute la câteva ore |
| Testul închis (pașii 17–19, doar cont personal) | 14 zile, plus câteva zile pentru răspunsul la cererea de producție |
| Recenzia de producție (pasul 20) | de la câteva zile la peste o săptămână |

# Când ceva nu merge

| Ce vezi | Ce verifici, în ordine |
|---|---|
| Cardul din Setări spune „Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon.” | 1. MedPlanner e instalat din Play, prin linkul de testare, nu de pe GitHub sau din Android Studio. 2. Cele trei produse sunt **Active**. 3. Au trecut câteva ore de la activare. 4. Pe telefon e versiunea 0.3.0 din Play. 5. Contul selectat în Magazin Play e în lista de testeri. |
| La plată, Google spune că articolul nu poate fi cumpărat sau că versiunea nu e configurată pentru facturare | Versiunea de pe telefon nu e cea din Play. O dezinstalezi și o instalezi din linkul de testare (pasul 16). |
| La plată apare cardul tău real, nu cardurile de test | Contul selectat în Magazin Play nu e tester de licență. Schimbi contul sau îl adaugi (pasul 15). **Dacă plătești așa, plata e reală.** |
| „Plata e în așteptare…” nu dispare | Plată cu cardul lent sau cu o metodă amânată. Se rezolvă singură când Google o confirmă sau o anulează; apoi redeschizi aplicația. |
| Play Console nu te lasă să creezi produse | Profilul de plăți nu e gata (pasul 2) sau versiunea 0.3.0 nu e încă trimisă pe testare internă (pasul 13). |
| La încărcarea AAB-ului: „versionCode 4 a fost deja folosit” | Ai mai urcat o dată 0.3.0. Îmi spui și cresc `versionCode`. |
| La încărcare: avertisment despre pagini de memorie de 16 KB | Îmi spui; soluția e actualizarea bibliotecii Compose. |
| Recenzia respinge versiunea | Citești motivul din e-mail și din Inbox-ul Play Console și mi-l trimiți. Cele mai probabile: declarațiile de permisiuni (pasul 12) sau politica de confidențialitate care nu se deschide (pasul 4). |

# Banii și contabilitatea

- **Cât rămâne:** Google oprește TVA-ul și comisionul de 15%. Din 10 lei rămân cam 7. Cifra exactă o vezi în rapoartele financiare.
- **Când vin banii:** lunar, în contul bancar din profilul de plăți. Încasările unei luni vin în jurul datei de 15 a lunii următoare, dacă suma trece de pragul minim de plată.
- **TVA-ul cumpărătorilor:** pentru cumpărătorii din UE, Google îl stabilește, îl încasează și îl plătește. Firma primește suma rămasă.
- **Rapoartele:** Play Console > **Descarcă rapoarte > Financiare** (Download reports > Financial). Lunar descarci raportul și îl dai contabilului.
- **Contabilitatea firmei:** cum se înregistrează încasările de la Google și comisionul lui hotărăște contabilul. Google nu emite facturi pe numele cumpărătorilor.
- **Rambursări:** un cumpărător poate cere rambursare de la Google. Donația nu deblochează nimic, deci aplicația nu are nimic de retras.

# Reguli de ținut minte

- **Nu pierde fișierul cheii și parolele.** Fără ele nu mai urci versiuni în Play până nu ți le resetează Google (câteva zile), iar pe GitHub nu mai poți publica deloc actualizări.
- **Numele pachetului `com.medplanner` e definitiv** după primul upload.
- **La fiecare versiune nouă:** `versionCode` + 1, versiune nouă în Play, note noi. Versiunea de pe GitHub (APK) e semnată cu aceeași cheie, deci cine o are o poate actualiza din Play.
- **Textele din magazin spun doar ce face aplicația azi.** O funcție anunțată înainte să meargă e „funcție înșelătoare” pentru Google.
- **Dacă aplicația primește vreodată acces la internet** (de exemplu sincronizare), se schimbă înainte Siguranța datelor (pasul 7.7) și politica de confidențialitate.

# Mai târziu: MedPlanner în engleză

Acum aplicația și pagina din magazin sunt doar în română. Când vrei și engleză, sunt două lucruri separate:

1. **Aplicația:** traducerea tuturor textelor din ecrane. E lucru de cod, îl fac eu, într-o versiune nouă. Telefoanele setate în engleză văd atunci aplicația în engleză, celelalte în română.
2. **Pagina din magazin:** Play Console > **Pagina principală din magazin** > **Gestionează traducerile** (Manage translations) > **Adaugă propriile traduceri** (Add your own translations) > **Engleză (Statele Unite) – en-US**. Lipești numele, descrierea scurtă și descrierea completă în engleză; îți dau textele odată cu traducerea aplicației. Capturile în engleză sunt opționale.

Pagina din magazin în engleză se pune abia după ce și aplicația e în engleză; altfel cine o instalează după o pagină în engleză găsește aplicația în română.
