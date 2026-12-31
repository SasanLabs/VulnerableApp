# Nuclei Benchmark

Nuclei is benchmarked against VulnerableApp in **DAST** mode. Target endpoints
are collected from `/sitemap.xml` via `scripts/build_targets.py`, scanned with
ProjectDiscovery's Nuclei CLI (or Docker image `projectdiscovery/nuclei:v3.11.1`),
and converted into VulnerableApp's benchmark input JSON.

## Latest results

| Scanner | Results file |
|---------|--------------|
| Nuclei  | [`benchmarks/Nuclei/nuclei-results.json`](nuclei-results.json) |

Results are auto-updated on `master` daily and on every manual workflow run once
a run succeeds on `master` (runs on other branches upload artifacts without
pushing to `master`).
Most Nuclei DAST templates carry no CWE, and the benchmark skips a Nuclei finding
without one, so Nuclei scores 0 for now even when it finds real issues.

## Running the benchmark via GitHub Actions

1. Go to the **Actions** tab → **Nuclei Benchmark**
2. Click **Run workflow**
3. On `master`, `benchmarks/Nuclei/nuclei-results.json` and
   `benchmarks/Nuclei/findings/nuclei-findings.json` are committed
   automatically when changed.

See [`.github/workflows/nuclei-benchmark.yml`](../../.github/workflows/nuclei-benchmark.yml)
for the full workflow definition.

## Running the benchmark locally

### 1. Start VulnerableApp

Using Docker Compose (Modern UI facade on port `80`):

```bash
docker compose -f docker-compose.without_llm.yml up -d
```

Or standalone JAR mode (port `9090`):

```bash
./gradlew bootJar --no-daemon
java -jar build/libs/VulnerableApp-1.0.0.jar
```

### 2. Build the target list from `/sitemap.xml`

When using Docker Compose (facade published on port `80`; use
`--replace-host VulnerableApp-facade` for the containerized Nuclei command in
Step 3, or `--replace-host 127.0.0.1` for a host `nuclei` binary):

```bash
mkdir -p benchmarks/Nuclei/.scan
curl -fsS http://127.0.0.1/sitemap.xml \
    -o benchmarks/Nuclei/.scan/sitemap.xml
python3 benchmarks/Nuclei/scripts/build_targets.py \
    --sitemap benchmarks/Nuclei/.scan/sitemap.xml \
    --output  benchmarks/Nuclei/.scan/targets.txt \
    --replace-host VulnerableApp-facade
```

When using standalone JAR mode (backend listening on port `9090`):

```bash
mkdir -p benchmarks/Nuclei/.scan
curl -fsS http://127.0.0.1:9090/VulnerableApp/sitemap.xml \
    -o benchmarks/Nuclei/.scan/sitemap.xml
python3 benchmarks/Nuclei/scripts/build_targets.py \
    --sitemap benchmarks/Nuclei/.scan/sitemap.xml \
    --output  benchmarks/Nuclei/.scan/targets.txt \
    --replace-host 127.0.0.1:9090
```

> Using `127.0.0.1` avoids local DNS resolution issues in Nuclei's dialer when
> scanning from the host. When scanning inside the Docker Compose network,
> target `http://VulnerableApp-facade/` instead.

### 3. Run Nuclei

With the local `nuclei` binary:

```bash
nuclei -no-stdin -duc -nmhe -dast -fuzz-param-frequency 1000 \
    -l benchmarks/Nuclei/.scan/targets.txt \
    -t dast/vulnerabilities/ \
    -etags csp-bypass,headless \
    -jsonl -o benchmarks/Nuclei/.scan/nuclei-raw.jsonl
```

Or with Docker against the `docker-compose.without_llm.yml` stack (mount a local
`nuclei-templates` checkout because the `projectdiscovery/nuclei` container
image does not bundle templates):

```bash
git clone --depth 1 --branch v10.5.4 https://github.com/projectdiscovery/nuclei-templates.git /tmp/nuclei-templates
NETWORK=$(docker inspect $(docker compose -f docker-compose.without_llm.yml ps -q | head -1) \
    --format '{{range $k,$v := .NetworkSettings.Networks}}{{$k}}{{end}}')
docker run --rm --network "$NETWORK" \
    -v "$(pwd)/benchmarks/Nuclei/.scan:/nuclei-out:rw" \
    -v "/tmp/nuclei-templates:/nuclei-templates:ro" \
    projectdiscovery/nuclei:v3.11.1 \
    -no-stdin -duc -nmhe -dast -fuzz-param-frequency 1000 \
    -l /nuclei-out/targets.txt \
    -t /nuclei-templates/dast/vulnerabilities/ \
    -etags csp-bypass,headless \
    -jsonl -o /nuclei-out/nuclei-raw.jsonl
```

> By default, Nuclei uses the public Interactsh server (`oast.online`) for
> out-of-band checks (such as blind SSRF). Pass `-ni` when running in an
> offline environment.

### 4. Convert findings and submit to `/scanner/benchmark`

```bash
python3 benchmarks/Nuclei/scripts/convert_nuclei_to_benchmark.py \
    --input  benchmarks/Nuclei/.scan/nuclei-raw.jsonl \
    --output benchmarks/Nuclei/findings/nuclei-findings.json

curl -fsS -X POST http://127.0.0.1:9090/VulnerableApp/scanner/benchmark \
    -H "Content-Type: application/json" \
    -d @benchmarks/Nuclei/findings/nuclei-findings.json \
    -o benchmarks/Nuclei/nuclei-results.json
```

(When using Docker Compose on port `80`, post to
`http://localhost/VulnerableApp/scanner/benchmark`.)

## Conversion script and tests

- `convert_nuclei_to_benchmark.py` accepts Nuclei JSONL (`-jsonl`) or JSON
  arrays (`-json-export`).
- Every valid ID in `info.classification.cwe-id` emits one finding. Only
  classifications reported by Nuclei are preserved (no tag-to-CWE mapping or
  custom `type` is synthesized). When `classification.cwe-id` is absent, only
  `url` (and `method` when present) is emitted, matching the ZAP converter.
- Run the unit tests (which also validate [`fixtures/sample-nuclei.jsonl`](fixtures/sample-nuclei.jsonl)):

```bash
python3 -m pytest benchmarks/Nuclei/scripts/ -v
```
