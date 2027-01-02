# REVIEWS.md

Review checklist for changes to the OWASP VulnerableApp Java/Spring Boot backend. It is a quick reference for maintainers, contributors and AI coding assistants reviewing a pull request. It complements [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md) and does not replace them.

## Before reviewing

- Read the linked issue and the code the change touches.
- Identify whether the change affects behaviour, the UI, an endpoint, the definitions format or the benchmark output.
- Keep in mind that the vulnerable levels are intentional. Do not treat an existing vulnerable implementation as a bug to "fix" unless the issue asks for it.

## Review checklist

### 1. Requirement fit

- [ ] The implementation does what the issue asks for.
- [ ] The scope matches the issue; no unrelated refactoring, renaming or formatting changes are mixed in.
- [ ] The change is documented where the project expects it (challenge description, README or docs, as applicable).

### 2. Consistency with the existing architecture and conventions

- [ ] The change follows the annotation-based structure described in the [Design Documentation](../docs/DesignDocumentation.md).
- [ ] Existing patterns for vulnerabilities, levels, templates and tests are reused instead of duplicated.
- [ ] Java code follows Google Java Style (AOSP) and the Checkstyle rules enforced by Spotless.

### 3. Regressions and tests

- [ ] Relevant tests are present under `src/test/java` and cover the new or changed behaviour.
- [ ] The author ran the build and tests; the results are described in the PR.
- [ ] Existing vulnerable and secure levels still behave as before.

### 4. Security and compatibility

- [ ] No real credentials, tokens, personal data or secrets are added to code, tests or logs.
- [ ] Backward compatibility is preserved for consumers of endpoints, annotations and the definitions format.
- [ ] The change is safe to run only locally or in a VM/container; the application is never exposed to the internet.

### 5. Simplicity and scope

- [ ] The solution is the simplest one that satisfies the requirement; avoid unnecessary abstractions or over-engineering.
- [ ] The change is easy to read and review, with comments only where the intent is not obvious.

## Multiple-repository impact

VulnerableApp is one part of a larger ecosystem. A change here can break another repository, and vice versa. The reviewer should check whether the affected surface is consumed by:

- [VulnerableApp-facade](https://github.com/SasanLabs/VulnerableApp-facade) — modern UI and gateway
- [VulnerableApp-jsp](https://github.com/SasanLabs/VulnerableApp-jsp) — JSP vulnerable app
- [VulnerableApp-php](https://github.com/SasanLabs/VulnerableApp-php) — PHP vulnerable app
- [LLMForge](https://github.com/SasanLabs/LLMForge) — vulnerable LLM features
- [facade-schema](https://github.com/SasanLabs/facade-schema) — facade contract SDK
- [AnalyticalEngine](https://github.com/SasanLabs/AnalyticalEngine) — benchmark result analysis

If an endpoint, annotation, definitions format or benchmark output changes, the PR should name the repositories that may be affected and state whether they were checked.

## Build and test commands

These are the commands CI runs. The full list and their purpose are described in [AGENTS.md](AGENTS.md).

| Command | Purpose |
|---|---|
| `./gradlew spotlessApply` | Format the code |
| `./gradlew checkstyleMain checkstyleTest` | Run Checkstyle |
| `./gradlew test --tests '<TestClassName>'` | Run a single test class |
| `./gradlew clean build` | Compile, run tests, Spotless and Checkstyle (the CI gate) |

## Using this checklist with AI coding assistants

The checklist is tool-agnostic. An AI assistant contributing to a pull request can use it to self-check before submission, and a reviewer can use it to drive a consistent review. Follow the existing project conventions; do not invent a parallel workflow or duplicate documentation already in CONTRIBUTING.md, AGENTS.md or the docs.
