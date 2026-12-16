# SonarQube Community Build

[SonarQube Community Build](https://github.com/SonarSource/sonarqube) (the free,
self-hosted edition) is benchmarked in SAST mode against the VulnerableApp source
tree.

## Latest results

| Quality profile                   | Results file                                                            |
|-----------------------------------|-------------------------------------------------------------------------|
| Default Java profile of the image | [`benchmarks/SonarQube/sonarqube-results.json`](sonarqube-results.json) |

Results are auto-updated on `master` every day and on every manual workflow run.

## Running the benchmark

The full pipeline (build the VulnerableApp image from the checkout, start the
Docker stack like the Semgrep benchmark, start SonarQube, scan, export, convert,
benchmark, commit results) is automated via GitHub Actions:

1. Open the **Actions** tab and pick **SonarQube Benchmark**
2. Click **Run workflow**
3. On `master`, results are committed automatically to the file above, along
   with the converted findings in `benchmarks/SonarQube/findings/sonarqube-findings.json`.
   On other branches, nothing is committed; download the
   `sonarqube-benchmark-artifacts` artifact of the run instead. It holds the raw
   API responses (issues, hotspots, active rules, profiles, analyzer versions),
   the scanner, server and application logs, the image digests, and a copy of
   the ground truth.

See [`.github/workflows/sonarqube-benchmark.yml`](../../.github/workflows/sonarqube-benchmark.yml)
for the full workflow definition. No SonarQube account or repository secret is
needed to scan: the server, its admin password and its token only exist during
the job.

To run it locally, from the repository root:

1. Build the classes and extract the dependency jars, which the Java analyzer
   needs to resolve types:

   ```bash
   ./gradlew bootJar
   unzip -q build/libs/VulnerableApp-1.0.0.jar 'BOOT-INF/lib/*' -d build/sonar-libs
   ```

2. Start the server and wait until `http://127.0.0.1:9000/api/system/status`
   says `UP`:

   ```bash
   docker network create sonarqube
   docker run -d --name sonarqube --network sonarqube -p 127.0.0.1:9000:9000 \
       -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true sonarqube:26.12.0.136340-community
   ```

3. Log in as `admin` / `admin`, change the password, create a local project with
   the key `vulnerableapp`, and create a **User** token under
   *My Account > Security*. Then run the scan:

   ```bash
   export SONAR_TOKEN=<user token>
   mkdir -p benchmarks/SonarQube/.scan
   docker run --rm --network sonarqube --user "$(id -u):$(id -g)" \
       -e SONAR_TOKEN -e SONAR_HOST_URL=http://sonarqube:9000 -e SONAR_USER_HOME=/tmp/.sonar \
       -v "$PWD:/usr/src:ro" -v "$PWD/benchmarks/SonarQube/.scan:/scan" \
       sonarsource/sonar-scanner-cli:12.5.0.4351_8.5.0 \
       -Dsonar.projectKey=vulnerableapp -Dsonar.sources=src/main/java -Dsonar.java.source=17 \
       -Dsonar.java.binaries=build/classes/java/main \
       -Dsonar.java.libraries='build/sonar-libs/BOOT-INF/lib/*.jar' \
       -Dsonar.scm.disabled=true -Dsonar.working.directory=/scan/scannerwork
   ```

4. Wait until the project page shows the analysis, then export and convert it
   with the scripts described below.
5. Start VulnerableApp from the same checkout (`./gradlew bootRun`, port 9090),
   so that the ground truth it serves matches the sources that were scanned.
6. Post the findings and save the response:

   ```bash
   curl -s -X POST http://localhost:9090/VulnerableApp/scanner/benchmark \
       -H "Content-Type: application/json" \
       -d @benchmarks/SonarQube/findings/sonarqube-findings.json \
       -o benchmarks/SonarQube/sonarqube-results.json
   ```

## Pinned versions and limits

| Item                    | Value                                                                                          |
|-------------------------|------------------------------------------------------------------------------------------------|
| Server                  | `sonarqube:26.12.0.136340-community`                                                           |
| Scanner                 | `sonarsource/sonar-scanner-cli:12.5.0.4351_8.5.0`                                              |
| Analyzers and rules     | Bundled in the server image: Java `9.0.0.60184`, PHP `4.3.0.27406`                             |
| Quality profile                   | Results file                                                            |
| Scanned sources         | `src/main/java`, with the compiled classes and the dependency jars                             |
| Source and ground truth | The same checkout: the image served by the app is built from it                                |
| Bounds                  | 4 GB each for server and scanner, 5 minutes to start, 20 to scan, 10 to process, 60 per job    |

