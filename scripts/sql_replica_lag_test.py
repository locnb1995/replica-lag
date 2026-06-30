#!/usr/bin/env python3
"""Measure replica lag at SQL level (bypass app) during concurrent app writes."""

import subprocess
import threading
import time
import statistics

import requests

BASE = "http://localhost:8080"
PRODUCT = "LP01"


def sql_primary(q):
    return subprocess.check_output(
        ["docker", "exec", "replica-lag-primary", "psql", "-U", "admin", "-d", "shop_db", "-tAc", q],
        text=True,
    ).strip()


def sql_replica(q):
    return subprocess.check_output(
        ["docker", "exec", "replica-lag-replica", "psql", "-U", "admin", "-d", "shop_db", "-tAc", q],
        text=True,
    ).strip()


def login():
    r = requests.post(f"{BASE}/api/auth/login", json={"username": "admin", "password": "admin123"}, timeout=15)
    return r.json()["data"]["token"]


def stress_writes(token, n, stop):
    h = {"Authorization": f"Bearer {token}"}
    i = 0
    while i < n and not stop.is_set():
        requests.post(
            f"{BASE}/api/orders",
            headers=h,
            json={"items": [{"productId": PRODUCT, "quantity": 1}]},
            timeout=30,
        )
        i += 1


def main():
    token = login()
    stop = threading.Event()
    t = threading.Thread(target=stress_writes, args=(token, 5000, stop), daemon=True)
    t.start()

    misses = 0
    hits = 0
    lags = []

    for i in range(500):
        # Insert marker row on primary
        marker = f"LAGMARK{i:04d}"
        sql_primary(
            f"INSERT INTO customers (customer_id, customer_name, username, password, user_role) "
            f"VALUES ('{marker}', 'LAG', 'u{i}', 'p', 'CUSTOMER') ON CONFLICT DO NOTHING;"
        )
        t0 = time.perf_counter()
        found = False
        while time.perf_counter() - t0 < 2:
            row = sql_replica(f"SELECT 1 FROM customers WHERE customer_id='{marker}';")
            if row == "1":
                lag = (time.perf_counter() - t0) * 1000
                lags.append(lag)
                hits += 1
                found = True
                break
            time.sleep(0.0005)
        if not found:
            misses += 1

    stop.set()
    t.join(timeout=5)

    print("SQL-level replication lag test (500 inserts on primary, immediate read on replica)")
    print(f"  hits within 2s : {hits}")
    print(f"  misses         : {misses}")
    if lags:
        print(f"  lag avg        : {statistics.mean(lags):.2f} ms")
        print(f"  lag p50        : {statistics.median(lags):.2f} ms")
        print(f"  lag p99        : {sorted(lags)[int(len(lags)*0.99)]:.2f} ms")
        print(f"  lag max        : {max(lags):.2f} ms")
    bytes_lag = sql_primary(
        "SELECT COALESCE(MAX(pg_wal_lsn_diff(sent_lsn, replay_lsn)),0) FROM pg_stat_replication;"
    )
    print(f"  bytes_lag now  : {bytes_lag}")


if __name__ == "__main__":
    main()
