# Rezultatele testării pe dispozitive reale

Fiabilitatea alarmelor pe Android nu se demonstrează cu teste unitare. Testele automate arată că logica e corectă; acest document arată dacă sistemul o lasă să ruleze.

Se completează la fiecare telefon nou și la fiecare actualizare majoră de sistem.

## Cum se rulează

Instalează versiunea de depanare:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Parcurge întâi ecranul de configurare, complet, inclusiv pasul de pornire automată.

### Proba 1 — Doze forțat

Creează un tratament cu o doză peste 20 de minute. Stinge ecranul, apoi:

```bash
adb shell dumpsys deviceidle force-idle
```

La final:

```bash
adb shell dumpsys deviceidle unforce
```

**Așteptat:** alarma sună, iar întârzierea din jurnal e sub un minut.

### Proba 2 — Repornire

Programează o doză peste 15 minute, apoi:

```bash
adb reboot
```

**Deblochează telefonul după repornire.** Baza de date nu e accesibilă înainte de prima deblocare — limitare acceptată, nu defect.

**Așteptat:** în jurnal apare `PORNIRE_SISTEM` urmat de `ARMATA`.

### Proba 3 — Actualizare a aplicației

Cu o alarmă armată, reinstalează peste versiunea existentă:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Așteptat:** `PORNIRE_SISTEM` în jurnal (din `MY_PACKAGE_REPLACED`) și alarma re-armată.

### Proba 4 — Schimbare de fus orar

Setări → Data și ora → dezactivează fusul automat și mută-l cu câteva ore.

**Așteptat:** dozele viitoare rămân la aceeași **oră locală**; nu se deplasează cu diferența de fus.

### Proba 5 — Trecerea la ora de vară

Mută data sistemului pe 28 martie 2026 seara, cu o doză a doua zi dimineața. Treci peste miezul nopții. Repetă pentru 24 octombrie 2026.

**Așteptat:** doza rămâne la ora configurată.

### Proba 6 — Noaptea reală

Doză la ora 3 dimineața. Telefon neatins, ecran stins, deconectat de la încărcător.

Proba care contează cel mai mult și singura care nu poate fi grăbită.

### Proba 7 — Auto-testul din aplicație

Rulează-l din ecranul de configurare. Proba de 15 minute e cea relevantă — se declanșează după ce telefonul a apucat să intre în Doze.

## Probele fazei 2 — backup și restaurare

Testele automate verifică formatul arhivei și restaurarea pe o bază în memorie. Ce nu pot verifica: că fișierul chiar ajunge pe stocarea telefonului, prin selectorul de sistem, și că se citește înapoi de acolo.

### Proba B1 — Backup pe stocare reală

Setări → „Salvează datele într-un fișier". Alege un loc și confirmă.

**Așteptat:** mesajul „Datele au fost salvate în fișierul ales.", iar fișierul apare în locul ales, ca `.zip` care conține `date.json`.

```bash
adb shell ls -l /sdcard/Download/
```

### Proba B2 — Restaurare pe telefon curat

Șterge datele aplicației, apoi restaurează arhiva.

```bash
adb shell pm clear com.medplanner
```

**Așteptat:** mesajul numără corect rândurile aduse, iar ecranul Azi și fila Persoane arată aceleași date ca înainte.

### Proba B3 — Alarma după restaurare

Imediat după B2, deschide Sănătatea alarmelor.

**Așteptat:** în jurnal apare `armata · pentru <ora primei doze> · restaurare`. Fără el, restaurarea a lăsat motorul de alarme cu o stare veche.

## Probele fazei 3B — rutare și escaladare

Singurele probe din tot proiectul care cer **două telefoane reale**. Nimic din ce urmează nu se poate verifica pe unul singur, și nici pe emulator.

