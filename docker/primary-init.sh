#!/bin/bash
# Chạy 1 lần khi primary khởi tạo cluster (docker-entrypoint-initdb.d).
# Tạo role dùng cho replication, một physical replication slot, và mở pg_hba cho replication.
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE ROLE repl_user WITH REPLICATION LOGIN PASSWORD 'repl_password';
    SELECT pg_create_physical_replication_slot('replica_slot');
EOSQL

# Cho phép replica (mọi host trong network của docker) kết nối bằng role replication.
{
  echo "host    replication    repl_user    0.0.0.0/0    md5"
  echo "host    replication    repl_user    ::/0         md5"
} >> "$PGDATA/pg_hba.conf"
