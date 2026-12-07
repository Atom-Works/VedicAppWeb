#!/bin/sh
# Does the dashboard's "Clean server junk" work. Lives next to docker-compose.yml on the server and runs from
# cron every minute; it does nothing unless an admin has pressed the button.
#   * * * * * flock -n /tmp/vedic-cleanup.lock sh /home/ubuntu/vedic/server-cleanup.sh >> /home/ubuntu/vedic/server-cleanup.log 2>&1
# It removes only: Docker's build cache, untagged Docker images, and every deploy backup except the newest.
# The database, uploaded APK, photos and the rollback image are never touched.
set -u
cd "$(dirname "$0")" || exit 1

sql() {
    docker compose exec -T mysql sh -c 'exec mysql -N -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE" -e "$1" 2>/dev/null' sh "$1"
}
used_mb() { df --output=used -BM / | tail -n 1 | tr -dc '0-9'; }

requested=$(sql "SELECT requested_at FROM server_cleanup WHERE id = 1 AND requested_at > finished_at" | tr -dc '0-9')
[ -n "$requested" ] || exit 0

before=$(used_mb)
docker builder prune -af
docker image prune -f
ls -1td backup-*/ 2>/dev/null | tail -n +2 | while read -r old; do rm -rf -- "$old"; done
freed=$((before - $(used_mb)))
[ "$freed" -gt 0 ] || freed=0

sql "UPDATE server_cleanup SET finished_at = $requested, result = 'Freed $freed MB' WHERE id = 1"
echo "$(date -Is) cleaned, freed $freed MB"
