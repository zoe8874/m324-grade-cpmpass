# Hier erstellt ihr alle Befehle damit die komplette Entwicklungsumgebung, installiert und gestartet werden kann
# Die einzelnen Schrite um die Anwedungen zu starten findet ihr im README.md

SONAR_HOST_URL ?= http://sonarqube:9000
SONAR_NETWORK ?= sonar-net
SONAR_TOKEN ?=

.PHONY: test clean coverage linting docker docker-frontend docker-clean

test:
	mvn -f backend/pom.xml test $(TEST_ARGS)

clean:
	mvn -f backend/pom.xml clean

coverage:
	mvn -f backend/pom.xml test $(TEST_ARGS)
	mvn -f backend/pom.xml dependency:copy-dependencies -DoutputDirectory=target/dependency

linting: coverage
	docker run --rm -e SONAR_HOST_URL="$(SONAR_HOST_URL)" -e SONAR_TOKEN="$(SONAR_TOKEN)" --network $(SONAR_NETWORK) -v .:/usr/src sonarsource/sonar-scanner-cli

.PHONY: frontend-ci eslint checkstyle pmd spotbugs pages
frontend-ci:
	npm --prefix frontend ci

eslint:
	cd frontend && node node_modules/@angular/cli/bin/ng.js lint

checkstyle:
	mvn -B -f backend/pom.xml org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=checkstyle.xml

pmd:
	mvn -B -f backend/pom.xml compile org.apache.maven.plugins:maven-pmd-plugin:3.28.0:check

spotbugs:
	mvn -B -f backend/pom.xml compile com.github.spotbugs:spotbugs-maven-plugin:4.9.8.0:check -Dspotbugs.excludeFilterFile=spotbugs-exclude.xml

pages:
	cd frontend && node build-pages.mjs

docker:
	docker build -t grade-compass-backend:latest -f backend/Dockerfile backend

docker-frontend:
	docker build -t grade-compass-frontend:latest -f frontend/Dockerfile frontend

docker-clean:
	docker compose -f backend/compose.yaml down
	-docker rm -f grade-compass-backend grade-compass-backend-v1 grade-compass-backend-v2 grade-compass-frontend
	-docker image rm -f grade-compass-backend:latest grade-compass-backend:1.0 grade-compass-backend:2.0 grade-compass-frontend:latest
