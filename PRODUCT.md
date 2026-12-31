# Charlie — repertuar

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Kotlin and Jetpack Compose, explicitly selected by the user. Standalone installable APK.

## Users

Polish-speaking visitors of Kino Charlie in Łódź who want to quickly choose a screening on a phone.

## Product Purpose

Browse the cinema schedule quickly, including without a network connection after synchronization. Open the cinema's existing checkout for a selected screening.

## Operating Context

The public cinema website is https://www.charlie.pl/. It publishes per-day HTML schedules, ScreeningEvent structured data, posters, film details and individual ticket links. Checkout remains online.

The user also approves https://bilety.charlie.pl/MSI/mvc/pl as a supplemental information source when the main website is difficult to use. Verified observations and integration caveats are recorded in `docs/sources/bilety-charlie.md`; this approval does not mean a second catalog importer is already implemented.

## Capabilities and Constraints

- Native schedule browsing, date selection, film details, saved films and bottom navigation.
- Room name is a primary screening-choice attribute: display it visibly with the available times on the schedule and saved-film list, in film details and before opening checkout. Equal times in different rooms remain distinct choices.
- Screening labels published by the cinema (such as `digital`, `napisy`, `dubbing`) and special-screening banners (such as `Pokaz specjalny!`, `Charlie dla dzieci`, or curated guest cycles) appear with each screening across the schedule, saved films, film details and checkout sheet without altering the monochrome/OLED design language.
- The screening sheet opens a prefilled event editor for the selected screening, preferring Google Calendar. Film and screening details come from the local catalog. The user confirms the save in the calendar app.
- Quiet background synchronization and local persistence, fetching up to 14 days ahead where the cinema publishes screenings.
- Uniform poster presentation using the main cinema poster, then a ticketing-system image matched by exact event, date, time and Polish or original title. Do not enlarge tiny legacy thumbnails. No third-party API credentials.
- Filmweb link should identify whether it opens search rather than a verified film page.
- Quiet app-update checks against the public GitHub release channel, at most daily while the app is used, plus manual checking, a dismissible update prompt dialog when a newer release is found, and an explicit APK download action. APK downloads stay inside the app with progress, cancellation and a durable verified result; Android handles installation with user confirmation and a one-time install-source permission.
- No account, custom backend or payment processing in this app.
- Independent, noncommercial hobby project: free to use, without advertising or user fees. The author is not affiliated with the cinema; do not imply endorsement, authorization or representation.
- Original code and documentation use the MIT license, including permission for downstream commercial use. The project's noncommercial operation is not an added license restriction. Cinema branding and source materials are outside this grant; see LICENSE and NOTICE.md.
- Pure black ordinary text in light mode; pure white text and true-black neutral OLED surfaces in dark mode, with readable selected controls, the positive logo plaque, and an explicit theme preference (System, Light, Dark OLED) in Kino.
- Android 8+ is the implemented minimum; phone is the primary target, with adaptive tablet navigation.

## Evidence on Hand

Public HTML captured on 2026-10-30 and 2026-12-22 is retained in `app/src/test/resources/schedule-2026-10-30.html`, `app/src/test/resources/schedule-2026-12-22.html` and `app/src/test/resources/film-1787938780.html`. Release verification is recorded in `docs/QA.md`; documentation navigation and maintenance are in `docs/README.md`.

## Product Principles

- Show cached content immediately. On first use, prepare today behind a brief welcome surface, then continue future days in the background without an artificial delay.
- Preserve useful local data when network refresh fails.
- Never invent screenings, availability or ticket prices.
- Keep choosing a screening separate from the online payment flow.
- Test import, offline persistence and real UI interactions (confirmed by user).
