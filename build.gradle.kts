plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.openapi.generator") version "7.28.0"
    id("com.google.cloud.tools.jib") version "3.5.5"
}

group = "mystery.game"
version = "0.0.1-SNAPSHOT"
description = "mystery"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-mongodb-reactive")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("io.projectreactor.kotlin:reactor-kotlin-extensions")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")
    implementation("tools.jackson.module:jackson-module-kotlin")
    // AWS SDK v2 (S3 client for DigitalOcean Spaces): 2.38.9 as of 2026-12-04, not checked against the latest release.
    implementation(platform("software.amazon.awssdk:bom:2.38.9"))
    implementation("software.amazon.awssdk:s3")

    implementation("io.kotest:kotest-assertions-core:5.8.1")

    implementation("com.scalar.maven:scalar-webflux:0.11.0")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    implementation("io.micrometer:micrometer-registry-otlp")
    // Required by Boot's OTLP metrics export (@ConditionalOnClass OpenTelemetryProperties); exports nothing by itself.
    implementation("org.springframework.boot:spring-boot-opentelemetry")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-mongodb-reactive-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mongodb")
    // Object mothers. Latest on Maven Central as of 2026-11-30 (a release candidate).
    testImplementation("io.github.serpro69:kotlin-faker:2.0.0-rc.13")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// OpenAPI-first: endpoint interfaces and request/response DTOs are generated from
// src/main/resources/static/openapi.yaml into build/generated/openapi (never committed, never hand-edited).
val openApiOutputDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set(layout.projectDirectory.file("src/main/resources/static/openapi.yaml").asFile.path)
    outputDir.set(openApiOutputDir.get().asFile.path)
    apiPackage.set("mystery.game.backend.infrastructure.api")
    modelPackage.set("mystery.game.backend.infrastructure.contract")
    // Generate only API interfaces and models (no supporting files, docs or tests).
    globalProperties.set(mapOf("apis" to "", "models" to ""))
    // Not generated: a typealias for ServerSentEvent<StreamedInvestigationEvent>, so the SSE operation can set id and event.
    schemaMappings.set(
        mapOf(
            "StreamedInvestigationEventSse" to
                "mystery.game.backend.investigation.events.infrastructure.rest.stream.StreamedInvestigationEventSse",
        ),
    )
    configOptions.set(
        mapOf(
            "useSpringBoot4" to "true",       // Jakarta + Jackson 3 (tools.jackson) by default
            "reactive" to "true",             // suspend functions
            "interfaceOnly" to "true",        // we write the controllers
            "useTags" to "true",              // one interface per tag; tag each operation uniquely
            "useResponseEntity" to "false",   // return the plain success type; errors go through exception handlers
            "skipDefaultInterface" to "true", // controllers must implement every operation
            "documentationProvider" to "none",
            "annotationLibrary" to "none",
            "useSwaggerUI" to "false",
            "useBeanValidation" to "true",
            // Keep the pre-7.24 output: the global JsonMapper owns inclusion and null handling.
            "generateJsonIncludeAnnotations" to "false",
            "generateJsonSetterNullsAnnotations" to "false",
        ),
    )
}

sourceSets.main {
    kotlin.srcDir(openApiOutputDir.map { it.dir("src/main/kotlin") })
}

// OpenTelemetry Java agent, shipped only in the container image: it sends traces and logs over OTLP (see jib.container).
// Metrics are not its job: Micrometer exports them (management.otlp.metrics.export.*), so the image sets OTEL_METRICS_EXPORTER=none.
val otelAgent: Configuration by configurations.creating { isTransitive = false }

dependencies {
    // Latest release on Maven Central as of 2026-12-13.
    otelAgent("io.opentelemetry.javaagent:opentelemetry-javaagent:2.34.0")
}

val otelAgentDir = layout.buildDirectory.dir("jib-extra")

val copyOtelAgent = tasks.register<Sync>("copyOtelAgent") {
    from(otelAgent)
    into(otelAgentDir.map { it.dir("otel") })
    rename { "opentelemetry-javaagent.jar" }
}

tasks.matching { it.name in setOf("jib", "jibDockerBuild", "jibBuildTar") }.configureEach {
    dependsOn(copyOtelAgent)
}

// Container image built without a Docker daemon. CI sets IMAGE_TAG to the commit SHA and the Docker Hub
// credentials in DOCKERHUB_USER / DOCKERHUB_PASSWORD; locally Jib falls back to the docker credential helper.
val imageTag = providers.environmentVariable("IMAGE_TAG").orElse("local").get()
val dockerHubUser = providers.environmentVariable("DOCKERHUB_USER").filter { it.isNotBlank() }.orNull
val dockerHubPassword = providers.environmentVariable("DOCKERHUB_PASSWORD").filter { it.isNotBlank() }.orNull

