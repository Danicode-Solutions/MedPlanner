package com.medplanner.data

import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.dozare.GeneratorOcurente
import com.medplanner.domain.dozare.OcurentaPlanificata
import com.medplanner.domain.dozare.ReguliRegenerare
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Tratament
import java.util.UUID
import javax.inject.Inject

/** Cate zile inainte se materializeaza dozele. */
const val ORIZONT_ZILE = 14L

/**
 * Aduce dozele materializate in acord cu programul curent al tratamentelor.
 *
 * Se apeleaza la: creare sau editare de tratament, pornirea aplicatiei,
 * pornirea telefonului, schimbarea orei sau a fusului, si o data pe zi
 * pentru extinderea orizontului.
 */
class RegeneratorDoze @Inject constructor(
    private val tratamentDao: TratamentDao,
    private val dozaDao: DozaDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    suspend fun regenereazaTot() {
        tratamentDao.toateActive().forEach { regenereaza(it.id) }
    }

    suspend fun regenereaza(tratamentId: String) {
        // Inclusiv sterse: un tratament sters trebuie sa-si piarda dozele viitoare,
        // iar pentru asta regeneratorul are nevoie sa-l vada.
        val tratament = tratamentDao.dupaIdInclusivSters(tratamentId)?.spreDomeniu() ?: return
        val acum = ceas.acum()
        // `LocalDate.ofInstant` exista abia din Java 9 si nu e disponibil pe API 26.
        val azi = acum.atZone(ceas.zona()).toLocalDate()

        val planificate = if (tratament.activ && !tratament.sters) {
            GeneratorOcurente(ceas.zona()).genereaza(tratament, azi, azi.plusDays(ORIZONT_ZILE))
        } else {
            emptyList()
        }

        val existente = dozaDao.aleTratamentului(tratamentId).map { it.spreDomeniu() }
        val plan = ReguliRegenerare.calculeaza(existente, planificate, acum)

        if (plan.deSters.isNotEmpty()) {
            dozaDao.stergeLogic(plan.deSters.map { it.id }, acum.toEpochMilli())
        }
        if (plan.deAdaugat.isNotEmpty()) {
            dozaDao.insereaza(plan.deAdaugat.map { it.spreDozaNoua(tratament) })
        }
    }

    private fun OcurentaPlanificata.spreDozaNoua(tratament: Tratament) = Doza(
        id = UUID.randomUUID().toString(),
        gospodarieId = identitate.gospodarieId,
        tratamentId = tratament.id,
        persoanaId = tratament.persoanaId,
        programatLa = instant,
        programatLocal = local,
        stare = StareDoza.IN_ASTEPTARE,
        creatLa = ceas.acum().toEpochMilli(),
        modificatLa = ceas.acum().toEpochMilli(),
        dispozitivOrigine = identitate.dispozitivId,
        sincronizatLa = null,
    ).spreEntitate()
}
