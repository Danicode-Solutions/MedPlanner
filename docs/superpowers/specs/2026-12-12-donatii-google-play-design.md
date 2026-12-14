# Donații prin Google Play — design

Data: 12 decembrie 2026. Versiunea țintă: 0.3.0 (`versionCode 4`).

## De ce

MedPlanner e gratuit, fără reclame și fără cont, și rămâne așa. Ownerul vrea ca utilizatorii care țin la aplicație să poată susține dezvoltarea printr-o donație, „ca o cafea”. Politica Google Play de plăți (secțiunea 4) interzice ca aplicația sau pagina din magazin să trimită oamenii la altă metodă de plată decât facturarea Google Play; singura excepție pentru donații sunt cele „tax exempt”, care nu e cazul aici. Deci donația din aplicație trece prin Google Play Billing.

Linkul Ko-fi pe GitHub (README + `.github/FUNDING.yml`) e decis tot de owner, dar se face separat, mai târziu. Nu intră aici.

## Decizii ale ownerului

- Donație în aplicație, prin Google Play Billing.
- Contul de dezvoltator e pe firma Danicode Solutions. Declarația de comerciant (trader, DSA) e „da”; apar public adresa și telefonul firmei.
- Trei sume: **10 lei, 25 lei, 50 lei**.
- Licența: rămâne GPLv3 și primește o permisiune suplimentară (GPLv3 secțiunea 7) pentru combinarea cu biblioteca Google Play Billing, în `README.md`, `README.ro.md` și `NOTICE`. Textul `LICENSE` nu se modifică (decis 13 decembrie 2026).

## Obiective

- Un card „Susține MedPlanner” în Setări, cu trei butoane de sumă.
- Donația nu deblochează nimic și se poate face de oricâte ori.
- După plată: „Mulțumim!” pe loc și un rând permanent în card, „Ai susținut MedPlanner. Mulțumim!”.
- Un om care nu donează nu vede nicio diferență în restul aplicației, cu o singură excepție (decizia ownerului, 13 decembrie 2026): un link mic „Susține MedPlanner cu o donație”, cu o inimioară, la sfârșitul listei din Azi.

## Ce NU facem

- Nicio fereastră, notificare sau banner care cere bani. Cardul stă în Setări. Singura excepție, decisă de owner pe 13 decembrie 2026: un link mic „Susține MedPlanner cu o donație”, cu o inimioară, la sfârșitul listei din Azi. Apare doar la cine nu a donat, nu apare cât se vede „Primii pași” și duce în Setări, la card. Nu e fereastră, notificare sau banner.
- Nimic blocat sau „premium”.
- Fără abonamente.
- Fără server, fără verificarea plății pe server. Donația nu deblochează nimic, deci o plată falsificată nu câștigă nimic.
- Fără statistici, fără alte SDK-uri de plăți (RevenueCat, Adapty etc.).
- Linkul Ko-fi (separat, mai târziu).

## Anti-obiective (ar fi eșec chiar dacă „merge”)

- Orice efect asupra alarmelor: codul de plăți nu e apelat din motorul de alarme, receptoare sau lucrători, iar orice eroare de plăți e prinsă și rămâne în card.
- Permisiunea `INTERNET` în manifestul final. Aplicația promite public că nu are internet. Plata o face aplicația Magazin Play, nu MedPlanner. Biblioteca de plăți aduce `INTERNET`, deci se scoate explicit din manifest, iar un test unitar o păzește. `ACCESS_NETWORK_STATE` rămâne (vezi „Permisiunile aduse de bibliotecă”): doar citește starea rețelei și nu poate trimite date.
- O donație pierdută: o plată reușită care nu e „consumată” e rambursată automat de Google după 3 zile, iar omul nu mai poate dona aceeași sumă până atunci.

## Variante luate în calcul

| Variantă | Ce înseamnă | De ce da / nu |
|---|---|---|
| **A. Google Play Billing Library direct** (aleasă) | Biblioteca oficială `billing-ktx`, ascunsă în spatele unei interfețe proprii | Singura variantă permisă în aplicație fără server și fără internet |
| B. SDK de plăți (RevenueCat etc.) | Un serviciu terț peste Billing | Cere internet și server; contrazice promisiunea „fără internet, fără servicii terțe” |
| C. Link extern (Ko-fi, Buy Me a Coffee) în aplicație sau în descriere | Buton care deschide browserul | Interzis de politica de plăți, secțiunea 4; risc de respingere sau suspendare |

