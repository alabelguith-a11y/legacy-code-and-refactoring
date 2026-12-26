#!/usr/bin/env bash
# First start of SonarQube and Jenkins: creates the password, picks the rules,
# scans the original app as the "before", and gives Jenkins its token.
set -euo pipefail
cd "$(dirname "$0")"
[ ! -e .env ] || { echo "Already set up. To start: docker compose up -d"; exit 1; }
trap 'echo "Setup failed. Run \"docker compose down -v\" here, then try again." >&2' ERR

sonar=http://localhost:9000
export ADMIN_PASSWORD="Aa1!$(openssl rand -hex 12)" SONAR_TOKEN=pending
docker compose up -d sonarqube
until curl -s "$sonar/api/system/status" | grep -q '"status":"UP"'; do sleep 2; done

curl -fsS -u admin:admin -X POST "$sonar/api/users/change_password" \
    -d login=admin -d previousPassword=admin --data-urlencode "password=$ADMIN_PASSWORD"
api() { curl -fsS -u "admin:$ADMIN_PASSWORD" -X POST "$sonar/api/$1" "${@:2}"; }
# The default rules ignore complexity.
api qualityprofiles/set_default -d language=java --data-urlencode "qualityProfile=Sonar way comprehensive"
# So that the links in the Jenkins log open in a browser.
api settings/set -d key=sonar.core.serverBaseURL -d value="$sonar"
SONAR_TOKEN=$(api user_tokens/generate -d name=jenkins -d type=GLOBAL_ANALYSIS_TOKEN | sed -E 's/.*"token":"([^"]+)".*/\1/')

# The tag marks the original app. Its date tells SonarQube that later changes are new code.
before=$(mktemp -d)
git worktree add -q --detach "$before" before-refactoring
(cd "$before/AltoroJ" && ./mvnw -q -B -ntp clean verify \
    org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -DskipTests \
    -Dsonar.host.url="$sonar" -Dsonar.projectVersion=original \
    -Dsonar.projectDate="$(git log -1 --format=%cd --date=format:%Y-%m-%dT%H:%M:%S%z)")
git worktree remove --force "$before"

(umask 077; printf 'ADMIN_PASSWORD=%s\nSONAR_TOKEN=%s\n' "$ADMIN_PASSWORD" "$SONAR_TOKEN" > .env)
docker compose up -d --build
echo "SonarQube: $sonar   Jenkins: http://localhost:8081   User: admin   Password: see ci/.env"
