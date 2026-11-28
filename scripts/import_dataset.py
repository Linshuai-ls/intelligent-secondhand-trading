"""Import the public project data into an EMPTY MySQL database. Never overwrites data."""
import argparse
import datetime as dt
import getpass
import hashlib
import json
import os
import pathlib
import re
import shutil
import sys
import urllib.parse
import pymysql
from pymysql.constants import CLIENT

REPO = pathlib.Path(__file__).resolve().parents[1]


def checked_package(folder):
    manifest = json.loads((folder / 'manifest.json').read_text(encoding='utf-8'))
    if hashlib.sha256((folder / 'schema.sql').read_bytes()).hexdigest() != manifest['schema_sha256']:
        raise ValueError('schema.sql checksum mismatch')
    seed = folder / 'seed.json'
    if hashlib.sha256(seed.read_bytes()).hexdigest() != manifest['seed_sha256']:
        raise ValueError('seed.json checksum mismatch')
    sources = json.loads((folder / 'sources.json').read_text(encoding='utf-8'))
    for item in sources['assets']:
        asset = folder / 'assets' / item['file']
        if asset.parent.resolve() != (folder / 'assets').resolve():
            raise ValueError('Invalid asset filename')
        if hashlib.sha256(asset.read_bytes()).hexdigest() != item['sha256']:
            raise ValueError('Image checksum mismatch: ' + item['file'])
    return json.loads(seed.read_text(encoding='utf-8')), sources


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--host', default='127.0.0.1')
    p.add_argument('--port', type=int, default=3306)
    p.add_argument('--user', default='root')
    p.add_argument('--database', required=True)
    p.add_argument('--api-url', default='http://localhost:9090', help='Public API URL, including /api when reverse-proxied')
    p.add_argument('--upload-dir', type=pathlib.Path, default=REPO / 'springboot/files')
    p.add_argument('--data-dir', type=pathlib.Path, default=REPO / 'data')
    p.add_argument('--preserve-timestamps', action='store_true')
    a = p.parse_args()
    api = a.api_url.rstrip('/')
    parsed = urllib.parse.urlsplit(api)
    if parsed.scheme not in ('http', 'https') or not parsed.netloc or parsed.query or parsed.fragment:
        raise ValueError('Provide a full HTTP(S) API URL without query or fragment')
    data, sources = checked_package(a.data_dir)
    # Move the scenario timeline to the current time so imported pending orders have a payment window.
    timestamp = re.compile(r'\d{4}-\d\d-\d\d[ T]\d\d:\d\d:\d\d')
    text = json.dumps(data, ensure_ascii=False)
    dates = [dt.datetime.strptime(x.replace('T', ' '), '%Y-%m-%d %H:%M:%S') for x in timestamp.findall(text)]
    shift = dt.datetime.now().replace(microsecond=0) - max(dates) if dates else dt.timedelta()

    def value(v):
        if not isinstance(v, str):
            return v
        v = v.replace('__PUBLIC_API__', api)
        if not a.preserve_timestamps:
            def moved(m):
                old = dt.datetime.strptime(m.group().replace('T', ' '), '%Y-%m-%d %H:%M:%S')
                return (old + shift).strftime('%Y-%m-%d' + ('T' if 'T' in m.group() else ' ') + '%H:%M:%S')
            v = timestamp.sub(moved, v)
        return v

    password = os.environ.get('DB_PASSWORD')
    if password is None:
        password = getpass.getpass('MySQL password: ')
    db = pymysql.connect(host=a.host, port=a.port, user=a.user, password=password, database=a.database,
                         charset='utf8mb4', autocommit=False, client_flag=CLIENT.MULTI_STATEMENTS)
    copied = []
    try:
        with db.cursor() as c:
            c.execute('SHOW TABLES')
            if c.fetchall():
                raise ValueError('Target database must be empty. Create a NEW database; no existing data will be overwritten.')
            c.execute((a.data_dir / 'schema.sql').read_text(encoding='utf-8'))
            while c.nextset():
                pass
            # DDL commits in MySQL; subsequent row inserts are one transaction.
            for table, rows in data['tables'].items():
                if not re.fullmatch(r'[a-z_]+', table):
                    raise ValueError('Invalid table name')
                if not rows:
                    continue
                columns = list(rows[0])
                if not all(re.fullmatch(r'[a-z_]+', x) for x in columns):
                    raise ValueError('Invalid column name')
                sql = 'INSERT INTO `' + table + '` (' + ','.join('`'+x+'`' for x in columns) + ') VALUES (' + ','.join(['%s']*len(columns)) + ')'
                c.executemany(sql, [tuple(value(row[x]) for x in columns) for row in rows])
            if not a.preserve_timestamps:
                now = dt.datetime.now().strftime('%Y-%m-%d %H:%M:%S')
                c.execute("update orders set time=%s where status='待支付'", (now,))
                c.execute("update local_payment_intent set created_at=%s where status='PENDING'", (now,))
            a.upload_dir.mkdir(parents=True, exist_ok=True)
            for item in sources['assets']:
                dest = a.upload_dir / item['file']
                if dest.exists():
                    if hashlib.sha256(dest.read_bytes()).hexdigest() != item['sha256']:
                        raise ValueError('Existing image conflicts: ' + item['file'])
                else:
                    shutil.copyfile(a.data_dir / 'assets' / item['file'], dest)
                    copied.append(dest)
        db.commit()
    except Exception:
        db.rollback()
        for path in copied:
            path.unlink(missing_ok=True)
        raise
    finally:
        db.close()
    print(json.dumps({'database': a.database, 'rows': {t: len(r) for t,r in data['tables'].items()},
                      'images': len(sources['assets']), 'api_url': api}, ensure_ascii=False))
    print('Import complete. Start the backend; public accounts are listed in README.md. Change public passwords before external use.')


if __name__ == '__main__':
    try:
        main()
    except Exception as e:
        sys.exit('Import stopped: ' + str(e))
