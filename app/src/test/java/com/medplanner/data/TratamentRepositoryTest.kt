package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class TratamentRepositoryTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var repository: TratamentRepository

    private val momentFix = Instant.ofEpochMilli(1_790_000_000_000L)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp-fix"
        override val gospodarieId = "gosp-fix"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TratamentRepository(db.tratamentDao(), CeasFix(momentFix), identitate)
    }

    @After
    fun inchide() = db.close()

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(8, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Test
    fun `un tratament salvat poate fi citit inapoi identic in partea de continut`() = runTest {
        repository.salveaza(tratament)
        val citit = repository.dupaId(tratament.id)

        assertThat(citit?.denumire).isEqualTo(tratament.denumire)
        assertThat(citit?.program).isEqualTo(tratament.program)
    }

    @Test
    fun `salvarea stampileaza momentul modificarii cu ceasul injectat`() = runTest {
        repository.salveaza(tratament)
        assertThat(repository.dupaId(tratament.id)?.modificatLa).isEqualTo(momentFix.toEpochMilli())
    }

    @Test
    fun `salvarea stampileaza dispozitivul de origine`() = runTest {
        repository.salveaza(tratament)
        assertThat(repository.dupaId(tratament.id)?.dispozitivOrigine).isEqualTo("disp-fix")
    }

    @Test
    fun `salvarea marcheaza randul ca nesincronizat`() = runTest {
        repository.salveaza(tratament.copy(sincronizatLa = 12345L))
        assertThat(repository.dupaId(tratament.id)?.sincronizatLa).isNull()
    }

    @Test
    fun `un tratament sters logic nu mai apare in interogari`() = runTest {
        repository.salveaza(tratament)
        repository.sterge(tratament.id)

        assertThat(repository.dupaId(tratament.id)).isNull()
        assertThat(repository.toateActive()).isEmpty()
    }
}
