# OWASP VulnerableApp - Developer Guide

## 1. Project Overview

OWASP VulnerableApp is a modular, deliberately vulnerable web application designed primarily for validating and benchmarking security scanners through reproducible vulnerability scenarios.

The project also supports security research, learning, experimentation, and security regression testing.

When contributing, prioritize:
- Maintaining the modular vulnerability architecture.
- Keeping vulnerability scenarios reproducible.
- Following existing implementation patterns.
- Avoiding unintended changes to existing vulnerability behavior.
- Maintaining compatibility with the existing application structure.

**Security warning:** This application is deliberately vulnerable. Run it only in a local environment, VM, or Docker container. Never expose it to the public internet.

## 2. Technology Stack

- Java 17
- Spring Boot 2.7.18
- Gradle 8.5
- H2 in-memory database
- JUnit 5
- Mockito
- AssertJ
- ReactJS and JavaScript/TypeScript for the separate modern UI
- Docker and Docker Compose

## 3. Prerequisites

Before working on the project, install:

- JDK 17
- Git
- An IDE such as IntelliJ IDEA or Eclipse
- Docker and Docker Compose (required for the full Docker-based application and modern UI workflow)

Verify Java and Gradle:

```bash
java -version
javac -version
./gradlew --version
```

Use the Gradle wrapper (`./gradlew`) rather than relying on a separately installed Gradle version.

## 4. Repository Structure

Important directories and files:

```text
VulnerableApp/
├── .github/
│   └── CONTRIBUTING.md
├── benchmarks/
├── config/
│   └── checkstyle/
├── docs/
│   └── DesignDocumentation.md
├── gradle/
├── scripts/
├── src/
│   ├── main/
│   │   ├── java/org/sasanlabs/
│   │   │   ├── benchmark/
│   │   │   ├── configuration/
│   │   │   ├── controller/
│   │   │   ├── internal/
│   │   │   ├── service/
│   │   │   │   └── vulnerability/
│   │   │   └── vulnerability/
│   │   └── resources/
│   │       ├── attackvectors/
│   │       ├── i18n/
│   │       ├── scanner/
│   │       ├── scripts/
│   │       └── static/
│   └── test/
│       └── java/org/sasanlabs/
├── build.gradle
├── gradlew
├── gradlew.bat
└── README.md
```

### Important directories

- `benchmark/`: Scanner benchmarking controllers, models, and services.
- `configuration/`: Application and database configuration.
- `internal/utility/annotations/`: Custom annotations used to define vulnerability endpoints and metadata.
- `service/`: Application services and vulnerability implementations.
- `vulnerability/`: Vulnerability-related types and definitions.
- `src/main/resources/attackvectors/`: Attack-vector payload definitions.
- `src/main/resources/i18n/`: Internationalization messages.
- `src/main/resources/static/`: Legacy UI resources and vulnerability templates.
- `src/test/java/`: Automated tests.

Tests generally follow the package structure of the corresponding main source classes.

## 5. Build and Run

### Build the project

```bash
./gradlew build
```

### Run the application locally

```bash
./gradlew bootRun
```

The application uses:

- Port: `9090`
- Context path: `/VulnerableApp`

Access the legacy UI at:

```text
http://localhost:9090/VulnerableApp
```

### Run using Docker

Build the Docker image:

```bash
./gradlew jibDockerBuild
```

For the complete application and modern UI, follow the Docker Compose instructions in the root README and the separate VulnerableApp-facade project.

### Modern UI testing

The repository provides scripts for testing local changes with the modern UI:

Windows:

```bash
.\scripts\testWithModernUI.bat
```

Linux/macOS:

```bash
./scripts/testWithModernUI.sh
```

These scripts require Docker and Docker Compose.

## 6. Application Configuration

Configuration files are located in:

```text
src/main/resources/
```

Important files:

- `application.properties`: Base application configuration.
- `application-public.properties`: Public profile configuration.
- `application-unsafe.properties`: Unsafe profile configuration.

The base configuration activates both `public` and `unsafe` profiles by default.

Other configuration details:

- Database: H2 in-memory database.
- H2 console path: `/h2`.
- Mail server: Mailpit.
- Benchmark output directory: `benchmarks`.
- SAST ground-truth resource: `scanner/sast/expectedIssues.csv`.

The H2 console can be accessed locally at:

```text
http://localhost:9090/VulnerableApp/h2
```

Do not commit credentials, secrets, or environment-specific configuration values.

When running with the `public` profile, configure the required
environment variables before starting the application. Refer to
`application-public.properties` for the complete list.

## 7. Architecture and Development Guidelines

### Application entry point

The Spring Boot application starts from:

