"""Restore the latest private ARMP backup in a disposable, network-isolated MySQL."""
from pathlib import Path
import gzip
import subprocess
import time

name = 'armp-restore-check'
backups = sorted(Path('/opt/armp/backups').glob('armp-*/database.sql.gz'))
if not backups:
    raise SystemExit('No ARMP backup found')
backup = backups[-1]
query = "SELECT COUNT(*) FROM armp.users; SELECT COUNT(*) FROM armp.flyway_schema_history WHERE success=1; SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema='armp';"
def mysql(container, sql, secret):
    return subprocess.run(['docker','exec','-i',container,'sh','-c',
        'MYSQL_PWD="$(cat '+secret+')" exec mysql -u root -N -B'],
        input=sql, text=True, capture_output=True, check=True).stdout

baseline = mysql('armp-mysql-1', query, '/run/secrets/mysql_root_password')
# Refuse to touch a pre-existing container with the same name.
if subprocess.run(['docker','inspect',name],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL).returncode == 0:
    raise SystemExit('Restore container already exists; inspect it before continuing')
subprocess.run(['docker','run','-d','--name',name,'--network','none','--memory','768m',
    '-e','MYSQL_ROOT_PASSWORD_FILE=/run/secrets/root',
    '-v','/opt/armp/secrets/mysql_root_password:/run/secrets/root:ro',
    'mysql:8.4.13','--innodb-buffer-pool-size=64M','--log-bin-trust-function-creators=ON'],check=True)
try:
    for attempt in range(90):
        try:
            mysql(name,'SELECT 1;', '/run/secrets/root')
            break
        except subprocess.CalledProcessError:
            time.sleep(2)
    else:
        raise RuntimeError('Restore MySQL did not become ready')
    mysql(name,'CREATE DATABASE armp CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;', '/run/secrets/root')
    with gzip.open(backup,'rt') as f:
        mysql(name,'USE armp;\n'+f.read(),'/run/secrets/root')
    restored = mysql(name,query,'/run/secrets/root')
    assert restored == baseline, 'Restored counts differ from the live database'
    print('Restauration isolée réussie : comptes, migrations et triggers concordants.')
finally:
    subprocess.run(['docker','rm','-f','-v',name],check=True)