## Produsele din Play Console

Produse în aplicație (one-time products), consumabile:

| ID produs (fix în cod) | Nume în Console | Preț în România |
|---|---|---|
| `donatie_10` | Donație 10 lei | 10 RON |
| `donatie_25` | Donație 25 lei | 25 RON |
| `donatie_50` | Donație 50 lei | 50 RON |

Prețurile pentru alte țări le convertește Google. Aplicația afișează prețul primit de la Google Play (`formattedPrice`), nu un text fix, ca în străinătate să apară moneda corectă.

## Comportamentul cardului

Locul: în `EcranSetari`, un `TitluSectiune("Susține MedPlanner")` cu `CardMp`, imediat înainte de „Despre”.

Textul fix: „MedPlanner e gratuit și fără reclame. Dacă îți e de folos, poți susține dezvoltarea cu o donație prin Google Play. Donația nu deblochează nimic.”

Stări:

| Stare | Ce vede omul |
|---|---|
| Se verifică | Textul fix și „Se verifică Google Play…”; fără butoane |
| Disponibil | Trei butoane unul sub altul, pe toată lățimea, cu prețul de la Google Play (ex. „Donează 10,00 lei”) |
| Indisponibil | Fără butoane. Explicația pe loc: „Donațiile merg doar prin Google Play, care nu e disponibil acum pe acest telefon.” Acoperă: telefon fără Magazin Play, produse negăsite, serviciu indisponibil, eroare de conectare |
| Plată în așteptare | „Plata e în așteptare. Când se confirmă, îți mulțumim aici.” (plăți amânate, ex. numerar în unele țări). Dispare singură când plata se rezolvă; nu are buton „Închide” |
| Mulțumim | „Mulțumim pentru susținere!” pe loc, cu buton „Închide”. Rămâne în starea comună a aplicației până apeși „Închide” sau până se oprește procesul, deci apare și la o deschidere ulterioară a Setărilor în aceeași rulare |
| Anulat de om | Nimic: fără mesaj de eroare |
| Eroare la plată | „Plata nu s-a făcut. Poți încerca din nou.”, cu buton „Închide” |

Rândul permanent „Ai susținut MedPlanner. Mulțumim!” apare sub textul fix după prima donație confirmată, oricare ar fi starea. Se ține doar pe telefon (SharedPreferences, ex. fișier `donatii`, cheie `a_sustinut`). Nu intră în backup-ul aplicației și nu se sincronizează.

## Cum se construiește

