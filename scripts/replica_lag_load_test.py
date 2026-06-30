#!/usr/bin/env python3
"""
Benchmark replica lag under high concurrent order writes.

Measures read-after-write miss rate for:
  A) replica-only  — GET immediately after POST, no X-Read-Primary header
  B) sticky-primary — GET immediately after POST, with X-Read-Primary from write response

Requires: pip install requests
"""

from __future__ import annotations

import statistics
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import dataclass, field

import requests

BASE_URL = "http://localhost:8080"
ADMIN_USER = "admin"
ADMIN_PASS = "admin123"
PRODUCT_ID = "LP01"
ORDER_QTY = 1

# High-load config
CONCURRENT_THREADS = 80
ORDERS_PER_THREAD = 25
POLL_INTERVAL_MS = 1
MAX_POLL_MS = 10_000


@dataclass
class ReadResult:
    order_id: int
    found: bool
    latency_ms: float
    error_code: str | None = None


@dataclass
class ScenarioStats:
    name: str
    total: int = 0
    misses: int = 0
    write_errors: int = 0
    latencies_ms: list[float] = field(default_factory=list)

    @property
    def miss_rate(self) -> float:
        return (self.misses / self.total * 100) if self.total else 0.0


def login(username: str, password: str) -> str:
    resp = requests.post(
        f"{BASE_URL}/api/auth/login",
        json={"username": username, "password": password},
        timeout=15,
    )
    resp.raise_for_status()
    body = resp.json()
    if body.get("code") != "00":
        raise RuntimeError(f"Login failed for {username}: {body}")
    return body["data"]["token"]


def ensure_product(admin_token: str) -> None:
    headers = {"Authorization": f"Bearer {admin_token}"}
    resp = requests.get(f"{BASE_URL}/api/products/{PRODUCT_ID}", headers=headers, timeout=15)
    if resp.status_code == 200 and resp.json().get("code") == "00":
        return
    create = requests.post(
        f"{BASE_URL}/api/admin/products",
        headers=headers,
        json={
            "productId": PRODUCT_ID,
            "productName": "LOAD TEST PRODUCT",
            "price": 10,
            "stock": 5_000_000,
        },
        timeout=15,
    )
    if create.json().get("code") not in ("00", "34"):
        raise RuntimeError(f"Cannot ensure product: {create.json()}")


def ensure_customer(admin_token: str, worker_id: int) -> tuple[str, str]:
    cid = f"LT{worker_id:04d}"[:10]
    uname = f"LOADTEST{worker_id:04d}"[:20]
    pwd = "loadtest123"
    headers = {"Authorization": f"Bearer {admin_token}"}
    resp = requests.post(
        f"{BASE_URL}/api/admin/customers",
        headers=headers,
        json={
            "customerId": cid,
            "customerName": "LOADTEST",
            "username": uname,
            "password": pwd,
        },
        timeout=15,
    )
    code = resp.json().get("code")
    if code not in ("00", "22", "11"):
        raise RuntimeError(f"Cannot create customer {cid}: {resp.json()}")
    return uname, pwd


def place_order(token: str) -> tuple[int | None, str | None, str | None]:
    """Returns (order_id, sticky_header, error_code)."""
    headers = {"Authorization": f"Bearer {token}"}
    resp = requests.post(
        f"{BASE_URL}/api/orders",
        headers=headers,
        json={"items": [{"productId": PRODUCT_ID, "quantity": ORDER_QTY}]},
        timeout=30,
    )
    sticky = resp.headers.get("X-Read-Primary")
    body = resp.json()
    if body.get("code") != "00":
        return None, sticky, body.get("code")
    return body["data"]["id"], sticky, None


def get_order(token: str, order_id: int, sticky: str | None) -> ReadResult:
    headers = {"Authorization": f"Bearer {token}"}
    if sticky:
        headers["X-Read-Primary"] = sticky
    t0 = time.perf_counter()
    resp = requests.get(f"{BASE_URL}/api/orders/{order_id}", headers=headers, timeout=15)
    elapsed = (time.perf_counter() - t0) * 1000
    body = resp.json()
    found = body.get("code") == "00"
    return ReadResult(order_id, found, elapsed, body.get("code"))


