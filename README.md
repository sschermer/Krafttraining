# Trainingsapp

Native Android-App (Kotlin) zur lokalen Erfassung von Krafttraining.

Aktueller Stand: **1.2.5 – Übungskatalog (Vorabversion)**.

## Version 1.2.5

JSON und Excel akzeptieren neue Übungen mit leerer oder unbekannter positiver ID. Die App vergibt interne IDs. Bekannte IDs aktualisieren bestehende Übungen. Nach dem Import für weitere Änderungen neu exportieren. Doppelte IDs oder Namen blockieren die Übernahme.

## Version 1.2.4

Im Übungskatalog alle Übungen als Excel oder JSON exportieren. Nur den eigenen Export bearbeiten. IDs bestehender Übungen beibehalten, bei neuen leer lassen. Messart reps oder time, ProSeite und Archiviert 1 oder 0. Die Vorschau zeigt Fehler und Änderungen vor dem Speichern. Ausgelassene Zeilen bleiben erhalten.

## Version 1.2.3

- Im laufenden Training über das Menü oder am Listenende Übungen nur für diese Sitzung hinzufügen und wieder entfernen. Der Trainingsplan bleibt unverändert.

## Version 1.2.2

- Der Leistungsindex verwendet pro Trainingsplan und Phase die erste gültige Leistung jeder Übung als Referenz. Hinzugefügte Übungen und ausgeführte Ersatzübungen beginnen bei 100; entfernte Übungen fallen aus dem Mittelwert. Wieder hinzugefügte Übungen behalten ihre bisherige Referenz, sofern Messart und Sollsatzanzahl übereinstimmen.
- Veränderte Messarten oder Sollsatzanzahlen erhalten getrennte Referenzen. Ersatzübungen nach bereits absolvierten Sätzen werden anhand der verbleibenden Sollsätze ausgewertet, nicht mit den Sätzen der ursprünglichen Übung vermischt.
- Historische Werte werden neu berechnet. Geänderte Übungsauswahl kann den Index verändern, selbst wenn die übrigen Leistungen gleich bleiben. Nicht normalisierbare Gewichte bleiben ausgeschlossen; geschätzte historische Sollwerte sind weiterhin gekennzeichnet.
- JSON-Auswertungen enthalten zusätzlich `uebungsReferenzen`; `referenzTrainingId` ist nur bei einer gemeinsamen Referenz gesetzt. `referenzUebungen` zählt die im jeweiligen Training betrachteten Übungen, nicht mehr die Übungen des ersten Trainings. Kein Datenbank- oder Backupformatwechsel.

## Version 1.2.1

- Ersatzübungen im Planeditor und im laufenden Training werden über dieselbe suchbare Kategorienansicht wie im Übungskatalog ausgewählt. Suche nach Name, Kategorie oder Gerät; mehrere Kategorien können geöffnet werden.
- Bereits ausgewählte und archivierte Übungen bleiben bei der Ersatzauswahl ausgeschlossen. Im Planeditor bleiben Position und Sollsatzanzahl erhalten; im laufenden Training bleiben bestätigte Sätze und der gespeicherte Plan unverändert.
- Keine Änderung am Datenbank- oder Exportformat.

## Version 1.2.0

- Feste, phasenbezogene Buchstaben-IDs A, B, C … Z, AA, AB … für Trainingspläne; Anzeigenamen bleiben frei änderbar. Neue Phasen starten bei A (leere A/B-Pläne wie bisher); kopierte Pläne werden in der neuen Phase neu ab A nummeriert.
- Migration vorhandener UUIDs pro Phase in Reihenfolge der Planpositionen; Trainings-, Übungs- und Satz-IDs bleiben erhalten. Lokale begonnene Trainings und gespeicherte Empfehlungen werden mitgeführt. Nach einem Update bei extern kopierten UUID-Empfehlungen bitte neu exportieren.
- SQLite-Schema 7, Sicherungsformat 6; Sicherungen der Versionen 1–5 bleiben importierbar.
- Einzeltraining-JSON Schema 4 und Textexporte: historische Soll-Übungen und Satzanzahlen (fehlende Snapshots explizit unbekannt), Leistungsindex inklusive Referenz und Berechnungsgrundlage, Zeitzone, präzise Zeitstempel, aktueller Plan und aktuelle GPT-Vorbelegung getrennt von tatsächlich absolvierten Sätzen.
- JSON-Empfehlungsimport bleibt unverändert Schema 1.


