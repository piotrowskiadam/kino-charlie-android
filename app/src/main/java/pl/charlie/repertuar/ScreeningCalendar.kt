package pl.charlie.repertuar

import android.content.Intent
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import pl.charlie.repertuar.data.Film
import pl.charlie.repertuar.data.Screening
import pl.charlie.repertuar.data.SourceLinks
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

private val ReleaseYear = Regex("""\b(?:18|19|20)\d{2}\b""")
private val CinemaZone = ZoneId.of("Europe/Warsaw")
internal const val CinemaLocation = "Kino Charlie, ul. Piotrkowska 203/205, 90-451 Łódź"

internal fun screeningCalendarIntent(film: Film, screening: Screening): Intent? {
    val time = try {
        LocalTime.parse(screening.time)
    } catch (_: DateTimeParseException) {
        return null
    }
    val start = screening.date.atTime(time).atZone(CinemaZone).toInstant()
    val year = ReleaseYear.findAll(film.production).lastOrNull()?.value
    val filmTitle = if (year == null) film.title else "${film.title} ($year)"
    val features = (listOf(screening.note.trim()) + screening.labels).filter { it.isNotBlank() }.distinct()
    val title = (listOf(filmTitle) + features).joinToString(" · ")
    val bookingUrl = SourceLinks.booking(screening.bookingUrl)
    val description = buildList {
        if (screening.room.isNotBlank()) add("Sala ${screening.room}")
        if (features.isNotEmpty()) add("Informacje o pokazie: ${features.joinToString(" · ")}")
        if (bookingUrl.isNotEmpty()) add("Kup bilety:\n$bookingUrl")
        if (film.description.isNotBlank()) add(film.description.trim())
    }.joinToString("\n\n")

    return Intent(Intent.ACTION_INSERT, Events.CONTENT_URI).apply {
        putExtra(Events.TITLE, title)
        putExtra(Events.EVENT_LOCATION, CinemaLocation)
        putExtra(Events.DESCRIPTION, description)
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start.toEpochMilli())
        if (film.durationMinutes > 0) {
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start.plusSeconds(film.durationMinutes * 60L).toEpochMilli())
        }
    }
}
