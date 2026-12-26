# Code legacy and refactoring: DevOps project

## What it does

This project takes AltoroJ, a bank app from 2008 with no tests, and makes it safe to change. It adds tests that record what the app does today, then a pipeline, then three refactorings measured with SonarQube before and after.

AltoroJ is a sample online bank written with JSP pages and servlets and no framework. Customers log in, see their accounts and transfer money. Administrators add users and accounts. A REST API offers much the same features under `/api`. The app is insecure on purpose, because it was made to demonstrate security tools.

The diagram is in `architecture.drawio`. The working rules, the "before" figures and the known traps are in `.claude/skills/working-on-altoroj/SKILL.md`.

## Where it stands

| Step | Status |
|---|---|
| 1. Measure the original app | Done |
| 2. Record what it does today in tests | Done, 26 tests |
| 3. Run it in Docker | Done, a login and a transfer work |
| 4. Jenkins pipeline with SonarQube | Done |
| 5. Three refactorings | 1 of 3 done: the login query |
| 6. Measure again and compare | Not started |

## Tools

| Tool | What it does for the refactoring |
|---|---|
| Git | One change per branch. The first commit is the original app, unchanged |
| Maven, JUnit and JaCoCo | Build, tests and coverage with one command |
| SonarQube | Measures the code before and after |
| Jenkins | Runs the tests and the quality check on every push |
| Docker | Runs the old app, SonarQube and Jenkins without installing them |

Kubernetes is left out on purpose. The database lives inside the app, so only one copy can run, and Kubernetes would not help the refactoring.

## Components

| Part | Role |
|---|---|
| `AltoroJ/` | HCL's original app (branch `AltoroJ-3.2`, commit `1919476`), plus what this project adds: `pom.xml`, `mvnw`, `test/` and `Dockerfile` |
| `docker-compose.yml` | Runs the app on this computer |
| `Jenkinsfile` | The pipeline: build and test, then the SonarQube quality gate |
| `ci/` | SonarQube and Jenkins in Docker, configured by files |

The app's Java code is in `AltoroJ/src/com/ibm/security/appscan/altoromutual/`:

| Part | Role |
|---|---|
| `WebContent/` (in `AltoroJ/`) | 26 JSP files, static pages, and the Swagger page for the API |
| `WebContent/WEB-INF/web.xml` | Maps URLs to servlets and filters |
| `WebContent/WEB-INF/app.properties` | Optional features, all switched off |
| `filter/` | `AuthFilter` protects `/bank/*` and `/admin/*`. `ApiAuthFilter` checks the API token. `AdminFilter` protects nothing, because its URL has a typo |
| `servlet/` | 10 servlets, each handling a form or a few URLs |
| `api/` | The REST API, built with Jersey |
| `util/OperationsUtil` | Transfers and feedback |
| `util/ServletUtil` | Settings, sessions, search |
| `util/DBUtil` | Every SQL query, plus the creation of the database and its demo data |
| `model/` | `User`, `Account`, `Transaction`, `Feedback`. The first two also read the database |
| `listener/StartupListener` | Prepares the settings, the log and the database when the app starts |
| `WebContent/WEB-INF/lib/Log4AltoroJ.jar` | The logging class, which exists only as this file |

## Data

The database is Apache Derby, embedded in the app. It has four tables: `PEOPLE`, `ACCOUNTS`, `TRANSACTIONS` and `FEEDBACK`. The app creates it on first use, next to its log: in the `altoroj-data` volume with Docker, in `~/altoro` otherwise.

The demo logins are `jsmith` / `demo1234` for a customer and `admin` / `admin` for the administrator. The others are in `DBUtil.initDB`.

## Build and test

The original build uses Gradle 3.0 and Eclipse. This project adds a Maven build, which needs only a JDK (17 or 27):

```bash
cd AltoroJ
./mvnw clean verify
```

The 26 tests cover the login, the admin forms and the transfers, which are the three parts to refactor. They use a real database but no web server.

### Bugs the tests record

Until it is fixed, each one is marked `a bug, pinned on purpose` in the tests, so that a refactoring cannot change it by accident.

| Bug | Status |
|---|---|
| Logging in with an apostrophe in the name (o'brien) causes a database error | Fixed by refactoring 1, the login query |
| If a transfer fails halfway, the money leaves one account and never reaches the other | To fix in refactoring 3, the transfer |
| A customer can transfer more than they have | Not planned |
| A transfer from an account to itself creates money. The page refuses it in the browser, the server does not | Not planned |
| Changing the password of an unknown user reports success | Not planned |
| The administrator is shown raw database errors | Not planned |

## Run

Build first, then from the project folder:

```bash
docker compose up -d --build
```

Open http://localhost:8080/altoromutual/. Only this computer can reach it. `docker compose down` stops it, and adding `-v` also resets the data.

## Pipeline

```bash
cd ci
./setup.sh              # first start only
docker compose up -d    # every start after that
```

Jenkins is at http://localhost:8081 and SonarQube at http://localhost:9000. The user is `admin`, and the password is in `ci/.env`, which stays out of Git.

Jenkins looks for new commits every two minutes and runs two stages on each branch:

1. **Build and test:** stops when a test fails.
2. **SonarQube quality gate:** stops when the new code has an issue, less than 80% coverage or more than 3% duplication. Coverage and duplication are not checked on changes of fewer than 20 lines.

The gate does not judge the old code, so each refactoring only has to be clean itself. New code means everything changed since the tag `before-refactoring`. `setup.sh` scans that tag and stores it in SonarQube as "original": it is the "before" of the comparison.

SonarQube Community keeps one result per project, so its dashboard shows the last branch scanned.

To watch Jenkins refuse a bad change, follow the demo in `README.md`.

## Key decisions

- **No deployment stage:** the pipeline is there to protect the refactoring.
- **Jenkins asks GitHub for changes:** GitHub cannot reach a laptop.
- **AltoroJ as the legacy app:** it is really old, it has no tests, and its Apache 2.0 license allows reuse.
- **Maven rather than Gradle:** Maven is the tool taught in the course. The library versions stay the same, so the first scan describes the original app.
- **Tests before refactoring:** they record what the app does today, bugs included.
- **Tests in `AltoroJ/test/`:** everything in `src/` is compiled as part of the app.
- **The "Sonar way comprehensive" rules:** SonarQube's default rules ignore complexity.
- **Tomcat 9:** the code uses `javax.servlet`, which Tomcat 10 dropped.
- **Not run as root, and only on `127.0.0.1`:** the app is insecure on purpose.

## Not checked yet

- In the running app, only the login, one transfer and the API's login check have been tried.
- The original Gradle build has not been tried.
