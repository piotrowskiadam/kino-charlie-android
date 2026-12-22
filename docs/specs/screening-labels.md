# Etykiety seansów

Użytkownik zgłosił potrzebę widoczności etykiet publikowanych przez kino przy konkretnych seansach (np. `digital`, `napisy`, `dubbing`, `lektor` i innych znaczników ze strony).

## Kryteria akceptacji

1. Parser odczytuje wszystkie etykiety seansu opublikowane w komórce filmu jako elementy `span[title]` (biorąc widoczny tekst znacznika z zapasowym odczytem atrybutu `title`), bez ograniczania się wyłącznie do wersji językowej.
2. Etykiety są wyświetlane spójnie z systemem wizualnym aplikacji: monochromatyczny tekst na neutralnym tle (`surfaceContainerLow` z obrysem `outlineVariant`, promień `6dp`, styl `labelMedium`), bez jaskrawych kolorów ze starej strony WWW.
3. Na liście repertuaru i zapisanych filmów etykiety wspólne dla wszystkich seansów w danej sali pojawiają się bezpośrednio pod nazwą sali, nad przyciskami godzin. Jeśli seanse w tej samej sali różnią się etykietami, każdy przycisk godziny pokazuje własne etykiety poniżej godziny.
4. Szczegóły filmu oraz arkusz wyboru przed zakupem pokazują etykiety konkretnego seansu tym samym komponentem.
5. Czytnik ekranu otrzymuje etykiety w opisie dostępności przycisku godziny (np. `16:50, sala Studyjna, digital, napisy`).
6. Etykiety zapisują się w istniejącym polu `Screening.version` w formacie cache JSON v1 (rozdzielone ` · `), więc starszy cache i zapisane filmy pozostają zgodne bez migracji. Aplikacja nie dopisuje etykiet, których brak w źródle.
