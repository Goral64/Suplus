# Co się zmieniło

## 0.2.0
- Nowość: **sterowanie głosem** po polsku. Dotknij mikrofonu i powiedz np. „zapal światło w salonie”, „zamknij wszystkie rolety”, „ustaw 21 stopni w sypialni”
  albo „co jest otwarte”. Używaj nazw kanałów z SUPLA.
- Bramy, furtki, drzwi, zawory i polecenia dla kilku kanałów naraz zawsze pytają o potwierdzenie na ekranie. Gdy panel nie zrozumie polecenia, nic nie wysyła.
- Do wyboru w Panel → Głos: wyłączone, po dotknięciu (domyślnie) albo także na hasło **„OK Supla”**. Hasło rozpoznaje sam tablet, bez internetu.
  To funkcja eksperymentalna i nie wykrywa hasła za każdym razem.
- Polecenia zamienia na tekst usługa rozpoznawania mowy z tabletu, zwykle Google. Potrzebna jest zgoda na mikrofon i język polski w tej usłudze.
- Próba naprawy instalacji na panelach Dahua, na których instalator się zamyka: dodany starszy format podpisu i prostsza ikona. Czeka na potwierdzenie na urządzeniu.
- Plik aplikacji jest większy (ok. 30 MB) przez moduł rozpoznawania hasła.

## 0.1.3
- Gniazdka, pompy i źródła ciepła mają własną zakładkę **Włączniki** i nie mieszają się już ze światłami. Zawory też mają osobną sekcję.
- Aktualizacja: panel sam znajduje i pobiera nową wersję, ale instaluje się ona tylko za zgodą użytkownika.
- Po aktualizacji panel sam wraca na ekran, jeśli ma zgodę na wyświetlanie nad innymi aplikacjami.

## 0.1.1
- Nowe logo Suplus: w lewym górnym rogu panelu, na ekranie pierwszego uruchomienia i jako ikona aplikacji.
- Wydania z opisem zmian pojawiają się w Releases automatycznie po zmianie numeru wersji.

## 0.1.0
- Pierwsza wersja: odpowiednik panelu SupLans na tablety z Androidem 8.0 i nowszym.
- Połączenie z SUPLA jako aplikacja kliencka. Serwer można znaleźć automatycznie po adresie e-mail.
- Ekran główny i zakładki tworzone z rodzajów kanałów: bramy, rolety, klimat, światło, czujniki, inne.
- Ostrzeżenie o długim otwarciu z sygnałem i ciszą nocną.
- Przygaszanie ekranu po ustawionym czasie. Pierwszy dotyk tylko rozjaśnia ekran.
- Pełny ekran i start po włączeniu tabletu (do wyboru w ustawieniach).
