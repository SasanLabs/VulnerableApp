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
   the scanner, server and application logs, `tool-versions.txt` (see below),
   and a copy of the ground truth.

See [`.github/workflows/sonarqube-benchmark.yml`](../../.github/workflows/sonarqube-benchmark.yml)
for the full workflow definition. No SonarQube account or repository secret is
needed to scan: the server, its admin password and its token only exist during
the job.

To run it locally, from the repository root:

1. Build the classes and extract the dependency jars, which the Java analyzer
   needs to resolve types:

   ```bash
   ./gradlew bootJar
   unzip -qo build/libs/VulnerableApp-1.0.0.jar 'BOOT-INF/lib/*' -d build/sonar-libs
   ```

2. Start the server and wait until `http://127.0.0.1:9000/api/system/status`
   says `UP`. If an earlier run was not cleaned up, do step 7 first:

   ```bash
   docker network create sonarqube
   docker run -d --name sonarqube --network sonarqube -p 127.0.0.1:9000:9000 \
       -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true sonarqube:community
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

7. Remove the server and its data:

   ```bash
   docker rm -f -v sonarqube
   docker network rm sonarqube
   ```

## Versions and limits

Each run pulls the latest SonarQube Community Build (`sonarqube:community`, the
tag the official image documentation uses for that edition), so no update of
this repository is needed when Sonar releases a new version. The analyzers and
their rules come with the server image. Each run saves what it used in
`tool-versions.txt`, in the artifact: the VulnerableApp commit, the server
version and image digest, the scanner version and the analyzer versions.
`plugins.json` and `rules-N.json` hold the full lists.

Because the image changes, two runs on the same commit can give different
results. A new version can add, remove or reclassify rules, change the CWEs they
declare, or remove a Web API endpoint such as `api/hotspots/search`, which is
deprecated. An endpoint that is gone makes the export fail visibly instead of
producing a partial benchmark. Compare `tool-versions.txt` of two runs before
comparing their results.

The scanner stays pinned. It downloads the analysis engine from the server, so
it rarely needs to follow server versions.

| Item                    | Value                                                                                                   |
|-------------------------|---------------------------------------------------------------------------------------------------------|
| Server                  | `sonarqube:community`, the latest Community Build                                                       |
| Scanner                 | `sonarsource/sonar-scanner-cli:12.5.0.4351_8.5.0`                                                       |
| Analyzers and rules     | Bundled in the server image; in the first run, Java `9.0.0.60184` and PHP `4.3.0.27406`                 |
| Quality profile         | `Sonar way core`, the default Java profile; 263 active rules in the first run, 59 of type Vulnerability |
| Scanned sources         | `src/main/java`, with the compiled classes and the dependency jars                                      |
| Source and ground truth | The same checkout: the image served by the app is built from it                                         |
| Bounds                  | 4 GB each for server and scanner, about 5 minutes to start, 20 to scan, about 10 to process, 60 per job |

In the first run (server `26.12.0.136340`), the image held 63 Java rules of type
Vulnerability. `Sonar way core`, `Sonar way extended` and
`Sonar way comprehensive` activated the same 59, so a larger one of these
profiles would not have added any scored finding.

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
  empty with the version of the first run.

## Rules and benchmark categories

The table maps the benchmark categories to the active rules that declare the same
CWE, which a finding needs to match. It says that a rule exists, not that it
detects the issue: several of them target other code, such as Android
(`java:S6288`, `java:S6363`) or template engines (`java:S5247`).

| Benchmark category                           | Expected CWE | SonarQube rules                                        |
|----------------------------------------------|--------------|--------------------------------------------------------|
| SQL injection                                | CWE-89       | `java:S2077`                                           |
| Cross-site scripting (reflected, persistent) | CWE-79       | `java:S5247`, `java:S6363`                             |
| Cryptographic failures                       | CWE-326      | `java:S2245`, `java:S4423`, `java:S4426`, `java:S5547` |
| Cryptographic failures                       | CWE-327      | `java:S2257`, `java:S4423`, `java:S5542`, `java:S5547` |
| Weak randomness, predictable session IDs     | CWE-330      | `java:S2245`, `java:S4347`                             |
| Plaintext password storage                   | CWE-256      | `java:S5344`                                           |
| Weak password hashing                        | CWE-916      | `java:S5344`                                           |
| JWT, server side                             | CWE-347      | `java:S5659`                                           |
| JWT, client side                             | CWE-522      | `java:S6288`                                           |
| Password reset token exposed via referrer    | CWE-200      | `java:S5689`, `java:S5804`                             |
| Insecure password reset link                 | CWE-319      | `java:S5332`                                           |
| Session fixation                             | CWE-384      | `java:S5876`                                           |
| Uncontrolled resource consumption            | CWE-400      | `java:S5693`                                           |

No active rule declares the CWE of the other categories, so their rows always
appear in `missedItems`: path traversal (CWE-22), command injection (CWE-77), LDAP
injection (CWE-90), header injection (CWE-113), username enumeration (CWE-204),
missing login rate limiting (CWE-307), web cache poisoning (CWE-349), file upload
(CWE-434), open redirect (CWE-601), XXE (CWE-611), missing logout invalidation
(CWE-613), IDOR (CWE-639), password reset tokens (CWE-640), denial of service
(CWE-730), SSRF (CWE-918), clickjacking (CWE-1021) and insecure JWT configuration
(CWE-1188).

## Reading the results

The figures below come from a local run of the workflow steps on 2026-12-20
(UTC), on the sources of commit `de31446`, with SonarQube Community Build
`26.12.0.136340`. The results file is newer once the workflow has run.

- **No taint analysis.** Community Build does not include injection vulnerability
  detection, which follows user input through the code, nor the OWASP/CWE
  compliance reports. Both are
  [commercial features](https://docs.sonarsource.com/sonarqube-community-build/feature-comparison-table/),
  and nothing here depends on them. The free rules look at code patterns, so
  these results say nothing about the commercial editions.
- **Former hotspots count as vulnerabilities.** SonarQube deprecated security
  hotspots in 2026.4, and the rules that raised them
  [now raise vulnerabilities](https://docs.sonarsource.com/sonarqube-server/server-update-and-maintenance/release-notes).
  That version has no Java or PHP hotspot rule left. The converter follows
  the type that SonarQube reports today. In this run, 26 of the 31 issues came
  from rules with the tag `former-hotspot`, including all 9 detected rows:
  `java:S2077` flags SQL queries that are built dynamically, without checking that
  user input reaches them. The API reference of that server also marks
  `api/hotspots/search` as deprecated since 2026.4. The export still calls it, so
  any hotspot of another version would be kept apart.
- **Supported rules versus the whole benchmark.** `coverage` is over all the
  expected rows. In this run, 38 of the 106 rows had a CWE that no active rule
  declares (see the list above), so they could not be detected. The other 68 rows
  are an upper bound, not a promise.
- **The line must be in the row's range and the CWE must be the same.** A finding
  matches from `Line` to `Line + LineCount - 1`, as described in the
  [SAST matching rules](../README.md#sast-matching-rules). For example, the SQL
  injection expected at `AuthLoginService.java:56` spans 2 lines, and SonarQube
  reports line 57. `java:S4036` reports two expected command injection lines, but
  as CWE-426 and CWE-427 (search path), not CWE-77, so they get no credit.
- **Weak hashes have another CWE.** `java:S4790` declares CWE-1240, while the
  ground truth uses CWE-916 for weak password hashing, so it could not match those
  rows. It reported no issue in this run.
- **Unmatched is not false positive.** A rule with several CWEs gives one finding
  per CWE, so each detected SQL injection (CWE-89) leaves its sibling CWE-943 in
  `unmatchedItems`. Findings on `Variant.SECURE` levels, on classes without
  ground-truth rows, and outside the intended vulnerability set (HTTP methods,
  cookie flags) also end up there.

## PHP

PHP is a local feasibility check only. The workflow does not scan it, and it has
no score.

The same server and scanner can analyse
[VulnerableApp-php](https://github.com/SasanLabs/VulnerableApp-php) without a
build (`-Dsonar.sources=. -Dsonar.inclusions='**/*.php'`). A local run on
2026-12-16 (UTC), on commit `0c16dc9`, analysed 25 files and reported 5 issues of
type Vulnerability:
hard-coded credentials (`php:S2068`, 2), clear-text protocols (`php:S5332`, 2)
and a weak hash (`php:S4790`, 1). None of them is about the NoSQL injection, file
upload or remote file inclusion flaws themselves.

Scoring it needs two things that do not exist yet:

1. Ground truth with source lines for the PHP code.
   [VulnerableApp-php#24](https://github.com/SasanLabs/VulnerableApp-php/issues/24)
   tracks the endpoint, not that dataset.
2. A way for the comparator to load it. It only reads the Java
   `expectedIssues.csv`, whose rows must not be used for PHP.
