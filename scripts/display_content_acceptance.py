"""只读检查前台数据中的测试占位文字及账号、交易记录。"""
import json
import pathlib
import re
import urllib.request
import pymysql

ROOT = pathlib.Path(__file__).resolve().parents[2]
cfg = json.loads((ROOT / '开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
pattern = re.compile('演示商品|测试设定|功能验收|流程验收|支付方式验收|本地联调|示例求购|示例帖子|测试版本A|接入检查|问题排查临时会话')
checks = []
db = pymysql.connect(host='127.0.0.1', port=cfg['port'], user=cfg['username'], password=cfg['app_password'], database=cfg['database'], charset='utf8mb4', cursorclass=pymysql.cursors.DictCursor)
with db.cursor() as q:
    for table, fields in [
        ('goods', ['name', 'content']), ('help', ['title', 'content']), ('posts', ['title', 'content', 'descr']),
        ('comment', ['content']), ('address', ['name', 'address']), ('orders', ['goods_name', 'user_name', 'address']),
        ('guide_session', ['title']), ('goods_profile', ['facts']),
        ('local_refund_request', ['reason', 'decision']), ('local_refund_event', ['note']),
    ]:
        q.execute('SELECT ' + ','.join('`' + f + '`' for f in fields) + ' FROM `' + table + '`')
        rows = q.fetchall()
        assert not any(pattern.search(str(row[f] or '')) for row in rows for f in fields), table
        checks.append({'table': table, 'records': len(rows), 'passed': True})
    q.execute('SELECT username,name FROM user WHERE username IN (%s,%s)', ('buyer', 'seller'))
    assert {r['username']: r['name'] for r in q.fetchall()} == {'buyer': '林晓', 'seller': '陈宇'}
    q.execute('SELECT COUNT(*) n FROM goods_fact_history WHERE goods_id BETWEEN 34 AND 38')
    assert q.fetchone()['n'] >= 5
    q.execute('SELECT goods_id,facts FROM goods_profile WHERE goods_id BETWEEN 34 AND 38')
    assert all('edition' not in json.loads(row['facts']) for row in q.fetchall())
    checks.append({'name': '账号显示名与属性更新历史正常', 'passed': True})
db.close()
for username in ['buyer', 'seller']:
    req = urllib.request.Request('http://127.0.0.1:9090/login', data=json.dumps({'username': username, 'password': cfg[username + '_password'], 'role': 'USER'}).encode(), headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(req, timeout=10) as response:
        result = json.load(response)
    assert result['code'] == '200'
    assert result['data']['name'] == {'buyer': '林晓', 'seller': '陈宇'}[username]
checks.append({'name': '原买卖账号密码仍可登录，接口返回新显示名', 'passed': True})
out = ROOT / '测试数据/求购与社区示例/展示内容规范/数据核验.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps({'passed': True, 'checks': checks}, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps({'passed': True, 'checks': len(checks)}, ensure_ascii=False))