- **Dependența:** `com.android.billingclient:billing-ktx`, versiunea **8.3.0**. Seria 9.x are metadate Kotlin 2.3, iar proiectul e pe Kotlin 2.1.21, deci nu se compilează. Se trece în `gradle/libs.versions.toml`, ca restul.
- **Separare pentru teste:** o interfață subțire peste `BillingClient` (conectare, încărcarea produselor, lansarea plății, consumare, interogarea plăților existente) și o logică separată care se poate testa cu o implementare falsă. Logica nu depinde de clase Android greu de construit în teste.
- **Configurarea clientului:** plăți în așteptare activate pentru produse unice (`PendingPurchasesParams ... enableOneTimeProducts()`), reconectare automată dacă versiunea bibliotecii o are.
- **Consumarea:** fiecare plată în starea `PURCHASED` pentru unul din cele trei ID-uri se consumă imediat. Abia după consumare reușită se salvează `a_sustinut = true` și se afișează „Mulțumim”. O plată `PENDING` nu se consumă.
- **Plăți rămase neconsumate:** la fiecare revenire în aplicație (`onResume` din `ActivitatePrincipala`), în fundal, dar doar pe telefoanele pe care s-a început o donație (`a_inceput_donatie`, scris sincron înainte de lansarea plății, sau `a_sustinut`), se interoghează plățile existente și se consumă ce a rămas: aplicație închisă în timpul plății, plată în așteptare confirmată ulterior. Cine nu a început niciodată o donație nu contactează Google Play decât dacă deschide Setările (cardul face și el verificarea). Erorile de aici se ignoră în tăcere. Așa nu depinde de deschiderea Setărilor în cele 3 zile.
- **Legătura cu ecranul:** un `ModelDonatii` (`@HiltViewModel`) și o `SectiuneDonatii` compozabilă, trimisă în `EcranSetari` ca lambda, ca `sectiuneBackup` și `sectiuneSincronizare`. Plata are nevoie de `Activity`, deci lansarea se face din `ActivitatePrincipala`.
- **Hilt:** implementarea e `@Singleton`; legătura interfață–implementare în `ModulLegaturi`.
- **Manifestul:** după adăugarea bibliotecii se verifică manifestul final al variantei release. Se așteaptă `com.android.vending.BILLING`. Biblioteca și dependențele ei de telemetrie aduc `INTERNET`; se scoate cu `tools:node="remove"`, iar un test unitar păzește asta. Tot în manifest se scoate canalul de trimitere al jurnalului de diagnostic Google (`datatransport`): înregistrarea backend-ului CCT din `TransportBackendDiscovery`, cu `tools:node="remove"`, păzită de un test; fără ea, biblioteca renunță la evenimente la prima încercare, în loc să le țină și să reîncerce în fundal. `ACCESS_NETWORK_STATE` rămâne: era deja în 0.2.1, fiindcă o declară WorkManager, iar Android 14+ o cere pentru lucrul în fundal cu condiții de rețea. La testul pe pista de testare din Play se confirmă că plata merge fără `INTERNET`.
- **Versiunea:** `versionCode 4`, `versionName "0.3.0"`.

### Detalii stabilite la verificarea designului

Alegeri de construcție, nu ale ownerului.

- **Cine consumă plata.** Componenta `@Singleton` de plăți deține ascultătorul de plăți (`PurchasesUpdatedListener`), consumarea și salvarea lui `a_sustinut`. `ModelDonatii` doar observă un `StateFlow` cu starea cardului. O plată care se termină în timpul unei rotiri, cu aplicația în fundal sau după moartea procesului, se consumă oricum, la primul eveniment, la verificarea de la revenirea în aplicație (pe telefoanele unde s-a început o donație) sau la deschiderea Setărilor. Mesajul „Mulțumim pentru susținere!” stă în starea comună a aplicației, nu în ecran: rămâne până apeși „Închide” sau până se oprește procesul, deci apare și dacă Setările se deschid abia mai târziu în aceeași rulare. Dacă procesul moare între timp, mesajul dispare, dar rândul permanent „Ai susținut MedPlanner. Mulțumim!” apare la următoarea deschidere.
- **Consumare o singură dată.** Ascultătorul și verificarea de la revenire pot primi aceeași plată. Consumarea e protejată:
  - un `Mutex`;
  - o mulțime de token-uri aflate în consumare;
  - un răspuns „deja consumat” e tratat ca succes.

  O plată consumată de verificarea de la revenire setează tot `a_sustinut`. Dacă Setările sunt pe ecran, arată și „Mulțumim”.
- **Permisiunile aduse de bibliotecă.**
  - `INTERNET` se scoate întotdeauna din manifestul final, cu `tools:node="remove"`. Un test unitar păzește asta. Biblioteca 8.3.0 aduce și telemetrie Google (`com.google.android.datatransport`) și `play-services-base`/`location`; fără `INTERNET` ele nu pot trimite nimic, iar înregistrarea backend-ului CCT al telemetriei e scoasă din manifest, ca jurnalul să nu mai reîncerce în fundal; deci politica poate spune simplu că aplicația tot nu are acces la internet.
  - `ACCESS_NETWORK_STATE` rămâne (decis). Era deja în 0.2.1, fiindcă o declară WorkManager, iar Android 14+ o cere pentru lucrul în fundal cu condiții de rețea. Ea doar citește dacă telefonul are rețea și nu permite trimiterea de date, deci promisiunea „fără internet” rămâne adevărată. Se menționează în ghid.
  - Dacă testul pe pista din Play arată că plata cere `INTERNET` chiar în MedPlanner, nu se publică. Se întreabă ownerul.
