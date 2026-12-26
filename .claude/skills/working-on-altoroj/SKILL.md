---
name: working-on-altoroj
description: Use when reading, building, testing, measuring or refactoring AltoroJ, the 2008 JSP/servlet bank in this repo, or when adding its Maven, SonarQube, Docker or Jenkins steps. Also when a build cannot find Log4AltoroJ, a test fails with "Can't find bundle for base name javax.servlet.LocalStrings", SonarQube reports almost no code smells, or two scans disagree.
---

# Working on AltoroJ

AltoroJ is a bank app from 2008 with no tests. The goal is to make it safe to change: record what it does today in tests, change one thing, then measure again with the same scan.

The app is in `AltoroJ/`. Run the Maven commands from there. `details.md` in the project folder has the status, the components, the recorded bugs and what has not been checked yet.

## Safety

The app is insecure on purpose.

- Publish ports on `127.0.0.1` only. Never deploy it where other people can reach it.
- Keep `advancedStaticPageProcessing` off in `app.properties`. It lets visitors run commands on the server.
- The project's repo is `alabelguith-a11y/legacy-code-and-refactoring` on GitHub. Never push to HCL's.

## When to stop

Stop and let the user review:

- the tests, before changing any app code
- each refactoring, before starting the next one
- anything to install, or to change outside the project folder

## Build and test

```bash
./mvnw clean verify
```

This runs the tests, builds `target/altoromutual.war` and writes the coverage report to `target/site/jacoco`. JDK 17 and 27 both work. Maven itself is not installed, so always use `./mvnw`. Tests use their own database in `target/home`, not the real `~/altoro`.

## Measure

SonarQube needs about 2 GB of RAM. The volume keeps the first scan for the before/after comparison.

```bash
docker run -d --name sonarqube -p 127.0.0.1:9000:9000 -v sonarqube_data:/opt/sonarqube/data sonarqube:community
```

At http://localhost:9000, sign in with admin/admin, set a new password and create a token (My Account, Security). Then:

```bash
export SONAR_TOKEN=<token>
# Once, before the first scan: the default rule set ignores complexity.
curl -u "$SONAR_TOKEN:" -X POST http://localhost:9000/api/qualityprofiles/set_default -d language=java --data-urlencode "qualityProfile=Sonar way comprehensive"
./mvnw clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.host.url=http://localhost:9000
```

Baseline before any change (2026-12-26, Java only): 155 code smells, 46 vulnerabilities, 2 bugs, 0% coverage, 0.8% duplication, cyclomatic complexity 357, cognitive complexity 367, 5 methods over the limit of 15, 16.5 h estimated fix time.

For the very first scan, add `-DskipTests` so that the "before" shows 0% coverage. With the current tests it is 23.6%.

## Refactoring

1. Find every caller, pages included: `grep -rn transferFunds src WebContent`.
2. Write tests for what the code does today, and see them pass before changing it. Keep bugs in the tests, marked `a bug, pinned on purpose`.
3. Make one change per branch and keep the behaviour the same.
4. Build, scan, and compare with the baseline.
5. Fix a bug in its own commit, together with the test that recorded it.

The tests in `test/` are the examples to copy: `TransferCharacterizationTest` calls static methods on a real database, and `AdminServletTest` calls a servlet without a web server.

The three changes to present:

| Where | Problem | Change |
|---|---|---|
| `DBUtil.isValidUser` | The login query is built from raw input, like 10 other queries | Prepared statement |
| `AdminServlet.doPost` | One if/else chain, complexity 39 | One small class per action |
| `DBUtil.transferFunds` | Two balance updates without a transaction | One transaction on its own connection. Today all requests share one, so turning off auto-commit there would affect everyone |

Also over the limit: `ServletUtil.searchArticles` (36), `OperationsUtil.doServletTransfer` (26), `DBUtil.getConnection` (16), `ServletUtil.initializeAppProperties` (16).

## Surprising behaviour

The bugs that the tests record are listed in `details.md`. They also show that `jsmith` / `demo1234` always works, because that login is hard-coded. These were only seen in the code:

- `doServletTransfer` looks up the source account in the browser's `AltoroAccounts` cookie. A transfer of 0 reports success.
- `AdminFilter` is mapped to `/adimn/*` (a typo), so any logged-in customer can open `/admin/*`.
- `AdminServlet` ignores the `enableAdminFunctions` switch. `/api/admin/*` obeys it, but reports success even when it did nothing.

## Traps

| Symptom | Cause and fix |
|---|---|
| Build cannot find `Log4AltoroJ` | The class exists only in `WebContent/WEB-INF/lib/Log4AltoroJ.jar`. Keep its system-scope dependency |
| `Can't find bundle for base name javax.servlet.LocalStrings` | Keep `javax.servlet-api` above `javaee-api` in the pom |
| SonarQube shows almost no code smells | It used the default "Sonar way core" rules. Run the `curl` above and scan again |
| Two scans disagree | Always use the Maven command. Scanning the source alone finds only 132 smells and 17 vulnerabilities |
| Tests end up in the war | Everything in `src/` is compiled as the app. Put tests in `test/` |
| Does not start on Tomcat 10 or later (not tried) | The code uses `javax.servlet`. Use Tomcat 9 or older |
| `JAXBContext` or `DataSource` not found, in the startup log | Java 17 no longer includes them. Harmless: only Jersey's XML support is off, and the app uses JSON |
