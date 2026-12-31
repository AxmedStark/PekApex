package az.pekstudios.pekapex.core.data.file

import az.pekstudios.pekapex.core.model.EventStatus
import az.pekstudios.pekapex.core.model.SessionKind
import az.pekstudios.pekapex.core.model.SessionStart
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CalendarFileReaderTest {

    private val reader = CalendarFileReader()

    @Test
    fun `reads a season`() {
        val season = reader.read(file())

        assertThat(season.seriesId).isEqualTo("f1")
        assertThat(season.seriesName).isEqualTo("Formula 1")
        assertThat(season.year).isEqualTo(2027)
        assertThat(season.updatedAt).isEqualTo(Instant.parse("2026-12-31T10:00:00Z"))
        val event = season.events.single()
        assertThat(event.id).isEqualTo("bahrain")
        assertThat(event.name).isEqualTo("Bahrain Grand Prix")
        assertThat(event.track).isEqualTo("Sakhir")
        assertThat(event.countryCode).isEqualTo("BH")
        assertThat(event.zone).isEqualTo(ZoneId.of("Asia/Bahrain"))
        assertThat(event.status).isEqualTo(EventStatus.PLANNED)
        val race = event.sessions.single()
        assertThat(race.id).isEqualTo("race")
        assertThat(race.name).isEqualTo("Race")
        assertThat(race.kind).isEqualTo(SessionKind.RACE)
        assertThat(race.start).isEqualTo(SessionStart.At(Instant.parse("2027-03-14T15:00:00Z")))
        assertThat(race.length).isEqualTo(Duration.ofMinutes(120))
        assertThat(race.isCancelled).isFalse()
        assertThat(race.movedFrom).isNull()
    }

    @Test
    fun `reads a session whose time is not known yet`() {
        val race = readRace(session(time = """"date": "2027-03-14""""))

        assertThat(race.start).isEqualTo(SessionStart.OnDay(LocalDate.of(2027, 3, 14)))
    }

    @Test
    fun `reads a moved session`() {
        val race = readRace(session(more = """, "movedFrom": "2027-03-14T13:00:00Z""""))

        assertThat(race.movedFrom).isEqualTo(Instant.parse("2027-03-14T13:00:00Z"))
    }

    @Test
    fun `reads a cancelled session`() {
        assertThat(readRace(session(more = """, "status": "cancelled"""")).isCancelled).isTrue()
    }

    @Test
    fun `reads cancelled and postponed weekends`() {
        assertThat(readStatus("cancelled")).isEqualTo(EventStatus.CANCELLED)
        assertThat(readStatus("postponed")).isEqualTo(EventStatus.POSTPONED)
    }

    @Test
    fun `knows all kinds of sessions`() {
        assertThat(readRace(session(kind = "practice")).kind).isEqualTo(SessionKind.PRACTICE)
        assertThat(readRace(session(kind = "qualifying")).kind).isEqualTo(SessionKind.QUALIFYING)
        assertThat(readRace(session(kind = "sprint")).kind).isEqualTo(SessionKind.SPRINT)
    }

    @Test
    fun `keeps a session of a kind that it doesn't know`() {
        assertThat(readRace(session(kind = "shakedown")).kind).isEqualTo(SessionKind.OTHER)
    }

    @Test
    fun `refuses a status that it doesn't know`() {
        assertBroken(file(event(status = "maybe")))
        assertBroken(file(event(session(more = """, "status": "maybe""""))))
    }

    @Test
    fun `refuses a newer version of the file`() {
        assertBroken(file().replace(""""version": 1""", """"version": 2"""))
    }

    @Test
    fun `refuses what is not a calendar`() {
        assertBroken("")
        assertBroken("<html>Not found</html>")
        assertBroken("[]")
        assertBroken("{}")
        assertBroken(file().dropLast(20))
    }

    @Test
    fun `refuses values of the wrong type`() {
        assertBroken(file().replace("2027,", "\"soon\","))
        assertBroken(file().replace("\"Formula 1\"", "null"))
        assertBroken(file().replace("\"Formula 1\"", "{}"))
        assertBroken(file().replace("\"Formula 1\"", "[]"))
    }

    @Test
    fun `refuses a wrong time, date, time zone or country`() {
        assertBroken(file(event(session(time = """"start": "2027-03-14 15:00""""))))
        assertBroken(file(event(session(time = """"date": "2027-02-30""""))))
        assertBroken(file().replace("Asia/Bahrain", "Asia/Nowhere"))
        assertBroken(file().replace("\"BH\"", "\"Bahrain\""))
    }

    @Test
    fun `refuses a session with both a start and a date, or with none`() {
        assertBroken(file(event(session(time = """"start": "2027-03-14T15:00:00Z", "date": "2027-03-14""""))))
        assertBroken(file(event(session(time = """"note": "none""""))))
    }

    @Test
    fun `refuses an impossible length`() {
        assertBroken(file().replace("\"minutes\": 120", "\"minutes\": 0"))
        assertBroken(file().replace("\"minutes\": 120", "\"minutes\": 100000"))
    }

    @Test
    fun `refuses the same id twice`() {
        assertBroken(file(event() + "," + event()))
        assertBroken(file(event(session() + "," + session())))
    }

    @Test
    fun `refuses an empty season and an empty weekend`() {
        assertBroken(file(events = ""))
        assertBroken(file(event(sessions = "")))
    }

    @Test
    fun `refuses files, lists and texts that are too big`() {
        assertBroken(file() + " ".repeat(1_000_000))
        assertBroken(file((1..101).joinToString { event(id = "race$it") }))
        assertBroken(file().replace("Formula 1", "F".repeat(201)))
    }

    private fun readRace(session: String) = reader.read(file(event(session))).events.single().sessions.single()

    private fun readStatus(status: String) = reader.read(file(event(status = status))).events.single().status

    private fun assertBroken(text: String) {
        assertThrows(BrokenCalendarFileException::class.java) { reader.read(text) }
    }

    private fun file(events: String = event()) = """
        {
          "version": 1, "series": "f1", "name": "Formula 1", "season": 2027,
          "updated": "2026-12-31T10:00:00Z",
          "events": [$events]
        }
    """.trimIndent()

    private fun event(sessions: String = session(), status: String? = null, id: String = "bahrain") = """
        {
          "id": "$id", "name": "Bahrain Grand Prix", "track": "Sakhir", "country": "BH",
          "zone": "Asia/Bahrain", ${status?.let { """"status": "$it",""" }.orEmpty()}
          "sessions": [$sessions]
        }
    """.trimIndent()

    private fun session(
        kind: String = "race",
        time: String = """"start": "2027-03-14T15:00:00Z"""",
        more: String = "",
    ) = """{ "id": "race", "name": "Race", "kind": "$kind", $time, "minutes": 120$more }"""
}
