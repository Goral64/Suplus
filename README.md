<p align="center"><img src="app/src/main/res/drawable-nodpi/logo.png" width="96" alt="Suplus"></p>

# Suplus

**Panel [SUPLA](https://www.supla.org) na tablet z Androidem.** Odpowiednik firmware'u SupLans (ESP32-P4) w postaci aplikacji APK:
ten sam wygląd, te same zakładki i zasady działania. Łączy się z SUPLA Cloud jak aplikacja na telefonie i nie potrzebuje serwera w domu.

![Ekran główny](docs/ekran-glowny.png)

> **Status:** wersja 0.1.0, wczesna. Protokół i logika są porównane w testach z kodem SupLans, a ekrany narysowane automatycznie.
> **Aplikacja nie była jeszcze uruchamiana na prawdziwym tablecie ani z prawdziwym kontem SUPLA.**

## Co potrafi

- **Ekran główny i zakładki** tworzone z rodzajów kanałów: Bramy, Rolety, Klimat, Światło, Czujniki, Inne.
- **Sterowanie:** bramy i furtki (z potwierdzeniem, przytrzymanie = impuls), rolety (suwak, góra / stop / dół, zamknij wszystkie),
  termostaty (co 0,5°), światła, włączniki i zawory.
- **Ostrzeżenie o otwarciu:** okno na ekranie i sygnał co minutę, z ciszą nocną.
- **Przygaszanie ekranu** po ustawionym czasie bez dotyku (15 s – 60 min albo nigdy) do wybranej jasności, także do czarnego ekranu.
  Pierwszy dotyk tylko rozjaśnia ekran i niczego nie naciska.
- **Panel ścienny:** pełny ekran, ekran stale włączony, start po włączeniu tabletu.
- **Każdy tablet:** układ skaluje się do wielkości ekranu. Android 8.0 lub nowszy, układ poziomy.

<table>
<tr><td><img src="docs/ekran-klimat.png" alt="Klimat"></td><td><img src="docs/ekran-rolety.png" alt="Rolety"></td></tr>
<tr><td><img src="docs/ekran-ostrzezenie.png" alt="Ostrzeżenie o otwarciu"></td><td><img src="docs/panel-ekran.png" alt="Ustawienia ekranu"></td></tr>
</table>

## Instalacja

**Wersja do prób:** otwórz **Actions → Kompilacja**, wybierz ostatnie zielone uruchomienie i pobierz `Suplus-test` (na dole strony).
W archiwum zip jest `Suplus-test.apk`. Otwórz go na tablecie i zezwól na instalację z tego źródła. Aplikacja nazywa się „Suplus test”.

**Wydanie:** plik `Suplus.apk` z zakładki **Releases** (gdy pojawi się pierwsze wydanie).

## Pierwsze uruchomienie

1. W SUPLA Cloud, w zakładce **Aplikacje**, włącz rejestrację aplikacji.
2. W Suplus wpisz e-mail konta. Serwer znajdzie się sam, możesz go też podać (np. `svr5.supla.org`). Hasło konta jest opcjonalne.
3. W SUPLA Cloud przypisz nowej aplikacji „Suplus …” identyfikator dostępu. Panel zobaczy kanały z lokalizacji tego identyfikatora.
4. W zakładce **Panel → Kanały** wybierz kanały ekranu głównego, termometr zewnętrzny i kanały do ostrzeżeń.

## Bezpieczeństwo

- Hasło konta nie jest zapisywane. Tablet pamięta tylko losowy klucz aplikacji, który możesz w każdej chwili zablokować w SUPLA Cloud.
- Certyfikat serwera jest sprawdzany. Serwer z własnym certyfikatem jest zapamiętywany przy pierwszym połączeniu, a późniejsza zmiana
  zatrzymuje połączenie do czasu potwierdzenia w **Panel → Konto SUPLA**.
- Ustawienia nie są chronione hasłem: kto ma dostęp do tabletu, może je zmienić.

## Różnice względem SupLans

- Ustawienia są w aplikacji (zakładka Panel), a nie na stronie WWW. Nie ma konfiguracji Wi-Fi, hasła do strony ani klawisza BOOT.
- Aktualizację pobiera panel, ale instalację potwierdzasz na ekranie, bo tego wymaga Android.
- „Zamknij wszystkie” rolety i otwarcie furtki pytają o potwierdzenie.
- Zawory pokazują właściwy stan, ciepła woda użytkowa ma zakres 5–80°, a kilka szybkich dotknięć − / + wysyła jedno polecenie.
- Po minucie w tle aplikacja rozłącza się z SUPLA. Ostrzeżenia działają tylko, gdy Suplus jest na ekranie.
- Przycisk mikrofonu jest na razie nieaktywny, jak w SupLans.

## Budowanie

Android Studio (otwórz folder) albo `./gradlew :app:assembleProba`. Testy: `./gradlew test`.

- `core/` – protokół SUPLA i logika bez zależności od Androida
- `app/` – aplikacja (Jetpack Compose)
- `narzedzia/wzorce.sh <folder SupLans>` – odświeża wzorce testów z kodu SupLans
- zrzuty w `docs/` rysują testy, a Actions dopisuje je do repozytorium po każdej zmianie na `main`

### Wydanie nowej wersji

1. Zmień `wersja` w `app/build.gradle.kts` i dopisz sekcję `## <numer>` na górze `ZMIANY.md`.
2. **Actions → Wydanie → Run workflow**.

Jednorazowo przygotuj klucz podpisu i zachowaj jego kopię. Bez niego nie da się wydać aktualizacji dla zainstalowanych aplikacji.

```
keytool -genkeypair -keystore suplus.jks -alias suplus -keyalg RSA -keysize 4096 -validity 20000
base64 -w0 suplus.jks
```

W **Settings → Secrets and variables → Actions** dodaj `SUPLUS_KLUCZ` (wynik `base64`), `SUPLUS_KLUCZ_HASLO` i `SUPLUS_KLUCZ_ALIAS` (`suplus`).
Panel sprawdza nowe wersje w wydaniach tego repozytorium, więc aktualizacje z aplikacji zadziałają dopiero, gdy będzie ono publiczne.

## Licencja

GPL-2.0 (plik [LICENSE](LICENSE)), jak SupLans i biblioteki SUPLA. Czcionka Montserrat: OFL. Ikony Font Awesome Free: CC BY 4.0 (`licencje/`).
Suplus nie jest oficjalnym produktem SUPLA; nazwa i logo SUPLA należą do ich właścicieli.
