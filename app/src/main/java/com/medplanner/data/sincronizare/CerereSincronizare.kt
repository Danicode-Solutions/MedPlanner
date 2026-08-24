package com.medplanner.data.sincronizare

/**
 * „S-a schimbat ceva local, ar fi bine sa sincronizam."
 *
 * Interfata exista ca `ServiciiDoze` sa nu cunoasca WorkManager, si ca testele
 * sa nu aiba nevoie de el. Cererea e o sugestie, nu o garantie: daca telefonul
 * n-are retea, WorkManager asteapta.
 */
interface CerereSincronizare {

    fun cere(motiv: String)

    companion object {
        /** Pentru teste si pentru orice cale in care sincronizarea nu e pornita. */
        val NIMIC: CerereSincronizare = object : CerereSincronizare {
            override fun cere(motiv: String) = Unit
        }
    }
}
