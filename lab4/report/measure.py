"""Повторить серию из lab4: python3 report/measure.py (JDK 17+, Python 3.9+)."""
import csv
import hashlib
import json
import platform
import random
import shutil
import subprocess
import sys
import threading
from datetime import datetime, timezone
from pathlib import Path
from time import perf_counter_ns

LAB = Path(__file__).resolve().parents[1]
DATA = LAB / "report/data"
sys.path.insert(0, str(LAB))
import harness

SEED, MAPPERS, REPEATS = 404, 4, 5
PARTITIONS = (1, 2, 4, 8, 16)


def measure(level, parts):
    # Тот же брокер и проверка, что в harness.run. Засекаем только запуск Main.
    broker = harness.Broker(level, SEED, parts)
    with harness.Server(("127.0.0.1", 0), harness.Handler) as server:
        server.broker = broker
        thread = threading.Thread(target=server.serve_forever, args=(0.05,), daemon=True)
        thread.start()
        try:
            host, port = server.server_address
            cmd = ["java", "-cp", "student-java/out", "Main", host, str(port),
                   str(MAPPERS), str(parts), str(level)]
            start = perf_counter_ns()
            subprocess.run(cmd, cwd=LAB, check=True, timeout=120, stdout=subprocess.PIPE)
            elapsed_ms = (perf_counter_ns() - start) / 1e6
        finally:
            server.shutdown()
            thread.join()
    error = broker.check()
    if error:
        raise RuntimeError(error)
    sizes = [len(log) for log in broker.logs]
    return [level, parts, f"{elapsed_ms:.3f}", sum(broker.paid.values()), sum(sizes),
            sum(broker.dlq.values()), len(broker.dlq), sum(broker.attempts.values()) - len(broker.done),
            " ".join(map(str, sizes))]


def main():
    DATA.mkdir(exist_ok=True)
    subprocess.run(["./student-java/build.sh"], cwd=LAB, check=True)
    started = datetime.now(timezone.utc).isoformat()
    rng = random.Random(SEED)
    rows = []
    for run in range(1, REPEATS + 1):
        cases = [(level, p) for level in (1, 2) for p in PARTITIONS]
        rng.shuffle(cases)
        for level, parts in cases:
            rows.append([run, *measure(level, parts)])
            print(f"{run}/{REPEATS}  L{level}  P={parts:2}  {rows[-1][3]} мс", flush=True)
    for level in (3, 4):
        rows.append([1, *measure(level, 4)])

    with (DATA / "runs.csv").open("w", newline="", encoding="utf-8") as out:
        writer = csv.writer(out, lineterminator="\n")
        writer.writerow(["run", "level", "partitions", "elapsed_ms", "paid", "shuffle",
                         "dlq", "dlq_unique", "redeliveries", "per_partition"])
        writer.writerows(rows)

    sources = [LAB / "harness.py", LAB / "student-java/build.sh",
               *sorted((LAB / "student-java/src").glob("*.java")), Path(__file__).resolve(), DATA / "runs.csv"]
    revision = None
    if shutil.which("git"):
        revision = subprocess.run(["git", "rev-parse", "HEAD"], cwd=LAB, text=True, capture_output=True).stdout.strip()
    manifest = {
        "started_utc": started, "base_commit": revision,
        "platform": platform.platform(), "python": platform.python_version(),
        "java": subprocess.check_output(["java", "-version"], stderr=subprocess.STDOUT, text=True).strip(),
        "seed": SEED, "map_workers": MAPPERS, "repeats_levels_1_2": REPEATS,
        "sha256": {str(p.relative_to(LAB)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sources},
    }
    (DATA / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
