# Deployment des Notenkompasses

Alle Befehle laufen im Repository-Stamm. Das Makefile leitet an das Projekt in `m324-grade-compass-main` weiter.

| Aufgabe | Workflow | Aufruf |
|---|---|---|
| Tests (A) | `unittest.yml` geplant | `make test` |
| Frontend prüfen (B) | `lint.yml` | `make frontend-ci eslint` |
| Backend prüfen (B) | `lint.yml` | `make checkstyle pmd spotbugs` |
| SonarQube lokal | separat | `make linting` |
| Serverkonfiguration prüfen (B) | lokal | `make compose-check` |
| Frontend veröffentlichen (B) | `pages.yml` | `make frontend-ci pages` baut das Artefakt |
| Backend veröffentlichen (A) | `image.yml` geplant | `make image`, `make push`, `make deploy` geplant |

## Übergabe an Person A

- Das Image heisst `ghcr.io/zoe8874/m324-grade-cpmpass/backend`. Den veröffentlichten Tag als `IMAGE_TAG` setzen.
- Auf dem Server `deploy/compose.yaml` und daneben eine private `.env` nach `deploy/.env.example` ablegen. Ein starkes, eindeutiges `DB_PASSWORD` setzen und den Dateizugriff auf den Deploy-Benutzer beschränken. Bei privatem Image braucht der Server Leserechte auf GHCR.
- Ein HTTPS-Reverse-Proxy auf dem Server leitet an `127.0.0.1:8080` weiter. PostgreSQL bleibt intern. Die REST-Pfade sind `/api/subjects` und `/api/grades`.
- Den öffentlichen Deploy-Schlüssel auf dem Server in `authorized_keys` hinterlegen. Die GitHub-Actions-Secrets heissen `SSH_PRIVATE_KEY`, `SSH_KNOWN_HOSTS`, `SSH_HOST` und `SSH_USER`. Den Hostschlüssel vor dem Speichern mit dem Fingerabdruck der Serverkonsole abgleichen.
- Unter Settings → Pages die Quelle GitHub Actions wählen. Unter Settings → Secrets and variables → Actions → Variables die Variable `BACKEND_URL` auf die HTTPS-Adresse ohne Pfad oder `/api` setzen. Danach `pages.yml` auf `main` starten.
- Geplante Seite [Notenkompass](https://zoe8874.github.io/m324-grade-cpmpass/). CORS erlaubt den Origin `https://zoe8874.github.io` ohne Projektpfad. Hash-Routing ermöglicht das Neuladen von Unterseiten.
- Für die gemeinsame Pipeline können `lint.yml` und `pages.yml` über `workflow_call` eingebunden werden. Dabei die separaten Push-Trigger entfernen, um doppelte Ausführungen zu vermeiden.

---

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

# 3 Linting – Lösungen

Code-Analyse der Applikation Notenkompass mit SonarQube (Community Build 26.11) und SonarScanner (Docker).
Gearbeitet wurde unter Windows 11 mit PowerShell, Docker Desktop und GNU Make.

---

## 3.1 Code Analyse durchführen

### 3.1.1 SonarQube starten und Analyse reproduzieren

**SonarQube starten** (im Hauptverzeichnis):

```powershell
docker compose -f local/compose.yaml up -d sonarqube
```

Danach ist SonarQube unter <http://localhost:9000> erreichbar. Beim ersten Login mit `admin` / `admin` muss das Passwort geändert werden.

**Token erstellen:** Administration → Security → Users → beim User `admin` auf *Update tokens* → Token generieren.
Der Token wird nicht im Projekt gespeichert.

**Coverage-Report und Libraries erzeugen:**

```powershell
cd backend
./mvnw test
./mvnw dependency:copy-dependencies "-DoutputDirectory=target/dependency"
cd ..
```

**Konfiguration** `sonar-project.properties` im Hauptverzeichnis:

```properties
sonar.projectKey=grade-compass
sonar.projectName=Notenkompass

sonar.sources=backend/src/main,frontend/src
sonar.tests=backend/src/test
sonar.test.inclusions=**/*.spec.ts,**/*Test.java,**/*Tests.java

sonar.java.binaries=backend/target/classes
sonar.java.libraries=backend/target/dependency/*.jar
sonar.java.test.binaries=backend/target/test-classes
sonar.java.test.libraries=backend/target/dependency/*.jar
sonar.java.source=25

sonar.coverage.jacoco.xmlReportPaths=backend/target/site/jacoco/jacoco.xml
sonar.coverage.exclusions=frontend/**
```

**Analyse starten** (PowerShell, im Hauptverzeichnis):

```powershell
docker run --rm -e SONAR_HOST_URL="http://sonarqube:9000" -e SONAR_TOKEN="<token>" --network sonar-net -v "${PWD}:/usr/src" sonarsource/sonar-scanner-cli
```

Ergebnis: `ANALYSIS SUCCESSFUL`, das Projekt *Notenkompass* erscheint in SonarQube.

**Anpassungen gegenüber der Anleitung (Windows):**

| Anleitung (Linux) | Windows | Grund |
|---|---|---|
| `SONAR_HOST_URL=http://localhost:9000` | `http://sonarqube:9000` | Der Scanner läuft in einem eigenen Container. Dort zeigt `localhost` auf den Scanner selbst. Im Netzwerk `sonar-net` ist SonarQube über den Containernamen `sonarqube` erreichbar. |
| `-u $(id -u):$(id -g)` | weggelassen | `id` gibt es unter Windows nicht und wird nicht benötigt. |
| `\` als Zeilenumbruch | Backtick `` ` `` oder alles auf einer Zeile | PowerShell-Syntax |
| `-v .:/usr/src` | `-v "${PWD}:/usr/src"` | aktueller Ordner in PowerShell |

SonarScanner legt das Verzeichnis `.scannerwork` an. Es gehört in die `.gitignore`.

### 3.1.2 Analyse mit `make linting` automatisieren

`Makefile` im Hauptverzeichnis:

```make
SONAR_HOST_URL ?= http://sonarqube:9000
SONAR_NETWORK ?= sonar-net
SONAR_TOKEN ?=

.PHONY: coverage linting

coverage:
	mvn -f backend/pom.xml test
	mvn -f backend/pom.xml dependency:copy-dependencies -DoutputDirectory=target/dependency

linting: coverage
	docker run --rm -e SONAR_HOST_URL="$(SONAR_HOST_URL)" -e SONAR_TOKEN="$(SONAR_TOKEN)" --network $(SONAR_NETWORK) -v .:/usr/src sonarsource/sonar-scanner-cli
```

Aufruf:

```powershell
make linting SONAR_TOKEN=<token>
```

- `linting` hängt von `coverage` ab: Zuerst laufen die Tests und das Kopieren der Libraries, danach die Analyse.
- **Der Token steht nicht im Makefile.** `SONAR_TOKEN ?=` ist leer und wird erst beim Aufruf übergeben. Das Makefile wird ins Repository committet, ein Token darin wäre für alle mit Zugriff aufs Repo sichtbar.
- Der `docker run`-Befehl steht auf einer Zeile, weil make unter Windows die Befehle an `cmd` weitergibt und `\` dort nicht als Zeilenumbruch funktioniert.

### 3.1.3 Test Coverage

**Coverage: 0.0 %** (auf 73 Zeilen, die abgedeckt werden müssten).

Die Tests laufen (53 Tests, alle erfolgreich), aber SonarQube erhält keinen Coverage-Report:

```
WARN  No coverage report can be found with sonar.coverage.jacoco.xmlReportPaths='backend/target/site/jacoco/jacoco.xml'
```

JaCoCo ist in der `pom.xml` nicht eingerichtet, deshalb entsteht keine `jacoco.xml`. Ohne Report wertet SonarQube jede Zeile als ungetestet.

### 3.1.4 Befunde mit dem Standard-Profil (Sonar way core)

| Art | Anzahl | Ort |
|---|---|---|
| Bugs (Reliability) | **2** | Frontend |
| Vulnerabilities (Security) | **0** | – |
| Code Smells (Maintainability) | **0** | – |

Die beiden Bugs:

| Datei | Zeile | Befund |
|---|---|---|
| `frontend/src/app/grades/grade.service.ts` | 15 | Regulärer Ausdruck mit super-linearer Laufzeit (Backtracking) |
| `frontend/src/app/subjects/subject.service.ts` | 10 | gleicher Befund |

Ein solcher regulärer Ausdruck kann bei bestimmten Eingaben sehr viele Möglichkeiten durchprobieren und die Anwendung stark verlangsamen (Risiko für ReDoS).

Im Backend findet *Sonar way core* keinen einzigen Befund, nicht einmal den leeren `catch`-Block im `GradeService`. Das Profil enthält nur wenige, besonders wichtige Regeln.

### 3.1.5 Befunde mit Sonar way comprehensive

Für alle Sprachen (CSS, HTML, Java, TypeScript) wurde unter *Policies → Quality Profiles* das Profil **Sonar way comprehensive** zugewiesen. In dieser SonarQube-Version heisst die Sprache *Web* in der Oberfläche *HTML*.

| Bereich | Sprachen | Befunde |
|---|---|---|
| Backend | Java | **20** |
| Frontend | TypeScript (5) + HTML (2) + CSS (0) | **7** |
| **Total** | | **27** |

Vergleich:

| | Sonar way core | Sonar way comprehensive |
|---|---|---|
| Backend | 0 | 20 |
| Frontend | 2 | 7 |
| Total | 2 | 27 |

*Sonar way comprehensive* hat deutlich mehr Regeln aktiv (z. B. Java: 608 statt 263) und meldet auch ungenutzte Imports und Felder, `System.out` statt Logger, auskommentierten Code und Verstösse gegen Namenskonventionen.

---

## 3.2 Befunde im Backend korrigieren

### 3.2.1 Beurteilung aller 20 Befunde

**`grade/GradeService.java`**

| Zeile | Regel | Befund | Entscheid | Begründung |
|---|---|---|---|---|
| 5 | S1128 | Ungenutzter Import `java.util.Map` | korrigieren | toter Code |
| 16 | S9438 | Feld `repository` → `final` | korrigieren | Abhängigkeit ändert nach dem Konstruktor nicht |
| 17 | S1068 | Ungenutztes Feld `unusedCounter` | korrigieren | wird nirgends verwendet |
| 17 | S9438 | `unusedCounter` → `final` | erledigt sich | Feld wird entfernt |
| 24 | S106 | `System.out` statt Logger | korrigieren | Logger ist filter- und konfigurierbar |
| 26 | S1481 | Ungenutzte Variable `unusedVariable` | korrigieren | toter Code |
| 26 | S1854 | Nutzlose Zuweisung an `unusedVariable` | erledigt sich | Variable wird entfernt |
| 37 | S108 | Leerer `catch`-Block | korrigieren | Fehler beim Speichern werden verschluckt |
| 37 | S7467 | `e` durch unbenanntes Muster ersetzen | erledigt sich | `try/catch` wird entfernt |
| 51–55 | S125 | Auskommentierter Code | korrigieren | gehört in die Git-Historie, nicht in den Code |

**`grade/Grade.java`**

| Zeile | Regel | Befund | Entscheid | Begründung |
|---|---|---|---|---|
| 11 | S116 | Feld `Id` | korrigieren → `id` | Java-Namenskonvention |
| 21 | S116 | Feld `Comment` | korrigieren → `comment` | Java-Namenskonvention |
| 19 | S1135 | TODO-Kommentar (Datum) | **akzeptieren** | geplante Erweiterung, nicht Teil dieser Aufgabe |
| 20 | S1135 | TODO-Kommentar (Gewichtung) | **akzeptieren** | geplante Erweiterung, nicht Teil dieser Aufgabe |

**`grade/GradeController.java`**

| Zeile | Regel | Befund | Entscheid | Begründung |
|---|---|---|---|---|
| 8 | S1128 | Ungenutzter Import `java.io.IOException` | korrigieren | toter Code |
| 14 | S9438 | Feld `service` → `final` | korrigieren | wie beim Service |

**`subject/Subject.java`**

| Zeile | Regel | Befund | Entscheid | Begründung |
|---|---|---|---|---|
| 11 | S116 | Feld `Id` | korrigieren → `id` | Namenskonvention, einheitlich mit `Grade` |

**Tests**

| Datei | Zeile | Regel | Befund | Entscheid | Begründung |
|---|---|---|---|---|---|
| `GradeIntegrationTest.java` | – | S1220 | Datei liegt in keinem Package | korrigieren | inkonsistent zu allen anderen Tests |
| `SubjectRepositoryTest.java` | 59 | S5778 | Lambda in `assertThatThrownBy` mit mehreren möglichen Exceptions | korrigieren | sonst ist unklar, welcher Aufruf die Exception auslöst |
| `SubjectRepositoryTest.java` | 77 | S5778 | gleich | korrigieren | gleich |

Zusammenfassung: **18 korrigiert** (davon 4, die durch eine andere Korrektur wegfallen), **2 akzeptiert**.

### 3.2.2 Korrekturen

- **`GradeService`**: ungenutzte Imports, Feld und Variable entfernt. `repository` ist `final`. `System.out` ist durch einen SLF4J-Logger ersetzt (`LOG.info("Creating grade for subject {}", ...)`). Der leere `try/catch` wurde **entfernt**, damit ein Fehler beim Speichern weitergegeben wird. Der auskommentierte Code wurde gelöscht. Zusätzlich ist `DEFAULT_COMMENT` jetzt `final` und die Liste in `findAll()` typisiert (`List<GradeResponse>`).
- **`Grade` / `Subject`**: Felder `Id` → `id` und `Comment` → `comment`. Hibernate schreibt Spaltennamen ohnehin klein, die Datenbanktabellen bleiben deshalb unverändert.
- **`GradeController`**: ungenutzter Import entfernt, `service` ist `final`.
- **`SubjectRepositoryTest`**: Das `Subject` wird vor dem Lambda erstellt, im Lambda steht nur noch `repository.saveAndFlush(...)`.
- **`GradeIntegrationTest`**: `package ch.bbzw.m324.grade_compass.grade;` ergänzt. Die Datei enthält nur den Aufgabentext der Übung aus den *Software Tests*, die Klasse selbst wird dort geschrieben.
- **TODOs** in `Grade.java`: in SonarQube als *Accepted* markiert, mit Begründung.

Alle **53 Tests laufen weiterhin erfolgreich**.

### 3.2.3 Erneute Analyse

| | Vorher | Nachher |
|---|---|---|
| Offene Befunde im Backend | 20 | **0** |
| davon korrigiert | – | 18 |
| davon akzeptiert | – | 2 (TODOs) |
| Tests | 53 grün | 53 grün |

### 3.2.4 Befund aus den Software Tests

Der **leere `catch`-Block im `GradeService`** (`java:S108`, Zeile 37):

```java
try {
    grade = repository.save(grade);
} catch (Exception e) {
}
return GradeResponse.from(grade);
```

Schlägt das Speichern fehl, wird die Exception verschluckt. Der Service gibt trotzdem eine `GradeResponse` zurück und der Client erhält *201 Created*, obwohl die Note nie in der Datenbank gespeichert wurde. Mit einem Test, in dem das gemockte Repository beim `save()` eine Exception wirft, wird dieser Fehler sichtbar. Nach der Korrektur wird der Fehler weitergegeben.

---

## 3.3 Tests oder Code Analyse?

### 3.3.1 Beispiele

**Nur ein Test findet:** einen fachlichen Fehler, zum Beispiel eine falsche Rundung (`/ 10.0` statt `/ 100.0`) oder eine falsche Grenze (`value <= 1` statt `value < 1`). Der Code ist für SonarQube korrekt, nur ein Test mit erwartetem Ergebnis merkt, dass das Ergebnis falsch ist.

**Nur SonarQube findet:** den leeren `catch`-Block. Solange die Datenbank funktioniert, laufen alle Tests grün, weil der `catch` nie erreicht wird. SonarQube erkennt das Problem direkt im Code. Ebenso ungenutzte Variablen, auskommentierten Code, `System.out` oder ein Passwort im Code.

### 3.3.2 Weshalb sich die Werkzeuge ergänzen

| | Tests | Code-Analyse |
|---|---|---|
| Prüft | ob der Code das Richtige tut (Verhalten) | wie der Code geschrieben ist (Qualität, Sicherheit) |
| Braucht | die Anforderungen | nur den Code und allgemeine Regeln |
| Arbeitsweise | führt den Code aus | liest den Code, ohne ihn auszuführen |
| Blind für | nicht ausgeführten Code, Qualität ohne Einfluss aufs Verhalten | fachliche Fehler in sauberem Code |

Tests prüfen, **ob** das Programm funktioniert, die Code-Analyse, **wie gut** es gebaut ist. Jedes Werkzeug ist dort blind, wo das andere stark ist. Zusätzlich zeigt SonarQube mit der Coverage, welcher Code noch nicht getestet wird.

---

## 3.4 Zugangsdaten im Code

### 3.4.1 Klasse `AdminConfig`

Datei `backend/src/main/java/ch/bbzw/m324/grade_compass/AdminConfig.java` mit dem Code aus der Aufgabe (ergänzt um `package` und `import`).

### 3.4.2 Reaktion von SonarQube

| | Ergebnis |
|---|---|
| Regel | `java:S2068` – *Credentials should not be hard-coded* |
| Meldung | *'PASSWORD' detected in this expression, review this potentially hard-coded password.* |
| Typ | **Vulnerability**, Software Quality *Security*, Schweregrad *Medium* |
| Anzahl | 2 Befunde: Zeile 8 (`PASSWORD = "Sup3rS3cret!"`) und Zeile 11 (`PASSWORD.equals(password)`) |
| Quality Gate | **Failed** – Bedingung *New issues > 0* verletzt |

In dieser SonarQube-Version sind Security Hotspots *deprecated*. Der Befund erscheint deshalb nicht unter *Security Hotspots*, sondern als Vulnerability auf der Issues-Seite (Tag `former-hotspot`).

### 3.4.3 Vorschlag von SonarQube

Im Tab *How can I fix it?* zeigt SonarQube:

| Noncompliant | Compliant |
|---|---|
| `String password = "Xk9mP2vL8qR4";` | `String password = getEncryptedPassword();` |

Das Passwort soll nicht im Code stehen, sondern **von aussen geladen** werden (Umgebungsvariable, Konfiguration ausserhalb des Repositorys, Secret-Store). Alles im Code ist für jeden mit Repo-Zugriff lesbar und bleibt auch nach dem Entfernen in der Git-Historie.

### 3.4.4 Korrektur

```java
@Configuration
public class AdminConfig {

    private final String adminPassword;

    public AdminConfig(@Value("${app.admin.password:}") String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public boolean isAdmin(String user, String password) {
        return !adminPassword.isEmpty()
                && "admin".equals(user)
                && adminPassword.equals(password);
    }
}
```

- Das Passwort wird über `@Value` aus der Konfiguration gelesen, z. B. über die Umgebungsvariable `APP_ADMIN_PASSWORD`.
- Der leere Standardwert (`:`) verhindert, dass die Anwendung und die Tests ohne gesetzte Variable abstürzen.
- `!adminPassword.isEmpty()` verhindert, dass ohne gesetztes Passwort ein Login mit leerem Passwort möglich ist.

Ergebnis: 0 Befunde, **Quality Gate Passed**, 53 Tests erfolgreich.

---

## 3.5 HTML-Regeln

### 3.5.1 Regel in einem neuen Projekt überprüfen

Gewählte Regel: **`Web:DoctypePresenceCheck`** – *"<!DOCTYPE>" declarations should appear before "<html>" tags* (Bug, Reliability, aktiv in *Sonar way core*).

Testprojekt im Ordner `linting/html-test`:

`sonar-project.properties`
```properties
sonar.projectKey=html-test
sonar.projectName=HTML Test
sonar.sources=.
```

`index.html` ohne DOCTYPE:
```html
<html lang="de">
<head>
  <title>HTML Test</title>
</head>
<body>
  <p>Hallo</p>
</body>
</html>
```

Analyse im Ordner `linting/html-test`:
```powershell
docker run --rm -e SONAR_HOST_URL="http://sonarqube:9000" -e SONAR_TOKEN="<token>" --network sonar-net -v "${PWD}:/usr/src" sonarsource/sonar-scanner-cli
```

| Schritt | HTML | Ergebnis |
|---|---|---|
| 1 | ohne `<!DOCTYPE>` | 1 Befund: *Insert a <!DOCTYPE> declaration to before this <html> tag.* (`index.html`, Zeile 1) |
| 2 | `<!DOCTYPE html>` ergänzt | 0 Befunde |

Die Regel funktioniert wie beschrieben.

---

## 3.6 Dokumentation prüfen

### 3.6.1 Neues Quality Profile

*Policies → Quality Profiles → Java → Sonar way core → ⋮ → Extend* mit dem Namen **Sonar way core + Javadoc**.
Ein erweitertes Profil erbt alle Regeln von *Sonar way core* und übernimmt spätere Änderungen daran automatisch.

### 3.6.2 Javadoc-Regel aktivieren

Im neuen Profil wurde die Regel **`java:S1176`** – *Public types, methods and fields (API) should be documented with Javadoc* – aktiviert.

### 3.6.3 Analyse mit dem neuen Profil

Das Profil wurde dem Projekt für Java zugewiesen.

| Parameter `forClasses` | Befunde |
|---|---|
| `**.api.**` (Standard) | **0** |
| `**` (alle Klassen) | **40** |

**Grund für 0 Befunde:** Der Parameter `forClasses` steht standardmässig auf `**.api.**`. Die Regel prüft damit nur Klassen in einem Package, das `api` enthält. Die Klassen des Notenkompass liegen in `ch.bbzw.m324.grade_compass`, `...grade` und `...subject`, keines davon enthält `api`. Nach dem Ändern auf `**` prüft die Regel alle Klassen.

Gemeldet werden fehlende Javadoc-Kommentare bei Klassen, Records, Interfaces, Konstruktoren, Methoden und öffentlichen Feldern (z. B. `Grade.comment`). Einfache Getter und Setter sind von der Regel ausgenommen.

### 3.6.4 `SubjectService` dokumentieren

Die Klasse `SubjectService` wurde vollständig mit Javadoc dokumentiert: Klasse, Konstruktor und die Methoden `create`, `findAll`, `update` und `delete`, jeweils mit `@param`, `@return` und `@throws`. Beispiel:

```java
/**
 * Legt ein neues Fach an.
 * <p>
 * Leerzeichen am Anfang und am Ende des Namens werden entfernt.
 *
 * @param request Anfrage mit dem Namen des neuen Fachs
 * @return das gespeicherte Fach inklusive der vergebenen ID
 * @throws ResponseStatusException mit Status 409 (Conflict), wenn bereits
 *                                 ein Fach mit diesem Namen existiert
 */
public SubjectResponse create(CreateSubjectRequest request) { ... }
```

| | Befunde `java:S1176` |
|---|---|
| vorher | 40 |
| nachher | **34** |

Die 6 Befunde in `SubjectService` (Klasse, Konstruktor, 4 Methoden) sind verschwunden.

# 5 Git – Lösungen

## 5.1 Lokales vs. remote Repository

| | Lokales Repository | Remote Repository |
|---|---|---|
| Ort | auf dem eigenen Computer | auf einem Server, z. B. GitHub |
| Zugriff | nur die Person an diesem Computer | alle mit Berechtigung (Team) |
| Zweck | Arbeitskopie: ändern, committen, Branches erstellen | gemeinsamer Stand, Austausch, Backup |
| Internet nötig | nein, Commits funktionieren offline | ja, für `clone`, `push`, `pull` |

Commits entstehen zuerst nur im lokalen Repository. Mit `git push` werden sie ins remote Repository übertragen, mit `git pull` werden Änderungen vom remote ins lokale Repository geholt.

## 5.2 Repository von GitHub kopieren

```console
git clone <link>
```

`<link>` ist der SSH-Link des Repositorys (GitHub → grüner Button *Code* → Tab *SSH*), z. B. `git@github.com:benutzername/projekt.git`.
Git erstellt im aktuellen Verzeichnis einen Ordner mit allen Dateien und der kompletten Versionsgeschichte. Die Verbindung zum Original wird als `origin` gespeichert.

## 5.3 Änderungen vom remote Repository übernehmen

```console
git pull
```

`git pull` führt zwei Schritte aus:
1. `git fetch`: holt die neusten Commits vom remote Repository
2. `git merge`: führt sie mit dem aktuellen lokalen Branch zusammen

## 4.4 Lokale Änderungen ins remote Repository übertragen

```console
git status
git add <file>
git commit -m "<message>"
git push
```

| Befehl | Wirkung |
|---|---|
| `git status` | zeigt neue, geänderte und gelöschte Dateien |
| `git add <file>` | merkt die Änderung für den nächsten Commit vor (stagen) |
| `git commit -m "<message>"` | speichert die vorgemerkten Änderungen als neue Version (lokal) |
| `git push` | überträgt die lokalen Commits ins remote Repository |

Bei einem neuen Branch braucht der erste Push `git push --set-upstream origin <branch>`.

## 5.5 Wozu werden Branches genutzt?

Ein Branch ist eine eigene Entwicklungslinie, auf der unabhängig vom Hauptstand (`main`) gearbeitet werden kann.

- **Parallel arbeiten:** Mehrere Personen arbeiten gleichzeitig an verschiedenen Aufgaben, ohne sich zu stören.
- **Features entwickeln:** z. B. `feature/video-sharing`. Das Feature wird erst nach Fertigstellung übernommen.
- **Fehler beheben:** z. B. `fix/navbar-bug`, `hotfix/db-crash`
- **Stabilen Stand schützen:** `main` bleibt lauffähig, halbfertiger Code landet nicht dort.
- **Ausprobieren:** Ein Branch kann einfach gelöscht werden, wenn ein Versuch nicht funktioniert.
- **Code Review:** Änderungen können vor dem Merge geprüft werden.

## 5.6 Branches praktisch

Repository `git-uebung` geklont, `README.md` war vorhanden.

```console
git branch develop
git branch doc/readme-instructions

git checkout develop
# main.cpp erstellen
git add main.cpp
git commit -m "Add main.cpp"

git checkout doc/readme-instructions
# README.md ändern (Abschnitt "## Anleitung" ergänzt)
git add README.md
git commit -m "Add instructions to README"
```

Verlauf:

```
* a6a9584 (HEAD -> doc/readme-instructions) Add instructions to README
| * 1415654 (develop) Add main.cpp
|/
* cf09190 (origin/main, origin/HEAD, main) Initial commit
```

| Branch | `README.md` | `main.cpp` |
|---|---|---|
| `main` | unverändert (`# git-uebung`) | nicht vorhanden |
| `develop` | unverändert (`# git-uebung`) | vorhanden |
| `doc/readme-instructions` | geändert (mit Abschnitt *Anleitung*) | nicht vorhanden |

- **`main`:** Der Branch ist unverändert und steht noch auf dem *Initial commit*. Die Arbeit auf den anderen Branches hat ihn nicht beeinflusst.
- **`develop`:** Nur hier existiert `main.cpp`. Die Änderung an der `README.md` aus dem anderen Branch ist nicht sichtbar.
- **`doc/readme-instructions`:** Nur hier ist die `README.md` geändert. `main.cpp` fehlt.

**Fazit:** Jeder Branch ist unabhängig. Änderungen sind nur auf dem Branch sichtbar, auf dem sie committet wurden. Bei `git checkout` tauscht Git die Dateien gegen den Stand des gewählten Branches aus. Vor einem Branch-Wechsel muss committet werden, sonst wandern nicht committete Änderungen mit.

## 5.7 Vorbereitungen beim Mergen

1. **Ziel-Branch auschecken** (`git checkout <ziel>`, prüfen mit `git branch`)
   `git merge <branch>` holt die Änderungen in den *aktuellen* Branch. Man muss also auf dem Branch stehen, der die Änderungen bekommen soll.
2. **Ziel-Branch aktualisieren** (`git pull`)
   Andere könnten inzwischen Änderungen gepusht haben. Ohne Aktualisierung wird in einen veralteten Stand gemergt, was zu abgelehnten Pushes, zusätzlichen Merge-Commits oder Konflikten führt.

Zusätzlich sollten mit `git status` keine nicht committeten Änderungen vorhanden sein.

```console
git status
git checkout main
git pull
git merge develop -m "Merge develop into main"
git push
```

## 5.8 Befehle für den Vorgang mit `develop/gui`

```
main:        0 ── 1 ─────────────── 4 (Merge) ── 5
                   \               /
develop/gui:        2 ────── 3 ───
```

```console
git commit -m "Commit 0"
git commit -m "Commit 1"

git branch develop/gui main
git checkout develop/gui
git commit -m "Commit 2"
git commit -m "Commit 3"
git push --set-upstream origin develop/gui

git checkout main
git pull
git merge develop/gui -m "Merge develop/gui into main"
git commit -m "Commit 5"
git push
```

Vor jedem `git commit` werden die Änderungen mit `git add <file>` gestagt.

## 5.9 Befehle für den Vorgang mit `develop/gui` und `develop/messages`

```
main:              0 ── 1 ───────────────────────── 7 (Merge) ── 8
                         \                         /
develop/gui:              2 ── 3 ────── 6 (Merge) ─
                                \      /
develop/messages:                4 ── 5
```

```console
git commit -m "Commit 0"
git commit -m "Commit 1"

git branch develop/gui main
git checkout develop/gui
git commit -m "Commit 2"
git commit -m "Commit 3"

git branch develop/messages develop/gui
git checkout develop/messages
git commit -m "Commit 4"
git commit -m "Commit 5"

git checkout develop/gui
git merge develop/messages -m "Merge develop/messages into develop/gui"

git checkout main
git pull
git merge develop/gui -m "Merge develop/gui into main"
git commit -m "Commit 8"
git push
```

`develop/messages` zweigt von `develop/gui` ab (zweiter Parameter von `git branch` = Basis). Zuerst wird `develop/messages` in `develop/gui` gemergt (6), danach `develop/gui` in `main` (7).

## 5.10 Merge-Konflikt

Vorbereitung:

```console
git checkout main
# greet.py: print("Hi")
git add greet.py
git commit -m "Add greet.py"

git branch ux/friendly-text main
git branch ux/session-end ux/friendly-text

git checkout ux/friendly-text
# greet.py: print("Welcome")
git add greet.py
git commit -m "Change greeting to Welcome"

git checkout ux/session-end
# greet.py: print("Hi") / print("See you")
git add greet.py
git commit -m "Add goodbye message"
```

### 5.10.1 Merge-Befehl

```console
git checkout ux/friendly-text
git merge ux/session-end -m "Merge ux/session-end into ux/friendly-text"
```

Ergebnis:

```
Auto-merging greet.py
CONFLICT (content): Merge conflict in greet.py
Automatic merge failed; fix conflicts and then commit the result.
```

### 4.10.2 Konflikt beheben

Inhalt von `greet.py` nach dem fehlgeschlagenen Merge:

```
<<<<<<< HEAD
print("Welcome")
=======
print("Hi")
print("See you")
>>>>>>> ux/session-end
```

- zwischen `<<<<<<< HEAD` und `=======`: Current Change (`ux/friendly-text`, Ziel des Merges)
- zwischen `=======` und `>>>>>>> ux/session-end`: Incoming Change (`ux/session-end`)

**Ursache:** Beide Branches haben dieselbe Stelle verändert. `ux/friendly-text` hat `Hi` durch `Welcome` ersetzt, `ux/session-end` hat `Hi` behalten und `See you` ergänzt. Git kann nicht automatisch entscheiden.

**Lösung:** Beide Absichten übernehmen, also die neue Begrüssung und die Verabschiedung. Die Konfliktmarkierungen werden entfernt:

```python
print("Welcome")
print("See you")
```

Merge abschliessen:

```console
git add greet.py
git commit -m "Merge ux/session-end into ux/friendly-text"
```

Ergebnis:

```
*   4dc7321 (HEAD -> ux/friendly-text) Merge ux/session-end into ux/friendly-text
|\
| * ec85887 (ux/session-end) Add goodbye message
* | 625ba3e Change greeting to Welcome
|/
* c2a4674 (main) Add greet.py
```

Der Merge-Commit `4dc7321` hat zwei Vorgänger und enthält die Änderungen beider Branches. `git status` meldet `nothing to commit, working tree clean`.