# AGENTS.md

Instructions for AI coding assistants working on OWASP VulnerableApp. They apply to any assistant and add to the contributor guide in [CONTRIBUTING.md](CONTRIBUTING.md).

## What this project is

VulnerableApp is a deliberately vulnerable web application used to learn about vulnerabilities and to benchmark security scanners. Each vulnerability has levels, and each level is marked secure or unsecure. The vulnerabilities are intentional: do not "fix" a vulnerable level unless the issue asks for it.

This repository is the Java/Spring Boot backend. How the backend is built (the `VulnerableAppRestController`, `VulnerableAppRequestMapping` and `AttackVector` annotations, and the `/VulnerabilityDefinitions` endpoint, served under the `/VulnerableApp` context path) is described in the [Design Documentation](../docs/DesignDocumentation.md).

## Related repositories

VulnerableApp is one part of a larger project. A change here can break another repository, and the reverse.

| Repository | Role |
|---|---|
| [VulnerableApp-facade](https://github.com/SasanLabs/VulnerableApp-facade) | Modern UI and gateway. Reads `/VulnerabilityDefinitions`, `/scanner/dast`, `/scanner/sast` and `/sitemap.xml` from each vulnerable app |
| [VulnerableApp-jsp](https://github.com/SasanLabs/VulnerableApp-jsp) | Vulnerable app in JSP, served behind the facade |
| [VulnerableApp-php](https://github.com/SasanLabs/VulnerableApp-php) | Vulnerable app in PHP, served behind the facade |
| [LLMForge](https://github.com/SasanLabs/LLMForge) | Vulnerable LLM features, served behind the facade |
| [facade-schema](https://github.com/SasanLabs/facade-schema) | Java SDK for the facade contract |
| [AnalyticalEngine](https://github.com/SasanLabs/AnalyticalEngine) | Analyses the scanner benchmark results in [`benchmarks/`](../benchmarks) |

The full stack is defined in [`docker-compose.yml`](../docker-compose.yml) (published images). [`docker-compose.local.yml`](../docker-compose.local.yml) runs only your local build of this app behind the facade, with Mailpit; it does not start the JSP, PHP or LLMForge apps. If you change an endpoint, an annotation, the definitions format or the benchmark output, search the repositories above for what reads it. In the pull request, name the repositories that may be affected and say whether you checked them.

## Before you change anything

1. Read the issue and the code it touches. Find a similar existing vulnerability or test and follow it.
2. Follow the existing conventions: the annotation-based structure in the [Design Documentation](../docs/DesignDocumentation.md), Google Java Style (AOSP) enforced by Spotless, and the Checkstyle rules (see [CONTRIBUTING.md](CONTRIBUTING.md)).
3. Find the tests that cover the code you will change, under `src/test/java`, before you write the change.
4. Keep the change to what the issue asks. No unrelated refactoring or formatting.
5. To add a new vulnerability, start from `./gradlew GenerateSampleVulnerability` (see the [README](../README.md#contributing-to-project)).

## Build and test commands

The project needs JDK 17. Formatting and the build also need Node.js with npm (Spotless runs Prettier on the JavaScript files), and the image commands need Docker.

| Command | What it does | Where it is used |
|---|---|---|
| `./gradlew spotlessApply` | Formats the code | [CONTRIBUTING.md](CONTRIBUTING.md) |
| `./gradlew checkstyleMain checkstyleTest` | Runs Checkstyle | [CI](workflows/gradle.yml) |
| `./gradlew test` | Runs the tests only; add `--tests '<TestClassName>'` to run one class | Part of `./gradlew clean build` |
| `./gradlew clean build` | Compiles and runs the tests, Spotless check and Checkstyle | [CI](workflows/gradle.yml) |
| `./gradlew bootJar` | Builds the runnable jar in `build/libs/` (the one whose name does not end in `-plain.jar`) | [PR startup gate](workflows/pr-startup-gate.yml) |
| `./gradlew jibDockerBuild` | Builds the local image `sasanlabs/owasp-vulnerableapp:unreleased` | [PR startup gate](workflows/pr-startup-gate.yml) |
| `./scripts/runIntegrationTests.sh` | Builds the local image, starts it with the published facade, JSP and PHP apps, and runs the tests in `src/integrationTest` through the facade. Needs port 80. Removes the stack afterwards | [Integration tests](workflows/integration-tests.yml) |
| `./scripts/testWithModernUI.sh` (`.bat` on Windows) | Builds the local image and starts it with the modern UI at `http://localhost`. Runs `docker compose` in the foreground until stopped | [README](../README.md#testing-with-modern-ui) |

## After you change something

1. Run `./gradlew spotlessApply`, then `./gradlew clean build` (this also runs Checkstyle, as CI does).
2. If the change affects behaviour or the UI, start the app and check the affected level by hand:
   - Legacy UI: run `java -jar` on the jar in `build/libs/` whose name does not end in `-plain.jar`, then open `http://localhost:9090/VulnerableApp`.
   - Modern UI (needs Docker): run `./scripts/testWithModernUI.sh`, then open `http://localhost`.
3. Fill in the [pull request template](PULL_REQUEST_TEMPLATE.md). Under "How Was This Tested?", list what you ran and its result, and say clearly what you could not test (for example the Docker or modern UI check) and why. Tick a checklist box only for what you actually did.

## Safety

Run the app only locally, in a VM or in a container, never exposed to the internet (see [SECURITY.md](SECURITY.md)). Do not add real credentials, tokens or personal data to code, tests or logs.
