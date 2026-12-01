# AlgoLevel Performance & Load Testing (`perf/`)

Home for **k6** load test scripts and latency/throughput regression checks.

> Benchmark results and dates are recorded in [`docs/metrics-log.md`](../docs/metrics-log.md).

## Running Locally (Prerequisites: [k6](https://k6.io/))

```bash
k6 run perf/ping.js
```

Override the target base URL for staging or custom ports:

```bash
BASE_URL=http://localhost:8080 k6 run perf/ping.js
```
