# Dalfox benchmark

This integration measures VulnerableApp with [Dalfox](https://github.com/hahwul/dalfox)
(MIT) in **DAST** mode. The
[GitHub Actions workflow](../../.github/workflows/dalfox-benchmark.yml) always
installs Dalfox's latest GitHub release and checks the archive against the
SHA-256 file published with it, so changes in results over time reflect scanner
improvements. Dalfox is fetched from upstream and not bundled here.

The workflow runs weekly, manually, and on PRs changing this integration. It
starts the modern UI Docker stack from `docker-compose.without_llm.yml` with the
published images, scans, converts the Dalfox report, submits it to
`/VulnerableApp/scanner/benchmark` and uploads the sitemap, target list, Dalfox
version, image IDs and digests, native report, scan log, stack logs, converted
findings, ground truth and benchmark response as artifacts.
On `master` it also commits the converted findings to
`findings/dalfox-findings.json` and the benchmark response to
`dalfox-results.json`. Runs on other branches commit nothing.

## Flow

```
GitHub Actions -> Dalfox CLI -> dalfox-report.json -> convert_dalfox_to_benchmark.py -> /scanner/benchmark
```

## Target discovery

Dalfox scans every URL in the facade's `/sitemap.xml`; the `/scanner/dast`
ground truth is only used by the benchmark endpoint after the scan. Dalfox has no
sitemap input, so the workflow writes the sitemap URLs to `targets.txt` with the
shared [`sitemap_to_targets.py`](../common/scripts/sitemap_to_targets.py) script
and passes it with `-i file`. The sitemap URLs carry no query parameters. Dalfox
finds the parameters itself with its parameter mining, for example `src` on the
`XSSInImgTagAttribute` levels, so no parameter names or values are hardcoded.

The sitemap does not say which method a level expects, and Dalfox does not send
`POST` requests to the levels that only accept `POST`. They answer
`405 Method Not Allowed` to every request, so Dalfox lists them as `clean`
without having tested them.

## Scan settings

- `-H 'Accept: text/html,*/*;q=0.8'`: the challenge pages insert these responses
  into the page as HTML, but without an `Accept` header that asks for HTML Spring
  answers `text/plain`, which Dalfox, like a browser, treats as inert. Without it
  Dalfox finds nothing on the XSS levels. The `*/*` fallback keeps levels that
  only answer JSON from refusing every request with `406 Not Acceptable`.
- `--only-poc v`: Dalfox reports only the findings it verified as exploitable
  (`V`). Reflection-only results (`R`), such as the escaped output of the secure
  `XSSWithHtmlTagInjection/LEVEL_4`, never reach the report.
- `--deep-scan`: levels with a required parameter, such as
  `XSSInImgTagAttribute`, answer `400` with `application/problem+json` when it is
  missing. Dalfox skips targets with that content type before it looks for
  parameters, and `--deep-scan` is its option to scan every content type.
- `--max-payloads-per-param 50`: `--deep-scan` also tries every payload instead of
  stopping at the first one that works, which takes too long without a cap. In
  local runs a cap of 200 detected the same levels.
- `--max-targets-per-host` set to the number of targets: every URL is on the
  facade host, and Dalfox otherwise skips targets past 100 per host.
- `--workers 10 --max-concurrent-targets 10` keep the load on the lab moderate.

Stored XSS mode (`--sxss`) and blind XSS callbacks are not used. Dalfox exits
with 0 when it finds nothing and 1 when it finds XSS; any other exit code fails
the workflow before conversion. Dalfox can still exit with 0 or 1 after losing
requests or skipping targets, so the workflow also fails when the report has
`meta.incomplete` set or a target whose status is not `clean` or `findings`.

## Conversion

`convert_dalfox_to_benchmark.py` turns every finding in Dalfox's native JSON
report into a benchmark finding with the proof-of-concept URL without its query,
Dalfox's method and its CWE (`CWE-79`). Payloads that give the same finding are
written once, because their number changes between runs. Matching and method checks
are left to the benchmark endpoint, which matches the CWE against the ground-truth
vulnerability types.

## Local run

Use only an instance you control.

```bash
docker compose -f docker-compose.without_llm.yml up -d
```

Download the latest release for your platform from the
[Dalfox releases page](https://github.com/hahwul/dalfox/releases/latest) and check
it against its `.sha256` file. Then write the sitemap URLs to `targets.txt` and run
the scan:

```bash
mkdir -p benchmarks/Dalfox/artifacts
curl --fail http://127.0.0.1/sitemap.xml -o benchmarks/Dalfox/artifacts/sitemap.xml &&
python3 benchmarks/common/scripts/sitemap_to_targets.py \
  --sitemap benchmarks/Dalfox/artifacts/sitemap.xml \
  --output benchmarks/Dalfox/artifacts/targets.txt &&
dalfox scan -i file benchmarks/Dalfox/artifacts/targets.txt \
  -H 'Accept: text/html,*/*;q=0.8' --only-poc v \
  --deep-scan --max-payloads-per-param 50 \
  --max-targets-per-host "$(grep -c . benchmarks/Dalfox/artifacts/targets.txt)" \
  --workers 10 --max-concurrent-targets 10 --no-color \
  -f json -o benchmarks/Dalfox/artifacts/dalfox-report.json
```

Dalfox exits with 1 when it finds XSS, so only an exit code above 1 means the
scan failed. Check the exit code and the report as the workflow's "Run Dalfox
CLI" step does, then convert the report and submit the findings:

```bash
python3 benchmarks/Dalfox/scripts/convert_dalfox_to_benchmark.py \
  --input benchmarks/Dalfox/artifacts/dalfox-report.json \
  --output benchmarks/Dalfox/artifacts/dalfox-findings.json &&
curl --fail-with-body -X POST http://127.0.0.1/VulnerableApp/scanner/benchmark \
  -H 'Content-Type: application/json' \
  -d @benchmarks/Dalfox/artifacts/dalfox-findings.json
```

If the scan or the conversion fails, inspect the report and Dalfox's output
instead of submitting. The report and findings files may still be from a
previous run.

Stop the stack with `docker compose -f docker-compose.without_llm.yml down` when
you are done. Run the converter tests with
`python3 -m unittest discover -s benchmarks/Dalfox/tests`; the fixtures are real
Dalfox 3.3.0 reports. The sitemap script has its own tests in
`benchmarks/common/tests`.

## Reading coverage

The comparator's `coverage` denominator is all UNSECURE Java DAST ground truth,
not just XSS, so an XSS scanner reports a small whole-benchmark percentage. Check
`detected` and `unmatched` instead.

In local Dalfox 3.4.1 runs against the 203 sitemap URLs of the Java application
image, Dalfox verified XSS on `PersistentXSSInHTMLTagVulnerability` levels 1 to 5,
`XSSInImgTagAttribute` levels 1 to 4 and `XSSWithHtmlTagInjection` levels 1 to 3,
and on none of the secure levels. It also verified XSS on `ErrorBasedSQLInjectionVulnerability` levels 1
to 4, whose SQL error messages echo the `id` value unescaped in an HTML
response. The ground truth lists those levels as SQL injection only, so they are
reported as unmatched. Unmatched findings require review; they are not
automatically false positives.