jib {
    from {
        image = "eclipse-temurin:25-jre"
        platforms {
            platform {
                architecture = "amd64"
                os = "linux"
            }
        }
    }
    to {
        image = "rafagomezp/mystery-backend:$imageTag"
        if (dockerHubUser != null && dockerHubPassword != null) {
            auth {
                username = dockerHubUser
                password = dockerHubPassword
            }
        }
    }
    extraDirectories {
        paths {
            path {
                setFrom(otelAgentDir)
                into = "/"
            }
        }
    }
    container {
        // Explicit: Jib would otherwise scan class files to find it.
        mainClass = "mystery.game.backend.MysteryApplicationKt"
        ports = listOf("8080")
        jvmFlags = listOf("-XX:MaxRAMPercentage=75", "-javaagent:/otel/opentelemetry-javaagent.jar")
        // Defaults the runtime environment may override; the endpoint, headers and service name come from it.
        environment =
            mapOf(
                "OTEL_METRICS_EXPORTER" to "none",
                "OTEL_TRACES_EXPORTER" to "otlp",
                "OTEL_LOGS_EXPORTER" to "otlp",
                "OTEL_EXPORTER_OTLP_PROTOCOL" to "http/protobuf",
            )
        user = "1000"
        creationTime.set("USE_CURRENT_TIMESTAMP")
    }
}

tasks.named("compileKotlin") {
    dependsOn(tasks.openApiGenerate)
}

// Adapter integration tests: Testcontainers, WireMock, WebFlux slices. Requires Docker.
// They see main and the compiled src/test output, so they reuse the Fakes and test
// mothers that live in src/test.
val integrationTest: SourceSet = sourceSets.create("integrationTest") {
    compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
}

configurations[integrationTest.implementationConfigurationName]
    .extendsFrom(configurations.testImplementation.get())
configurations[integrationTest.runtimeOnlyConfigurationName]
    .extendsFrom(configurations.testRuntimeOnly.get())

// Latest stable as of 2026-11-29 (4.0.0-beta.44 is newer but a beta)
val wiremockDependency = "org.wiremock:wiremock-standalone:3.13.2"

dependencies {
    integrationTest.implementationConfigurationName(wiremockDependency)
}

val integrationTestTask = tasks.register<Test>("integrationTest") {
    description = "Runs adapter integration tests (Testcontainers, WireMock, WebFlux slices)."
    group = "verification"
    testClassesDirs = integrationTest.output.classesDirs
    classpath = integrationTest.runtimeClasspath
    shouldRunAfter(tasks.test)
    // The document controller test uploads a 100 MiB video: the client body, the joined part and its copy are all on this heap.
    maxHeapSize = "1g"
    // DUMMY OTLP header, read from the environment like in a real deployment; proves the export carries it.
    environment("OTEL_EXPORTER_OTLP_HEADERS", "api-key=dummy-test-key")
}

// End-to-end tests: the whole application on a random port, called over HTTP; happy-path journeys only.
// Requires Docker (Testcontainers) and uses WireMock to serve the JWK set for real signed JWTs.
val e2eTest: SourceSet = sourceSets.create("e2eTest") {
    compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
}

configurations[e2eTest.implementationConfigurationName]
    .extendsFrom(configurations.testImplementation.get())
configurations[e2eTest.runtimeOnlyConfigurationName]
    .extendsFrom(configurations.testRuntimeOnly.get())

dependencies {
    e2eTest.implementationConfigurationName(wiremockDependency)
    // Payload assertions in E2E tests. Latest on Maven Central as of 2026-11-30 (a release candidate).
    e2eTest.implementationConfigurationName("org.skyscreamer:jsonassert:2.0-rc1")
}

val e2eTestTask = tasks.register<Test>("e2eTest") {
    description = "Runs end-to-end tests: the whole application called over HTTP (happy-path client journeys)."
    group = "verification"
    testClassesDirs = e2eTest.output.classesDirs
    classpath = e2eTest.runtimeClasspath
    shouldRunAfter(tasks.test, integrationTestTask)
}

tasks.check {
    dependsOn(integrationTestTask, e2eTestTask)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xemit-jvm-type-annotations")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    // Tests (test and integrationTest) run with the `test` profile: src/test/resources/application-test.properties.
    systemProperty("spring.profiles.active", "test")
    // Each cached Spring context retains the class metadata of the whole app; the default of 32 exhausts the default test heap.
    systemProperty("spring.test.context.cache.maxSize", "16")
    // The build cache is for compilation only: a test run depends on Docker, so it must always really run.
    outputs.doNotCacheIf("tests depend on Docker and must always run") { true }
}
