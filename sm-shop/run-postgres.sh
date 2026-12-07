#!/usr/bin/env bash
set -euo pipefail

app_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
env_file="$app_dir/.env.local"

if [[ ! -f "$env_file" ]]; then
  echo "Missing $env_file. Add the Supabase Session pooler host, user, and DB password." >&2
  exit 1
fi

set -a
source "$env_file"
set +a

for name in SHOPIZER_DB_HOST SHOPIZER_DB_USER SHOPIZER_DB_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "Missing $name in $env_file" >&2
    exit 1
  fi
done

if [[ "$SHOPIZER_DB_HOST" != *.pooler.supabase.com || "$SHOPIZER_DB_USER" != postgres.* ]]; then
  echo "Use the Host and User from Supabase Connect > Session pooler in $env_file" >&2
  exit 1
fi

export SPRING_PROFILES_ACTIVE=postgres

jar_file="$app_dir/target/shopizer.jar"
if [[ ! -f "$jar_file" ]]; then
  echo "Missing $jar_file. Build from the repository root with ./mvnw -pl sm-shop -am -DskipTests package" >&2
  exit 1
fi

java_bin="java"
if [[ -n "${JAVA_HOME:-}" ]]; then
  java_bin="$JAVA_HOME/bin/java"
fi

cd "$app_dir"
exec "$java_bin" -jar "$jar_file" "$@"