## Version 1.1.0

- Hantelstangen im Übungskatalog verwalten; verwendete Stangen werden beim Löschen archiviert.
- Gewicht pro Satz als Gesamtgewicht oder Scheibengewicht pro Seite erfassen. Stangen-ID, Name und Eigengewicht werden historisch gespeichert. Gesamtgewicht einer symmetrisch beladenen Stange = 2 × Seitengewicht + Stangengewicht.
- Alte Trainingsdaten bleiben unverändert; unbekannte Gewichtsbezüge sind gekennzeichnet und können in der Historie ausdrücklich korrigiert werden. Unklare Gewichte werden nicht als tatsächliche Gewichte verglichen.
- Einzeltraining- und vollständiger Zwischenablageexport enthalten die stabilen IDs, Satz-Gewichtsbezüge, aktuellen Hantelstangen und Planinformationen.
- GPT-Empfehlungen über die Zwischenablage auf der Startseite importieren: Format TrainingsappRecommendation, Schema 1. Prüfung von Quelltraining, Phase, Plan, Übungs-ID, Name, Satz, Gewichtskonvention und Stange. Einzelne Empfehlungen auswählen; Vorbelegung nur für die nächste Einheit desselben Plans, keine automatische Bestätigung von Sätzen. Empfehlungen werden nicht als Historie gesichert und bei einem Backup-Import verworfen.
- Datenbankschema 6, Backupformat 5; ältere Sicherungen bleiben importierbar.


## Version 1.0.0

- Drei Hauptbereiche: Training, Planung und Auswertung; Einstellungen separat.
- Frei benennbare und duplizierbare Trainingspläne mit stabilen IDs, individueller Satzanzahl und explizitem Speichern.
- Kompakte Trainingserfassung mit sichtbaren Vorwerten pro Satz, Abschlussmarkierungen, Satzbemerkungen und Übungswechseln.
- Suchbarer Übungskatalog mit mehreren gleichzeitig geöffneten Kategorien.
- Farbthemes Sage, Forest und Graphite.
- Leistungsindex pro Trainingsplan und Phase (erste Einheit als Referenz, reguläre Sätze voll, Zusatzsätze zu einem Drittel, RIR nicht berücksichtigt), einschließlich Gesamtsatzanzahl. Vergleichbare Übungen werden gleich gewichtet. Ältere Einheiten ohne historisch erfasste Sollsatzanzahl verwenden eine als geschätzt gekennzeichnete Zwei-Satz-Annahme.
- Datenbankmigration auf Schema 5; vollständiges JSON-Backup Version 4 mit Import älterer Formate 1–3.
- Die Oberfläche bleibt in Kotlin mit nativen Android Views implementiert; es wurden keine neuen UI-Abhängigkeiten eingeführt.
- Vor Installation der Vorabversion wird eine externe JSON-Sicherung empfohlen. Die Bedienung auf einem realen Gerät ist noch zu prüfen.

Die nachstehenden älteren Versionsbeschreibungen dokumentieren den damaligen Funktionsstand.

## Version 0.1 – erster Implementierungsstand

- 43 vorinstallierte Übungen in 8 Kategorien (inklusive Wandsitz, Plank und Side Plank)
- Eigene Übungen und Kategorien hinzufügen bzw. bearbeiten
- Trainingspläne A und B mit frei wählbaren Übungen
- Vor Trainingsbeginn Abfrage, ob Konditionstraining durchgeführt wurde (Art und Dauer)
- Zwei voreingestellte Sätze je Übung, weitere über **+ Satz**
- Gewichtseingabe pro Seite, Wiederholungen, Sekunden bei isometrischen Übungen und optional RIR
- Zuletzt erfasste Werte werden beim nächsten Training als Eingabevorschlag verwendet
- SQLite-Datenbank speichert Trainingseinheiten dauerhaft
- Fortschrittstabelle: chronologisch links nach rechts; neueste Ergebnisse ganz rechts; `30 / 10-10`, `45s-40s`
- Einfaches Liniendiagramm pro Übung
- Körpergewicht jederzeit mit Datum/Uhrzeit erfassen und als Verlauf ansehen
- Export als XLSX, CSV und vollständiges JSON-Backup, Import des JSON-Backups

## Android-Build

Voraussetzungen: Android SDK (API 35, Build Tools 35.0.0) und JDK 17. Der eingecheckte Gradle-Wrapper verwendet **Gradle 8.14.8**; CI verwendet **Temurin 17.0.21.1+2**. Android Gradle Plugin und Kotlin sind ebenfalls auf feste Versionen gesetzt.

