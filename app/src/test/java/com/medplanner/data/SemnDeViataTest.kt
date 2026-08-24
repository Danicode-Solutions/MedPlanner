package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class SemnDeViataTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var dispozitive: DispozitivRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `randul propriu se creeaza o singura data`() = runTest {
        dispozitive.asiguraRandulMeu()
        dispozitive.asiguraRandulMeu()

        assertThat(db.dispozitivDao().numar()).isEqualTo(1)
    }

    @Test
    fun `un al doilea apel nu suprascrie numele ales de utilizator`() = runTest {
        dispozitive.asiguraRandulMeu()
        dispozitive.redenumeste("Telefonul lui tata")

        dispozitive.asiguraRandulMeu()

        assertThat(dispozitive.alMeu()?.nume).isEqualTo("Telefonul lui tata")
    }

    @Test
    fun `insemnarea unei sincronizari scrie momentul si il lasa de replicat`() = runTest {
        dispozitive.asiguraRandulMeu()
        ceas.avanseaza(600)

        dispozitive.insemneazaSincronizare()

        val alMeu = dispozitive.alMeu()!!
        assertThat(alMeu.ultimaSincronizare).isEqualTo(ceas.acum().toEpochMilli())
        // `sincronizatLa = null` ca sa plece dincolo: pe telefonul celuilalt,
        // asta e singura informatie despre cat de proaspete sunt datele mele.
        assertThat(alMeu.sincronizatLa).isNull()
    }

    @Test
    fun `marcarea ca ingrijitor se pastreaza`() = runTest {
        dispozitive.asiguraRandulMeu()

        dispozitive.seteazaIngrijitor(true)

        assertThat(dispozitive.alMeu()?.esteIngrijitor).isTrue()
    }

    @Test
    fun `scrierea pe un rand inexistent il creeaza intai`() = runTest {
        // Fara asigurare, un „sunt ingrijitor" apasat inainte de prima
        // sincronizare n-ar avea ce sa modifice si s-ar pierde in tacere.
        dispozitive.seteazaIngrijitor(true)

        assertThat(dispozitive.alMeu()?.esteIngrijitor).isTrue()
    }
}
