[en-US](README.md) | [ru](docs/i18n/ru/README.md) | [zh-CN](docs/i18n/zh-CN/README.md) | [hi](docs/i18n/hi/README.md) | [pa](docs/i18n/pu/README.md) | [ko](docs/i18n/ko/README.md) | [pt-BR](docs/i18n/pt-BR/README.md) | [fr](docs/i18n/fr/README.md) | [id](docs/i18n/id/README.md)

# ![OWASP VulnerableApp](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/logos/Coloured/iconColoured.png) OWASP VulnerableApp

![OWASP Lab](https://img.shields.io/badge/OWASP-Lab%20Project-yellow) ![](https://img.shields.io/github/v/release/SasanLabs/VulnerableApp?style=flat) [![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0) ![Java CI with Gradle](https://github.com/SasanLabs/VulnerableApp/workflows/Java%20CI%20with%20Gradle/badge.svg) [![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](http://makeapullrequest.com) [![Docker Pulls](https://badgen.net/docker/pulls/sasanlabs/owasp-vulnerableapp?icon=docker&label=pulls)](https://hub.docker.com/r/sasanlabs/owasp-vulnerableapp/) [![codecov](https://codecov.io/gh/SasanLabs/VulnerableApp/graph/badge.svg?token=DTS3PA8WXZ)](https://codecov.io/gh/SasanLabs/VulnerableApp)

## Break it. Scan it. Reproduce it. Benchmark against it. Improve it.

OWASP VulnerableApp is a modular deliberately vulnerable application designed primarily for validating and benchmarking security scanners through reproducible test scenarios, while also supporting learning and experimentation.

### 🔍 What makes it different
Unlike traditional vulnerable applications, VulnerableApp is designed as a testable security ecosystem, not a static training app.

### It enables:

- 🔬 Scanner benchmarking for tools like Burp Suite, OWASP ZAP, and custom DAST engines
- 🧩 Modular vulnerability design that allows new scenarios without modifying core services
- 📊 Security regression testing across releases and environments
- 🎯 Realistic attack surface simulation for modern web application patterns
- 🧪 Deterministic vulnerability behavior for repeatable scanning results
- 🧠 Built for security engineers, researchers, and educators

![Entire architecture stack](https://github.com/SasanLabs/VulnerableApp/blob/master/docs/logos/Sasanlabs/english.png)


### VulnerableApp helps you:

- Validate how security tools behave across known vulnerability patterns
- Build controlled environments for security experimentation
- Extend vulnerability coverage as new attack techniques emerge
- Run consistent, repeatable security testing pipelines

### ⚙️ Why it matters

Most vulnerable apps are:
- Static
- Hard to extend
- Designed only for manual learning

### VulnerableApp is built for:
automation, reproducibility, and evolution

## 🎥 Video Overview

New to the project? Watch this OWASP Spotlight session for a high-level overview of VulnerableApp:

[OWASP Spotlight series: VulnerableApp overview](https://www.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T)

## User Interface
#### Challenge Mode
![Challenge Mode](docs/gifs/challenge-mode.gif)

#### Switching Modes (Challenge & Scanner)
![Switching Modes](docs/gifs/scanner-mode.gif)

#### Scanner Mode Endpoints (DAST & SAST)
![Scanner Mode](docs/gifs/scanner-mode1.gif)

#### Scanner Mode Benchmark Comparator
![Scanner Benchmark](docs/gifs/scanner-benchmark.gif)

### Running the project

> [!WARNING]
> VulnerableApp is deliberately vulnerable. Run it only on your own machine, in a VM, or in a Docker container, and never expose it to the internet. See the [Security Policy](.github/SECURITY.md) for what to report, what not to report, and how to run it safely.

There are 2 ways to run the project:
1. The simplest way to run the project is using Docker containers which will run the full-fledged VulnerableApplication with all the components. For running as Docker application, follow following steps:
    1. Download and Install [Docker](https://docs.docker.com/compose/install/) with the Compose plugin, and verify it with `docker compose version`
    2. Clone this Github repository
    3. Open the terminal and Navigate to the Project root directory
    4. Run the command ```docker compose pull && docker compose up```
    5. Navigate to browser and visit `http://localhost` and this will give the User Interface for VulnerableApp.
    6. Mailpit is also available at `http://localhost/mailpit/` for viewing emails captured by the local SMTP server.
    
    **Note**: [`docker-compose.yml`](docker-compose.yml) pins the published `latest` images, which [the Docker workflow](.github/workflows/docker.yml) rebuilds from `master` on every push, so they can be newer than the latest GitHub release. To run your own local build instead, follow [Testing with Modern UI](#testing-with-modern-ui).
2. Another way to run the VulnerableApp is as standalone Vulnerable Application. This needs JDK 17 or newer installed and available on the `PATH` as `java`:
    1. Navigate to [Releases Section](https://github.com/SasanLabs/VulnerableApp/releases) in github and download the Jar for the latest released version. Use the versioned jar, for example `VulnerableApp-2.3.0.jar`; `VulnerableApp-plain.jar` is not runnable.
    2. Move the downloaded JAR into the project root directory, then open the terminal in that directory
    3. Run the command ```java -jar VulnerableApp-<version>.jar```, replacing `<version>` with the version you downloaded
    4. Navigate to browser and visit `http://localhost:9090/VulnerableApp`. This will give the Legacy User Interface for the VulnerableApp.

## Building the project
Building needs JDK 17 and, for the Gradle format checks, Node.js with npm. On Windows, run the Gradle commands as `.\gradlew.bat <task>` instead of `./gradlew <task>`.

There are 2 ways in which this project can be built and used:
1. As a Docker application which will help in running the full-fledged VulnerableApplication. For running as Docker application, follow following steps:
    1. Build the docker image by running `./gradlew jibDockerBuild`
    2. Download [Docker-Compose](https://github.com/SasanLabs/VulnerableApp-facade/blob/main/docker-compose.yml) and run in the same directory `docker compose up`
    3. Navigate to browser and visit `http://localhost` and this will give the User Interface for VulnerableApp.
2. As a SpringBoot application which will run with the Legacy UI or Rest API but gives the benefit of debugging and solving issues. This is the simple way, 
    1. Import the project into your favorite IDE and run it
    2. Navigate to browser and visit: `http://localhost:9090/VulnerableApp` and this will give the Legacy User Interface for VulnerableApp which you can use to debug and test.

## Contributing to Project

There are multiple ways in which you can contribute to the project (see [CONTRIBUTING.md](.github/CONTRIBUTING.md) for the full contributing guidelines):
1. If you are a developer and trying to start on to the project, then the suggestion is to go through the list of [issues](https://github.com/SasanLabs/VulnerableApp/issues) which contains `good first issue` which can be a good starter.
2. If you are a developer or a security professional looking to add new Vulnerability type then you can Generate the Sample Vulnerability by running `./gradlew GenerateSampleVulnerability` (`.\gradlew.bat GenerateSampleVulnerability` on Windows). It will generate the Sample Vulnerability template which has placeholders and comments. Modified files can be seen in the logs of the command or in the github history. You can navigate to those files, fill in the placeholders and then build the project to see the effect of the changes.
3. In case you are looking to contribute to the project by publicising it or working on the growth of the project, please feel free to add your thoughts to discussions section or issues and we can discuss over them.

## Testing with Modern UI
VulnerableApp-facade provides a modern UI for VulnerableApp. To test your local changes with the Modern UI:

1. **Prerequisite**: Install Docker with the [Docker Compose plugin](https://docs.docker.com/compose/install/) and verify it with `docker compose version`.
2. **Run Testing Script**:
   - On Windows: `.\scripts\testWithModernUI.bat`
   - On Linux/Mac: `./scripts/testWithModernUI.sh`

This script will build your local changes into a Docker image (`sasanlabs/owasp-vulnerableapp:unreleased`) and start the full stack (including facade, jsp, and php services) using `docker-compose.local.yml`.

3. **Access the UI**: Navigate to `http://localhost` to see the modern UI with your changes.

4. **Access Mailpit**: Navigate to `http://localhost/mailpit/` to view emails captured by the local SMTP server.

## Technologies used
- Java17
- Spring Boot
- ReactJS
- Javascript/TypeScript
 
### Connecting to embedded H2 database
For accessing database from browser, visit: `http://localhost:9090/VulnerableApp/h2`

Database Connection properties:
```properties
JDBC Url: jdbc:h2:mem:testdb
User Name: admin
Password: hacker
```

## Currently handled Vulnerability types

1. [JWT Vulnerability](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/jwt/)
2. [Command Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/commandInjection)
3. [Cryptography Failures](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cryptographicFailures)
4. [File Upload Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/fileupload)
5. [Path Traversal Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/pathTraversal)
6. [SQL Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection)
    1. [Error Based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/ErrorBasedSQLInjectionVulnerability.java)
    2. [Union Based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/UnionBasedSQLInjectionVulnerability.java)
    3. [Blind SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/BlindSQLInjectionVulnerability.java)
7. [XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss)
    1. [Persistent XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/persistent)
    2. [Reflected XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/reflected)
8. [XXE](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xxe)
9. [Open Redirect](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect)
    1. [Http 3xx Status code based](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/urlRedirection/Http3xxStatusCodeBasedInjection.java)
10. [SSRF](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ssrf)
11. [IDOR](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/idor)
12. [Clickjacking](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/clickjacking)
13. [LDAP Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ldapInjection)
14. [Authentication Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/authentication)
15. [Password Reset Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/passwordReset)
16. [Insecure Deserialisation](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/deserialization)
17. [Session Management](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sessionManagement)
18. [OTP Based Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/otp)
19. [Cache Poisoning](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cachePoisoning)

> **New to security?** To learn what these vulnerabilities are, see the
> [OWASP Vulnerabilities list](https://community.owasp.org/vulnerabilities/)
> and the [CWE Top N lists](https://cwe.mitre.org/scoring/index.html#top_n_lists).

## Benchmarking your scanner

VulnerableApp ships a comparator that grades a scanner's findings against the
project's built-in ground truth and writes a coverage / missed / unmatched
report. Both DAST and SAST scanners are supported via the same endpoint:

![Scanner Benchmark](docs/gifs/scanner-benchmark.gif)

- Endpoint: `POST http://<baseurl>/VulnerableApp/scanner/benchmark`
- Request body — pick the shape that matches your scanner:
  - DAST: `{ tool, scanType: "DAST", findings: [ { url, type, cwe, wascId } ] }` (`scanType` is optional and defaults to `DAST`; `type`/`cwe`/`wascId` are individually optional — `type` or `cwe` matching is enough, and `wascId` is used only without a usable `cwe`)
  - SAST: `{ tool, scanType: "SAST", findings: [ { filePath, line, cwe, type } ] }`
- Response body and `benchmarks/<tool>-results.json` on disk: coverage report
- Ground truth: `GET http://<baseurl>/VulnerableApp/scanner/dast` for DAST and `GET http://<baseurl>/VulnerableApp/scanner/sast` for SAST. The bare `/scanner` path is deprecated and stays until 30 Sep 2027.

Running the scanner itself is out of scope — you supply the JSON. See
[`benchmarks/README.md`](benchmarks/README.md) for the full input/output
schemas, matching rules, canonical vulnerability-type vocabulary, and `curl`
examples.

## Contact
In case you are stuck with any of the steps or understanding anything related to project and its goals, read [Security Policy](.github/SECURITY.md) if then also it is not resolved
feel free to shoot a mail at karan.sasan@owasp.org or raise an [issue](https://github.com/SasanLabs/VulnerableApp/issues), and we will try our best to help you.

## External Usage, Research & Integrations

OWASP VulnerableApp is used and referenced in independent security research, scanner evaluations, AI-powered security testing, security education, and integrations with other OWASP projects.

See [External Usage, Research & Integrations page](docs/Usage.md) for links to research papers, scanner benchmarks, AI security testing, OWASP integrations, and other public references.

## Project Documentation & Resources

1. [OWASP VulnerableApp overview — OWASP Spotlight](https://www.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T)
2. [OWASP Spotlight overview video](https://www.youtube.com/watch?v=HRRTrnRgMjs)
3. [Project documentation](https://sasanlabs.github.io/VulnerableApp)
4. [Design documentation](https://sasanlabs.github.io/VulnerableApp/DesignDocumentation.html)
5. [OWASP project page](https://owasp.org/projects/vulnerableapp)
6. [OWASP VulnerableApp overview video](https://www.youtube.com/watch?v=AjL4B-WwrrA&ab_channel=OwaspVulnerableApp)
7. [Scanner benchmarking documentation](benchmarks/README.md)

### Blogs
1. [Overview of Owasp-VulnerableApp - Medium article](https://hussaina-begum.medium.com/an-extensible-vulnerable-application-for-testing-the-vulnerability-scanning-tools-cc98f0d94dbc)
2. [Overview of Owasp-VulnerableApp - Blogspot post](https://hussaina-begum.blogspot.com/2020/10/an-extensible-vulnerable-application.html)
3. [Introduction to Owasp VulnerableApp by Kenji Nakajima](https://jpn.nec.com/cybersecurity/blog/220520/index.html)
4. [Gen AI based platform Shannon exploiting VulnerableApp](https://qiita.com/fiord/items/9351bcff6d646862f181)
5. [I Built the OWASP ZAP File Upload Addon. Here’s Why VulnerableApp-Facade Had to Exist First](https://medium.com/p/52c4f2226ed3)
   
### Troubleshooting references
1. [Reddit exploiting SQL Injection Vulnerability](https://www.reddit.com/r/hacking/comments/11wtf17/owasp_vulnerableappfacade_sql_injection/)
