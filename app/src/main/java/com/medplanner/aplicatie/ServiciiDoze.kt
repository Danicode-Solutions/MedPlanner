package com.medplanner.aplicatie

import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.MotorVeghe
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.poze.CuratatorPoze
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.data.sincronizare.CerereSincronizare
import com.medplanner.domain.Ceas
import com.medplanner.domain.dozare.GardaLaNevoie
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.MotivStoc
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul punct prin care trec mutatiile de doze si tratamente.
 *
 * Fiecare metoda se termina cu o re-armare. Asta face invariantul „exact o
 * alarma armata, corespunzand primei doze scadente" valid prin constructie:
 * nu exista drum prin care starea sa se schimbe fara ca alarma sa fie reevaluata.
 *
 * Interfata din faza 1C apeleaza exclusiv acest strat. Un apel direct la
 * repository dintr-un ViewModel este un defect, nu o scurtatura.
 */
@Singleton
class ServiciiDoze @Inject constructor(
    private val doze: DozaRepository,
    private val tratamente: TratamentRepository,
    private val persoane: PersoanaRepository,
    private val regenerator: RegeneratorDoze,
    private val motor: MotorAlarme,
    private val ceas: Ceas,
    private val miscariStoc: MiscareStocDao,
    private val cerere: CerereSincronizare = CerereSincronizare.NIMIC,
    /**
     * Nulabil cu valoare implicita, ca `cerere`: zecile de teste care construiesc
     * ServiciiDoze manual nu se schimba, iar Hilt il injecteaza in productie.
     */
    private val veghe: MotorVeghe? = null,
    /** Nulabil cu valoare implicita, ca `veghe` si `cerere`: acelasi motiv. */
    private val curatator: CuratatorPoze? = null,
) {

    /**
     * Sfarsitul oricarei mutatii: reevalueaza ambele alarme si sugereaza o runda
     * de sincronizare.
     *
     * Un singur loc, ca sa nu existe o cale de scriere care sa uite vreuna
     * dintre cele trei. `dupaSincronizare` NU trece pe aici — ar programa runda
     * urmatoare la fiecare runda, la nesfarsit.
     */
    private suspend fun dupaMutatie(sursa: String) {
        motor.rearmeaza(sursa)
        veghe?.rearmeaza(sursa)
        cerere.cere(sursa)
    }

    suspend fun confirma(dozaId: String, laMomentul: Instant? = null) {
        // Starea dinainte decide daca stocul trebuie scazut. O doza deja
        // confirmata, reconfirmata din greseala, nu are voie sa consume a doua
        // oara din cutie.
        val inainte = doze.dupaId(dozaId)
        doze.confirma(dozaId, laMomentul ?: ceas.acum())
        if (inainte != null && inainte.stare != StareDoza.LUATA) {
            scadeStoc(inainte)
        }
        dupaMutatie("confirmare")
    }

    /**
     * Registru plus sold curent. Registrul explica discrepantele fata de
     * realitate; soldul e ce se afiseaza si ce declanseaza avertizarea de prag.
     */
    private suspend fun scadeStoc(doza: Doza) {
        val tratament = tratamente.dupaId(doza.tratamentId) ?: return
        val stoc = tratament.stocCurent ?: return // stoc neurmarit pentru acest tratament

        val acum = ceas.acum()
        miscariStoc.insereaza(
            MiscareStocEntity(
                id = UUID.randomUUID().toString(),
                gospodarieId = tratament.gospodarieId,
                tratamentId = tratament.id,
                delta = -tratament.unitatePeDoza,
                motiv = MotivStoc.DOZA,
                dozaId = doza.id,
                laData = acum.toEpochMilli(),
                creatLa = acum.toEpochMilli(),
                modificatLa = acum.toEpochMilli(),
                dispozitivOrigine = tratament.dispozitivOrigine,
                sters = false,
                sincronizatLa = null,
            )
        )
        tratamente.salveaza(tratament.copy(stocCurent = stoc - tratament.unitatePeDoza))
    }

    /**
     * „Am luat acum", pentru tratamentele la nevoie.
     *
     * Doza se creeaza INDIFERENT de ce spune garda. Aplicatia avertizeaza, nu
     * blocheaza: nu stie mai bine decat omul care are durere. Rezultatul gardii
     * se intoarce pentru afisare, nu ca sa decida daca scrie sau nu.
     */
    suspend fun inregistreazaLaNevoie(tratamentId: String): RezultatGarda {
        val tratament = tratamente.dupaId(tratamentId) ?: return RezultatGarda.Permis
        val program = tratament.program as? Program.LaNevoie ?: return RezultatGarda.Permis

        val acum = ceas.acum()
        val azi = acum.atZone(ceas.zona()).toLocalDate()
        val dozeAzi = doze.aleTratamentului(tratamentId)
            .filter { it.programatLa.atZone(ceas.zona()).toLocalDate() == azi }

        val rezultat = GardaLaNevoie.verifica(program, dozeAzi, acum)

        val noua = Doza(
            id = UUID.randomUUID().toString(),
            gospodarieId = tratament.gospodarieId,
            tratamentId = tratament.id,
            persoanaId = tratament.persoanaId,
            programatLa = acum,
            programatLocal = LocalDateTime.ofInstant(acum, ceas.zona()),
            stare = StareDoza.LUATA,
            confirmatLa = acum,
            creatLa = acum.toEpochMilli(),
            modificatLa = acum.toEpochMilli(),
            dispozitivOrigine = tratament.dispozitivOrigine,
        )
        doze.creeaza(noua)
        scadeStoc(noua)

        // Dozele la nevoie nu produc alarme, dar re-armarea ramane neconditionata:
        // nicio mutatie nu iese din acest strat fara sa reevalueze alarma.
        dupaMutatie("la nevoie")
        return rezultat
    }

    suspend fun sari(dozaId: String) {
        doze.sari(dozaId)
        dupaMutatie("sarita")
    }

    suspend fun amana(dozaId: String, minute: Long) {
        doze.amana(dozaId, ceas.acum().plusSeconds(minute * 60))
        dupaMutatie("amanare $minute min")
    }

    suspend fun marcheazaDeclansata(dozaId: String) {
        doze.marcheazaDeclansata(dozaId)
        dupaMutatie("declansare")
    }

    /**
     * Persoana nu are doze, deci nu se re-armeaza nimic. Metoda sta totusi aici
     * ca sa existe un singur punct de scriere in aplicatie — o regula uniforma
     * e mai usor de respectat decat una cu exceptii.
     */
    suspend fun salveazaPersoana(persoana: Persoana) {
        persoane.salveaza(persoana)
        dupaMutatie("salvare persoana")
    }

    /**
     * Arhivarea unei persoane ii opreste si tratamentele.
     *
     * Altfel dozele ei ar continua sa se genereze si sa sune, iar „arhivat" ar
     * insemna doar „ascuns din lista" — exact genul de jumatate de masura care
     * produce alarme la 3 noaptea pentru cineva care nu mai locuieste aici.
     */
    suspend fun arhiveazaPersoana(persoanaId: String) {
        val persoana = persoane.dupaId(persoanaId) ?: return
        persoane.salveaza(persoana.copy(activa = false))

        tratamente.alePersoaneiAcum(persoanaId)
            .filter { it.activ }
            .forEach { tratament ->
                tratamente.salveaza(tratament.copy(activ = false))
                regenerator.regenereaza(tratament.id)
            }

        dupaMutatie("arhivare persoana")
    }

    suspend fun reactiveazaPersoana(persoanaId: String) {
        val persoana = persoane.dupaId(persoanaId) ?: return
        persoane.salveaza(persoana.copy(activa = true))
        // Tratamentele NU se reactiveaza automat: care dintre ele mai sunt
        // valabile e o decizie medicala, nu una de interfata.
        dupaMutatie("reactivare persoana")
    }

    suspend fun salveazaTratament(tratament: Tratament) {
        tratamente.salveaza(tratament)
        regenerator.regenereaza(tratament.id)
        dupaMutatie("editare tratament")
    }

    suspend fun stergeTratament(id: String) {
        tratamente.sterge(id)
        regenerator.regenereaza(id)
        dupaMutatie("stergere tratament")
    }

    /** Pornirea aplicatiei sau a telefonului: extinde orizontul, apoi re-armeaza. */
    suspend fun laPornire(sursa: String) {
        regenerator.regenereazaTot()
        // Ieftin: cateva zeci de fisiere, o data la pornire. Aici si nu intr-un
        // Worker separat, ca sa nu existe inca o piesa in miscare pentru un
        // lucru care dureaza milisecunde. O curatare esuata nu opreste pornirea.
        runCatching { curatator?.curata() }
        dupaMutatie(sursa)
    }

    /** Schimbare de ora sau de fus: dozele viitoare se recalculeaza pe noul ofset. */
    suspend fun laSchimbareDeTimp(sursa: String) {
        regenerator.regenereazaTot()
        dupaMutatie(sursa)
    }

    /**
     * Utilizatorul tocmai a acordat permisiunea de alarme exacte.
     *
     * Alarma armata pana acum fara ea (inexacta) trebuie re-armata ca alarma de
     * ceas, desi doza tinta e aceeasi: altfel ar ramane inexacta pana la urmatoarea
     * schimbare. Dozele nu se schimba, deci nici veghea si nici sincronizarea.
     */
    suspend fun laPermisiuneAlarmeExacte(sursa: String) {
        motor.rearmeaza(sursa, fortat = true)
    }

    /**
     * Dupa aplicarea unor modificari remote care ating dozele.
     *
     * Nu regenereaza: dozele se replica ele insele, nu se recalculeaza local din
     * tratamentul venit din afara. Doar alarma trebuie reevaluata.
     *
     * Aceasta e intrarea in plus din spec 15.5 la lista de re-armare din 7.
     */
    suspend fun dupaSincronizare() {
        motor.rearmeaza("sincronizare")
        // O doza confirmata pe celalalt telefon schimba ce trebuie vegheat aici.
        veghe?.rearmeaza("sincronizare")
    }
}
