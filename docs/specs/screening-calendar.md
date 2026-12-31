# Seans w kalendarzu

- Panel wybranego seansu zawiera pod akcją kasy przycisk „Dodaj do kalendarza” z błękitnym obrysem i ikoną kalendarza. Przycisk działa z zapisanym repertuarem offline i przy seansie bez odnośnika do zakupu.
- Tytuł wydarzenia zawiera nazwę filmu, rok z danych o produkcji oraz dostępne informacje o wybranym pokazie. Opis łączy nazwę sali, notatkę o pokazie (np. cykl lub udział gości), etykiety takie jak „napisy” i pobrany opis filmu. Pola bez danych są pomijane.
- Jeśli wybrany seans ma prawidłowy link do kasy kina, opis zawiera go w osobnej sekcji „Kup bilety”. Aplikacja używa adresu tego seansu także podczas eksportu offline.
- Lokalizacja to Kino Charlie, ul. Piotrkowska 203/205, 90-451 Łódź. Początek odpowiada godzinie seansu w strefie `Europe/Warsaw`. Jeśli znamy czas trwania filmu, sugerowany koniec wynika z jego długości. Przy braku czasu trwania koniec ustala edytor.
- Aplikacja otwiera Kalendarz Google, jeśli obsłuży żądanie, lub dostępny kalendarz Androida. Użytkownik może zmienić dane, wybrać kalendarz i zatwierdzić zapis. Gdy urządzenie nie ma odpowiedniego edytora, panel wyświetla komunikat.
