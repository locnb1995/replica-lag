#!/bin/bash
# Entrypoint cho replica. Lần đầu (data dir rỗng) -> clone toàn bộ từ primary bằng pg_basebackup.
# Cờ -R ghi sẵn standby.signal + primary_conninfo nên container sẽ chạy ở chế độ hot standby.
set -e

DATADIR="/var/lib/postgresql/data"

if [ -z "$(ls -A "$DATADIR" 2>/dev/null)" ]; then
  echo "[replica] Data dir rỗng -> chờ primary sẵn sàng rồi pg_basebackup..."
  until pg_isready -h postgres-primary -p 5432 -U admin; do
    echo "[replica] đợi primary..."
    sleep 2
  done

  export PGPASSWORD=repl_password
  gosu postgres pg_basebackup \
    -h postgres-primary -p 5432 -U repl_user \
    -D "$DATADIR" -Fp -Xs -P -R -S replica_slot

  echo "[replica] pg_basebackup hoàn tất."
fi

chown -R postgres:postgres "$DATADIR"
chmod 0700 "$DATADIR"

# Bàn giao cho entrypoint chuẩn của image postgres để khởi động server (sẽ là standby).
exec docker-entrypoint.sh postgres