```text
src/main/java/org/sasanlabs/Application.java
```

It uses `@SpringBootApplication` and starts the application through `SpringApplication.run()`.

### Vulnerability implementation

Vulnerability controllers use custom annotations defined in:

```text
src/main/java/org/sasanlabs/internal/utility/annotations/
```

Important annotations include:

- `@VulnerableAppRestController`: Defines a vulnerability controller and its description.
- `@VulnerableAppRequestMapping`: Defines vulnerability endpoints, levels, variants, and optional HTML templates.
- `@AttackVector`: Defines attack-vector metadata and payload information.
- `@ChallengeCard`: Defines challenge descriptions, hints, and payloads.

Follow existing vulnerability implementations when adding new scenarios.

### Endpoint discovery

`EndPointsInformationProvider` discovers vulnerability endpoint metadata using Spring beans, Java reflection, and the custom annotations.

It collects information such as:
- Vulnerability names and descriptions.
- Endpoint levels and variants.
- HTTP methods and protocols.
- Attack-vector metadata.
- Challenge-card information.

This metadata supports the application's dynamically generated vulnerability interface.

### Adding a new vulnerability

Use the project's sample vulnerability generator:

```bash
./gradlew GenerateSampleVulnerability
```

The task generates a sample vulnerability template containing placeholders and comments.

Inspect the generated files and logs, replace the placeholders, and follow the patterns used by existing vulnerability implementations.

Before changing an existing vulnerability, inspect its related tests and resource files.

## 8. Testing

The project uses JUnit 5, Mockito, and AssertJ.

Run all tests:

```bash
./gradlew test
```

Run the main and test Checkstyle checks:

```bash
./gradlew checkstyleMain checkstyleTest
```

Verify formatting:

```bash
./gradlew spotlessCheck
```

Apply formatting:

```bash
./gradlew spotlessApply
```

Run the combined verification:

```bash
./gradlew test checkstyleMain checkstyleTest spotlessCheck
```

### Testing guidelines

- Add or update tests when introducing or modifying functionality.
- Follow the existing JUnit 5 testing patterns.
- Use Mockito when dependencies need to be mocked.
- Use AssertJ or JUnit assertions consistently with nearby tests.
- Test both expected and invalid inputs.
- For vulnerability implementations, verify the behavior of relevant endpoint levels and secure variants.
- Avoid modifying tests simply to make an implementation pass without understanding the expected behavior.

## 9. Coding Standards

Follow the existing project conventions:

- Use Java 17-compatible language features.
- Follow Google Java Style (AOSP format).
- Use Spotless for formatting.
- Use Checkstyle to validate code quality.
- Keep changes focused and consistent with the existing architecture.
- Prefer existing project utilities and patterns over introducing unnecessary dependencies.
- Preserve existing endpoint mappings, vulnerability metadata, and expected behavior unless the task explicitly requires changing them.

The project uses:

- Spotless with Google Java Format (AOSP).
- Checkstyle with configuration under `config/checkstyle/`.

## 10. Contribution Workflow

Before implementing an issue:

1. Read the issue description and acceptance criteria.
2. Check existing implementations and related tests.
3. Review the contribution guidelines in `.github/CONTRIBUTING.md`.
4. Ask for clarification when requirements are unclear.
5. Make focused changes related to the issue.
6. Add or update tests when necessary.
7. Run the relevant build and verification commands.
8. Submit a pull request describing the changes and verification performed.

For contribution guidelines, refer to:

```text
.github/CONTRIBUTING.md
```

For new contributors, issues labelled `good first issue` can be a useful starting point.

## 11. Useful Commands

| Task | Command |
|---|---|
| List Gradle tasks | `./gradlew tasks --all` |
| Build project | `./gradlew build` |
| Run application | `./gradlew bootRun` |
| Run tests | `./gradlew test` |
| Run Checkstyle | `./gradlew checkstyleMain checkstyleTest` |
| Check formatting | `./gradlew spotlessCheck` |
| Apply formatting | `./gradlew spotlessApply` |
| Build Docker image | `./gradlew jibDockerBuild` |
| Generate sample vulnerability | `./gradlew GenerateSampleVulnerability` |

## 12. Documentation References

- Root README: `README.md`
- Contribution guidelines: `.github/CONTRIBUTING.md`
- Design documentation: `docs/DesignDocumentation.md`
- Scanner benchmarking: `benchmarks/README.md`
- Project documentation: https://sasanlabs.github.io/VulnerableApp

---

**General instruction for contributors and coding assistants:** Understand the existing implementation before making changes. Prefer small, targeted modifications, preserve established conventions, and verify changes with the project's build and test commands.