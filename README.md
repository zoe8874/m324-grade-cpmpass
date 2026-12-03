# Aufgabe 02 – Software Tests

## 1. Tests ausführen

**1.1** Entpacke das ZIP-File und führe im Verzeichnis `backend` die Tests mit `mvn test` aus. Es werden **44 Tests** ausgeführt; keiner schlägt fehl.

```text
[INFO]
[INFO] Tests run: 44, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

**1.2** Das Target `test` im [Makefile](m324-grade-compass-main/Makefile) führt `mvn -f backend/pom.xml test` aus.

**1.3** Das Target `clean` führt Maven `clean` aus und entfernt `backend/target`.

**1.4** Testarten erkennt man an den verwendeten Annotationen und Test-Doubles:

- Unit Tests: `SubjectServiceTest`, `GradeServiceTest`; Mockito-Mocks, kein Spring-Kontext.
- Controller Tests: `SubjectControllerTest`, `GradeControllerTest`; `@WebMvcTest`, MockMvc und gemockte Services.
- Repository Test: `SubjectRepositoryTest`; `@DataJpaTest` und H2.
- Integration Tests: `SubjectIntegrationTest`, `GradeIntegrationTest`; `@SpringBootTest` und H2.
- PostgreSQL Integration Test: `SubjectPostgresTest`; `@SpringBootTest` und Testcontainers.

## 2. Test Coverage

JaCoCo ist im Backend-POM eingebunden. Der HTML-Bericht liegt nach `mvn test` unter `backend/target/site/jacoco/index.html`.

| Package | Line Coverage | Branch Coverage |
|---|---:|---:|
| `subject` | 100 % | 100 % |
| `grade` | 96,3 % | 100 % |

Vor den zusätzlichen Tests fehlten insbesondere Tests für `SubjectService.update()` und `SubjectService.delete()`. Ebenfalls nicht getestet war der Speicherfehlerpfad in `GradeService.create()`. Im aktuellen Bericht bleibt `Grade.setValue()` unabgedeckt.

## 3. Unit Tests für `SubjectService`

Mockito-Tests prüfen `update`: Der Name wird getrimmt und gespeichert; bei unbekannter ID kommt 404 und es wird nicht gespeichert; bei einem doppelten Namen kommt 409 und es wird nicht gespeichert. `delete` löscht ein Fach; bei unbekannter ID kommt 404 und es wird nichts gelöscht.

## 4. Unit Tests für `GradeService`

Ein parametrischer Test prüft 1.0 und 6.0 als gültige Werte sowie 0.99 und 6.01 als ungültige. Weitere Tests prüfen Rundung auf zwei Nachkommastellen und Weitergabe einer Repository-Exception. Ursache war ein leerer `catch`-Block in `GradeService`; er wurde entfernt.

## 5. Controller Tests

`GradeControllerTest` prüft POST-Erfolg (201), fehlende Pflichtfelder (400, Service wird nicht aufgerufen) und GET mit allen Noten. `SubjectControllerTest` prüft PUT und DELETE für Erfolg und unbekannte IDs sowie 400 bei ungültigem Namen. Leerer, nur aus Leerzeichen bestehender oder fehlender Name wird parametrisiert getestet.

## 6. Integration Test

`GradeIntegrationTest` prüft Erstellen und Auflisten, ungültige Note (400, nichts gespeichert) und Rundung. Bei unbekannter `subjectId` wird eine Note derzeit akzeptiert. Das ist fachlich nicht sinnvoll; die Fach-ID sollte vor dem Speichern validiert werden.

## 7. Tests optimieren

Die langsamste Testklasse im vollständigen Lauf war `GradeIntegrationTest` (ca. 15 Sekunden), da Spring-Kontext und Datenbank gestartet werden. Ein wiederverwendeter Spring-Testkontext und schlankes Testdaten-Setup helfen.

Der vollständige Lauf bestand mit **69 Tests**, 0 Fehlern:

```text
[INFO] Tests run: 69, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Das Coverage-Ziel von mindestens 90 % Line Coverage und 100 % Branch Coverage ist erreicht. Das Target `make test` ist vorhanden; da `make` in der Umgebung nicht installiert war, wurde mit `mvnw clean test` geprüft.

## 8. Zusatz: Integration Test mit PostgreSQL

`SubjectPostgresTest` startet `postgres:18` mit Testcontainers und prüft Speichern/Wiederlesen sowie doppelte Namen; beide Tests bestanden. Der Test ist langsamer, weil ein Docker-Container und eine echte Datenbank gestartet werden. Er lohnt sich für PostgreSQL-spezifisches Verhalten und produktionsnahe Datenbanktests.

