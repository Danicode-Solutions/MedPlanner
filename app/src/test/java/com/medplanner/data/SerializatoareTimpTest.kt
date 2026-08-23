package com.medplanner.data

import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.SerializatorDayOfWeek
import com.medplanner.data.backup.SerializatorLocalDate
import com.medplanner.data.backup.SerializatorLocalDateTime
import com.medplanner.data.backup.SerializatorLocalTime
import kotlinx.serialization.json.Json
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Pur JVM: nimic din android.jar, deci fara Robolectric. */
class SerializatoareTimpTest {

    private val json = Json

    @Test
    fun `data se scrie ca zi epocala, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorLocalDate, LocalDate.of(1960, 1, 1))

        assertThat(text).isEqualTo("-3653")
    }

    @Test
    fun `ora se scrie ca secunda din zi, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorLocalTime, LocalTime.of(8, 30))

        assertThat(text).isEqualTo("30600")
    }

    @Test
    fun `momentul local se scrie ISO, ca sa fie citibil cu ochiul`() {
        val text = json.encodeToString(
            SerializatorLocalDateTime,
            LocalDateTime.of(2026, 9, 1, 8, 0),
        )

        assertThat(text).isEqualTo("\"2026-09-01T08:00\"")
    }

    @Test
    fun `ziua saptamanii se scrie ca numar, la fel ca in baza`() {
        val text = json.encodeToString(SerializatorDayOfWeek, DayOfWeek.WEDNESDAY)

        assertThat(text).isEqualTo("3")
    }

    @Test
    fun `fiecare tip se intoarce identic dupa dus-intors`() {
        val data = LocalDate.of(2026, 2, 28)
        val ora = LocalTime.of(23, 59, 59)
        val moment = LocalDateTime.of(2026, 10, 25, 3, 30)

        assertThat(json.decodeFromString(SerializatorLocalDate, json.encodeToString(SerializatorLocalDate, data)))
            .isEqualTo(data)
        assertThat(json.decodeFromString(SerializatorLocalTime, json.encodeToString(SerializatorLocalTime, ora)))
            .isEqualTo(ora)
        assertThat(
            json.decodeFromString(
                SerializatorLocalDateTime,
                json.encodeToString(SerializatorLocalDateTime, moment),
            )
        ).isEqualTo(moment)
        assertThat(
            json.decodeFromString(
                SerializatorDayOfWeek,
                json.encodeToString(SerializatorDayOfWeek, DayOfWeek.SUNDAY),
            )
        ).isEqualTo(DayOfWeek.SUNDAY)
    }
}
