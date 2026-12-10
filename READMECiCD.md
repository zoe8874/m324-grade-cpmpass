# CI/CD mit GitHub Actions

Repository: [Keno-U/cicd-uebung](https://github.com/Keno-U/cicd-uebung)

---

## Aufgabe 1.1: Begriffe

| Begriff | Bedeutung |
|---|---|
| **Workflow** | Automatisierter Ablauf, definiert als YAML-Datei in `.github/workflows/`. Besteht aus einem oder mehreren Jobs |
| **Event** | Auslöser eines Workflows, z. B. `push`, `pull_request` oder `workflow_call` |
| **Job** | Gruppe von Steps, die auf **einem Runner** ausgeführt werden. Jobs laufen standardmässig parallel, mit `needs` nacheinander |
| **Step** | Einzelner Arbeitsschritt in einem Job: entweder ein Shell-Befehl (`run`) oder eine Action (`uses`) |
| **Action** | Wiederverwendbarer Baustein, z. B. `actions/checkout` |
| **Runner** | Maschine (VM oder Container), auf der ein Job läuft, z. B. `ubuntu-latest` |

```
Workflow (.yml)
├── Event (on: push)
├── Job 1 (runs-on: ubuntu-latest)
│   ├── Step 1
│   └── Step 2
└── Job 2 (needs: Job 1)
    ├── Step 1
    └── Step 2
```

---

## Aufgabe 1.2: Wann ist ein Workflow erfolgreich?

- **Success:** Alle Steps aller Jobs enden mit Exit-Code `0`.
- **Failure:** Sobald ein Step einen Exit-Code ungleich `0` liefert, schlägt der Step fehl und damit auch der Job und der ganze Workflow.
- **Skipped:** Jobs, die mit `needs` von einem fehlgeschlagenen Job abhängen, werden nicht ausgeführt.
- **Cancelled:** Der Workflow wurde manuell oder durch einen neueren Run abgebrochen.

| Job A | Job B (`needs: A`) | Workflow |
|---|---|---|
| Success | Success | Success |
| Failure | Skipped | Failure |
| Success | Failure | Failure |

---

## Aufgabe 1.3: Jobs und Reihenfolge

`build_1` und `build_2` laufen parallel. `test_1` und `test_2` starten erst, wenn beide Builds erfolgreich sind.

`.github/workflows/build-test.yml`

```yml
name: Build and Test

on: [push]

jobs:
    build_1:
        runs-on: ubuntu-latest
        steps:
            - run: echo "${{ github.job }}"

    build_2:
        runs-on: ubuntu-latest
        steps:
            - run: echo "${{ github.job }}"

    test_1:
        needs: [build_1, build_2]
        runs-on: ubuntu-latest
        steps:
            - run: echo "${{ github.job }}"

    test_2:
        needs: [build_1, build_2]
        runs-on: ubuntu-latest
        steps:
            - run: echo "${{ github.job }}"
```

![Build and Test](docs/cicd/build-test.png)

---

## Aufgabe 1.4: Images

Mit `container:` läuft ein Job in einem Docker-Image statt direkt auf dem Runner.

`.github/workflows/images.yml`

```yml
name: Images

on: [push]

jobs:
    hi_alpine:
        runs-on: ubuntu-latest
        container: alpine
        steps:
            - run: |
                echo "Hi from Alpine"
                cat /etc/os-release

    hi_busybox:
        runs-on: ubuntu-latest
        container: busybox
        steps:
            - run: echo "Hi from BusyBox"

    hi_default:
        runs-on: ubuntu-latest
        steps:
            - run: |
                echo "Hi from Ubuntu"
                cat /etc/os-release
```

`cat /etc/os-release` zeigt, dass `hi_alpine` wirklich in Alpine Linux läuft und `hi_default` in Ubuntu.

![Images](docs/cicd/images.png)

---

## Aufgabe 2.1: C++ kompilieren und testen

`main.cpp`

```cpp
#include <iostream>

int main() {
    std::cout << "Hello World" << std::endl;
    return 0;
}
```

`.github/workflows/cpp.yml`

```yml
name: C++ Build and Test

on: [push]

jobs:
    build:
        runs-on: ubuntu-latest
        steps:
            - uses: actions/checkout@v5
            - run: |
                mkdir bin
                g++ -o bin/hello main.cpp
            - uses: actions/upload-artifact@v4
              with:
                name: hello
                path: bin/hello
                retention-days: 1

    test:
        needs: build
        runs-on: ubuntu-latest
        steps:
            - uses: actions/download-artifact@v4
              with:
                name: hello
                path: bin
            - run: |
                chmod +x bin/hello
                ./bin/hello
```

| Teil | Bedeutung |
|---|---|
| `actions/checkout` | holt den Code des Repos auf den Runner |
| `upload-artifact` / `download-artifact` | Jeder Job läuft auf einem eigenen Runner. Das kompilierte Programm wird deshalb als Artifact zwischen den Jobs weitergegeben |
| `retention-days: 1` | Das Artifact wird nach einem Tag gelöscht |
| `chmod +x` | Beim Upload gehen die Dateirechte verloren, deshalb muss das Programm wieder ausführbar gemacht werden |

Ergebnis: Das Artifact `hello` (2.58 KB) wurde erstellt, und der Job `test` gibt `Hello World` aus.

![C++ Artifact](docs/cicd/cpp-artifact.png)

> Die Warnung „Node.js 20 is deprecated“ ist nur ein Hinweis von GitHub und hat keinen Einfluss auf das Ergebnis.

---

## Aufgabe 2.2: Reusable Workflows (Include)

`main.yml` ruft `workflow_1.yml` und `workflow_2.yml` auf.

`.github/workflows/main.yml`

```yml
name: Main

on: [push]

jobs:
    call_workflow_1:
        uses: ./.github/workflows/workflow_1.yml

    call_workflow_2:
        uses: ./.github/workflows/workflow_2.yml
```

`.github/workflows/workflow_1.yml` (`workflow_2.yml` analog)

```yml
name: Workflow 1

on:
    workflow_call:

jobs:
    job_1:
        runs-on: ubuntu-latest
        steps:
            - run: echo "Ich bin Workflow 1 (aufgerufen von ${{ github.workflow }})"
```

- `on: workflow_call` bewirkt, dass der Workflow nur läuft, wenn ein anderer Workflow ihn aufruft. Deshalb zeigen „Workflow 1“ und „Workflow 2“ auf GitHub **0 Runs**. Ihre Jobs erscheinen im Run von „Main“.
- In einem aufgerufenen Workflow gehört der `github`-Context zum **aufrufenden** Workflow. `${{ github.workflow }}` gibt daher `Main` aus.
- **Fehler beim ersten Versuch:** Die Dateien hiessen `worflow_1.yml` und `worklfow_2.yml`. Die Meldung „workflow was not found“ verschwand nach dem Umbenennen.

![Main Workflow](docs/cicd/main-reusable.png)

---

## Aufgabe 2.3: Workflow-Variable vs. Job-Variable

`.github/workflows/variables.yml`

```yml
name: Variables

on: [push]

env:
    WORKFLOW_VAR: "Ich gelte im ganzen Workflow"

jobs:
    job_a:
        runs-on: ubuntu-latest
        env:
            JOB_VAR: "Ich gelte nur in job_a"
        steps:
            - run: |
                echo "WORKFLOW_VAR: $WORKFLOW_VAR"
                echo "JOB_VAR: $JOB_VAR"

    job_b:
        runs-on: ubuntu-latest
        steps:
            - run: |
                echo "WORKFLOW_VAR: $WORKFLOW_VAR"
                echo "JOB_VAR: $JOB_VAR"
```

| Job | WORKFLOW_VAR | JOB_VAR |
|---|---|---|
| `job_a` | Ich gelte im ganzen Workflow | Ich gelte nur in job_a |
| `job_b` | Ich gelte im ganzen Workflow | *(leer)* |

| | Workflow-Variable | Job-Variable |
|---|---|---|
| Definiert | `env:` auf oberster Ebene | `env:` innerhalb eines Jobs |
| Gültig in | allen Jobs und Steps | nur in diesem Job |

Zusätzlich gibt es Step-Variablen. Bei gleichem Namen gewinnt die spezifischere Ebene: Step vor Job vor Workflow.

![Variables](docs/cicd/variables.png)

---

## Aufgabe 2.4: Repo-, Branch-, Workflow- und Job-Name ausgeben

`.github/workflows/info.yml`

```yml
name: Info

on: [push]

jobs:
    show_info:
        runs-on: ubuntu-latest
        steps:
            - name: Ausgabe mit Context
              run: |
                echo "Repository: ${{ github.repository }}"
                echo "Branch:     ${{ github.ref_name }}"
                echo "Workflow:   ${{ github.workflow }}"
                echo "Job:        ${{ github.job }}"

            - name: Ausgabe mit Umgebungsvariablen
              run: |
                echo "Repository: $GITHUB_REPOSITORY"
                echo "Branch:     $GITHUB_REF_NAME"
                echo "Workflow:   $GITHUB_WORKFLOW"
                echo "Job:        $GITHUB_JOB"
```

Ausgabe (beide Steps identisch):

```
Repository: Keno-U/cicd-uebung
Branch:     main
Workflow:   Info
Job:        show_info
```

- **Context `${{ github.* }}`:** GitHub setzt den Wert **vor** der Ausführung ein, deshalb steht im Log schon `Run echo "Repository: Keno-U/cicd-uebung"`. Der Context funktioniert überall im YAML, auch in `if:`.
- **Umgebungsvariable `$GITHUB_*`:** Die Shell setzt den Wert erst **während** der Ausführung ein. Das funktioniert nur in `run:`.

![Info](docs/cicd/info.png)

---

## Aufgabe 2.5: Pipeline mit Rule (Deployment nur im Branch `deployment`)

`.github/workflows/pipeline.yml`

```yml
name: Pipeline

on: [push]

jobs:
    build:
        runs-on: ubuntu-latest
        steps:
            - run: echo "Build auf Branch ${{ github.ref_name }}"

    test:
        needs: build
        runs-on: ubuntu-latest
        steps:
            - run: echo "Test auf Branch ${{ github.ref_name }}"

    deployment:
        needs: test
        if: github.ref_name == 'deployment'
        runs-on: ubuntu-latest
        steps:
            - run: echo "Deployment auf Branch ${{ github.ref_name }}"
```

`if: github.ref_name == 'deployment'` ist die Rule: Der Job läuft nur bei einem Push auf den Branch `deployment`.

| Branch | build | test | deployment |
|---|---|---|---|
| `main` | ✅ Success | ✅ Success | ⊘ Skipped |
| `deployment` | ✅ Success | ✅ Success | ✅ Success |

**Branch `main`:**

![Pipeline main](docs/cicd/pipeline-main.png)

**Branch `deployment`:**

![Pipeline deployment](docs/cicd/pipeline-deployment.png)