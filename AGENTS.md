# AGENTS.md

Instructions for AI coding agents working on VulnerableApp.

## Build and test

- `./gradlew test` runs the unit tests and the architecture tests.
- `./gradlew spotlessApply` formats the Java sources (Google Java Format, AOSP variant).
- `./gradlew checkstyleMain checkstyleTest` runs Checkstyle.

## Architecture tests

`src/test/java/org/sasanlabs/ArchitectureTest.java` uses [ArchUnit](https://www.archunit.org/)
through [Taikai](https://github.com/enofex/taikai) to enforce conventions that are easy to break
and hard to spot in review:

- no `System.out` or `System.err` usage
- no `@Autowired` fields and no injection into static members
- `@SpringBootApplication` resides in the base package
- `@Configuration` classes end with `Configuration`
- controllers end with `Controller`
- test classes end with `Test` and are executable by JUnit

These rules run as part of `./gradlew test` and fail the build when violated. Add new rules to
`ArchitectureTest` instead of documenting them only here. Rules that the existing code does not
satisfy yet stay out of the test until the violations are fixed.