Înainte: pe fiecare telefon, Setări → dă-i un nume distinct. Escaladarea cere ca telefonul îngrijitorului să aibă „Sunt îngrijitor" bifat.

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| E1 | Rutare | Persoană atribuită telefonului A. La ora dozei sună **numai** A | |
| E2 | Persoană fără proprietar | „Toate telefoanele" ales. Sună pe amândouă — fail-safe, nu defect | |
| E3 | Escaladare | A nu confirmă. La +escaladare, B primește notificare, **fără** ecran plin | |
| E4 | Escaladare stinsă | A confirmă înainte de prag. B nu primește nimic | |
| E5 | Telefon offline | A în modul avion peste o oră. B alertează cu „nu s-a sincronizat" | |
| E6 | Alarmele proprii neatinse | Pe tot parcursul, alarmele de doză ale lui B sună normal | |

**E6 e cea care contează cel mai mult.** Escaladarea n-are voie să strice ce funcționa; un `PendingIntent` prost ales ar face exact asta, și s-ar vedea abia a doua zi dimineața.

---

## Faza 4 — pozele și raportul

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| F1 | Poză cu camera | Asistent → „Fă o poză" → poza apare în pasul 1 și rămâne după salvare | ✓ S23 Ultra |
| F2 | Poză din galerie | Aceeași, prin selectorul de sistem. **Fără niciun prompt de permisiuni** | |
| F3 | Dimensiunea fișierului | `adb shell run-as com.medplanner ls -l files/photos/` — sub ~200 KB per poză | ✓ 133 KB |
| F4 | **Poza pe alarmă** | Alarmă cu poză, ecran blocat: cutia se vede mare, fără deblocare | ✓ S23 Ultra, după acordarea ecranului plin |
| F5 | Poza în backup | Arhivă cu poze → `pm clear` → restaurare: poza revine | |
| F6 | Fișier care nu e imagine | Din galerie sau selector, alege un PDF: apare mesajul, asistentul rămâne în picioare | |
| F7 | Poză fără fișier | Șterge manual din `files/photos/` un fișier încă referit: fișa și alarma arată textul, nu se prăbușesc | |
| F8 | **Orientarea** | Fotografiază cutia ținând telefonul în picioare: poza apare în picioare, nu culcată — în fișă și pe alarmă | ✓ S23 Ultra |
| F9 | Backup fără poze | Restaurează o arhivă făcută înainte de faza 4: pozele existente rămân | |
| F10 | Curățarea capturii | După o poză cu camera, repornește aplicația: `captura_temp.jpg` dispare din `files/photos/` | ✓ 2,18 MB eliberați |
| R1 | PDF generat | Istoric → alege persoana → „Raport pentru medic": PDF-ul se deschide, tabelele sunt întregi | ✓ S23 Ultra |
| R2 | Diacritice în PDF | „Ștefan", „ă", „î" se văd corect, nu ca pătrate — **și pe hârtie, nu doar pe ecran** | |
| R3 | Trimiterea | Selectorul se deschide, fișierul chiar ajunge în Gmail sau Drive | ✓ S23 Ultra |
| R5 | **Primul raport din viața procesului** | Închide aplicația complet, deschide-o, cere raportul imediat: trebuie să reușească din prima | ✓ S23 Ultra |
| R4 | Raport pe mai multe pagini | Interval de 30 de zile cu multe doze: paginile se succed, nimic important nu e tăiat la hotar | |

**F4 justifică jumătate din fază** — e singurul motiv pentru care pozele există: cineva trezit la 3 dimineața, cu patru cutii albe pe noptieră, trebuie să vadă care.

**F4 a picat prima dată, pe 25 august 2026, și motivul merită reținut.** Alarma a sunat, dar ecranul plin n-a apărut: doar după deblocare se vedea poza. `adb shell appops get com.medplanner USE_FULL_SCREEN_INTENT` a arătat `default; rejectTime=` chiar la ora declanșării — sistemul respinsese cererea. Pe Android 14 și mai nou, `default` **nu** înseamnă permis pentru această operație; permisiunea se acordă automat doar aplicațiilor pe care sistemul le recunoaște ca fiind de tip ceas sau apel, iar un APK instalat lateral nu intră acolo.

Partea urâtă: `NotificationManager.canUseFullScreenIntent()` a raportat `true`. Ecranul de configurare a desenat bifă, iar butonul care ar fi dus la setarea potrivită se ascunde exact când pasul pare gata — deci nu exista niciun drum prin interfață către reparație. Alarma se degrada tăcut la o notificare obișnuită, adică fix comportamentul pe care faza 4 trebuia să-l înlocuiască.

