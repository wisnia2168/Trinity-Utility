# Trinity Utility

Open-source'owa (GPL-3.0) aplikacja desktopowa w Kotlinie dla parafii – wielomodułowa powłoka
z narzędziami parafialnymi. Zbudowana w oparciu o **Compose Multiplatform Desktop** i zawiera
pełny port aplikacji „Plan miesiąca” z Androida, moduł „Ogłoszenia” do tworzenia ogłoszeń
parafialnych z eksportem do PDF A4 na szablonie parafii oraz moduł „Statystyka” do prowadzenia
miesięcznych tabel frekwencji z eksportem do PDF.

![Ekran główny](docs/screenshot-home.png)

W lewym dolnym rogu paska bocznego, nad numerem wersji, znajduje się przycisk **Ustawienia**
(ikona koła zębatego). Obok numeru wersji (w lewym dolnym rogu aplikacji) znajduje się okrągły
przycisk **„i”** otwierający pływające okno „O aplikacji” z opisem programu, logo parafii
(plik `Logo pełne.png` spakowany jako zasób `images/logo-pelne.png`), przyciskiem **„Licencja”**
(prezentującym tekst GPL-3.0 z zasobu `texts/License.md`, na podstawie `LICENSE`) oraz przyciskiem
**„Strona internetowa parafii”** otwierającym [https://www.trojca.waw.pl/](https://www.trojca.waw.pl/)
w domyślnej przeglądarce. Przełącznik jasny/ciemny motyw pozostaje w prawym górnym pasku aplikacji.
Ikona aplikacji powstała ze znaku parafii – złotego krzyża w okręgu
(pliki `app/icons/trinity-utility.{png,ico,icns}` generuje skrypt `scripts/generate-icons.py`).

## Moduły

| Moduł | Opis | Stan |
| --- | --- | --- |
| **Plan miesiąca** (`:module-plan`) | Kalendarz parafialny na miesiąc: planowanie nabożeństw i wydarzeń, eksport do 4-stronicowego PDF A4 (`Template2.pdf`), import/eksport JSON, pobieranie hasła miesiąca z [biblianacodzien.pl](https://biblianacodzien.pl) | pełna funkcjonalność (port z Androida) |
| **Ogłoszenia** (`:module-announcements`) | Ogłoszenia parafialne, intencje i komunikaty: edycja sekcji i ogłoszeń, import z PDF/TXT/CSV lub wklejonego tekstu, podgląd A4 na żywo i eksport do PDF na szablonie parafii | pełna funkcjonalność |
| **Statystyka** (`:module-statistics`) | Miesięczne tabele frekwencji na nabożeństwach: edycja w podglądzie dokumentu, kalendarz dat, podpowiedzi godzin, automatyczne sumy kolumn Trójca/Tabita/Włochy, nawigacja po miesiącach, usuwanie tabel i eksport do PDF (`Statystyka.pdf`) | pełna funkcjonalność |

Na ekranie głównym znajdują się trzy kafelki modułów („Plan miesiąca”, „Ogłoszenia”, „Statystyka”).
Moduły są całkowicie niezależne – każdy implementuje kontrakt `UtilityModule` z modułu `:core`,
a powłoka (`:app`) jedynie je składa. Zmiana lub usunięcie jednego modułu nie wpływa na pozostałe.

### Funkcje modułu „Plan miesiąca”

- lista planów miesięcznych (tworzenie, usuwanie, ładowanie przykładu „Listopad 2026”),
- edytor bloków dokumentu: **relokacja bloczków przez kliknięcie i przytrzymanie, przeciągnięcie
  i upuszczenie na nowym miejscu** (również zamiana miejscami oraz przenoszenie na inne strony
  z automatycznym przewijaniem przy krawędzi), duplikowanie, usuwanie, podgląd dopasowania A4,
- ustawienia parafii (nazwa, adres, logo, wybór fontu planu, kolorystyka),
- podgląd PDF z zapisem na dysk i otwarciem w systemowej przeglądarce,
- tło edytora i podglądu dokumentu dopasowane do motywu – w trybie ciemnym ciemne
  (`surfaceVariant`, tak samo jak panel podglądu w module „Ogłoszenia”), w jasnym jasne,
- generowanie 4-stronicowego PDF A4 na podstawie szablonu `Template2.pdf` (PDFBox),
- import i eksport planu w formacie JSON,
- pobieranie hasła miesiąca (biblianacodzien.pl – API/HTML, z możliwością ręcznego wklejenia tekstu).

### Funkcje modułu „Ogłoszenia”

![Ogłoszenia](docs/screenshot-announcements.png)

- metadane dokumentu: **Tytuł niedzieli / święta**, **Data** (kalendarz z poniedziałkiem jako
  pierwszym dniem tygodnia), **Własny zapis daty** (opcjonalny, automatycznie wypełniany po wyborze
  daty), **Hasło / werset**, **Oznaczenie wersetu** oraz **Nazwa dokumentu** (domyślnie „Ogłoszenia
  parafialne”),
- lista elementów dokumentu: **nagłówki sekcji** i **ogłoszenia**; treść ogłoszenia dzieli się na
  akapity pustą linią, a podpunkty wpisuje się po jednym w wierszu; numeracja ogłoszeń zaczyna się
  od nowa po każdym nagłówku sekcji, a elementy można dodawać, usuwać i przenosić strzałkami
  w górę/w dół albo przez przytrzymanie i przeciągnięcie karty w nowe miejsce (pozostałe elementy
  rozsuwają się, a przy krawędzi listy działa automatyczne przewijanie),
- okrągły przycisk **duplikowania ogłoszenia** po lewej stronie etykiety „Ogłoszenie #…” –
  dodaje nowe ogłoszenie o tej samej treści i podpunktach bezpośrednio pod oryginalnym,
- przyciski **Dodaj ogłoszenie** i **Nagłówek sekcji** po przewinięciu listy ogłoszeń pozostają
  przypięte pod górnym paskiem modułu (unoszą się nad listą), a po powrocie na górę wracają
  na swoje miejsce; lista edytora i panel podglądu mają paski przewijania przy swoich krawędziach,
- **szybki import**: „Wklej ogłoszenia / wczytaj PDF” – odczyt pliku PDF (PDFBox, offline), TXT lub
  CSV albo wklejenie tekstu; automatyczne czyszczenie nagłówków i stopek, scalanie dzielonych
  wyrazów, usuwanie „Strona X z Y” i znaczników, wykrywanie tytułu, daty i wersetu, parsowanie
  sekcji, ogłoszeń i podpunktów, podgląd liczby ogłoszeń/sekcji/podpunktów i usuniętych linii,
  opcje „Uzupełnij tytuł, datę i werset z PDF”, „Zastąp obecną treść” oraz „Pokaż oczyszczony tekst”,
- **podgląd A4 na żywo** (strony białe, skalowane do panelu) renderowany z tego samego generatora
  PDF co eksport, dzięki czemu podgląd jest wierny wydrukowi,
- automatyczna paginacja: przepełnienie tworzy kolejną stronę, a jeśli podział wypada w środku
  sekcji, na nowej stronie nie powtarza się nagłówka sekcji; numeracja
  „Strona X z Y” jest aktualizowana na wszystkich stronach,
- sekcje rozpoznawane po nagłówku otrzymują odpowiednie ikony (kościół, kalendarz, świeca);
  sekcja **Intencji** zaczyna się na nowej stronie i ma delikatne tło z lewą złotą linią,
- **eksport PDF** wierny szablonom `Template.pdf` / `Template 2 pages.pdf` i przykładowi
  `Example.pdf`: A4 595,68 × 842,4 pt, pełnoszerokie zdjęcie kopuły z białą kartą i logo parafii,
  nagłówek Cormorant Garamond Bold 33,75 pt, złoty separator z ornamentem krzyża, tytuł Lato
  Regular 21 pt (z ujemnym trackingiem jak w przykładzie), werset Lato Italic 12,5 pt w cudzysłowach
  „…”, treść Lato Regular 13 pt z interlinią 15,6 pt, stopka z „www.trojca.waw.pl”,
  „warszawa-trojca@luteranie.pl · 22 556-46-60” i numerem strony; na każdej stronie generator
  rysuje własny nagłówek dokumentu (z automatycznym dopasowaniem długiej nazwy), a „Ciąg dalszy”
  na kolejnych stronach pochodzi z tła szablonu,
- fonty (Cormorant Garamond SemiBold/Bold, Lato Regular/Bold/Italic/Black) i szablon tła są
  osadzone w zasobach modułu – generator działa całkowicie offline,
- dokument jest automatycznie zapisywany lokalnie w pliku `announcements.json` w katalogu danych
  aplikacji (zapis atomowy, z bezpiecznym powrotem do pustego dokumentu przy uszkodzonym pliku).

> **Uwaga o szablonie:** dostarczone pliki `Template.pdf`, `Template 2 pages.pdf` i `Example.pdf`
> mają starszy układ (bez złotej ramki, pełne zdjęcie kopuły na każdej stronie, tytuł Lato 21 pt,
> treść 13 pt), natomiast bieżąca strona generatora na trojca.waw.pl używa nowszego CSS (m.in.
> ramka, inny rozmiar treści). Priorytetem modułu jest wierność dostarczonym szablonom i
> przykładowi, dlatego układ stron odwzorowuje `Example.pdf`, a z nowszych elementów dodano
> jedynie styl sekcji intencji i ikony nagłówków.

### Funkcje modułu „Statystyka”

![Statystyka](docs/screenshot-statistics.png)

- górny pasek z przyciskami **„Nowy miesiąc”** (dialog wyboru miesiąca i roku, domyślnie kolejny
  miesiąc po ostatniej tabeli, z blokadą duplikatów) oraz **„Eksportuj”** (zapis aktualnie
  wyświetlanej tabeli do pliku `.pdf`),
- podgląd dokumentu w aktualnym stanie – biała strona w proporcjach wzoru `Statystyka.pdf`
  (poziomy Letter), z tytułem „Frekwencja na nabożeństwach: <Miesiąc Rok>”, kolorową tabelą
  10 kolumn i 21 wierszami danych; podgląd skaluje się do dostępnego obszaru okna,
- edycja każdej komórki przez kliknięcie:
  - **Data** – miniaturowy kalendarz wybranego miesiąca (pierwszy dzień tygodnia to poniedziałek,
    nagłówki Pn–Nd), zapis w formacie `DD/MM`, przycisk „Wyczyść”,
  - **Nazwa** – pole tekstowe,
  - **Godzina** – pole tekstowe oraz szybkie podpowiedzi `Poranne`, `10:00`, `10:30`, `11:00`,
    `19:00` (chip w stylu imion duchownych z „Planu miesiąca”),
  - pozostałe kolumny (**Trójca**, **Tabita**, **Włochy** – dominicantes/communicantes/internet) –
    wartości liczbowe; puste pole oznacza brak wpisu,
- ostatni wiersz **„Razem w tym miesiącu”** (pierwsze trzy kolumny scalone) automatycznie sumuje
  wartości kolumn „Trójca”, „Tabita” i „Włochy”,
- podgląd podświetla czerwoną ramką (2 dp) komórkę danych lub sumy pod kursorem myszy –
  podświetlenie jest wyłącznie elementem interaktywnego podglądu i nie pojawia się w eksportowanym PDF,
- przełącznik **„Podświetlenie rzędu”** po prawej stronie górnego paska (obok przycisków „Nowy miesiąc”
  i „Eksportuj”): po włączeniu, gdy kursor znajduje się nad komórką danych, wszystkie pozostałe komórki
  tego wiersza otrzymują lekko czerwone wypełnienie (obramowanie komórki pod kursorem nadal jest czerwone),
- czerwony przycisk **„X”** w prawym górnym rogu podglądu otwiera ostrzeżenie „Czy na pewno chcesz
  usunąć tabelę tego miesiąca? Tej operacji nie da się odwrócić.” z przyciskami **„Tak”** i **„Nie”**,
- na dole ekranu strzałki **w lewo / w prawo** przełączają podgląd na poprzedni/następny miesiąc
  (z licznikiem pozycji); „Nowy miesiąc” automatycznie przechodzi na nowo dodaną tabelę,
- eksport PDF odwzorowuje wzór `Statystyka.pdf`: pozioma strona 791,95 × 611,95 pt, czcionka
  Carlito (Regular/Bold), kolorowe nagłówki i wiersze kolumn `#FFD965`/`#FEF2CC` (Trójca),
  `#8EAADB`/`#D9E2F3` (Tabita), `#A8D08D`/`#E2EFD9` (Włochy), obramowania 0,55 pt,
  dopasowanie tekstu do szerokości komórek oraz sumy w wierszu „Razem w tym miesiącu”.

## Ustawienia aplikacji

Ekran **Ustawienia** (przycisk w lewym dolnym rogu paska bocznego) jest wspólny dla wszystkich
modułów i zawiera:

- **Skalowanie aplikacji** – selektor po prawej stronie nagłówka, w tej samej linii; wybór z listy:
  `100%` i kolejne wartości co `25%` aż do `250%` (`100, 125, 150, 175, 200, 225, 250%`).
  Zmiana działa natychmiast: interfejs (czcionki, ikony, odstępy) oraz okno skalują się
  proporcjonalnie, z ograniczeniem do obszaru ekranu.
- **Domyślne miejsce zapisu plików** – przełącznik w tej samej linii co nagłówek sekcji. Po włączeniu użytkownik wybiera folder
  w oknie systemowego menedżera plików (na KDE – natywne okno KDE z miejscami jak w Dolphinie),
  a wszystkie generowane pliki (PDF, JSON, eksporty z podglądu) zapisują się od razu w tym
  folderze, bez pytania o lokalizację. Po wyłączeniu aplikacja przy każdym zapisie ponownie
  pyta o miejsce (systemowe okno „Zapisz jako”).
- **Kopia zapasowa** – osobna sekcja ustawień wspólna dla wszystkich modułów:
  - **Miejsce kopii zapasowej** – wybór katalogu, w którym zapisywane są archiwa ZIP
    `trinity-utility-backup-RRRR-MM-DD_GG-mm-ss.zip` (zawierają dane wszystkich modułów:
    `plan/plan_miesiaca.db`, `announcements/announcements.json`, `statistics/statistics.db`
    oraz `backup.json` z wersją formatu i datą utworzenia; bazy SQLite są kopiowane spójnie
    przez `VACUUM INTO`, więc kopia obejmuje też zmiany oczekujące w pliku WAL),
  - **Stwórz kopię zapasową teraz** – natychmiastowe archiwum w wybranym katalogu wraz
    z automatycznym przycinaniem najstarszych kopii do wybranego limitu,
  - **Regularne tworzenie kopii zapasowej** – przełącznik pod przyciskiem „Stwórz kopię zapasową
    teraz”; dopiero po jego włączeniu odblokowują się dwa kolejne pola (domyślnie zablokowane),
  - **Częstotliwość automatycznego tworzenia nowej kopii zapasowej** – wybór w tej samej linii
    co etykieta: `nigdy`, `1 dzień`, `3 dni`, `1 tydzień`, `2 tygodnie`, `miesiąc` (30 dni);
    przy działającej aplikacji harmonogram sprawdza co minutę, czy minął wybrany odstęp, i tworzy
    kopię automatyczną (także od razu po starcie, jeśli kopia zalega),
  - **Liczba przechowywanych kopii zapasowych** – wybór w tej samej linii co etykieta:
    `1`, `2`, `3` lub `4` ostatnich kopii (starsze archiwa są usuwane),
  - **Importuj kopię zapasową** – wybór pliku ZIP, potwierdzenie operacji i przywrócenie danych
    wszystkich modułów (moduły nieobecne w kopii mają czyszczone bieżące dane; przed podmianą
    zamykane jest połączenie bazy „Planu miesiąca”, a nieaktualne pliki `-wal`/`-shm` są usuwane),
  - informacja o dacie ostatniej kopii zapasowej.

![Ustawienia](docs/screenshot-settings.png)

Ustawienia (skalowanie, domyślny folder zapisu, katalog i harmonogram kopii zapasowych) są
zapisywane w pliku `settings.properties` w katalogu danych aplikacji (`DesktopPlatform.appDataDir()`),
obok bazy planu. Logikę przechowuje `AppSettingsStore` w module `:core`, a zapis plików
(`DesktopPlatform.saveFile`) automatycznie korzysta z `AppSettingsStore.current()`.

### Zapamiętywanie okna

Aplikacja zapamiętuje położenie, rozmiar oraz stan okna (zwykłe lub zmaksymalizowane) między
uruchomieniami w pliku `window-state.properties` w katalogu danych aplikacji. Zapis następuje przy
zamknięciu okna, a przy starcie zapisane granice są przywracane dopiero po ustabilizowaniu
obramowania menedżera okien (dzięki temu rozmiar okna nie dryfuje między uruchomieniami).
Przy zmaksymalizowanym oknie zapamiętywane są również ostatnie swobodne granice, do których okno
wraca po przywróceniu rozmiaru. Zapisana pozycja jest korygowana względem aktualnie podłączonych
ekranów (okno nie odtworzy się poza widocznym obszarem). Model i walidację geometrii
(`WindowGeometry`, `WindowGeometryStore`, `sanitizedForScreens`) pokrywa `WindowGeometryTest`.

## Systemowe okna wyboru plików

Wszystkie okna otwierane przy wyborze folderu (domyślne miejsce zapisu, „Zmień folder…”),
zapisie („Zapisz jako” dla PDF/JSON) oraz otwarciu pliku (import JSON) pochodzą z systemowego
menedżera plików, a nie z wbudowanego okna Swing:

- **KDE Plasma (Linux)** – natywne okno KDE (`kdialog`): pasek miejsc (Dokumenty, Pobrane, Kosz,
  urządzenia), widok i skróty jak w Dolphinie, filtry rozszerzeń oraz zapamiętywanie katalogu,
- **pozostałe pulpity Linuksa** – `zenity` (okno GTK) z filtrami plików,
- **macOS / Windows** – natywne okna zapisu/odczytu (AWT `FileDialog`); na macOS również natywny
  wybór folderu, a na Windowsie wybór folderu przez `JFileChooser` z systemowym wyglądem,
- **brak `kdialog`/`zenity`** – awtowe okno zapisu/odczytu i `JFileChooser` z systemowym wyglądem.

Na Linuksie okno systemowe działa w osobnym procesie, a aplikacja czeka na wynik w pętli wtórnej
AWT, dzięki czemu jej interfejs pozostaje odświeżany. Wybór backendu, budowę poleceń i filtrów
rozszerzeń pokrywa `DesktopPlatformTest`.

## Architektura

```
core/                  # współdzielony motyw (paleta + Carlito), kontrakt UtilityModule,
                       # DesktopPlatform (dialogi plików, wybór katalogu, przeglądarka),
                       # AppSettings/AppSettingsStore (skalowanie, domyślny folder zapisu),
                       # WindowGeometry/WindowGeometryStore (stan okna),
                       # znak i ikona aplikacji, ekran „wkrótce”
module-plan/           # port modułu Plan miesiąca (dane SQLite, PDF, sieć, UI)
module-announcements/  # moduł Ogłoszenia (dane JSON, import tekstu, układ stron, PDF, UI + podgląd)
module-statistics/     # moduł Statystyka (dane SQLite, PDF, UI podglądu i edycji)
app/                   # powłoka aplikacji: sidebar, pasek górny, ekran główny, ustawienia,
                       # AppBackupManager (kopie zapasowe ZIP, import, harmonogram), pakowanie
```

- `:core` – brak zależności od modułów funkcjonalnych.
- Moduły funkcjonalne zależą wyłącznie od `:core`.
- `:app` zależy od wszystkich modułów i rejestruje je w jednej liście.

### Dane i prywatność

Wszystkie dane przechowywane są lokalnie na komputerze użytkownika:

- Linux: `~/.local/share/trinity-utility/plan/plan_miesiaca.db` (lub `$XDG_DATA_HOME`),
  `~/.local/share/trinity-utility/announcements/announcements.json` oraz
  `~/.local/share/trinity-utility/statistics/statistics.db`,
- macOS: `~/Library/Application Support/Trinity Utility/plan/plan_miesiaca.db`,
  `~/Library/Application Support/Trinity Utility/announcements/announcements.json` oraz
  `~/Library/Application Support/Trinity Utility/statistics/statistics.db`,
- Windows: `%APPDATA%\Trinity Utility\plan\plan_miesiaca.db`,
  `%APPDATA%\Trinity Utility\announcements\announcements.json` oraz
  `%APPDATA%\Trinity Utility\statistics\statistics.db`.

Ustawienia aplikacji (skalowanie, domyślny folder zapisu, katalog i harmonogram kopii
zapasowych) trafiają do `settings.properties`, a stan okna (położenie, rozmiar, maksymalizacja)
do `window-state.properties` w tym samym katalogu danych. Pliki wygenerowane przez użytkownika
(PDF, JSON) są zapisywane tam, gdzie wskaże użytkownik – lub w folderze wybranym w ustawieniach.
Kopie zapasowe modułów trafiają do katalogu wybranego w sekcji „Kopia zapasowa”.

Zmienna środowiskowa `TRINITY_UTILITY_DATA_DIR` pozwala nadpisać katalog danych (przydatne w testach).
Bazy to SQLite (`org.xerial:sqlite-jdbc`): schemat planu jest przeniesiony 1:1 z wersji Android
(Room), a moduł „Statystyka” przechowuje miesiące i wiersze tabel w tabelach `statistics_months`
i `statistics_entries` (klucz obcy z kaskadowym usuwaniem wpisów razem z miesiącem). Moduł
„Ogłoszenia” przechowuje pojedynczy dokument w pliku JSON (`announcements.json`) z atomowym
zapisem przez plik tymczasowy.

### Wygląd

Paleta barw zaczerpnięta z [trojca.waw.pl](https://www.trojca.waw.pl/):

| Kolor | Hex | Zastosowanie |
| --- | --- | --- |
| Złoty | `#a8977b` | akcenty, ikony, przyciski |
| Ciemny brąz | `#7f715c` | akcenty drugorzędne |
| Grafit | `#3f4245` | tła/obramowania |
| Atrament | `#111518` | tekst, ciemny sidebar |
| Jasny szary | `#eaeaec`, `#f4f4f5` | tła wariantów jasnych |
| Biel | `#ffffff` | powierzchnie |

Czcionka **Carlito** (licencja OFL) jest używana w całym interfejsie – również w module
„Plan miesiąca” (podgląd planu dodatkowo korzysta z fontów League Spartan / Lato / Futura PT
osadzonych w module). Eksport PDF modułu „Ogłoszenia” osadza czcionki **Cormorant Garamond**
oraz **Lato** (licencja OFL) w zasobach modułu.

## Wymagania

- JDK 21 (np. Eclipse Temurin) – Gradle uruchamiany z `JAVA_HOME` wskazującym JDK 21,
- Gradle nie jest wymagany globalnie – repozytorium zawiera wrapper (`./gradlew`, `gradlew.bat`),
  a przy pierwszym uruchomieniu pobierze Gradle 9.3.1,
- system Linux do zbudowania `.deb`, `.rpm`, `.AppImage`; Windows do `.exe`, `.msi`;
  macOS do `.dmg`.

## Budowanie i uruchamianie

```bash
# Uruchomienie aplikacji
./gradlew :app:run

# Testy jednostkowe (w tym integracyjne: PDF, JSON, SQLite)
./gradlew test

# Wszystkie testy + kompilacja
./gradlew build
```

### Instalatory

| Platforma | Format | Polecenie | Wynik |
| --- | --- | --- | --- |
| Linux | `.deb` | `./gradlew :app:packageDeb` | `app/build/compose/binaries/main/deb/trinity-utility_1.0.0_amd64.deb` |
| Linux | `.rpm` | `./gradlew :app:packageRpm` | `app/build/compose/binaries/main/rpm/` |
| Linux | `.AppImage` | `./gradlew :app:packageAppImageFile` | `app/build/compose/binaries/main/appimage/TrinityUtility-1.0.0-x86_64.AppImage` |
| Windows | `.exe` | `gradlew.bat :app:packageExe` | `app\build\compose\binaries\main\exe\` |
| Windows | `.msi` | `gradlew.bat :app:packageMsi` | `app\build\compose\binaries\main\msi\` |
| macOS | `.dmg` | `./gradlew :app:packageDmg` | `app/build/compose/binaries/main/dmg/` |

Uwagi:

- `.rpm` wymaga zainstalowanego `rpmbuild` (pakiet `rpm`), np. `sudo apt-get install rpm`.
- `packageAppImageFile` wymaga Linuksa x86_64, `bash`, `curl` oraz skryptu `scripts/build-appimage.sh`,
  który pobiera `appimagetool` (do `build/tools/`) i składa plik `.AppImage` z dystrybucji `app-image`.
- Wtyczka Compose Desktop 1.13 dla `TargetFormat.AppImage` generuje jedynie katalog `app-image`
  (jpackage nie obsługuje natywnie AppImage), dlatego właściwy plik `.AppImage` buduje powyższy task.
- `.exe` i `.msi` można budować tylko na Windows, `.dmg` tylko na macOS (ograniczenia jpackage).
- Pakiet `.deb` instaluje aplikację w `/opt/trinity-utility` wraz z wpisem w menu aplikacji
  (ikona ze znaku parafialnego i skrót „Trinity Utility”). Po zbudowaniu pakietu task
  `fixDebIcon` (uruchamiany automatycznie po `packageDeb`) podmienia ikonę wskazywaną przez wpis
  `.desktop` na `app/icons/trinity-utility-256.png` – kompensuje błąd jpackage z JDK 25, który
  przy pakowaniu z gotowego app-image wpisywał domyślną ikonę Javy zamiast ikony aplikacji.
- Ikony aplikacji znajdują się w `app/icons/` (`trinity-utility.png`, `trinity-utility-1024.png`,
  `trinity-utility.ico`, `trinity-utility.icns`) i są generowane ze znaku parafialnego
  (`app/icons/trinity-symbol.png`) przez `python3 scripts/generate-icons.py` (wymaga Pillow).
- Gotowy workflow GitHub Actions (`.github/workflows/build-installers.yml`) buduje wszystkie
  formaty na odpowiednich systemach i publikuje je jako artefakty (oraz w wydaniu przy tagu `v*`).

## Testy

```bash
./gradlew test          # wszystkie moduły (core + module-plan + module-announcements + module-statistics + app)
```

Zakres testów (`core`):

- `AppSettingsTest` – dostępne wartości skalowania (100–250% co 25%), zaokrąglanie nieprawidłowych
  wartości, opcje i etykiety kopii zapasowych (interwały, liczba kopii, sanityzacja), dodawanie
  rozszerzeń plików, wyznaczanie celu zapisu w domyślnym folderze.
- `DesktopPlatformTest` – rozpoznawanie pulpitu KDE, wybór backendu systemowych okien
  (`kdialog`/`zenity`), wyszukiwanie programów w `PATH`, budowa poleceń i filtrów rozszerzeń.
- `WindowGeometryTest` – zapis i odczyt geometrii okna (zwykłe i zmaksymalizowane), korygowanie
  rozmiaru do minimalnego i ekranu, zerowanie pozycji poza ekranami, akceptacja okna na drugim
  monitorze oraz traktowanie nieznanego zapisu stanu (np. `FULLSCREEN`) jak zwykłe okno.

Zakres testów (`app`):

- `AppBackupManagerTest` – tworzenie archiwum ZIP z `backup.json` i danymi wszystkich modułów,
  pomijanie modułów bez danych, przycinanie najstarszych kopii do limitu, spójny snapshot SQLite
  obejmujący zmiany oczekujące w WAL, import przywracający dane i usuwający nieaktualne pliki
  `-wal`/`-shm`, usuwanie danych modułów nieobecnych w kopii, odrzucanie plików, które nie są
  kopią zapasową, logika terminów automatycznych kopii (`isBackupDue`) oraz wymóg włączonego
  przełącznika „Regularne tworzenie kopii zapasowej”, wybranego katalogu i dodatniego interwału
  (`shouldCreateScheduledBackup`).

Zakres testów (`module-plan`):

- `PlanMiesiacaTest` – kalendarz liturgiczny (odmiana miesięcy, niedziele), kodowanie godzin,
  model danych, logika dopasowania A4, walidacja odpowiedzi API hasła miesiąca,
- `PlanDesktopIntegrationTest` – generowanie 4-stronicowego PDF A4 z przykładu „Listopad 2026”
  (weryfikacja liczby stron, wymiarów, tekstu), round-trip JSON przez repozytorium SQLite,
  zamiana miejscami bloków i dodawanie nabożeństwa. Relokacja bloczków w edytorze (długie
  przytrzymanie + przeciągnięcie) korzysta z `LayoutCoordinates.localToRoot`, dzięki czemu
  poprawnie działa także po przewinięciu strony źródłowej poza widoczny obszar (auto-scroll).

Zakres testów (`module-statistics`):

- `StatisticsDomainTest` – nazwy miesięcy i lata, liczba dni, przesunięcie siatki kalendarza
  z poniedziałkiem jako pierwszym dniem tygodnia, format i parsowanie dat `DD/MM`, geometria
  wzoru `Statystyka.pdf` (10 kolumn, 21 wierszy, szerokości i granice kolumn), sumowanie wyłącznie
  kolorowych kolumn Trójca/Tabita/Włochy, normalizacja wierszy oraz szybkie podpowiedzi godziny
  z opcją „Poranne” na początku listy,
- `StatisticsRepositoryTest` – zapis i odczyt miesięcy oraz wpisów w SQLite (po ponownym otwarciu
  bazy), aktualizacja i czyszczenie wartości, kaskadowe usuwanie miesiąca wraz z wpisami,
  dodawanie miesięcy z blokadą duplikatów, wybór nowego miesiąca, nawigacja strzałkami oraz
  przełączanie zaznaczenia po usunięciu,
- `StatisticsPdfGeneratorTest` – generowanie jednostronicowego PDF o wymiarach 791,95 × 611,95 pt,
  podmiana nazwy miesiąca w tytule, obecność nagłówków i wpisów, sumy kolumn w wierszu
  „Razem w tym miesiącu”, bezpieczne dopasowanie długich tekstów i znaków spoza czcionki.

Zakres testów (`module-announcements`):

- `AnnouncementsTextProcessorTest` – formatowanie polskich dat, składanie polskich znaków,
  czyszczenie nagłówków/stopek i dzielonych wyrazów, wykrywanie tytułu, daty i wersetu, parsowanie
  sekcji, ogłoszeń i podpunktów (w tym znaczniki `➢` i `•`) oraz licznik podpunktów,
- `AnnouncementsImporterTest` – odczyt plików TXT/CSV (UTF-8, BOM, fallback CP1250) i tekstu z PDF,
- `AnnouncementsRepositoryTest` – serializacja/deserializacja JSON, zapis i odczyt pliku, powrót do
  pustego dokumentu przy uszkodzonym pliku i domyślna nazwa dokumentu,
- `AnnouncementsLayoutTest` – rozmieszczenie tytułu i wersetu, zawijanie długich nagłówków, podział
  treści na strony bez powtarzania nagłówka sekcji, numeracja „Strona X z Y”,
  reset numeracji i punktory sekcji, tło intencji, przenoszenie elementów,
- `AnnouncementsPdfGeneratorTest` – PDF A4 w wymiarach szablonu, tekst warstwy PDF, polskie znaki,
  wielostronicowa paginacja z numeracją i nagłówkami, nadpisywanie nazwy dokumentu na każdej
  stronie, zapis do pliku i bezpieczna nazwa pliku wynikowego.

## Licencja

Projekt jest udostępniany na licencji **GNU General Public License v3.0** – szczegóły w pliku
[LICENSE](LICENSE).

Zasoby i biblioteki firm trzecich:

- **Carlito** – Copyright 2013 The Carlito Project Authors, licencja SIL Open Font License 1.1
  (plik `licenses/OFL-Carlito.txt`; fonty w `core/src/main/resources/fonts/`),
- **Lato** – Copyright 2010–2014 by tyPoland Łukasz Dziedzic, licencja SIL Open Font License 1.1
  (plik `licenses/OFL-Lato.txt`; fonty w `module-announcements/src/main/resources/fonts/`),
- **Cormorant Garamond** – Copyright 2015 The Cormorant Project Authors, licencja SIL Open Font
  License 1.1 (plik `licenses/OFL-CormorantGaramond.txt`; fonty w
  `module-announcements/src/main/resources/fonts/`),
- **League Spartan / Lato / Futura PT** – fonty używane w podglądzie planu (pliki w
  `module-plan/src/main/resources/fonts/`),
- szablon `Template2.pdf`, szablony i przykłady `Template.pdf`, `Template 2 pages.pdf`,
  `Example.pdf` oraz logo parafii – zasoby przeznaczone dla Parafii Świętej Trójcy w Warszawie,
- biblioteki: Compose Multiplatform (Apache-2.0), Apache PDFBox (Apache-2.0), SQLite JDBC (Apache-2.0),
  OkHttp (Apache-2.0), org.json (JSON), SLF4J (MIT), Kotlin (Apache-2.0).

Źródła inspiracji: [trojca.waw.pl](https://www.trojca.waw.pl/) (paleta barw) oraz
[biblianacodzien.pl](https://biblianacodzien.pl) (hasło miesiąca).
