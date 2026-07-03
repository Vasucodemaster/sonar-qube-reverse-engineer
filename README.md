# RevQ Platform

**An industrial-grade Reverse Engineering & Quality Analysis platform, built on Spring Boot and SonarQube.**

RevQ takes a Git repository URL, clones it, statically **reverse engineers its architecture**
(classes, packages, inheritance, dependency graph, complexity), and orchestrates a real
**SonarQube quality scan** (bugs, vulnerabilities, code smells, security hotspots, duplication,
coverage, technical debt). Both result sets are exposed through a REST API and a live
dashboard. The default demo target is SonarQube's own open-source codebase
(`https://github.com/SonarSource/sonarqube`) — a fitting stress test, since it means the tool
is used to inspect the very product it integrates with.

This was built as an "industrial" evolution of the classic academic
*"Reverse Engineering and Quality Analysis using SonarQube"* project brief: instead of a manual
report, it is a working, automated, multi-service pipeline.

---

## How it works

```
 ┌──────────────┐    ┌────────────────────┐    ┌──────────────────┐    ┌────────────────────┐
 │  POST         │    │ GitCloneService     │    │ ReverseEngineering │    │ SonarScannerService │
 │  /api/analyses│───▶│ (JGit shallow clone)│───▶│ Service (JavaParser)───▶│ + SonarQubeApiClient │
 └──────────────┘    └────────────────────┘    └──────────────────┘    └────────────────────┘
                                                                                   │
                                                                                   ▼
                                                                     ┌───────────────────────┐
                                                                     │ ProjectAnalysis (JPA)   │
                                                                     │  persisted + exposed on │
                                                                     │  the dashboard / REST   │
                                                                     └───────────────────────┘
```

1. **Clone** — `GitCloneService` shallow-clones the target repo into an isolated workspace per run (JGit).
2. **Reverse engineer** — `ReverseEngineeringService` walks every `.java` file with JavaParser and
   rebuilds: type inventory (class/interface/enum/record), inheritance, field/method counts, an
   approximate McCabe cyclomatic complexity per type, and a package-level dependency graph.
3. **Scan** — `SonarScannerService` shells out to the real `sonar-scanner` CLI against the checked-out
   source, pointed at your SonarQube server.
4. **Fetch metrics** — `SonarQubeApiClient` polls the SonarQube Compute Engine task, then reads back
   bugs, vulnerabilities, code smells, security hotspots, duplication %, coverage %, technical debt,
   and the quality gate status via the SonarQube Web API.
5. **Persist & serve** — everything is saved to `ProjectAnalysis` (H2 by default, Postgres optional)
   and rendered on a live dashboard (blueprint/schematic themed) with a package dependency graph.

## Project layout

```
revq-platform/
├── pom.xml
├── docker-compose.yml          # local SonarQube server + its Postgres store
├── src/main/java/com/revq/platform/
│   ├── config/                 # SonarQubeProperties, RevqProperties, WebClient, async executor
│   ├── controller/              # AnalysisController (REST), DashboardController (UI)
│   ├── service/                 # GitCloneService, ReverseEngineeringService,
│   │                             # SonarScannerService, SonarQubeApiClient,
│   │                             # AnalysisOrchestrationService
│   ├── model/                   # ProjectAnalysis JPA entity, AnalysisStatus enum
│   ├── dto/                     # ArchitectureGraph, ClassNode, AnalysisRequest/Summary
│   ├── repository/              # ProjectAnalysisRepository (Spring Data JPA)
│   └── exception/                # AnalysisException, GlobalExceptionHandler
├── src/main/resources/
│   ├── application.yml
│   ├── templates/dashboard.html
│   └── static/{css,js}/dashboard.*
└── src/test/java/...            # ReverseEngineeringServiceTest
```

## Prerequisites

- **Java 17+** and **Maven 3.8+**
- **Docker** (to run a local SonarQube server via `docker-compose.yml`) — or point at any
  SonarQube server you already have