# Aufgabe 04 – Abhängigkeiten

## 1. Abhängigkeiten verstehen

**1.1** Fehlende Laufzeit-Abhängigkeiten können verhindern, dass die Anwendung startet oder Funktionen wie Datenbankzugriffe funktionieren. Fehlende Build-/Test-Abhängigkeiten verhindern Kompilierung oder Tests; inkompatible Versionen können Laufzeitfehler verursachen.

**1.2** Das aktuelle Backend-`pom.xml` deklariert **11 direkte Abhängigkeiten**. `mvnw dependency:tree` zeigt **107 Einträge** inklusive transitiver Abhängigkeiten.

**1.3** Die Spring-Versionen kommen vom Parent `spring-boot-starter-parent` (hier **4.1.2**); dessen Dependency Management verwaltet kompatible Versionen.

**1.4** `runtime` bedeutet, dass die Abhängigkeit zur Laufzeit verfügbar ist; der PostgreSQL-Treiber wird im Betrieb benötigt. `test` gilt nur für Tests; H2 ist dort die In-Memory-Datenbank. Testcontainers wird ebenfalls nur für Tests gebraucht.

**1.5** Im Frontend sind `dependencies` für den Betrieb der App vorgesehen, `devDependencies` für Entwicklung, Test und Build. `package-lock.json` hält konkrete Versionen fest. `npm install` kann den Lockfile aktualisieren; `npm ci` installiert exakt daraus und schlägt bei Abweichungen fehl.

## 2. Backend als Container

**2.1** Das Backend-Dockerfile verwendet Maven/JDK zum Bauen und ein kleineres JRE-Image zum Ausführen. Zwei Stufen halten Build-Werkzeuge aus dem Laufzeit-Image heraus; `.dockerignore` schliesst `target` aus. Tests werden beim Image-Build übersprungen (`-DskipTests`), da Testcontainers in der isolierten Build-Stufe keinen Docker-Daemon hat.

**2.2** Das Target `make docker` erstellt `grade-compass-backend:latest`.

**2.3** Datenbank und Backend verwenden dasselbe Docker-Netzwerk: `backend_default`. In `DB_URL` muss der Compose-Service `postgres` statt `localhost` stehen, denn `localhost` im Backend-Container bezeichnet den Backend-Container selbst. `GET http://localhost:8080/api/subjects` lieferte HTTP 200.

**2.4** Nach Änderung einer Java-Datei blieb der Dependency-Layer im Cache; die Paketierung dauerte ca. 31 Sekunden. Mit Actuator in `pom.xml` wurde der Dependency-Layer neu gebaut (ca. 53 Sekunden), die Paketierung dauerte ca. 29 Sekunden.

**2.5** Das Target `docker-clean` stoppt Compose und entfernt die vorgesehenen Container und Images.

Gemessene Image-Grössen:

- Version 1.0: ca. **599 MB**
- Version 2.0 mit Actuator: ca. **603 MB**

## 3. Versionen nebeneinander betreiben

**3.1** In Version 2.0 wurde `@Size(max = 50)` gesetzt; der dazu angepasste Testlauf bestand.

**3.2** Die Images liefen gleichzeitig auf Port 8080 (Version 1.0) und Port 8081 (Version 2.0). Ein Name mit 60 Zeichen ergab bei 1.0 HTTP 201 und bei 2.0 HTTP 400. Beide GET-Endpunkte lieferten HTTP 200.

**3.3** Für ein Rollback Version 2.0 stoppen und den Container mit Image 1.0 wieder starten.

**3.4** Gemeinsame Schemaänderungen können die jeweils andere Version beschädigen und einen Rollback erschweren. Änderungen daher schrittweise und rückwärtskompatibel migrieren (z. B. erst erweitern, später entfernen oder umbenennen).

## 4. Zusatz: Frontend als Container

**4.1** Das Frontend-Dockerfile baut die Angular-App mit Node (`npm ci`, `npm run build`) und liefert das Ergebnis mit nginx aus.

**4.2** nginx braucht eine eigene Konfiguration mit `try_files ... /index.html`: Angular verwaltet `/subjects` und `/grades` clientseitig. Ohne Fallback würde nginx bei direktem Aufruf oder Neuladen nach einer Datei suchen und 404 liefern.

**4.3** Das Target `make docker-frontend` baut das Frontend-Image. Es ist ca. **93.1 MB** gross; `/subjects` lieferte HTTP 200.