def poll_replica_until_found(token: str, order_id: int) -> float | None:
    """Poll replica (no sticky) until order visible. Returns lag ms or None on timeout."""
    deadline = time.perf_counter() + MAX_POLL_MS / 1000
    t0 = time.perf_counter()
    while time.perf_counter() < deadline:
        result = get_order(token, order_id, sticky=None)
        if result.found:
            return (time.perf_counter() - t0) * 1000
        time.sleep(POLL_INTERVAL_MS / 1000)
    return None


def run_worker(
    worker_id: int,
    token: str,
    use_sticky: bool,
    stats: ScenarioStats,
    lag_samples: list[float],
    lock: threading.Lock,
) -> None:
    for _ in range(ORDERS_PER_THREAD):
        order_id, sticky, err = place_order(token)
        if order_id is None:
            with lock:
                stats.write_errors += 1
            continue

        result = get_order(token, order_id, sticky if use_sticky else None)
        with lock:
            stats.total += 1
            if not result.found:
                stats.misses += 1
            else:
                stats.latencies_ms.append(result.latency_ms)

        if not use_sticky:
            if not result.found:
                lag = poll_replica_until_found(token, order_id)
                if lag is not None:
                    with lock:
                        lag_samples.append(lag)


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    sorted_v = sorted(values)
    k = (len(sorted_v) - 1) * p / 100
    f = int(k)
    c = min(f + 1, len(sorted_v) - 1)
    if f == c:
        return sorted_v[f]
    return sorted_v[f] + (sorted_v[c] - sorted_v[f]) * (k - f)


def print_stats(stats: ScenarioStats) -> None:
    print(f"\n{'=' * 60}")
    print(f"  {stats.name}")
    print(f"{'=' * 60}")
    print(f"  Total reads       : {stats.total}")
    print(f"  Write errors      : {stats.write_errors}")
    print(f"  Misses (not found): {stats.misses}")
    print(f"  Miss rate         : {stats.miss_rate:.1f}%")
    if stats.latencies_ms:
        print(f"  Read latency avg  : {statistics.mean(stats.latencies_ms):.1f} ms")
        print(f"  Read latency p50  : {percentile(stats.latencies_ms, 50):.1f} ms")
        print(f"  Read latency p99  : {percentile(stats.latencies_ms, 99):.1f} ms")