Reparat prin păstrarea butonului la vedere pe API 34+, cu textul „Verifică" și o explicație care spune că bifa nu e de încredere. **La fiecare telefon nou, verifică F4 pe teren, nu prin ce raportează ecranul de configurare.**

**F6, F7 și F8 nu au acoperire în teste.** `ShadowBitmapFactory` din Robolectric întoarce un bitmap indiferent ce octeți primește — deci și ramura „nu e o imagine" (`decodeByteArray == null`) **și** garda de dimensiuni (`outWidth <= 0`) din `StocarePoze` sunt inaccesibile pe JVM; sunt căi de cod distincte, F6 trebuie să le atingă pe amândouă. Din același motiv, `compress` nu produce un JPEG real sub Robolectric, deci nici rotirea EXIF (F8) nu se poate verifica acolo, nici calitatea 80 și mărimea reală pe disc — `CALITATE_JPEG` ar putea deveni 100 fără ca nimic să se facă roșu.

**F9 acoperă un defect real, găsit la audit și reparat.** Semnalul „arhiva asta descrie pozele" era prezența folderului `poze/` în zip — dar faza 2 îl scria gol în fiecare arhivă, tocmai ca faza 4 să nu ceară tratament special. Rezultatul: restaurarea unui backup vechi ștergea toate pozele. Acum semnalul e câmpul `pozeIncluse` din `date.json`, absent în arhivele vechi.

**R2 poate să pice tăcut.** Un PDF cu pătrate în loc de diacritice arată perfect pe telefon și prost abia la imprimantă — verifică-l printat, nu doar deschis.

**R4 e compromisul rutei alese.** Paginile se taie geometric, nu semantic: `page-break-inside: avoid` nu are efect, fiindcă desenăm direct pe canvas în loc să trecem prin paginatorul de imprimare. Dacă un rând important cade fix pe hotar, leacul e mai mult aer în HTML.

**Generarea PDF-ului a fost cea mai scumpă parte a fazei, și niciun eșec n-a fost vizibil din suită.** Patru probleme înlănțuite, fiecare descoperită doar pe telefon, în ordinea asta:

1. `PrintDocumentAdapter` nu poate fi condus din afara pachetului `android.print` — abordarea din plan era imposibilă, nu doar greșită.
2. Un `WebView` **neatașat** la o fereastră nu randează: `draw()` iese fără să scrie nimic, iar `measure`/`layout` chemate de mână nu țin locul atașării. Rezultatul era un PDF valid, cu pagini de dimensiunea corectă, complet albe — greu de bănuit, fiindcă fișierul exista și avea octeți în el.
3. Atașat cu un pixel înălțime, ierarhia își reface layout-ul înainte de desenare și îl readuce la acel pixel: din tot raportul se desena o dungă orizontală. Înălțimea reală trebuie pusă în `layoutParams`, nu doar în `layout()`.
4. La prima folosire din viața procesului, `WebView` își pornește motorul, iar măsurătoarea rămâne zero mult după `onPageFinished` — deci primul raport eșua mereu și abia al doilea reușea. De aici proba R5.

Toate patru sunt invizibile pe JVM: Robolectric nu randează `WebView`. Verifică R1 și R5 pe fiecare telefon nou, nu presupune că merg pentru că merg aici.

---

## Interfața — probe pe care numai un telefon le poate da

| # | Proba | Cum se verifică | Rezultat |
|---|---|---|---|
| U1 | **Tastatura** | În fiecare ecran cu câmpuri — asistentul de tratament, fișa persoanei, adăugarea unei persoane, numele telefonului din Setări — deschide tastatura și verifică: partea de jos a formularului rămâne accesibilă prin derulare | ✓ S23 Ultra (asistent) |
| U2 | Tastatura în dialoguri | Dialogul de adăugare a unei persoane și cel de editare a fișei: câmpul și butoanele rămân vizibile cu tastatura deschisă | |
| U3 | Rotirea ecranului | Într-un formular pe jumătate completat, rotește telefonul: datele introduse supraviețuiesc | |

