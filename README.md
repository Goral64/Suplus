# Suplus – Supla na tablecie, na dużym ekranie

![Suplus – Supla na tablecie, na dużym ekranie](grafiki/baner.png)

**Panel [SUPLA](https://www.supla.org) na tablet z Androidem.** Odpowiednik firmware'u SupLans (ESP32-P4) w postaci aplikacji APK:
ten sam układ, te same zakładki i zasady działania. Łączy się z SUPLA Cloud jak aplikacja na telefonie i nie potrzebuje serwera w domu.

**[Pobierz najnowszą wersję](https://github.com/Lector81/Suplus/releases/latest/download/Suplus.apk)** · [Instalacja](#instalacja) · [Pierwsze uruchomienie](#pierwsze-uruchomienie) · [Wesprzyj projekt](#wesprzyj-projekt)

![Ekran główny](docs/ekran-glowny.png)

> **Status:** wczesna wersja do testów, działa już na pierwszym tablecie (11", Android 12). Uwagi i błędy zgłaszaj
> w [Issues](https://github.com/Lector81/Suplus/issues) albo w [wątku na forum](https://forum.supla.org/viewtopic.php?t=19324).

## Co potrafi

- **Ekran główny i zakładki** według rodzaju kanału (Bramy, Rolety, Klimat, Światło, Włączniki, Czujniki, Inne) albo według lokalizacji z SUPLA Cloud.
- **Sterowanie:** bramy i furtki (z potwierdzeniem, przytrzymanie = impuls), rolety (pasek albo okno z roletą, którą przesuwasz palcem,
  góra / stop / dół, zamknij wszystkie), termostaty (co 0,5°, z informacją, czy grzeją, chłodzą, czy czekają), światła z jasnością i kolorem,
  włączniki i zawory (po zalaniu panel ostrzega i pyta przed otwarciem zaworu).
- **Sceny i grupy** z SUPLA Cloud, w osobnych zakładkach.
- **Dotyk, pilot i klawiatura:** na telewizorze z Androidem wybrany element ma białą obwódkę.
- **Sterowanie głosem** po polsku: po dotknięciu ikony mikrofonu albo na komendę „OK Supla” (do wyboru). Bramy zawsze pytają o potwierdzenie. Panel może odpowiadać głosem i czytać powiadomienia, jeśli tablet ma polski głos.
- **Odczyty:** temperatura, wilgotność, moc, napięcie i prąd z licznika energii, liczniki wody, gazu i ciepła, kanały ogólnego przeznaczenia. Gdy czujnik milczy, widać ostatni odczyt z godziną.
- **Miasto i pogoda** na górze ekranu, z temperaturą z internetu albo z własnego termometru w SUPLA.
- **Bateria** czujników, które podają SUPLI jej poziom.
- **Powiadomienia z historią:** zalanie, zawory, słaba bateria, a po włączeniu także ruch, otwarcie, temperatura i moc. Tworzy je panel, gdy jest na ekranie.
- **Ostrzeżenie o otwarciu:** okno na ekranie i sygnał co minutę, z ciszą nocną.
- **Przygaszanie ekranu** po ustawionym czasie bez dotyku (15 s – 60 min albo nigdy) do wybranej jasności, także do czarnego ekranu.
  Pierwszy dotyk tylko rozjaśnia ekran i niczego nie naciska.
- **Wygaszacz** (do wyboru): zegar, zegar z pogodą albo z prognozą na 5 dni.
- **Panel ścienny:** pełny ekran, ekran stale włączony, start po włączeniu tabletu.
- **Każdy tablet:** układ skaluje się do wielkości ekranu. Android 8.0 lub nowszy, układ poziomy.

<table>
<tr><td><img src="docs/ekran-klimat.png" alt="Klimat"></td><td><img src="docs/ekran-rolety.png" alt="Rolety"></td></tr>
<tr><td><img src="docs/ekran-ostrzezenie.png" alt="Ostrzeżenie o otwarciu"></td><td><img src="docs/panel-ekran.png" alt="Ustawienia ekranu"></td></tr>
<tr><td><img src="docs/ekran-rolety-okna.png" alt="Okna z roletami"></td><td><img src="docs/ekran-czujniki.png" alt="Czujniki"></td></tr>
<tr><td><img src="docs/okno-koloru.png" alt="Kolor światła"></td><td><img src="docs/ekran-lokalizacja.png" alt="Lokalizacja Salon"></td></tr>
</table>

## Instalacja

1. Na tablecie pobierz [Suplus.apk](https://github.com/Lector81/Suplus/releases/latest/download/Suplus.apk). Ten link zawsze prowadzi do najnowszej podpisanej wersji.
2. Otwórz pobrany plik i zezwól na instalację z tego źródła. Play Protect może ostrzegać, bo aplikacja nie pochodzi ze Sklepu Play.

## Pierwsze uruchomienie

1. W SUPLA Cloud, w zakładce **Aplikacje**, włącz rejestrację aplikacji.
2. W Suplus wpisz e-mail konta. Serwer znajdzie się sam, możesz go też podać (np. `svr5.supla.org`). Hasło konta jest opcjonalne.
3. W SUPLA Cloud przypisz nowej aplikacji „Suplus …” identyfikator dostępu. Panel zobaczy kanały z lokalizacji tego identyfikatora.
4. W zakładce **Panel → Kanały** wybierz kanały ekranu głównego, termometr zewnętrzny i kanały do ostrzeżeń.

## Bezpieczeństwo

- Hasło konta nie jest zapisywane. Tablet pamięta tylko losowy klucz aplikacji, który możesz w każdej chwili zablokować w SUPLA Cloud.
- Certyfikat serwera jest sprawdzany. Serwer z własnym certyfikatem jest zapamiętywany przy pierwszym połączeniu, a późniejsza zmiana
  zatrzymuje połączenie do czasu potwierdzenia w **Panel → Konto SUPLA**.
- Hasło „OK Supla” rozpoznaje sam tablet i ten dźwięk go nie opuszcza. Polecenie, gdy widać „Słucham”, trafia do usługi rozpoznawania mowy tabletu, zwykle Google.
- Kamera jest domyślnie wyłączona. Po włączeniu działa tylko przy przygaszonym ekranie i 10 s przed przygaszeniem, żeby wykryć ruch. Obraz nie jest zapisywany ani wysyłany.
- Pogoda jest pobierana tylko po wybraniu miasta. Serwis Open-Meteo dostaje nazwę i położenie miasta, bez danych konta i kanałów.
- Ustawienia nie są chronione hasłem: kto ma dostęp do tabletu, może je zmienić.

## Różnice względem SupLans

- Ustawienia są w aplikacji (zakładka Panel), a nie na stronie WWW. Nie ma konfiguracji Wi-Fi, hasła do strony ani klawisza BOOT.
- Panel sam znajduje i pobiera nową wersję, ale nic nie instaluje się bez zgody użytkownika.
- „Zamknij wszystkie” rolety i otwarcie furtki pytają o potwierdzenie.
- Zawory pokazują właściwy stan, ciepła woda użytkowa ma zakres 5–80°, a kilka szybkich dotknięć − / + wysyła jedno polecenie.
- Po minucie w tle aplikacja rozłącza się z SUPLA. Ostrzeżenia działają tylko, gdy Suplus jest na ekranie.
- Sterowanie głosem, którego w SupLans jeszcze nie ma.

## Źródła danych

[Weather data by Open-Meteo.com](https://open-meteo.com/) i nazwy miast z [GeoNames](https://www.geonames.org/), na licencji [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Budowanie

Android Studio (otwórz folder) albo `./gradlew :app:assembleProba`. Testy: `./gradlew test`.

- `core/` – protokół SUPLA i logika bez zależności od Androida
- `app/` – aplikacja (Jetpack Compose)
- `narzedzia/wzorce.sh <folder SupLans>` – odświeża wzorce testów z kodu SupLans
- zrzuty w `docs/` rysują testy, a Actions dopisuje je do repozytorium po każdej zmianie na `main`

### Wydanie nowej wersji

Zmień `wersja` w `app/build.gradle.kts` i dopisz sekcję `## <numer>` na górze `ZMIANY.md`. Po wysłaniu zmian na `main` GitHub sam zbuduje APK,
przetestuje go i opublikuje wydanie z opisem zmian i dopiskiem o wsparciu (`.github/wsparcie.md`).

Sekret `APK_KLUCZ` (keystore PKCS12 w base64) daje stały podpis i plik `Suplus.apk`. Hasło do niego to sekret `APK_KLUCZ_HASLO`;
bez niego używane jest to samo hasło co w SuplikWearOS, więc możesz użyć tego samego klucza. Bez sekretu wydanie
nie powstaje. Wersja do prób (`Suplus-test.apk`) jest tylko w Actions, na stronie uruchomienia. Zachowaj kopię klucza: bez niego nie da się wydać aktualizacji dla zainstalowanych aplikacji.

Aplikacja szuka nowych wersji w wydaniach tego repozytorium.

Baner odświeża `python3 narzedzia/baner.py`: wstawia aktualny zrzut ekranu głównego do `grafiki/baner-wzor.png`.

## Wesprzyj projekt

Suplus jest darmowy i rozwijam go po godzinach. Jeśli Ci się przydaje, możesz postawić mi kawę:

- [BuyCoffee](https://buycoffee.to/lector)
- [PayPal](https://www.paypal.com/paypalme/Lector)

Wpłata jest dobrowolna i niczego nie odblokowuje. Pomaga też zgłoszenie błędu albo gwiazdka na GitHubie. Dziękuję!

## Licencja

GPL-2.0 (plik [LICENSE](LICENSE)), jak SupLans i biblioteki SUPLA. Czcionka Montserrat: OFL. Ikony Font Awesome Free: CC BY 4.0. Hasło „OK Supla”: sherpa-onnx i model gigaspeech KWS, Apache-2.0 (`licencje/`).
Suplus nie jest oficjalnym produktem SUPLA; nazwa SUPLA należy do jej właściciela.