def main() -> int:
    print("Replica Lag Load Test")
    print(f"  threads={CONCURRENT_THREADS}  orders/thread={ORDERS_PER_THREAD}")
    print(f"  total writes≈{CONCURRENT_THREADS * ORDERS_PER_THREAD}")

    # Health check
    try:
        requests.get(f"{BASE_URL}/api/auth/login", timeout=3)
    except requests.RequestException:
        print(f"ERROR: App not reachable at {BASE_URL}")
        return 1

    admin_token = login(ADMIN_USER, ADMIN_PASS)
    ensure_product(admin_token)

    # One customer per thread to avoid order ownership conflicts
    print("\nPreparing test customers...")
    customer_tokens: list[str] = []
    for i in range(CONCURRENT_THREADS):
        uname, pwd = ensure_customer(admin_token, i)
        customer_tokens.append(login(uname, pwd))

    lock = threading.Lock()

    # Scenario A: replica-only immediate read
    replica_stats = ScenarioStats(name="A) REPLICA ONLY (no X-Read-Primary)")
    replica_lags: list[float] = []

    print("\nRunning scenario A: write → immediate read from REPLICA...")
    t0 = time.perf_counter()
    with ThreadPoolExecutor(max_workers=CONCURRENT_THREADS) as pool:
        futures = [
            pool.submit(run_worker, i, customer_tokens[i], False, replica_stats, replica_lags, lock)
            for i in range(CONCURRENT_THREADS)
        ]
        for f in as_completed(futures):
            f.result()
    duration_a = time.perf_counter() - t0
    print_stats(replica_stats)
    if replica_lags:
        print(f"  Replica catch-up lag (poll until found):")
        print(f"    samples : {len(replica_lags)}")
        print(f"    avg     : {statistics.mean(replica_lags):.1f} ms")
        print(f"    p50     : {percentile(replica_lags, 50):.1f} ms")
        print(f"    p95     : {percentile(replica_lags, 95):.1f} ms")
        print(f"    p99     : {percentile(replica_lags, 99):.1f} ms")
        print(f"    max     : {max(replica_lags):.1f} ms")
        timeouts = (CONCURRENT_THREADS * ORDERS_PER_THREAD) - len(replica_lags) - replica_stats.write_errors
        print(f"    timeouts: {timeouts}")
    print(f"  Duration: {duration_a:.1f}s")

    # Scenario B: sticky primary
    sticky_stats = ScenarioStats(name="B) STICKY PRIMARY (with X-Read-Primary)")
    sticky_lags: list[float] = []

    print("\nRunning scenario B: write → immediate read with STICKY PRIMARY...")
    t0 = time.perf_counter()
    with ThreadPoolExecutor(max_workers=CONCURRENT_THREADS) as pool:
        futures = [
            pool.submit(run_worker, i, customer_tokens[i], True, sticky_stats, sticky_lags, lock)
            for i in range(CONCURRENT_THREADS)
        ]
        for f in as_completed(futures):
            f.result()
    duration_b = time.perf_counter() - t0
    print_stats(sticky_stats)
    print(f"  Duration: {duration_b:.1f}s")

    # Scenario C: sticky window expired then read replica
    expired_stats = ScenarioStats(name="C) STICKY EXPIRED (sleep 600ms → read REPLICA)")
    expired_lags: list[float] = []

    print("\nRunning scenario C: write → sleep 600ms → read from REPLICA...")
    t0 = time.perf_counter()

    def run_expired_worker(worker_id: int, token: str) -> None:
        for _ in range(min(ORDERS_PER_THREAD, 10)):
            order_id, _, err = place_order(token)
            if order_id is None:
                with lock:
                    expired_stats.write_errors += 1
                continue
            time.sleep(0.6)  # > sticky window (500ms)
            result = get_order(token, order_id, sticky=None)
            with lock:
                expired_stats.total += 1
                if not result.found:
                    expired_stats.misses += 1
                    lag = poll_replica_until_found(token, order_id)
                    if lag is not None:
                        expired_lags.append(lag + 600)  # include sleep

    with ThreadPoolExecutor(max_workers=CONCURRENT_THREADS) as pool:
        futures = [
            pool.submit(run_expired_worker, i, customer_tokens[i])
            for i in range(CONCURRENT_THREADS)
        ]
        for f in as_completed(futures):
            f.result()
    duration_c = time.perf_counter() - t0
    print_stats(expired_stats)
    if expired_lags:
        print(f"  Total catch-up time (sleep+poll): avg={statistics.mean(expired_lags):.1f}ms p99={percentile(expired_lags, 99):.1f}ms")
    print(f"  Duration: {duration_c:.1f}s")

    print(f"\n{'=' * 60}")
    print("  SUMMARY")
    print(f"{'=' * 60}")
    print(f"  Replica-only miss rate  : {replica_stats.miss_rate:.1f}%  ({replica_stats.misses}/{replica_stats.total})")
    print(f"  Sticky-primary miss rate: {sticky_stats.miss_rate:.1f}%  ({sticky_stats.misses}/{sticky_stats.total})")
    print(f"  Sticky-expired miss rate : {expired_stats.miss_rate:.1f}%  ({expired_stats.misses}/{expired_stats.total})")
    if replica_lags:
        p99_lag = percentile(replica_lags, 99)
        window_ms = 500
        print(f"  Replica lag P99         : {p99_lag:.1f} ms  (sticky window = {window_ms} ms)")
        if p99_lag > window_ms:
            print(f"  ⚠ P99 lag > sticky window → reads after window expires may still miss")
        else:
            print(f"  ✓ P99 lag < sticky window → sticky covers most read-after-write cases")

    return 0


if __name__ == "__main__":
    sys.exit(main())
