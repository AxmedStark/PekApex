package az.pekstudios.pekapex.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RaceEventTest {

    private val start = Instant.parse("2027-03-14T15:00:00Z")

    private val race = Session(
        id = "race",
        name = "Race",
        kind = SessionKind.RACE,
        start = SessionStart.At(start),
        length = Duration.ofMinutes(120),
    )

    @Test
    fun `a planned session has a start`() {
        assertThat(event(race).startOf(race)).isEqualTo(start)
    }

    @Test
    fun `a session without a known time has no start`() {
        val onlyDay = race.copy(start = SessionStart.OnDay(LocalDate.of(2027, 3, 14)))

        assertThat(event(onlyDay).startOf(onlyDay)).isNull()
    }

    @Test
    fun `a cancelled session has no start`() {
        val cancelled = race.copy(isCancelled = true)

        assertThat(event(cancelled).startOf(cancelled)).isNull()
    }

    @Test
    fun `no session of a cancelled or postponed weekend has a start`() {
        assertThat(event(race, EventStatus.CANCELLED).startOf(race)).isNull()
        assertThat(event(race, EventStatus.POSTPONED).startOf(race)).isNull()
    }

    private fun event(session: Session, status: EventStatus = EventStatus.PLANNED) = RaceEvent(
        id = "bahrain",
        name = "Bahrain Grand Prix",
        track = "Sakhir",
        countryCode = "BH",
        zone = ZoneId.of("Asia/Bahrain"),
        status = status,
        sessions = listOf(session),
    )
}
