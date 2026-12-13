IMAGE_TAG ?= local
IMAGE ?= rafagomezp/mystery-backend:$(IMAGE_TAG)
ENV_FILE ?= local.env
TRUSTSTORE ?= $(HOME)/mystery-truststore.jks
TRUSTSTORE_PASSWORD ?= changeit
BOOT_JAR := build/libs/backend-0.0.1-SNAPSHOT.jar

.PHONY: help run-local spotless clean-build compile compilation-check integration-test check dev-local docker-build docker-push docker-run image-tar all

help:
	@echo "Available targets:"
	@echo "  spotless            - Run Spotless code formatting check"
	@echo "  compile             - Compile all code (production, tests, integration tests, test fixtures)"
	@echo "  integration-test    - Run integration tests"
	@echo "  clean-build         - Clean and build the project"
	@echo "  check               - Run spotless check and clean build"
	@echo "  dev-local           - Build and run dev-local in one shot (re-run on every code change)"
	@echo "  run-local           - Build the boot jar and run MysteryApplication with profile local, the truststore and the variables from $(ENV_FILE)"
	@echo "  docker-build        - Build the image into the local Docker daemon (Jib, tag IMAGE_TAG, default local)"
	@echo "  image-tar           - Build the image as build/jib-image.tar without Docker"
	@echo "  docker-push         - Build and push the image to Docker Hub (IMAGE_TAG, docker login required)"
	@echo "  docker-run          - Run $(IMAGE) on port 8080 with the variables from $(ENV_FILE) (ENV_FILE=, IMAGE_TAG= to override)"

spotless:
	./gradlew spotlessKotlinApply

compile:
	./gradlew compileKotlin compileTestKotlin compileTestFixturesKotlin --console=plain

integration-test:
	./gradlew integrationTest

clean-build:
	./gradlew clean build

docker-build:
	./gradlew jibDockerBuild

image-tar:
	./gradlew jibBuildTar

docker-push:
	./gradlew jib

docker-run:
	@test -f $(ENV_FILE) || { echo "$(ENV_FILE) not found: create it with NAME=value lines (see CLAUDE.md)"; exit 1; }
	docker run --rm -p 8080:8080 --env-file $(ENV_FILE) -e COOKIE_SECURE=false $(IMAGE)

run-local:
	@test -f $(ENV_FILE) || { echo "$(ENV_FILE) not found: create it with NAME=value lines (see CLAUDE.md)"; exit 1; }
	./gradlew bootJar
	@while IFS= read -r line || [ -n "$$line" ]; do \
		case "$$line" in ''|\#*) ;; *) export "$$line" ;; esac; \
	done < $(ENV_FILE); \
	exec java \
		-Djavax.net.ssl.trustStore=$(TRUSTSTORE) \
		-Djavax.net.ssl.trustStorePassword=$(TRUSTSTORE_PASSWORD) \
		-Dspring.profiles.active=local \
		-jar $(BOOT_JAR)

stop:
	./gradlew --stop

.DEFAULT_GOAL := all