**U1 a găsit un defect real, pe 24 august 2026, la prima instalare pe telefon.** Tastatura acoperea partea de jos a asistentului, iar derularea nu o mai putea aduce în vizor. Cauza: din Android 15, o aplicație cu `targetSdk` 35 sau mai mare primește edge-to-edge din oficiu, iar fereastra nu se mai redimensionează la deschiderea tastaturii; `Scaffold` știe de barele de sistem, dar nu și de tastatură. Reparat cu `Modifier.imePadding()`.

**De ce n-a prins-o nimic până atunci:** cele 571 de teste rulează pe JVM, unde nu există tastatură de sistem, iar pe emulator se scrie cu tastatura calculatorului — care nu deschide IME-ul deloc. Niciun test automat din acest proiect nu poate vedea o tastatură. De aceea proba stă aici, nu în suită.

---

## Rezultate

| Telefon | Android | Interfață | P1 Doze | P2 Reboot | P3 Update | P4 Fus | P5 Ora de vară | P6 Noaptea | P7 Auto-test | B1 Backup | B2 Restaurare | B3 Re-armare | Reglaje necesare |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Emulator Pixel 7 | 14 (API 34) | AOSP | — | — | ✓ | — | — | — | ✓ (0 s) | ✓ | ✓ | ✓ | niciunul |
| _(telefon real)_ | | | | | | | | | | | | | |

**Ce a confirmat emulatorul, 23 august 2026:** `USE_EXACT_ALARM` se acordă automat la instalare, fără interacțiune. Proba de 60 de secunde a sunat cu întârziere 0 s. `MY_PACKAGE_REPLACED` a fost prins de `ReceptorSistem` la reinstalare și jurnalizat. Probele auto-testului nu apar în statisticile reale.

**Fără `USE_EXACT_ALARM`, emulator Android 14, 12 decembrie 2026** (versiunea 0.2.1 scoate permisiunea pentru Google Play): la instalare curată `SCHEDULE_EXACT_ALARM` e refuzată. Versiunea 0.2.0 compilată fără `USE_EXACT_ALARM` crăpa la „Pornește proba” cu `SecurityException` din `setAlarmClock`. Versiunea 0.2.1: tratamentul se salvează, iar alarma apare în `dumpsys alarm` ca inexactă (`window=+1h`), fără crash; auto-testul programează ambele probe, tot fără crash. După `appops set com.medplanner SCHEDULE_EXACT_ALARM allow`, alarma a fost re-armată singură ca alarmă de ceas (`exactAllowReason=permission`, apare la „Next alarm clock”). După retragere, Android a anulat-o (`exact_alarm_permission_revoked`) și a oprit procesul, fără niciun anunț către aplicație; la deschiderea aplicației alarma a fost re-armată, inexactă.

**Backup, 23 august 2026:** arhiva scrisă prin selectorul de sistem în `/sdcard/Download/medplanner-2026-08-23.zip`, 1478 de octeți, cu `date.json` lizibil și cu aceleași reprezentări ca baza (`dataStart: 20688` zi epocală, `ore: [28800]` secunde). După `pm clear`, restaurarea a raportat „1 persoană, 1 tratament, 14 doze", iar jurnalul a arătat `armata · pentru 24.08 08:00:00 · restaurare`.

**Ce nu poate confirma un emulator** și rămâne obligatoriu pe telefon: Doze real (P1), repornire completă (P2), schimbarea fusului și ora de vară (P4, P5), noaptea pe baterie (P6), și mai ales reglajele proprietare de pornire automată — emulatorul rulează AOSP curat, unde problema pur și simplu nu există.

Legendă: ✓ trecut · ✗ eșuat · — netestat

Un model care eșuează repetat la **P1** sau **P6** necesită fie reglaje suplimentare de pornire automată, fie o discuție onestă cu persoana care îl folosește.

## Observații per model

_(Notează aici ce a cerut fiecare telefon la pasul de pornire automată. Lista din `GhidAutostart` are nevoie de corecturi de fiecare dată când apare o versiune nouă de interfață.)_