- **Backup.** `a_sustinut` nu intră nici în exportul propriu al aplicației (`ModelBackup`). La restaurare, rândul de mulțumire dispare, iar asta e acceptabil.
- **Plata în așteptare** nu se salvează. Se deduce la fiecare interogare (`PENDING`) și se afișează doar cât timp plata e în starea aceea.
- **Dependența** e `implementation` simplu. Testele unitare folosesc doar clientul fals; nicio clasă din `billing-ktx` nu apare în testele de logică.
- **Textele** se scriu direct în compozabil, ca restul ecranului `EcranSetari`.

## Teste

- **Unitare, pe logică, cu client fals:**
  - consumă doar plățile `PURCHASED`;
  - salvează „a susținut” doar după consumare reușită;
  - `PENDING` duce la starea „Plată în așteptare”, fără consumare;
  - plățile rămase sunt consumate la verificarea de la pornire;
  - anularea de către om nu produce eroare;
  - Billing indisponibil sau produse lipsă duc la „Indisponibil”;
  - un ID necunoscut nu e consumat.
- **UI (Compose):** fiecare stare a cardului afișează textul ei, iar butoanele trimit ID-ul corect.
- **Manifest:** verificarea de mai sus, pe release.
- **Plată adevărată:** se poate testa doar după urcarea în Play. Se urcă 0.3.0 pe pista de testare, se creează produsele, iar contul tău se adaugă la testerii de licență. Se încearcă cu cardurile de test ale Google: „aprobă mereu”, „refuză mereu” și cel „lent”, pentru plata în așteptare.

## Documente de actualizat (în aceeași versiune)

- `docs/politica-confidentialitate.md` (RO și EN):
  - paragraf nou despre donații: plata o face Google Play, după regulile Google; MedPlanner nu vede datele cardului; primește doar confirmarea plății și ține pe telefon faptul că ai donat;
  - propoziția „nu există servicii terțe” se corectează;
  - data se actualizează.
- `docs/google-play/ghid-google-play.md`:
  - declarația de comerciant: „da”, pe firmă;
  - profilul de plăți (cont bancar, date fiscale);
  - crearea celor trei produse, cu ID-urile și prețurile de mai sus;
  - testerii de licență;
  - Data safety reevaluat: se verifică ghidul Google despre datele de plată prin Billing și se scrie răspunsul concret;
  - eticheta „Conține achiziții în aplicație” apare automat;
  - paragraful despre comerciant și rândul „fără `INTERNET`” se actualizează.
- Descrierea completă din magazin: un rând, „Donații opționale prin Google Play; nu deblochează nimic.”
- Notele versiunii 0.3.0.

(Din 14 decembrie 2026, ghidul de publicare `docs/google-play/` nu mai e în git, iar textele magazinului stau direct în pașii lui. Decizia e a ownerului. Folderul e doar local, în `.gitignore`.)
- `docs/superpowers/specs/2026-08-23-medplanner-design.md`: o secțiune scurtă despre donații, cu trimitere la acest document.
- `README.md`, `README.ro.md` și `NOTICE` (fișier nou): permisiunea suplimentară de licență.

## Ordinea lansării

1. Versiunea 0.2.1 merge acum, neschimbată, pe testul închis (12 testeri, 14 zile).
2. Profilul de plăți și declarația de comerciant se fac în Play Console.
3. Versiunea 0.3.0 se urcă pe pista de testare. Abia după ce există o versiune cu permisiunea `BILLING`, Play Console permite crearea produselor.
4. Se creează produsele și se testează cu testerii de licență.
5. Se promovează în producție.

## Lăsat la latitudinea constructorului

- Forma exactă a interfeței peste `BillingClient` și numele claselor, după tiparul din cod (`Programator...`, `Logica...`).
- Ordinea butoanelor și aranjarea lor (rând sau coloană), după componentele din `ui/comun`.
- Dacă conexiunea cu Google Play se închide la ieșirea din Setări sau rămâne deschisă cât trăiește procesul.
