#!/bin/sh
# Prawdziwa aktualizacja na emulatorze: stara wersja sama instaluje nowa bez zadnego dotkniecia i wraca na ekran.
# Uzycie: narzedzia/proba_aktualizacji.sh stara.apk nowa.apk   (wersje debug, nowa ma numer 9.9.9)
P=io.github.lector81.suplus.debug
wersja() { adb shell dumpsys package $P | sed -n 's/^ *versionName=//p' | head -1 | tr -d '\r'; }
widac() { adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$P/"; }
koniec() { echo "::error::$1"; adb logcat -d -s Suplus PackageInstaller PackageInstallerSession ActivityTaskManager AndroidRuntime | tail -60; adb exec-out screencap -p > proba.png; exit 1; }
adb install -r "$1" || exit 1
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb push "$2" /data/local/tmp/nowa.apk && adb shell chmod 644 /data/local/tmp/nowa.apk
adb shell am start -W -n $P/io.github.lector81.suplus.MainActivity
sleep 5
widac || koniec "aplikacja sie nie uruchomila"
echo "przed: $(wersja)"
adb shell run-as $P mkdir -p files
adb shell run-as $P cp /data/local/tmp/nowa.apk files/nowa.apk
adb logcat -c
adb shell am broadcast -n $P/io.github.lector81.suplus.ProbaReceiver
i=0; while [ $i -lt 60 ]; do case "$(wersja)" in 9.9.9*) break;; esac; i=$((i+1)); sleep 2; done
case "$(wersja)" in 9.9.9*) echo "OK zainstalowana bez pytania: $(wersja)";; *) koniec "nowa wersja sie nie zainstalowala";; esac
i=0; while [ $i -lt 20 ]; do widac && { sleep 3; widac && echo "OK panel wrocil na ekran"; adb exec-out screencap -p > proba.png; exit 0; }; i=$((i+1)); sleep 2; done
koniec "panel nie wrocil na ekran po aktualizacji"