- **sonar-scanner CLI** on your `PATH` — [download here](https://docs.sonarsource.com/sonarqube-server/latest/analyzing-source-code/scanners/sonarscanner/)
- **Git**

## Running it locally

**1. Start a SonarQube server** (skip if you already have one):

```bash
docker compose up -d
# wait ~60s for SonarQube to finish booting, then open http://localhost:9000
# first login: admin / admin (you'll be forced to change it)
```

**2. Generate a SonarQube token**: in the SonarQube UI go to *My Account → Security → Generate
Token*, and copy it.

**3. Configure RevQ** — either export environment variables or edit `application.yml` directly:

```bash
export REVQ_SONAR_URL=http://localhost:9000
export REVQ_SONAR_TOKEN=squ_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

**4. Build and run:**

```bash
mvn clean package -DskipTests
java -jar target/revq-platform.jar
```

**5. Open the dashboard:** [http://localhost:8080](http://localhost:8080). The repository field
is pre-filled with SonarQube's own repo as the demo target — click **Run analysis** and watch the
status strip move through cloning → reverse engineering → scanning → fetching metrics →
complete. Note: SonarQube's own codebase is large; a first full scan can take several minutes.
Point the field at a smaller repo first if you just want a quick smoke test.

## REST API

| Method | Path                              | Description                                   |
|--------|-----------------------------------|------------------------------------------------|
| POST   | `/api/analyses`                   | Start a new analysis (`{ "repoUrl", "branch" }`) |
| GET    | `/api/analyses`                   | List the 20 most recent runs                   |
| GET    | `/api/analyses/{id}`               | Status + summary metrics for one run            |
| GET    | `/api/analyses/{id}/architecture` | Full reverse-engineered architecture graph (JSON) |

## Configuration reference (`application.yml`)

| Property                          | Env override             | Default                                  |
|------------------------------------|---------------------------|--------------------------------------------|
| `revq.workspace-dir`               | `REVQ_WORKSPACE_DIR`      | system temp dir / revq-workspace           |
| `revq.demo-repo-url`               | `REVQ_DEMO_REPO_URL`      | `https://github.com/SonarSource/sonarqube.git` |
| `revq.max-files-to-parse`          | `REVQ_MAX_FILES`          | `5000`                                     |
| `revq.sonarqube.server-url`        | `REVQ_SONAR_URL`          | `http://localhost:9000`                    |
| `revq.sonarqube.token`             | `REVQ_SONAR_TOKEN`        | *(required)*                               |
| `revq.sonarqube.scanner-command`   | `REVQ_SONAR_SCANNER_CMD`  | `sonar-scanner`                            |

## Running the tests

```bash
mvn test
```

`ReverseEngineeringServiceTest` exercises the JavaParser-based analysis directly against sample
sources (no SonarQube server required) — it checks type discovery, class vs. interface
classification, complexity scoring, and package-level dependency edge derivation.

## Extending it

- Swap H2 for Postgres in production by overriding `REVQ_DB_URL` / `REVQ_DB_DRIVER` and adding
  the `postgresql` driver (already on the classpath).
- The architecture graph JSON (`GET /api/analyses/{id}/architecture`) is generic enough to feed
  any external visualization tool, not just the bundled dashboard.
- `ReverseEngineeringService` currently targets Java sources; the same pipeline shape (clone →
  parse → structural model) generalizes to other languages by swapping the parser.

---

## Uploading this project to GitHub

From inside the `revq-platform/` project folder:

```bash
# 1. Initialize a local git repository (skip if already a repo)
git init

# 2. Stage everything (the .gitignore already excludes target/, data/, IDE files, secrets)
git add .

# 3. Make your first commit
git commit -m "Initial commit: RevQ reverse engineering & quality analysis platform"

# 4. Create a new, empty repository on GitHub
#    Go to https://github.com/new — name it (e.g. "revq-platform"),
#    do NOT initialize it with a README/.gitignore/license (you already have them locally)

# 5. Point your local repo at the new GitHub remote (replace with your own URL)
git branch -M main
git remote add origin https://github.com/<your-username>/revq-platform.git

# 6. Push
git push -u origin main
```

If you'd rather use the GitHub CLI instead of the website for step 4–6:

```bash
gh repo create revq-platform --public --source=. --remote=origin --push
```

**Before your first push**, double-check you haven't committed secrets: `REVQ_SONAR_TOKEN`
should only ever be set as an environment variable or in a local, git-ignored file — never
hard-coded into `application.yml` and committed. The provided `.gitignore` already excludes
`.env` and `*.local` files if you choose to use one.

### Keeping it updated

```bash
git add .
git commit -m "Describe what changed"
git push
```

### Optional: add a CI badge

If you want automated builds on every push, add `.github/workflows/build.yml` running
`mvn -B verify`, then drop a badge like this at the top of this README:

```markdown
![Build](https://github.com/<your-username>/revq-platform/actions/workflows/build.yml/badge.svg)
```
