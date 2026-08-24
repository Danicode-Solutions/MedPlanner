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

## Rezultate

| Telefon | Android | Interfață | P1 Doze | P2 Reboot | P3 Update | P4 Fus | P5 Ora de vară | P6 Noaptea | P7 Auto-test | B1 Backup | B2 Restaurare | B3 Re-armare | Reglaje necesare |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Emulator Pixel 7 | 14 (API 34) | AOSP | — | — | ✓ | — | — | — | ✓ (0 s) | ✓ | ✓ | ✓ | niciunul |
| _(telefon real)_ | | | | | | | | | | | | | |

**Ce a confirmat emulatorul, 23 august 2026:** `USE_EXACT_ALARM` se acordă automat la instalare, fără interacțiune. Proba de 60 de secunde a sunat cu întârziere 0 s. `MY_PACKAGE_REPLACED` a fost prins de `ReceptorSistem` la reinstalare și jurnalizat. Probele auto-testului nu apar în statisticile reale.

**Backup, 23 august 2026:** arhiva scrisă prin selectorul de sistem în `/sdcard/Download/medplanner-2026-08-23.zip`, 1478 de octeți, cu `date.json` lizibil și cu aceleași reprezentări ca baza (`dataStart: 20688` zi epocală, `ore: [28800]` secunde). După `pm clear`, restaurarea a raportat „1 persoană, 1 tratament, 14 doze", iar jurnalul a arătat `armata · pentru 24.08 08:00:00 · restaurare`.

**Ce nu poate confirma un emulator** și rămâne obligatoriu pe telefon: Doze real (P1), repornire completă (P2), schimbarea fusului și ora de vară (P4, P5), noaptea pe baterie (P6), și mai ales reglajele proprietare de pornire automată — emulatorul rulează AOSP curat, unde problema pur și simplu nu există.

Legendă: ✓ trecut · ✗ eșuat · — netestat

Un model care eșuează repetat la **P1** sau **P6** necesită fie reglaje suplimentare de pornire automată, fie o discuție onestă cu persoana care îl folosește.

## Observații per model

_(Notează aici ce a cerut fiecare telefon la pasul de pornire automată. Lista din `GhidAutostart` are nevoie de corecturi de fiecare dată când apare o versiune nouă de interfață.)_