```sh
./gradlew --dependency-verification strict :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

GitHub Actions prüft Pull Requests und jeden Push auf `main` mit Unit- und Robolectric-Tests, Android Lint und APK-Builds. Die Gradle-Verifikation prüft die eingecheckten SHA-256-Werte der Abhängigkeiten; Lockdateien fixieren ihre aufgelösten Versionen. Auch der Wrapper und seine Gradle-Distribution besitzen feste Prüfsummen. Abhängigkeitsänderungen müssen zusammen mit ihren Lockdateien und geprüften Verifikationswerten überprüft werden.

Debug-APKs und Testberichte liegen unter **Actions → Android APK → letzter Lauf → Artifacts**. Auf `main` wird außerdem die geprüfte Release-APK mit dem dauerhaften Schlüssel signiert und als Pre-Release veröffentlicht. Eine Debug-APK verwendet einen anderen Schlüssel und ist kein Update für die signierte App.

## Daten und Einschränkungen

Daten bleiben lokal auf dem Gerät. Eine vollständige JSON-Sicherung dient zum Wiederherstellen; beim Import werden aktuelle lokale Daten ersetzt. XLSX ist für die Auswertung, nicht zum Wiederherstellen. Fortschrittskurven zeigen derzeit den jeweils höchsten eingetragenen Gewichts-/Zeitwert pro Training. Vorinstallierte A/B-Pläne sind Beispiele und frei anpassbar. Trainingshistorie bleibt erhalten, wenn Übungen aus Plänen entfernt werden.

**Hinweis zum Gewicht:** Bei Übungen mit `Gewicht pro Seite` ist die Eingabe für jeweils eine Seite vorgesehen, nicht das Gesamtgewicht. Das Kennzeichen bleibt im Export erhalten.

## Weiterentwicklung

- Persistente Trainingszeiträume mit archivierten Planversionen
- Verbesserte Statistiken (Trainingsvolumen, Bestleistungen, Vergleich von Wiederholungen und RIR)
- Ausführlichere Konfigurations- und Filtermöglichkeiten
- Signierte Release-APK nach erfolgreichem Test

Keine personenbezogenen Trainingsdaten in das GitHub-Repository hochladen.


# Android-Signierung und Updates

## Einmalige Einrichtung

Die Trainingsapp verwendet ab Version 0.1.1 einen **festen privaten Release-Schlüssel**.
Die Datei `Trainingsapp-Signierschluessel.p12` wird **niemals** in diesem öffentlichen Repository gespeichert.

Der Besitzer erhält privat zwei Dateien:
1. `Trainingsapp-Signierschluessel.p12` — dauerhafter privater Signierschlüssel; offline sichern.
2. `Trainingsapp-GitHub-Secrets.txt` — enthält die beiden für GitHub Actions benötigten Geheimwerte; getrennt und geschützt sichern.

In GitHub (am Laptop im Browser):
1. `Settings → Secrets and variables → Actions → New repository secret` öffnen.
2. `ANDROID_KEYSTORE_BASE64` mit dem gleichnamigen Wert aus der privaten Textdatei erstellen.
3. `ANDROID_SIGNING_PASSWORD` mit dem gleichnamigen Wert erstellen.
4. Unter `Actions → Android APK → Run workflow → Run workflow` einen neuen Build starten.
5. Nach erfolgreicher Signaturprüfung erscheint eine aktualisierbare APK unter `Releases`.

Der Buildjob erhält keine Signiergeheimnisse und führt Gradle ausschließlich mit Leserechten für das Repository aus. Ein separater Signierjob auf einem frischen Runner übernimmt genau das geprüfte APK-Artefakt, kontrolliert dessen Prüfsumme, Paket, Version und Berechtigungen und signiert es mit Android-SDK-Werkzeugen. Dort werden weder Projektcode noch Gradle ausgeführt. Der temporäre Keystore wird auch bei Fehlern entfernt. Erst ein dritter Job erhält Schreibrechte für die Veröffentlichung.

Bei fehlenden Signiergeheimnissen schlägt der Signierschritt fehl und es wird keine Release-APK veröffentlicht. Die unabhängig erzeugte Debug-APK bleibt als Testartefakt verfügbar.

Der SHA-256-Zertifikatsfingerabdruck ist im Workflow hinterlegt. Signaturen, die
nicht diesem privaten Schlüssel entsprechen, werden nicht veröffentlicht.

## Wichtig beim Umstieg

Die bestehende Version 0.1.0 ist mit einem temporären **Debug-Schlüssel** signiert.
Android akzeptiert die neue Release-Signatur daher **nicht als direktes Update**
über der alten Debug-APK.

Falls bereits Trainingsdaten vorhanden sind:
1. In der alten App **Daten → Sicherung exportieren (.json)** ausführen.
2. Die JSON-Sicherung außerhalb der App speichern.
3. Die alte Debug-App deinstallieren.
4. Die neue **signierte** APK installieren.
5. In der neuen App die JSON-Sicherung importieren.

Danach können zukünftige **signierte** APKs mit derselben `applicationId`,
demselben Schlüssel und höherer `versionCode` ohne Deinstallation installiert
werden. Der Build verwendet dazu die steigende GitHub-Actions-Laufnummer.

Der private Schlüssel und die zugehörigen Passwörter müssen dauerhaft sicher
aufbewahrt werden. Gehen sie verloren, ist eine reibungslose Update-Kette
nicht mehr möglich.

## Technischer Status

- Test-Builds (Debug): unabhängig von den Secrets
- Signierter Build: nur auf `main` nach Einrichtung der Secrets
- `apksigner verify` und Prüfung des Zertifikats vor der Veröffentlichung
- Fest auf Commit-SHAs gesetzte GitHub Actions und getrennte Rechte für Build, Signatur und Veröffentlichung
- SHA-256-Prüfsumme und `release.json` mit Commit, Workflow-Lauf und Versionscode bei jeder neuen Veröffentlichung
- Neue signierte Testversionen unter GitHub Releases, nicht nur Actions-Artefakten

## Version 0.2.0 – Datenintegrität und Bedienung

- Vorherige Gewichte/Wiederholungen bleiben sichtbare **Vorschläge**, zählen aber nie automatisch als absolviert.
- Jeden tatsächlich absolvierten Satz über die **✓-Checkbox** bestätigen; nur diese Sätze werden gespeichert.
- Ein zusätzlich angelegter Satz ist grundsätzlich unbestätigt.
- Die Bestätigung, Eingabewerte und die gewählte Trainingsart A/B werden laufend als lokaler Entwurf gesichert.
- Nach dem Beenden und erneuten Öffnen der App kann ein unterbrochenes Training fortgesetzt werden.
- Unvollständige Sätze werden nicht stillschweigend in die Historie übernommen.
- Der Bildschirm behält nach „+ Satz“/„− Letzter Satz“ seine Scrollposition.

### Update-Hinweise

**Erste signierte Installation:** Die alte Debug-APK hat eine andere Signatur. Vor deren Deinstallation eine JSON-Datensicherung erstellen, wenn Trainingsdaten vorhanden sind. Anschließend die erste signierte APK installieren und die Sicherung importieren. Danach können Versionen mit demselben Release-Schlüssel und höherer Versionsnummer ohne Neuinstallation aktualisiert werden. Die Signierung muss im CI erst mit beiden GitHub-Secrets eingerichtet sein.

## Version 0.3.0 – Trainingsphasen, Datumsänderung und Kategorien

- Datenbankversion 2: vorhandene Trainingsdaten/Übungen/Pläne werden **ohne Löschung** in die erste Trainingsphase überführt.
- Auf Start und Training: **Training erstellen** → leeren A/B-Plan beginnen oder bisherigen Plan kopieren.
- Die vorherige aktive Phase wird bei Erstellung der neuen Phase archiviert; alternativ explizit über **Trainingsphase abschließen**.
- Archivierte Pläne bleiben nachvollziehbar und werden nicht rückwirkend verändert.
- Auswahl des Trainingsplans: Kategorien zunächst geschlossen; **immer nur eine** geöffnet; Anzahl ausgewählter Übungen erscheint **in Klammern** hinter jeder Kategorie.
- Die Trainingszeit kann vor und während der Erfassung frei auf ein zurückliegendes Datum/Uhrzeit eingestellt werden. Auch gespeicherte Einheiten lassen sich im Verlauf nachträglich bearbeiten (inkl. Sätzen, RIR und Konditionsangaben).
- In der Auswertung lässt sich eine Phase oder **Alle Phasen** auswählen.
- JSON-Backups enthalten jetzt die Trainingsphasen. **Alte Sicherungen (Formatversion 1) bleiben importierbar**.
- CSV und XLSX enthalten Phasenzuordnung; die XLSX-Datei besitzt ein eigenes Blatt für Trainingsphasen.
- Ein noch nicht abgeschlossenes Training blockiert den Phasenwechsel zum Schutz der Entwurfsdaten.

Versionsfolge: signierte APKs verwenden unverändert `de.trainingsapp` und denselben privaten Signierschlüssel; GitHub Actions versieht sie mit fortlaufenden `versionCode`-Werten.

## Version 0.3.1 – Kategorien und Körpergewicht

- Die Übungskategorien sind sowohl unter **Training** (A/B-Plan) als auch unter **Übungen** (Katalog) einklappbar. Standardmäßig ist keine Kategorie geöffnet.
- Tippen auf die Kategorie öffnet oder schließt sie; es kann nur **eine gleichzeitig** geöffnet sein.
- Das Kürzel `(n)` neben dem Namen zeigt, wie viele Übungen dieser Kategorie im gewählten A-/B-Plan enthalten sind. Im Katalog können Übungen direkt angehakt und wieder abgewählt werden.
- Ein Knopf namens **„Training erstellen“** wird auf Wunsch **nicht** angezeigt. Die bestehende Phasenverwaltung bleibt unter „Neue Trainingsphase“ in der Übersicht erhalten.
- Ein eigener Tab **Gewicht** ist dauerhaft sichtbar: Körpergewicht samt frei wählbarem Messdatum/Uhrzeit erfassen, ändern und löschen.
- Zeitreihendiagramm für das Körpergewicht mit Zeitfiltern 7/30/90 Tage, 1 Jahr und gesamter Zeitraum; Anzeige des Gewichtsverlaufs und der Änderung im Zeitraum.
- Alle Gewichtsmessungen bleiben lokal gespeichert und gehen weiterhin in JSON-Backups sowie XLSX-Exporte ein.


## Version 0.3.2 – Leere A/B-Pläne beim ersten Start

- Bei einer **Neuinstallation** werden keine Übungen mehr automatisch in Training A oder B eingetragen. Der Übungskatalog selbst bleibt mit allen Übungen befüllt.
- Die Startseite zeigt bei einem leeren Plan eine eindeutige Aufforderung, Übungen selbst auszuwählen, statt einen leeren Trainingsstart anzubieten.
- **Wichtig bei Updates:** Bereits vorhandene A/B-Pläne werden absichtlich **nicht automatisch gelöscht**, um individuell angepasste Pläne zu schützen.
- Auf einem schon verwendeten Gerät lassen sich bestehende Pläne bei Bedarf im Bereich `Training` über `A/B-Pläne vollständig leeren` und anschließende Bestätigung zurücksetzen. Gespeicherte Trainingseinheiten und archivierte Phasen bleiben erhalten.

## Version 0.3.3 – Korrigierte Fortschrittstabelle

- Der Fehler entstand, weil der allgemeine Layout-Helfer die festgelegte Zellenhöhe wieder durch `WRAP_CONTENT` ersetzte. Jetzt werden Zellen direkt mit festen Layoutparametern eingesetzt.
- Übungsnamen und Ergebniszellen besitzen dasselbe Zeilenraster (76 dp), die gesamte Kopfzeile 44 dp.
- Namen können bis zu drei Zeilen haben; Datumsüberschriften erscheinen ohne Zeilenumbruch als `dd.MM.yy`.
- Linke Übungsspalte bleibt fixiert, die Ergebnis-Spalten horizontal scrollen. Trainingsdaten und Datenbank bleiben unverändert.

## Version 0.4.0 – Fortschrittsfarben und Einzeltraining-JSON

### Fortschrittstabelle
- Erzielte Fortschritte gegenüber dem vorherigen Training mit derselben Übung und demselben Trainingsplan (A/B) erscheinen **grün**, eindeutige Rückgänge **rot**.
- Vergleichsbasis ist das tatsächliche Trainingsdatum (einschließlich rückwirkender Einträge), auch über Trainingsphasen hinweg.
- Vergleichbar sind nur identische Satzzahlen mit vollständigen Werten. Je Satz werden Gewicht und Wiederholungen oder die Haltedauer betrachtet. Es ist ein Fortschritt, wenn mindestens ein Wert steigt und keiner fällt; entsprechend Rückgang, wenn mindestens einer fällt und keiner steigt.
- Bei gemischten Ergebnissen, identischen Leistungen, fehlendem früheren Vergleich oder unterschiedlicher Satzzahl bleibt die Zelle **neutral**.
- RIR wird bewusst nicht als Fortschrittsindikator verwendet. Das Schema ist ein konservativer Vergleich, keine trainingswissenschaftliche Gesamtbewertung.

### Einzeltraining als JSON herunterladen
- Nach dem Speichern fragt die App, ob dieses Training als JSON-Datei heruntergeladen werden soll. Ablehnen verändert die gespeicherte Einheit nicht.
- Jede gespeicherte Einheit erhält auch im Verlauf einen eigenen Button **„Training als JSON herunterladen“**.
- Die exportierte UTF-8-JSON enthält Datum/Uhrzeit, Phase, A/B, vorausgegangene Kondition, alle Übungen und die tatsächlich gespeicherten Sätze mit Gewicht, Wiederholungen, Sekunden und optional RIR.
- Die JSON dient der Auswertung in ChatGPT oder anderen Werkzeugen und enthält nur die gewählte Trainingseinheit. Sie ist **keine Datenbank-Sicherung** und wird nicht durch die vorhandene Backup-Importfunktion akzeptiert.
- Eine direkte Übergabe an einen ChatGPT-Chat ist ausdrücklich nicht vorgesehen.


## Version 0.5.0 – Übungsaustausch, Satznotizen und Updates

- Während laufender Einheiten ist **Übung ersetzen** verfügbar. Die Ersatzübung wird aus dem einklappbaren Übungskatalog gewählt, ein Grund kann optional eingegeben werden. Der A/B-Plan bleibt unverändert.
- Vorher bestätigte Sätze der ursprünglichen Übung bleiben mit ihren tatsächlichen Übungswerten erhalten; der Austausch wird als eigener Datensatz gespeichert, unabhängig davon, ob vor dem Wechsel ein Satz abgeschlossen war.
- **Austausch rückgängig** ist verfügbar, solange die neue Ersatzübung noch keinen bestätigten Satz hat und nicht erneut ersetzt wurde.
- Jeder Satz hat eine optionale Bemerkung; diese wird im Entwurf, beim Speichern, bei nachträglichen Änderungen und in CSV/Excel/JSON mitgeführt.
- Einzeltraining-JSON wird mit Schema 2 exportiert: Feld `bemerkung` je Satz und `uebungswechsel` mit Ausgangsübung, Ersatzübung und Grund.
- SQLite-Schema 3 führt `training_sets.note` und `exercise_swaps` ein; bestehende Daten bleiben erhalten. Vollständige Datensicherungen verwenden Version 3, ältere Versionen 1 und 2 bleiben importierbar.
- **Software-Updates**: automatischer Check bei App-Start, manuelle Suche auf der Startseite und in „Daten“. Update-Kanal: nur stabile Releases oder auch Pre-Releases (Standard). Popup unterscheidet beide und zeigt Version, Build, Größe und Neuerungen.
- Aktionen: „Aktualisieren“, „Später“, „Überspringen“. Übersprungene Updates erscheinen wieder bei manueller Suche.
- Updates werden ausschließlich nach Zustimmung heruntergeladen; HTTPS-Hostliste, Größenlimit, SHA-256-Prüfsumme (seit 0.5.6 verpflichtend) sowie APK-Paketname, Versionscode und Signaturfingerabdruck werden geprüft. Danach Übergabe an den Android-Installer, ohne stilles Installieren.
- Die GitHub-Releasetags werden nach Version **und Buildnummer** verglichen, da auch spätere Builds derselben Version eine höhere Android-`versionCode` besitzen.


## Version 0.5.1 – Trainingsdaten in die Zwischenablage

- Nach **Training abschließen und speichern** erscheinen drei Alternativen: **JSON herunterladen**, **Text kopieren** und **Später**.
- **Text kopieren** legt den lesbaren, vollständig strukturierten Inhalt der gespeicherten Trainingseinheit in die Android-Zwischenablage. Datum und Zeit, A/B, Phase, vorangegangene Kondition, sämtliche absolvierten Sätze, Gewichtseinheit, Wiederholungen beziehungsweise Sekunden, RIR, Satzbemerkungen und dokumentierte Übungswechsel bleiben erhalten.
- Im **Verlauf** kann jede gespeicherte Trainingseinheit sowohl als JSON-Datei exportiert als auch als lesbarer Text in die Zwischenablage kopiert werden.
- Im Bereich **Daten & Sicherung** erscheint unmittelbar neben dem vollständigen JSON-Backup die Option **Alle Trainingsdaten als Text kopieren**. Der lesbare Text umfasst alle Trainingsphasen und A/B-Pläne, die vollständige Trainingshistorie, Satzbemerkungen, Übungswechsel, Gewichtsmessungen und den Übungskatalog einschließlich archivierter Übungen.
- Nur die Zwischenablage wird beschrieben; es gibt keine automatische ChatGPT-Verbindung, keinen Upload und keine API-Kosten. Der kopierte Text ist zur Auswertung gedacht, nicht als wiederherstellbare JSON-Datensicherung.
- Version **0.5.1** wird als Pre-Release veröffentlicht und besitzt einen höheren Android-Versioncode als **0.5.0 Build 51**, damit die automatische und manuelle Updateprüfung getestet werden kann.

## Version 0.5.2 – Stabilere Updatesuche mit Diagnose

- Fehlerursache: Die bisherige automatische Updatesuche wurde nur beim vollständigen Erstellen einer frischen Activity gestartet, nicht bei der Wiederaufnahme einer weiterhin laufenden Activity. Die Prüfung wird nun beim Wiederöffnen im Vordergrund aufgerufen, mit Drosselung gegen wiederholte GitHub-Anfragen.
- Diagnose: Unter Daten → Update-Einstellungen stehen letzter Suchzeitpunkt und ein lesbarer Status einschließlich Fehlergrund. Bei manueller Prüfung erscheint die konkrete Ursache statt einer pauschalen Meldung.
- Absicherung: Unit-Tests prüfen die Erkennung von v0.5.1-build54 gegenüber installiertem 0.5.0 Build 51, nur stabile Releases, übersprungene Builds und spätere Builds derselben Versionsnummer.
- Die bestehenden Installationsprüfungen für Signatur, Paket, Android-Versioncode, Download-Herkunft und Prüfsumme bleiben erhalten.
- Die 0.5.2-APK wird als Pre-Release veröffentlicht.

## Version 0.5.3 – Ein Trainingsplan-Reiter und Pull-to-Refresh

- Die Navigation besitzt jetzt fünf Bereiche: Start, Trainingsplan, Verlauf, Gewicht und Daten. Der bisherige separate Reiter Übungen entfällt, ebenso die doppelte A/B-Übungsauswahl.
- Der Trainingsplan-Reiter kombiniert A/B-Auswahl, Kategorien als aufklappbare Abschnitte, Checkboxen zur Planaufnahme, eigene Übungen und eigene Kategorien, Übungsbearbeitung, Archivieren/Reaktivieren, Anzeige archivierter Übungen, Training starten, Phase anlegen/abschließen und Plan leeren. Katalogpflege ist auch ohne aktive Phase möglich.
- Über jeder Hauptseite liegt ein Android-SwipeRefreshLayout. Eine senkrechte Wischgeste nach unten am **oberen Rand des Seiteninhalts** löst eine manuelle GitHub-Updatesuche aus. Der Ladekreis bleibt bis zum Abschluss oder Fehler der Netzabfrage sichtbar; ein parallel laufender automatischer Check wird wiederverwendet.
- Die Geste funktioniert auch, wenn der automatische Check in den Update-Einstellungen deaktiviert ist. Ein Update wird weiterhin erst nach ausdrücklicher Zustimmung heruntergeladen. Es werden keine Trainingsdaten gesendet.
- SQLite-Datenbank, Trainingshistorie und vollständige Sicherungsformate bleiben unverändert.

## Version 0.5.4 – Android-App-Icon

- Das freigegebene Hantelmotiv ohne Pfeil ist als zentrierte adaptive Android-Vordergrundgrafik hinterlegt (WebP mit Transparenz).
- Dunkelgrüner Hintergrundverlauf, der zum Farbschema der App passt. Adaptive und runde Launcher-Symbole sowie eine monochrome Variante für Android-Themed-Icons sind vorhanden.
- Die Icon-Einträge sind im AndroidManifest gesetzt. Trainingsdatenbank, Updatefunktion und sonstige App-Funktionen bleiben unverändert.

## Version 0.5.5 – Körpergewicht korrigieren und löschen

- Unter **Gewicht → Messwerte bearbeiten / löschen** steht eine vollständig chronologisch sortierte Liste aller Gewichtsmessungen bereit, unabhängig vom ausgewählten Zeitraum des Diagramms. Die Anzahl gespeicherter Einträge wird direkt auf der Schaltfläche angezeigt.
- Bei jedem Eintrag können Gewichtswert, Datum und Uhrzeit nachträglich bearbeitet werden. Nach dem Speichern wird die Liste erneut angezeigt.
- **Löschen** fragt mit Datum und konkretem Gewichtswert nach einer Bestätigung. Dabei wird ausschließlich die ausgewählte Messung aus der SQLite-Datenbank entfernt. Alle übrigen Gewichts- und Trainingsdaten bleiben erhalten.
- Gewichtskurve, Verlauf, Kennzahlen, JSON-/CSV-/Excel-Export und die Zwischenablage-Auswertung verwenden den aktuellen Datenbankstand und werden nach Änderungen neu dargestellt.
- Das Datenbankschema bleibt unverändert. Die Version wird als signiertes Pre-Release für den Update-Test veröffentlicht.

## Version 0.5.6 – Sicherheits- und Stabilitätskorrekturen

- **Dateiexporte:** Format und ausgewählte Trainingseinheit werden über Activity-Neuerstellung und gespeicherten Prozesszustand hinweg erhalten. Fehlt der Auftrag, wird der Export abgebrochen. Ein verlorener Einzeltraining-Auftrag kann dadurch keine vollständige Sicherung auslösen.
- **JSON-Wiederherstellung:** Dateigröße (maximal 32 MiB), UTF-8, Schema, Typen, Wertebereiche, eindeutige IDs und Datenverknüpfungen werden vor dem Ersetzen geprüft. Gültige Sicherungen der Versionen 1, 2 und 3 bleiben unterstützt. Der Import läuft im Hintergrund und lässt sich abbrechen. Datenbankfehler und Abbrüche vor dem Commit rollen die gesamte Änderung zurück.
- **Unterbrochene Trainings:** Eine erfolgreiche Wiederherstellung erhält innerhalb derselben Datenbanktransaktion eine neue lokale Kennung. Ein alter Trainingsentwurf kann sich auch nach einem Prozessabbruch nicht mit zufällig gleichen IDs an den wiederhergestellten Datenbestand anhängen. Die Kennung enthält keine Trainingsdaten und wird nicht exportiert.
- **CSV und Zwischenablage:** Potenzielle Tabellenformeln in Textfeldern werden beim CSV-Export neutralisiert; numerische Werte bleiben Zahlen. Kopierte Trainingsdaten tragen die Android-Markierung für sensible Zwischenablage-Inhalte.
- **Updates:** Erfolgreiche automatische Suchen haben mindestens 15 Minuten Abstand. Fehler führen zu gestaffelten Wartezeiten; ausdrückliche GitHub-Serverlimits gelten auch für manuelle Anfragen. Manuelle Suchen können den normalen Abstand umgehen. Eine gültige SHA-256-Prüfsumme ist vor dem Anbieten und Installieren eines Updates erforderlich; fehlt sie, wird eine konkrete Meldung angezeigt.
- **Build und Signatur:** Aktualisierte Buildwerkzeuge, feste Action-Commits, Abhängigkeitsverifikation und getrennte Build-, Signier- und Veröffentlichungsjobs. App-ID und bisheriges Signierzertifikat bleiben erhalten. Die neue signierte APK wird als Pre-Release bereitgestellt.

Diese Korrekturen beseitigen konkrete technische Befunde. Ob Google Play Protect eine APK künftig ohne Warnung akzeptiert, lässt sich daraus nicht zusichern.

## Version 0.5.7 – Kategorieauswahl beim Anlegen und Bearbeiten von Übungen

- Im Übungsdialog lassen sich alle vorhandenen Standard- und eigenen Kategorien direkt auswählen. Auch Kategorien mit ausschließlich archivierten Übungen bleiben verfügbar.
- Über **+ Neue Kategorie anlegen** erscheint ein zusätzliches Eingabefeld. Ein neuer Kategoriename wird gemeinsam mit der Übung gespeichert; leere Namen werden abgelehnt. Bereits vorhandene Kategorien werden bei gleicher Schreibweise (unabhängig von Groß-/Kleinschreibung) wiederverwendet.
- Beim Anlegen ist die Kategorie bewusst auszuwählen; beim Bearbeiten ist die bisherige Kategorie vorausgewählt.
- Datenbankschema, bestehende Pläne, Trainingshistorie und Sicherungsformate bleiben unverändert. Die bestehende CI baut, prüft und signiert die APK für das Update.
