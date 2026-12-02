# Skills Guide

This document describes the project-specific skills that contributors and AI coding assistants may need when working on OWASP VulnerableApp.

## 1. Understand the Project

- Understand the purpose of OWASP VulnerableApp as a deliberately vulnerable application for security learning and scanner benchmarking.
- Identify the relevant application component before making changes.
- Read the related issue and existing documentation before starting work.
- Preserve intentionally vulnerable behaviour unless the issue explicitly requests a change.

## 2. Explore the Codebase

- Locate the relevant source files, classes, configurations and tests.
- Search for similar implementations before adding new code.
- Follow the existing project structure and coding conventions.
- Understand how the change may affect other components or related repositories.

## 3. Java Development

- Understand the existing Java and Spring Boot application structure.
- Follow the project's existing coding patterns.
- Keep changes focused and avoid unnecessary complexity.
- Add or update tests when required by the change.

## 4. Testing and Validation

Use the project's existing Gradle commands to validate changes.

- Apply formatting using `./gradlew spotlessApply`.
- Run Checkstyle using `./gradlew checkstyleMain checkstyleTest`.
- Run tests using `./gradlew test`.
- Run the complete build using `./gradlew clean build`.

For targeted testing, use the appropriate Gradle test options documented in the project.

Do not report a test as successful unless it has actually been executed.

## 5. Documentation

- Write clear and concise documentation.
- Follow the existing Markdown formatting conventions.
- Avoid duplicating information already available in project documentation.
- Keep user-facing documentation focused on current behaviour.

## 6. Security Awareness

- Understand that vulnerabilities in this project are intentionally included for educational and testing purposes.
- Do not remove or modify vulnerability behaviour unless explicitly requested by the issue.
- Use local, isolated environments for testing.
- Never include real credentials, access tokens or personal information in code or documentation.

## 7. Pull Request Preparation

- Keep each change focused on the assigned issue.
- Explain the purpose and scope of the changes.
- Mention the tests executed and their results.
- Identify any limitations or areas that were not tested.
- Consider possible effects on other repositories in the VulnerableApp ecosystem.

For detailed project instructions, refer to [AGENTS.md](https://github.com/Deepika-2709/VulnerableApp/blob/master/.github/AGENTS.md) and [CONTRIBUTING.md](https://github.com/Deepika-2709/VulnerableApp/blob/master/.github/CONTRIBUTING.md).
