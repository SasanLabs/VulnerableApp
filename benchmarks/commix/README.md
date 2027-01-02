# Commix benchmark

This integration measures the Java OS command-injection challenges with
[Commix](https://github.com/commixproject/commix) in **DAST** mode. The
[GitHub Actions workflow](../../.github/workflows/commix-benchmark.yml) always
installs Commix's newest version-numbered release tag, so changes in results over
time reflect scanner improvements. Commix is GPLv3-or-later; it is fetched from
upstream and not bundled here.

The workflow runs weekly, manually, and on PRs changing this integration. It
starts the application with `docker-compose.without_llm.yml`, scans, converts the
Commix reports, submits them to `/VulnerableApp/scanner/benchmark` and uploads the
raw reports, logs and results as artifacts. It does not push results or need
repository write permissions.

## Flow

```
GitHub Actions -> Commix CLI -> JSON reports -> convert_commix_to_benchmark.py -> /scanner/benchmark
```

## Target discovery

The `CommandInjection` URLs are read from the application's `sitemap.xml`; the
`/scanner/dast` ground truth is only used by the benchmark endpoint after the
scan. Commix's `-x` option only accepts sitemap URLs that already carry GET
parameters, and the sitemap lists none, so the workflow adds
`?ipaddress=127.0.0.1` to each URL and passes `-p ipaddress`. This parameter is
hardcoded for now. The sitemap lists the container-internal host, so the workflow
also rewrites it to `http://localhost`, the address the runner can reach.

## Scan settings

Each URL is scanned with `--technique=c` (classic results-based command
injection), `--batch`, `--timeout=10` and `--retries=0`. `--answers` keeps Commix
from opening a pseudo-terminal shell or waiting on a prompt. Commix exits with `0`
when it found an injection and `2` when it finished without finding one; any other
exit code fails the run.

## Conversion

The converter reads the report Commix writes for each target with `--report-json`
(available since v4.2) and emits a `COMMAND_INJECTION` finding (CWE-77, WASC-31)
for every injection point, with the query string removed. It fails when there are
no reports or a report's `status` is not `completed`, so an unfinished scan is
never submitted as a clean result. Matching, de-duplication and method checks are
left to the benchmark endpoint.

## Local run

Use only an instance you control.

```bash
docker compose -f docker-compose.without_llm.yml up -d
git clone https://github.com/commixproject/commix.git /tmp/commix
mkdir -p benchmarks/commix/artifacts/commix-reports
```

Check out the newest version-numbered tag (`git -C /tmp/commix tag`), then for each
`CommandInjection` URL from `http://localhost/VulnerableApp/sitemap.xml`, with the
level as the report name:

```bash
python3 /tmp/commix/commix.py --url "<url>?ipaddress=127.0.0.1" -p ipaddress \
  --technique=c --batch --ignore-stdin --disable-coloring --timeout=10 --retries=0 \
  --answers='shell=n,recognize=u,continue=N,skip=Y' \
  --output-dir=benchmarks/commix/artifacts/commix-output \
  --report-json=benchmarks/commix/artifacts/commix-reports/<level>.json
```

Then convert the reports and submit the findings:

```bash
python3 benchmarks/commix/scripts/convert_commix_to_benchmark.py \
  --input benchmarks/commix/artifacts/commix-reports \
  --output benchmarks/commix/findings/commix-findings.json
curl --fail-with-body -X POST http://localhost/VulnerableApp/scanner/benchmark \
  -H 'Content-Type: application/json' \
  -d @benchmarks/commix/findings/commix-findings.json
```

Run the converter tests with `python3 -m unittest discover -s benchmarks/commix/tests`.

## Reading coverage

The comparator's `coverage` denominator is all UNSECURE Java DAST ground truth,
not just command injection, so a command-injection-only scan reports a small
whole-benchmark percentage. Check `detected` and `unmatched` for this category.
