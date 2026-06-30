#!/usr/bin/env python3
"""Burst write + immediate cross-read to expose replica lag misses."""

import statistics
import threading
import time
from concurrent.futures import ThreadPoolExecutor

import requests

BASE = "http://localhost:8080"
PRODUCT = "LP01"
ADMIN = ("admin", "admin123")


def login(u, p):
    r = requests.post(f"{BASE}/api/auth/login", json={"username": u, "password": p}, timeout=15)
    return r.json()["data"]["token"]


def main():
    admin_tok = login(*ADMIN)
    # ensure load customer
    cid, uname = "BURST01", "BURSTUSER01"
    requests.post(
        f"{BASE}/api/admin/customers",
        headers={"Authorization": f"Bearer {admin_tok}"},
        json={"customerId": cid, "customerName": "BURST", "username": uname, "password": "burst123"},
        timeout=15,
    )
    tok = login(uname, "burst123")
    h = {"Authorization": f"Bearer {tok}"}

    order_ids: list[int] = []
    lock = threading.Lock()
    misses = 0
    hits = 0
    lag_samples: list[float] = []

    def writer(n):
        for _ in range(n):
            r = requests.post(
                f"{BASE}/api/orders",
                headers=h,
                json={"items": [{"productId": PRODUCT, "quantity": 1}]},
                timeout=30,
            )
            body = r.json()
            if body.get("code") == "00":
                oid = body["data"]["id"]
                with lock:
                    order_ids.append(oid)

    def reader():
        nonlocal misses, hits
        while True:
            with lock:
                if not order_ids:
                    continue
                oid = order_ids[-1]
            t0 = time.perf_counter()
            r = requests.get(f"{BASE}/api/orders/{oid}", headers=h, timeout=10)
            body = r.json()
            if body.get("code") == "00":
                hits += 1
            else:
                misses += 1
                # poll until found
                while time.perf_counter() - t0 < 5:
                    r2 = requests.get(f"{BASE}/api/orders/{oid}", headers=h, timeout=10)
                    if r2.json().get("code") == "00":
                        lag_samples.append((time.perf_counter() - t0) * 1000)
                        break
                    time.sleep(0.001)

    stop = threading.Event()

    def reader_loop():
        while not stop.is_set():
            reader()

    # 20 writers burst, 40 readers hammering latest order
    readers = [threading.Thread(target=reader_loop, daemon=True) for _ in range(40)]
    for t in readers:
        t.start()

    with ThreadPoolExecutor(max_workers=20) as pool:
        list(pool.map(writer, [500] * 20))  # 10000 orders

    time.sleep(2)
    stop.set()

    total = hits + misses
    print(f"Burst test: {total} immediate reads on latest order")
    print(f"  hits   : {hits}")
    print(f"  misses : {misses}")
    print(f"  miss % : {misses/total*100:.2f}%" if total else "  no reads")
    if lag_samples:
        print(f"  catch-up lag: avg={statistics.mean(lag_samples):.1f}ms p99={sorted(lag_samples)[int(len(lag_samples)*0.99)]:.1f}ms max={max(lag_samples):.1f}ms")


if __name__ == "__main__":
    main()
