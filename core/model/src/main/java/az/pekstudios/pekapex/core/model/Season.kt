package az.pekstudios.pekapex.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** All race weekends of one series in one year. */
data class Season(
    val seriesId: String,
    val seriesName: String,
    val year: Int,
    val updatedAt: Instant,
    val events: List<RaceEvent>,
)

/** One race weekend, or one rally. */
data class RaceEvent(
    val id: String,
    val name: String,
    val track: String,
    val countryCode: String,
    /** The time zone of the track. */
    val zone: ZoneId,
    val status: EventStatus,
    val sessions: List<Session>,
) {
    /**
     * The moment to count down to or to remind of. Null when there is none: the
     * time is not known yet, or the session does not take place as planned.
     */
    fun startOf(session: Session): Instant? = when {
        status != EventStatus.PLANNED || session.isCancelled -> null
        else -> (session.start as? SessionStart.At)?.instant
    }
}

enum class EventStatus {
    PLANNED,

    /** It will be later, but the new date is not known. */
    POSTPONED,
    CANCELLED,
}

data class Session(
    val id: String,
    val name: String,
    val kind: SessionKind,
    val start: SessionStart,
    /** The planned length. The real one could tell how the race went. */
    val length: Duration,
    val isCancelled: Boolean = false,
    /** The old start, if the session was moved. */
    val movedFrom: Instant? = null,
)

enum class SessionKind {
    PRACTICE,
    QUALIFYING,
    SPRINT,
    RACE,
    OTHER,
}

sealed interface SessionStart {
    data class At(val instant: Instant) : SessionStart

    /** Only the day at the track is known, so there is nothing to count down to. */
    data class OnDay(val date: LocalDate) : SessionStart
}
