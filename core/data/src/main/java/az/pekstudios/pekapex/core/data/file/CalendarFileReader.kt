package az.pekstudios.pekapex.core.data.file

import az.pekstudios.pekapex.core.model.EventStatus
import az.pekstudios.pekapex.core.model.RaceEvent
import az.pekstudios.pekapex.core.model.Season
import az.pekstudios.pekapex.core.model.Session
import az.pekstudios.pekapex.core.model.SessionKind
import az.pekstudios.pekapex.core.model.SessionStart
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads the calendar file of one series. It takes the whole file or nothing: a
 * calendar with a silently missing race is worse than an old one.
 */
class CalendarFileReader {

    fun read(text: String): Season {
        ensure(text.length <= MAX_LENGTH) { "The file is too big" }
        return try {
            JsonParser.parseString(text).toObject().toSeason()
        } catch (e: JsonParseException) {
            throw BrokenCalendarFileException("Not a JSON file", e)
        } catch (e: DateTimeException) {
            throw BrokenCalendarFileException("A wrong date, time or time zone", e)
        }
    }

    private fun JsonObject.toSeason(): Season {
        val version = int("version")
        ensure(version == VERSION) { "Version $version of the file is not known" }

        val events = objects("events", MAX_EVENTS).map { it.toEvent() }
        ensureUnique(events.map { it.id })
        return Season(
            seriesId = text("series"),
            seriesName = text("name"),
            year = int("season"),
            updatedAt = Instant.parse(text("updated")),
            events = events,
        )
    }

    private fun JsonObject.toEvent(): RaceEvent {
        val sessions = objects("sessions", MAX_SESSIONS).map { it.toSession() }
        ensureUnique(sessions.map { it.id })
        val country = text("country")
        ensure(COUNTRY.matches(country)) { "$country is not a country code" }
        return RaceEvent(
            id = text("id"),
            name = text("name"),
            track = text("track"),
            countryCode = country,
            zone = ZoneId.of(text("zone")),
            status = when (val status = optionalText("status")) {
                null -> EventStatus.PLANNED
                "postponed" -> EventStatus.POSTPONED
                "cancelled" -> EventStatus.CANCELLED
                else -> broken("Status $status is not known")
            },
            sessions = sessions,
        )
    }

    private fun JsonObject.toSession(): Session {
        val minutes = int("minutes")
        ensure(minutes in 1..MAX_MINUTES) { "$minutes minutes is not a possible length" }
        return Session(
            id = text("id"),
            name = text("name"),
            kind = kind(text("kind")),
            start = start(),
            length = Duration.ofMinutes(minutes.toLong()),
            isCancelled = when (val status = optionalText("status")) {
                null -> false
                "cancelled" -> true
                else -> broken("Status $status is not known")
            },
            movedFrom = optionalText("movedFrom")?.let(Instant::parse),
        )
    }

    /** Either `start`, the exact moment, or `date`, when the time is not known yet. */
    private fun JsonObject.start(): SessionStart {
        val start = optionalText("start")
        val date = optionalText("date")
        ensure((start == null) != (date == null)) { "A session needs either a start or a date" }
        return if (start != null) {
            SessionStart.At(Instant.parse(start))
        } else {
            SessionStart.OnDay(LocalDate.parse(date))
        }
    }

    /** A new kind may come before the app knows it. The session is still worth showing. */
    private fun kind(name: String) = when (name) {
        "practice" -> SessionKind.PRACTICE
        "qualifying" -> SessionKind.QUALIFYING
        "sprint" -> SessionKind.SPRINT
        "race" -> SessionKind.RACE
        else -> SessionKind.OTHER
    }

    private fun ensureUnique(ids: List<String>) = ensure(ids.toSet().size == ids.size) { "The same id is there twice" }

    private companion object {
        const val VERSION = 1
        const val MAX_LENGTH = 1_000_000
        const val MAX_EVENTS = 100
        const val MAX_SESSIONS = 100

        /** Five days, longer than any race or rally. */
        const val MAX_MINUTES = 5 * 24 * 60
        val COUNTRY = Regex("[A-Z]{2}")
    }
}