The image holds 63 Java rules of type Vulnerability. The 59 active ones are the
same in the three "Sonar way" profiles, so a larger profile would not add any
scored finding.

To update, change the two tags at the top of the workflow and in this file.

## Scripts

```bash
python3 benchmarks/SonarQube/scripts/export_sonarqube_report.py \
    --url http://127.0.0.1:9000 --project vulnerableapp \
    --output benchmarks/SonarQube/.scan/api

python3 benchmarks/SonarQube/scripts/convert_sonarqube_to_benchmark.py \
    --input    benchmarks/SonarQube/.scan/api \
    --output   benchmarks/SonarQube/findings/sonarqube-findings.json \
    --hotspots benchmarks/SonarQube/.scan/sonarqube-hotspots.json
```

`export_sonarqube_report.py` saves every page of the free Web API responses.
`convert_sonarqube_to_benchmark.py` emits one finding per CWE of each issue of
type Vulnerability: the path, the line SonarQube reports, and the CWE.

- **CWE source.** CWE IDs come from the security standards that the analyzer
  declares for the rule, never from a mapping written here. The API does not
  return them as a field, so the export asks for the `cwe` facet of each rule,
  which SonarQube computes from them.
- **Skipped issues.** An issue without a line, or whose rule has no CWE, is
  skipped with a warning, because the SAST matcher cannot score it.
- **Security hotspots** are written to a separate file, uploaded with the
  artifacts, and never sent to the benchmark. See below for why that file is
  empty with the pinned version.

## Reading the results

- **No taint analysis.** Community Build does not include injection vulnerability
  detection, which follows user input through the code, nor the OWASP/CWE
  compliance reports. Both are
  [commercial features](https://docs.sonarsource.com/sonarqube-community-build/feature-comparison-table/),
  and nothing here depends on them. The free rules look at code patterns, so
  these results say nothing about the commercial editions.
- **Former hotspots count as vulnerabilities.** Sonar is phasing out security
  hotspots, and the pinned version has no Java or PHP hotspot rule left: they
  are now of type Vulnerability, with the tag `former-hotspot`. The converter
  follows the type SonarQube reports. In the first run, 33 of the 38 issues came
  from such rules, including all 9 detected rows: `java:S2077` flags SQL queries
  that are built dynamically, without checking that user input reaches them.
  `api/hotspots/search` is deprecated since 2026.4; the export still calls it,
  so any hotspot of another version would be kept apart.
- **Supported rules versus the whole benchmark.** `coverage` is over all the
  expected rows. In the first run (106 rows), 38 rows had a CWE that no active
  rule declares, such as command injection (CWE-77), path traversal (CWE-22),
  XXE (CWE-611), SSRF (CWE-918), open redirect (CWE-601) and IDOR (CWE-639), so
  they could not be detected. The other 68 rows are an upper bound, not a
  promise: for CWE-79, for example, the only rules are about template engines and
  Android WebViews.
- **Matching is exact on the line and the CWE.** `java:S4036` reports two
  expected command injection lines, but as CWE-426 and CWE-427 (search path),
  not CWE-77, so they get no credit. `java:S4790` (weak hashes)
  declares CWE-1240, while the ground truth uses CWE-916 for weak password hashing.
- **Unmatched is not false positive.** A rule with several CWEs gives one finding
  per CWE, so each detected SQL injection (CWE-89) leaves its sibling CWE-943 in
  `unmatchedItems`. Findings on `Variant.SECURE` levels, on classes without
  ground-truth rows, and outside the intended vulnerability set (HTTP methods,
  cookie flags) also end up there.

## PHP

PHP is a feasibility check only. It is not part of the workflow and has no score.

The same server and scanner can analyse
[VulnerableApp-php](https://github.com/SasanLabs/VulnerableApp-php) without a
build (`-Dsonar.sources=. -Dsonar.inclusions='**/*.php'`). A local run on commit
`0c16dc9` analysed 25 files and reported 5 issues of type Vulnerability:
hard-coded credentials (`php:S2068`, 2), clear-text protocols (`php:S5332`, 2)
and a weak hash (`php:S4790`, 1). None of them is about the NoSQL injection, file
upload or remote file inclusion flaws themselves.

Scoring it needs two things that do not exist yet:

1. Ground truth with source lines for the PHP code.
   [VulnerableApp-php#24](https://github.com/SasanLabs/VulnerableApp-php/issues/24)
   tracks the endpoint, not that dataset.
2. A way for the comparator to load it. It only reads the Java
   `expectedIssues.csv`, whose rows must not be used for PHP.
