package pl.charlie.repertuar.data

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CharlieParserTest {
    @Test fun `ticket poster matches the exact event date time and film without replacing room metadata`() {
        val parser = CharlieParser()
        val day = parser.parseDay(javaClass.getResource("/schedule-2026-10-30.html")!!.readText(charset("ISO-8859-2")),
            LocalDate.parse("2026-10-30"), 100L)
        val html = javaClass.getResource("/ticket-posters-2026-10-30.html")!!.readText()
        assertEquals("https://bilety.charlie.pl/MSI/ImageData.ashx?id=2980&mode=thumb",
            parser.ticketPosters(html, day)["1783855134"])
        assertTrue(parser.ticketPosters(html.replace("97086", "100000").replace("97087", "100001")
            .replace("97196", "100002").replace("97197", "100003"), day).isEmpty())
        assertTrue(parser.ticketPosters(html.replace("30 października 2026", "31 października 2026"), day).isEmpty())
        assertTrue(parser.ticketPosters(html.replace("bilety.charlie.pl/MSI/ImageData", "evil.example/MSI/ImageData"), day).isEmpty())
    }
    @Test fun `source thumbnail is retained as fallback when structured poster is broken`() {
        val html = javaClass.getResource("/schedule-2026-10-30.html")!!.readText(charset("ISO-8859-2"))
        val day = CharlieParser().parseDay(html, LocalDate.parse("2026-10-30"), 100L)
        assertEquals("https://www.charlie.pl/grafika/filmy/male/8434.jpg", day.films.single { it.id == "1783855134" }.thumbnailUrl)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrong date or generic homepage cannot overwrite a cached schedule`() {
        val html = javaClass.getResource("/schedule-2026-10-30.html")!!.readText(charset("ISO-8859-2"))
        CharlieParser().parseDay(html, LocalDate.parse("2026-10-31"), 100L)
    }

    @Test fun `foreign or insecure checkout is never accepted from source markup`() {
        val html = javaClass.getResource("/schedule-2026-10-30.html")!!.readText(charset("ISO-8859-2"))
            .replace("https://bilety.charlie.pl/", "https://bilety.charlie.pl.evil.example/")
        val day = CharlieParser().parseDay(html, LocalDate.parse("2026-10-30"), 100L)
        assertTrue(day.screenings.isNotEmpty())
        assertTrue(day.screenings.all { it.bookingUrl.isBlank() })
        assertEquals("", SourceLinks.booking("http://bilety.charlie.pl/MSI/"))
        assertEquals("", SourceLinks.booking("https://other@bilety.charlie.pl/MSI/"))
    }

    @Test fun `film description and credits are readable offline metadata`() {
        val html = javaClass.getResource("/film-1787938780.html")!!.readText(charset("ISO-8859-2"))
        val film = CharlieParser().parseDetails(html, Film("1787938780", "Czas, który nie nadszedł",
            "https://www.charlie.pl/index.php?i=film&id=1787938780"))
        assertEquals("Julia Rogowska", film.director)
        assertEquals(105, film.durationMinutes)
        assertTrue(film.description.startsWith("W świecie, w którym starzenie się"))
        assertTrue(film.description.contains("Sara i Oskar"))
        assertTrue(film.detailsFetched)
    }

    @Test fun `live cinema HTML associates each screening with its exact film room and checkout`() {
        val html = javaClass.getResource("/schedule-2026-10-30.html")!!.readText(charset("ISO-8859-2"))
        val day = CharlieParser().parseDay(html, LocalDate.parse("2026-10-30"), 100L)
        val lalka = day.films.single { it.title == "Lalka" }
        assertEquals("1783855134", lalka.id)
        assertEquals(162, lalka.durationMinutes)
        assertEquals("https://www.charlie.pl/grafika/filmy/plakaty/9/9067.jpg", lalka.posterUrl)
        assertEquals(4, day.screenings.count { it.filmId == lalka.id })
        val screenings = day.screenings.filter { it.filmId == lalka.id && it.room == "Studyjna" }
        assertEquals(listOf("13:45", "16:50"), screenings.map { it.time })
        assertTrue(screenings.all { it.room == "Studyjna" })
        assertTrue(screenings[0].bookingUrl.contains("event_id=97086&"))
        assertTrue(screenings[1].bookingUrl.contains("event_id=97087&"))
        assertTrue(day.films.any { it.title == "Pieśni lasu" })
    }

    @Test fun `screening labels include digital subtitles dubbing and other source badges`() {
        val html = javaClass.getResource("/schedule-2026-12-22.html")!!.readText(charset("ISO-8859-2"))
        val day = CharlieParser().parseDay(html, LocalDate.parse("2026-12-22"), 100L)
        val duneId = day.films.single { it.title == "Diuna: Część trzecia" }.id
        val duneScreenings = day.screenings.filter { it.filmId == duneId }
        assertEquals(2, duneScreenings.size)
        assertTrue(duneScreenings.all { it.labels == listOf("digital", "napisy") })
        assertEquals("digital · napisy", duneScreenings.first().version)

        val violettaId = day.films.single { it.title == "Violetta Villas" }.id
        val violettaScreenings = day.screenings.filter { it.filmId == violettaId }
        assertTrue(violettaScreenings.isNotEmpty())
        assertTrue(violettaScreenings.all { it.labels == listOf("digital") })

        val pikkuliId = day.films.single { it.title == "Pikkuli i Świąteczny Renifer" }.id
        val pikkuliScreenings = day.screenings.filter { it.filmId == pikkuliId }
        assertTrue(pikkuliScreenings.isNotEmpty())
        assertTrue(pikkuliScreenings.all { it.labels == listOf("dubbing") })

        val budapesztId = day.films.single { it.title == "Budapeszt 1957" }.id
        val budapesztScreenings = day.screenings.filter { it.filmId == budapesztId }
        assertTrue(budapesztScreenings.isNotEmpty())
        assertTrue(budapesztScreenings.all { it.labels == listOf("napisy") })

        val customHtml = html.replace("title=\"projekcja cyfrowa\"><b>digital</b>", "title=\"kopia 35mm\"><b>35mm</b>")
        val customDay = CharlieParser().parseDay(customHtml, LocalDate.parse("2026-12-22"), 100L)
        assertTrue(customDay.screenings.filter { it.filmId == violettaId }.all { it.labels == listOf("35mm") })
    }

    @Test fun `ticket poster matches original title from schedule when MSI lists original title`() {
        val parser = CharlieParser()
        val day = parser.parseDay(javaClass.getResource("/schedule-2026-12-22.html")!!.readText(charset("ISO-8859-2")),
            LocalDate.parse("2026-12-22"), 100L)
        val msiHtml = javaClass.getResource("/ticket-posters-2026-12-22.html")!!.readText()
        val budapeszt = day.films.single { it.title == "Budapeszt 1957" }
        val zeroAd = day.films.single { it.title == "Narodzenie Króla. Zero A.D." }
        val wicker = day.films.single { it.title == "Wiklinowy mąż" }
        val detektywi = day.films.single { it.title == "Mali detektywi i tajemniczy prezent" }

        assertEquals("Árva", budapeszt.originalTitle)
        assertEquals("Zero A.D.", zeroAd.originalTitle)
        assertEquals("Wicker", wicker.originalTitle)

        val posters = parser.ticketPosters(msiHtml, day)
        assertEquals("https://bilety.charlie.pl/MSI/ImageData.ashx?id=3170&mode=thumb", posters[budapeszt.id])
        assertEquals("https://bilety.charlie.pl/MSI/ImageData.ashx?id=3154&mode=thumb", posters[zeroAd.id])
        assertEquals("https://bilety.charlie.pl/MSI/ImageData.ashx?id=3174&mode=thumb", posters[wicker.id])
        assertNull(posters[detektywi.id])

        val mismatched = parser.ticketPosters(msiHtml.replace("&#193;rva", "Zupełnie inny film"), day)
        assertNull(mismatched[budapeszt.id])
    }

    @Test fun `special screening banner notes are extracted and formatted without affecting regular screenings`() {
        val html = javaClass.getResource("/schedule-2026-12-22.html")!!.readText(charset("ISO-8859-2"))
        val parser = CharlieParser()
        val day = parser.parseDay(html, LocalDate.parse("2026-12-22"), 100L)

        val sekretyId = day.films.single { it.title == "Sekrety i kłamstwa" }.id
        assertEquals("Pokaz specjalny!", day.screenings.single { it.filmId == sekretyId }.note)

        val pikkuliId = day.films.single { it.title == "Pikkuli i Świąteczny Renifer" }.id
        assertEquals("Charlie dla dzieci, bilet dla dziecka - 18 zł",
            day.screenings.first { it.filmId == pikkuliId && it.room == "Klubowa" }.note)

        val budapesztId = day.films.single { it.title == "Budapeszt 1957" }.id
        assertTrue(day.screenings.filter { it.filmId == budapesztId }.all { it.note.isEmpty() })

        val mixedCase = parser.parseDay(html.replace("POKAZ SPECJALNY!", "Kino z Dianą Dąbrowską"),
            LocalDate.parse("2026-12-22"), 100L)
        assertEquals("Kino z Dianą Dąbrowską", mixedCase.screenings.single { it.filmId == sekretyId }.note)
    }

    @Test fun `today schedule page without h1 heading is accepted while homepage and wrong date are rejected`() {
        val html = javaClass.getResource("/schedule-2027-01-01.html")!!.readText(charset("ISO-8859-2"))
        val parser = CharlieParser()
        val day = parser.parseDay(html, LocalDate.parse("2027-01-01"), 100L)
        assertEquals(26, day.screenings.size)
        assertTrue(day.films.any { it.title == "Violetta Villas" })

        val homepageHtml = html.replace(
            "<title>Repertuar 1 stycznia 2027 - Kino CHARLIE</title>",
            "<title>Kino CHARLIE w Łodzi, ul. Piotrkowska 203/205</title>",
        )
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseDay(homepageHtml, LocalDate.parse("2027-01-01"), 100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseDay(html, LocalDate.parse("2027-01-02"), 100L)
        }
    }
}
