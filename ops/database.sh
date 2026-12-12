#!/usr/bin/env bash
set -euo pipefail

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
compose=(docker compose --project-directory "$root" --env-file "${ROOTSTATS_ENV_FILE:-$root/.env.release}"
    -f "$root/compose.release.yml" -p "${ROOTSTATS_PROJECT:-rootstats-release}")

database() {
    "${compose[@]}" exec -T postgres "$@"
}

case "${1:-}" in
    backup)
        umask 077
        destination=${2:-$root/backups}
        mkdir -p -- "$destination"
        timestamp=$(date -u +%Y%m%dT%H%M%SZ)
        target="$destination/rootstats-$timestamp.dump"
        temporary=$(mktemp "$destination/.rootstats-XXXXXX")
        trap 'rm -f -- "$temporary"' EXIT
        database sh -ec 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom' > "$temporary"
        ln -- "$temporary" "$target"
        printf '%s\n' "$target"
        ;;
    verify)
        archive=${2:?Indica la ruta al archivo .dump}
        test -s "$archive"
        restored="rootstats_restore_$(date -u +%s)_$BASHPID"
        database sh -ec 'createdb -U "$POSTGRES_USER" --template=template0 "$1"' sh "$restored"
        trap 'database sh -ec '\''dropdb -U "$POSTGRES_USER" "$1"'\'' sh "$restored"' EXIT
        database sh -ec 'exec pg_restore -U "$POSTGRES_USER" -d "$1" --single-transaction --no-owner --no-privileges' sh "$restored" < "$archive"
        database sh -ec 'exec psql -X --csv -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$1"' sh "$restored" <<'SQL'
SELECT (SELECT max(installed_rank) FROM flyway_schema_history WHERE success) AS schema_version,
       (SELECT count(*) FROM admin_users) AS administrators,
       (SELECT count(*) FROM players) AS players,
       (SELECT count(*) FROM games) AS games,
       (SELECT count(*) FROM game_participants) AS participations;
SQL
        ;;
    *)
        printf 'Uso: %s backup [directorio] | verify archivo.dump\n' "$0" >&2
        exit 2
        ;;
esac
