#!/bin/sh
set -eu
umask 077
cd /opt/armp
mkdir -p backups
stamp=$(date -u +%Y%m%d-%H%M%S)
target="backups/armp-$stamp"
mkdir "$target"
docker compose exec -T mysql sh -c 'MYSQL_PWD="$(cat /run/secrets/mysql_root_password)" exec mysqldump -u root --single-transaction --routines --triggers --hex-blob --set-gtid-purged=OFF armp' > "$target/database.sql"
gzip "$target/database.sql"
tar -czf "$target/configuration.tar.gz" compose.yaml .env secrets certificate-fonts \
  -C /opt/est-qcm compose.override.yaml deploy/Caddyfile.shared
sha256sum "$target/database.sql.gz" "$target/configuration.tar.gz" > "$target/SHA256SUMS"
# Fixed, root-owned backup directory; never follow external paths or symlinks.
find /opt/armp/backups -mindepth 1 -maxdepth 1 -type d -name 'armp-*' | sort -r | tail -n +8 | while IFS= read -r old; do
  case "$old" in /opt/armp/backups/armp-*) rm -rf -- "$old" ;; esac
done
printf 'Sauvegarde ARMP : %s\n' "$target"
