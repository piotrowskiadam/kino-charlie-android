package pl.charlie.repertuar.ui

import android.content.Intent
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import pl.charlie.repertuar.StartupPhase
import pl.charlie.repertuar.screeningCalendarIntent
import pl.charlie.repertuar.data.*
import pl.charlie.repertuar.updates.*
import java.time.LocalDate
import java.time.Instant

class CharlieInteractionsTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.parse("2026-10-30")
    private val film = Film("one", "Lalka", "https://www.charlie.pl/", genre = "dramat", durationMinutes = 162)
    private val second = Film("two", "Pieśni lasu", "https://www.charlie.pl/", genre = "dokumentalny")

    @Test fun readyApkRemainsInstallableOfflineWhenLatestVersionAdvances() {
        val ready = AppRelease(AppVersion.parse("0.1.8"), 300L, "a".repeat(64))
        val newer = AppRelease(AppVersion.parse("0.1.9"), 400L, "b".repeat(64))
        var installed = false
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, false, {}, {}, {}, {}, today,
                updates = AppUpdateUi(UpdateState(newer),
                    transfer = ApkDownloadState(ready, DownloadPhase.Ready, 300L), install = { installed = true },
                    dismissedVersion = "0.1.9"))
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Zainstaluj aktualizację").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(installed) }
        compose.onNodeWithText("Pobierz nowszą wersję 0.1.9").performScrollTo().assertIsNotEnabled()
    }

    @Test fun cancelledNativeDownloadCanBeRetriedInsideCinemaTab() {
        val release = AppRelease(AppVersion.parse("0.1.9"), 300L, "a".repeat(64))
        val transfer = mutableStateOf(ApkDownloadState(release, DownloadPhase.Downloading, 75L))
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, true, {}, {}, {}, {}, today,
                updates = AppUpdateUi(UpdateState(release), transfer = transfer.value,
                    cancel = { transfer.value = ApkDownloadState(release, DownloadPhase.Failed, error = "Anulowano pobieranie.") },
                    download = { transfer.value = ApkDownloadState(it, DownloadPhase.Downloading) }))
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Anuluj pobieranie").performScrollTo().performClick()
        compose.onNodeWithText("Anulowano pobieranie.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pobierz ponownie").performScrollTo().performClick()
        compose.onNodeWithText("Pobieranie aktualizacji… 0%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sprawdź aktualizacje").performScrollTo().assertIsNotEnabled()
    }

    @Test fun nativeDownloadShowsProgressAndReadyApkCanInstallOfflineWithoutOpeningBrowser() {
        val release = AppRelease(AppVersion.parse("0.1.9"), 300L, "a".repeat(64))
        val transfer = mutableStateOf(ApkDownloadState())
        val online = mutableStateOf(true)
        var installed = false
        var opened = false
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, online.value, {}, {}, {}, { opened = true }, today,
                updates = AppUpdateUi(UpdateState(release),
                    download = { transfer.value = ApkDownloadState(it, DownloadPhase.Downloading, 75L) },
                    transfer = transfer.value, install = { installed = true }, dismissedVersion = "0.1.9"))
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Pobierz aktualizację").performScrollTo().performClick()
        compose.onNodeWithText("Pobieranie aktualizacji… 25%").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pobierz aktualizację").assertDoesNotExist()
        compose.runOnIdle {
            transfer.value = ApkDownloadState(release, DownloadPhase.Ready, 300L)
            online.value = false
        }
        compose.onNodeWithText("Zainstaluj aktualizację").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(installed); assertFalse(opened) }
    }

    @Test fun filmwebSearchIncludesEncodedPolishTitleInCurrentQueryParameter() {
        var opened = ""
        val title = "Zażółć & ja?"
        val item = film.copy(title = title)
        val library = Library(films = mapOf(item.id to item), days = mapOf(today to ScheduleDay(
            today, listOf(item), listOf(Screening(item.id, today, "13:45", "Studyjna")), 1_000L)))
        compose.setContent { CharlieTheme {
            CharlieApp(library, false, null, true, {}, {}, {}, { opened = it }, today)
        } }
        compose.onNodeWithTag("film-${item.id}").performClick()
        compose.onNodeWithText("Szukaj w Filmweb").performScrollTo().performClick()
        compose.runOnIdle {
            val uri = android.net.Uri.parse(opened)
            assertEquals("www.filmweb.pl", uri.host)
            assertEquals(title, uri.getQueryParameter("query"))
            assertNull(uri.getQueryParameter("q"))
        }
    }

    @Test fun cinemaTabOffersTheNewVersionAndDownloadKeepsScheduleAvailable() {
        var downloaded: AppRelease? = null
        val library = Library(films = mapOf("one" to film), days = mapOf(today to ScheduleDay(
            today, listOf(film), listOf(Screening("one", today, "13:45", "Studyjna")), 1_000L)))
        compose.setContent { CharlieTheme {
            CharlieApp(library, false, null, true, {}, {}, {}, {}, today,
                updates = AppUpdateUi(UpdateState(AppRelease(AppVersion.parse("0.1.9")), 1_000L),
                    download = { downloaded = it }, dismissedVersion = "0.1.9"))
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Dostępna wersja 0.1.9").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pobierz aktualizację").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("https://github.com/piotrowskiadam/kino-charlie-android/releases/download/v0.1.9/Charlie-MVP-0.1.9.apk",
                downloaded?.downloadUrl)
        }
        compose.onNodeWithTag("tab-schedule").performClick()
        compose.onNodeWithTag("film-one").assertExists()
    }

    @Test fun knownUpdateRemainsVisibleOfflineWithoutAllowingDownloadOrChecking() {
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, false, {}, {}, {}, {}, today,
                updates = AppUpdateUi(UpdateState(AppRelease(AppVersion.parse("0.1.9")), 1_000L),
                    dismissedVersion = "0.1.9"))
        } }
        compose.onNodeWithContentDescription("Dostępna aktualizacja aplikacji", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Dostępna wersja 0.1.9").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pobierz aktualizację").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Sprawdź aktualizacje").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Połącz się z internetem, aby sprawdzić lub pobrać aktualizację.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun manualUpdateCheckShowsProgressThenReportsNoNewerVersion() {
        val state = mutableStateOf(UpdateState(error = "Nie udało się sprawdzić aktualizacji."))
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, true, {}, {}, {}, {}, today,
                updates = AppUpdateUi(state.value, check = { state.value = UpdateState(checking = true) }))
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithText("Sprawdź aktualizacje").performScrollTo().performClick()
        compose.onNodeWithText("Sprawdzamy aktualizacje…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sprawdź aktualizacje").assertIsNotEnabled()
        compose.runOnIdle { state.value = UpdateState(checkedAt = 1_000L) }
        compose.onNodeWithText("Masz aktualną wersję aplikacji.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pobierz aktualizację").assertDoesNotExist()
    }

    @Test fun firstLaunchReleasesTodayWhileFutureDaysAreStillPreparing() {
        val library = mutableStateOf(Library())
        compose.setContent {
            CharlieTheme {
                CharlieApp(library.value, true, null, true, {}, {}, {}, {}, today, StartupPhase.Preparing)
            }
        }
        compose.onNodeWithTag("startup-welcome").assertIsDisplayed()
        compose.onNodeWithTag("tab-schedule").assertDoesNotExist()
        compose.runOnIdle {
            library.value = Library(films = mapOf("one" to film), days = mapOf(today to ScheduleDay(
                today, listOf(film), listOf(Screening("one", today, "13:45", "Studyjna")), 1_000L)))
        }
        compose.onNodeWithTag("startup-welcome").assertDoesNotExist()
        compose.onNodeWithTag("film-one").assertExists()
        compose.onNodeWithTag("room-one-Studyjna", useUnmergedTree = true).assertTextEquals("Sala Studyjna")
        compose.onNodeWithTag("date-$today").assertIsSelected()
        compose.onNodeWithTag("date-${today.plusDays(1)}").performClick()
        compose.onNodeWithText("Pobieramy repertuar").performScrollTo().assertIsDisplayed()
    }

    @Test fun firstUseOfflineExplainsConnectionAndRetryRestartsPreparation() {
        val phase = mutableStateOf(StartupPhase.Failed)
        val online = mutableStateOf(false)
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, online.value, { phase.value = StartupPhase.Preparing }, {}, {}, {}, today, phase.value)
        } }
        compose.onNodeWithText("Na pierwszy repertuar potrzebujesz internetu.", substring = true).assertIsDisplayed()
        compose.runOnIdle { online.value = true }
        compose.onNodeWithText("Spróbuj ponownie").performClick()
        compose.onNodeWithText("Przygotowujemy Twój repertuar…").assertIsDisplayed()
        compose.onNodeWithText("Spróbuj ponownie").assertDoesNotExist()
    }

    @Test fun aValidEmptyTodayExitsWelcomeAndExplainsThatThereAreNoScreenings() {
        val library = Library(days = mapOf(today to ScheduleDay(today, emptyList(), emptyList(), 1_000L)))
        compose.setContent { CharlieTheme {
            CharlieApp(library, false, null, true, {}, {}, {}, {}, today, StartupPhase.Preparing)
        } }
        compose.onNodeWithTag("startup-welcome").assertDoesNotExist()
        compose.onNodeWithText("Jeszcze bez seansów").performScrollTo().assertIsDisplayed()
    }

    @Test fun localCacheIsCheckedBeforeWelcomeAndCachedOfflineLaunchGoesStraightToProgram() {
        val phase = mutableStateOf(StartupPhase.CheckingCache)
        val library = mutableStateOf(Library())
        compose.setContent { CharlieTheme {
            CharlieApp(library.value, false, null, false, {}, {}, {}, {}, today, phase.value)
        } }
        compose.onNodeWithTag("startup-cache").assertIsDisplayed()
        compose.onNodeWithTag("startup-welcome").assertDoesNotExist()
        compose.runOnIdle {
            library.value = Library(films = mapOf("one" to film), days = mapOf(today to ScheduleDay(
                today, listOf(film), listOf(Screening("one", today, "13:45", "Studyjna")), 1_000L)))
            phase.value = StartupPhase.Ready
        }
        compose.onNodeWithTag("startup-welcome").assertDoesNotExist()
        compose.onNodeWithTag("film-one").assertExists()
        compose.onNodeWithContentDescription("Kino-Galeria Charlie").assertIsDisplayed()
    }

    private fun launch(online: Boolean = false, onBook: (Screening) -> Unit = {}, todayState: State<LocalDate>? = null,
        multipleRooms: Boolean = false) {
        compose.setContent {
            var library by remember { mutableStateOf(Library(
                days = mapOf(today to ScheduleDay(today, listOf(film, second), listOf(
                    Screening("one", today, "13:45", "Studyjna", "https://bilety.charlie.pl/MSI/?event_id=1"),
                    Screening("two", today, "16:20", "Kameralna")) + if (multipleRooms) listOf(
                    Screening("one", today, "14:45", "Studyjna"),
                    Screening("one", today, "15:45", "Studyjna"),
                    Screening("one", today, "16:45", "Studyjna"),
                    Screening("one", today, "13:45", "Kameralna", "https://bilety.charlie.pl/MSI/?event_id=3")) else emptyList(), 1_000L),
                    today.plusDays(1) to ScheduleDay(today.plusDays(1), listOf(second), listOf(
                        Screening("two", today.plusDays(1), "17:00", "Kameralna")), 1_000L)),
                films = mapOf("one" to film, "two" to second))) }
            CharlieTheme {
                CharlieApp(library, false, null, online, {}, { id -> library = library.copy(
                    savedIds = if (id in library.savedIds) library.savedIds - id else library.savedIds + id)
                }, onBook, {}, todayState?.value ?: today)
            }
        }
    }

    @Test fun dateAndSearchFilterTheCachedSchedule() {
        launch()
        compose.onNodeWithTag("film-one").assertExists()
        compose.onNodeWithTag("date-${today.plusDays(1)}").performClick()
        compose.onNodeWithTag("film-one").assertDoesNotExist()
        compose.onNodeWithTag("film-two").assertExists()
        compose.onNodeWithTag("search").performTextInput("PIESNI")
        compose.onNodeWithTag("film-two").assertExists()
        compose.onNodeWithTag("search").performTextReplacement("nieistniejący")
        compose.onNodeWithText("Nie znaleziono filmu").assertIsDisplayed()
    }

    @Test fun filmCanBeSavedFromDetailsAndFoundInSavedTabOffline() {
        launch()
        compose.onNodeWithTag("film-one").performClick()
        compose.onNodeWithContentDescription("Zapisz film").performClick()
        compose.onNodeWithContentDescription("Wróć do repertuaru").performClick()
        compose.onNodeWithTag("tab-saved").performClick()
        compose.onNodeWithTag("film-one").assertExists()
        compose.onNodeWithTag("film-two").assertDoesNotExist()
    }

    @Test fun screeningSelectionShowsExactRoomAndExplainsOnlineCheckout() {
        launch()
        compose.onNodeWithTag("screening-${today}|13:45|one|Studyjna").performClick()
        compose.onNodeWithTag("selected-room").assertTextEquals("Sala Studyjna").assertIsDisplayed()
        compose.onNodeWithText("Do zakupu biletu potrzebujesz internetu.").assertIsDisplayed()
        compose.onNodeWithText("Przejdź do kasy kina").assertIsNotEnabled()
    }

    @Test fun onlineCheckoutReceivesTheSelectedScreeningsExactSourceUrl() {
        var selected: Screening? = null
        launch(online = true, onBook = { selected = it })
        compose.onNodeWithTag("screening-${today}|13:45|one|Studyjna").performClick()
        compose.onNodeWithText("Przejdź do kasy kina").performClick()
        compose.runOnIdle { assertEquals("https://bilety.charlie.pl/MSI/?event_id=1", selected?.bookingUrl) }
    }

    @Test fun calendarButtonIncludesTheSelectedRoomsTicketLinkEvenOffline() {
        val item = film.copy(production = "Polska 2025", description = "Autorski opis filmu.")
        val otherRoom = Screening(item.id, today, "13:45", "Studyjna",
            bookingUrl = "https://bilety.charlie.pl/MSI/?event_id=1", version = "napisy")
        val ticketLink = "https://bilety.charlie.pl/MSI/?event_id=2"
        val selected = otherRoom.copy(room = "Klubowa", version = "digital · dubbing",
            bookingUrl = ticketLink, note = "Pokaz specjalny z udziałem gości")
        val library = Library(films = mapOf(item.id to item), days = mapOf(today to ScheduleDay(
            today, listOf(item), listOf(otherRoom, selected), 1_000L)))
        var editor: Intent? = null
        compose.setContent { CharlieTheme(dark = true) {
            CharlieApp(library, false, null, false, {}, {}, { fail("Calendar action opened checkout") }, {}, today,
                onAddToCalendar = { film, screening ->
                    editor = screeningCalendarIntent(film, screening)
                    null
                })
        } }
        compose.onNodeWithTag("screening-${selected.key}").performScrollTo().performClick()
        compose.onNodeWithText("Dodaj do kalendarza").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            val intent = checkNotNull(editor)
            assertEquals(Intent.ACTION_INSERT, intent.action)
            assertEquals(Events.CONTENT_URI, intent.data)
            assertEquals("Lalka (2025) · Pokaz specjalny z udziałem gości · digital · dubbing",
                intent.getStringExtra(Events.TITLE))
            assertEquals("Kino Charlie, ul. Piotrkowska 203/205, 90-451 Łódź", intent.getStringExtra(Events.EVENT_LOCATION))
            assertEquals("Sala Klubowa\n\nInformacje o pokazie: Pokaz specjalny z udziałem gości · digital · dubbing" +
                "\n\nKup bilety:\n$ticketLink\n\nAutorski opis filmu.",
                intent.getStringExtra(Events.DESCRIPTION))
            assertEquals(Instant.parse("2026-10-30T12:45:00Z").toEpochMilli(),
                intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1))
            assertEquals(Instant.parse("2026-10-30T15:27:00Z").toEpochMilli(),
                intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1))
        }
    }

    @Test fun calendarDraftOmitsMissingDetailsAndInvalidTicketLinks() {
        val screening = Screening(second.id, today, "15:00", "Zielona")
        for (link in listOf("", "https://example.com/tickets")) {
            val intent = checkNotNull(screeningCalendarIntent(second, screening.copy(bookingUrl = link)))
            assertEquals(second.title, intent.getStringExtra(Events.TITLE))
            assertEquals("Sala Zielona", intent.getStringExtra(Events.DESCRIPTION))
            assertFalse(intent.hasExtra(CalendarContract.EXTRA_EVENT_END_TIME))
        }
    }

    @Test fun changingCinemaDateAfterMidnightUpdatesTheSelectedDay() {
        val currentDay = mutableStateOf(today)
        launch(todayState = currentDay)
        compose.onNodeWithTag("film-one").assertExists()
        compose.runOnIdle { currentDay.value = today.plusDays(1) }
        compose.onNodeWithTag("date-${today.plusDays(1)}").assertIsSelected()
        compose.onNodeWithTag("film-one").assertDoesNotExist()
        compose.onNodeWithTag("film-two").assertExists()
    }

    @Test fun unfetchedDateDoesNotClaimAnotherDaysSavedTimestamp() {
        launch(online = true)
        compose.onNodeWithTag("date-${today.plusDays(2)}").performClick()
        compose.onAllNodesWithText("Ten dzień czeka na pobranie").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Zapisano", substring = true).assertDoesNotExist()
    }

    @Test fun roomNamesAreVisibleBeforeSelectingTimeOnScheduleAndSavedFilms() {
        launch(multipleRooms = true)
        compose.onNodeWithTag("room-one-Studyjna", useUnmergedTree = true).performScrollTo().assertTextEquals("Sala Studyjna")
        compose.onNodeWithTag("room-one-Kameralna", useUnmergedTree = true).performScrollTo().assertTextEquals("Sala Kameralna")
        compose.onNodeWithText("Lalka", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithTag("film-details").performScrollToNode(hasText("Sala Kameralna"))
        compose.onNodeWithText("Sala Kameralna").assertIsDisplayed()
        compose.onNodeWithContentDescription("Zapisz film").performClick()
        compose.onNodeWithContentDescription("Wróć do repertuaru").performClick()
        compose.onNodeWithTag("tab-saved").performClick()
        compose.onNodeWithTag("room-one-Studyjna", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("room-one-Kameralna", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test fun identicalTimesInDifferentRoomsKeepTheSelectedRoomAndCheckoutUrl() {
        var selected: Screening? = null
        launch(online = true, onBook = { selected = it }, multipleRooms = true)
        compose.onNodeWithTag("screening-${today}|13:45|one|Kameralna").performScrollTo().performClick()
        compose.onNodeWithTag("selected-room").assertTextEquals("Sala Kameralna").assertIsDisplayed()
        compose.onNodeWithText("Przejdź do kasy kina").performClick()
        compose.runOnIdle {
            assertEquals("Kameralna", selected?.room)
            assertEquals("https://bilety.charlie.pl/MSI/?event_id=3", selected?.bookingUrl)
        }
    }

    @Test fun screeningLabelsAreVisibleOnScheduleDetailsAndCheckoutSheet() {
        val labeled = listOf(
            Screening("one", today, "16:50", "Studyjna", "https://bilety.charlie.pl/MSI/?event_id=1", "digital · napisy"),
            Screening("one", today, "19:45", "Studyjna", "https://bilety.charlie.pl/MSI/?event_id=2", "digital · napisy"),
            Screening("two", today, "14:00", "Klubowa", version = "dubbing"),
            Screening("two", today, "18:00", "Klubowa", version = "digital · napisy"),
        )
        val library = Library(
            days = mapOf(today to ScheduleDay(today, listOf(film, second), labeled, 1_000L)),
            films = mapOf("one" to film, "two" to second),
        )
        compose.setContent { CharlieTheme {
            CharlieApp(library, false, null, true, {}, {}, {}, {}, today)
        } }
        compose.onNodeWithTag("labels-one-Studyjna", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("digital", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("napisy", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("screening-$today|16:50|one|Studyjna")
            .assertContentDescriptionEquals("16:50, sala Studyjna, digital, napisy")

        compose.onNodeWithTag("labels-two-Klubowa", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("screening-$today|14:00|two|Klubowa").performScrollTo()
            .assertContentDescriptionEquals("14:00, sala Klubowa, dubbing")
        compose.onNodeWithTag("screening-$today|18:00|two|Klubowa").performScrollTo()
            .assertContentDescriptionEquals("18:00, sala Klubowa, digital, napisy")

        compose.onNodeWithTag("screening-$today|16:50|one|Studyjna").performScrollTo().performClick()
        compose.onNodeWithTag("selected-labels", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Wróć do przeglądania").performClick()

        compose.onNodeWithTag("film-one").performScrollTo().performClick()
        compose.onNodeWithTag("film-details").performScrollToNode(hasTestTag("detail-labels-$today|16:50|one|Studyjna"))
        compose.onNodeWithTag("detail-labels-$today|16:50|one|Studyjna", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun themeSelectorSwitchesBetweenSystemLightAndOledDark() {
        val selectedTheme = mutableStateOf(ThemePreference.System)
        compose.setContent { CharlieTheme(dark = selectedTheme.value == ThemePreference.Dark) {
            CharlieApp(Library(), false, null, true, {}, {}, {}, {}, today,
                theme = selectedTheme.value, onThemeChange = { selectedTheme.value = it })
        } }
        compose.onNodeWithTag("tab-cinema").performClick()
        compose.onNodeWithTag("theme-system").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("theme-dark").performScrollTo().performClick()
        compose.onNodeWithTag("theme-dark").assertIsSelected()
        compose.runOnIdle { assertEquals(ThemePreference.Dark, selectedTheme.value) }
    }

    @Test fun updateDialogCanBeDismissedOrStartDownload() {
        val release = AppRelease(AppVersion.parse("0.2.0"), 300L, "a".repeat(64))
        val dismissed = mutableStateOf<String?>(null)
        var downloaded: AppRelease? = null
        compose.setContent { CharlieTheme {
            CharlieApp(Library(), false, null, true, {}, {}, {}, {}, today,
                updates = AppUpdateUi(UpdateState(release, 1_000L),
                    download = { downloaded = it },
                    dismissedVersion = dismissed.value,
                    dismissPrompt = { dismissed.value = it }))
        } }
        compose.onNodeWithTag("update-dialog").assertIsDisplayed()
        compose.onNodeWithText("Później").performClick()
        compose.onNodeWithTag("update-dialog").assertDoesNotExist()
        compose.runOnIdle { dismissed.value = null }
        compose.onNodeWithTag("update-dialog").assertIsDisplayed()
        compose.onNodeWithText("Pobierz").performClick()
        compose.runOnIdle { assertEquals(release, downloaded) }
    }

    @Test fun specialScreeningCalloutShowsOnScheduleDetailsAndCheckoutSheet() {
        val special = Screening("one", today, "19:00", "Studyjna",
            "https://bilety.charlie.pl/MSI/?event_id=1", "digital · napisy", "Kino z Dianą Dąbrowską")
        val library = Library(
            days = mapOf(today to ScheduleDay(today, listOf(film), listOf(special), 1_000L)),
            films = mapOf("one" to film),
        )
        compose.setContent { CharlieTheme {
            CharlieApp(library, false, null, true, {}, {}, {}, {}, today)
        } }
        compose.onNodeWithTag("note-one", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kino z Dianą Dąbrowską", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("screening-$today|19:00|one|Studyjna")
            .assertContentDescriptionEquals("19:00, sala Studyjna, Kino z Dianą Dąbrowską, digital, napisy")

        compose.onNodeWithTag("screening-$today|19:00|one|Studyjna").performClick()
        compose.onNodeWithTag("selected-note", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Wróć do przeglądania").performClick()

        compose.onNodeWithTag("film-one").performScrollTo().performClick()
        compose.onNodeWithTag("film-details").performScrollToNode(hasTestTag("detail-note-$today|19:00|one|Studyjna"))
        compose.onNodeWithTag("detail-note-$today|19:00|one|Studyjna", useUnmergedTree = true).assertIsDisplayed()
    }
}
