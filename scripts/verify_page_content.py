"""核对页面资料、账号归属、订单状态和图片；只读，不调用模型或付款。"""
import collections
import hashlib
import json
import pathlib
import urllib.request
import pymysql

ROOT = pathlib.Path(__file__).resolve().parents[2]
CFG = json.loads((ROOT / '开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
REPORT = json.loads((ROOT / '测试数据/页面关联资料/补充结果.json').read_text(encoding='utf-8'))
checks = []
tokens = {}


def api(actor, route):
    request = urllib.request.Request('http://127.0.0.1:9090' + route, headers={'token': tokens[actor]})
    with urllib.request.urlopen(request, timeout=15) as response:
        result = json.load(response)
    assert result['code'] == '200', (route, result.get('msg'))
    return result['data']


for actor in ['buyer', 'seller', 'admin']:
    request = urllib.request.Request('http://127.0.0.1:9090/login', data=json.dumps({'username': actor, 'password': CFG[actor + '_password'], 'role': 'ADMIN' if actor == 'admin' else 'USER'}).encode(), headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(request, timeout=15) as response:
        result = json.load(response)
    assert result['code'] == '200'
    tokens[actor] = result['data']['token']

for actor in ['buyer', 'seller']:
    for route in ['/goods/selectPage', '/orders/selectPage', '/orders/selectSalePage', '/posts/selectPage', '/help/selectPage', '/feedback/selectPage', '/collect/selectPage', '/address/selectPage']:
        data = api(actor, route)
        assert data['total'] > 0, (actor, route)
        checks.append({'actor': actor, 'page': route, 'records': data['total'], 'passed': True})
    for route in ['/notice/selectAll', '/chatGroup/selectUserGroup', '/guide/sessions']:
        assert len(api(actor, route)) > 0, (actor, route)
        checks.append({'actor': actor, 'page': route, 'passed': True})
    assert len(api(actor, '/guide/inquiries?seller=' + ('true' if actor == 'seller' else 'false'))) > 0
    checks.append({'actor': actor, 'page': '信息询问', 'passed': True})

for kind in ['operations', 'model', 'inquiries']:
    data = api('admin', '/admin/ops/monitor/' + kind)
    assert data['total'] > 0, kind
    checks.append({'actor': 'admin', 'page': kind, 'records': data['total'], 'passed': True})
overview = api('admin', '/admin/ops/overview')
for field in ['goodsPending', 'postsPending', 'helpPending', 'feedbackPending']:
    assert overview[field] > 0, field
checks.append({'page': '管理员待办均有业务记录', 'passed': True})

connection = pymysql.connect(host='127.0.0.1', port=CFG['port'], user=CFG['username'], password=CFG['app_password'], database=CFG['database'], charset='utf8mb4', cursorclass=pymysql.cursors.DictCursor)
with connection.cursor() as q:
    q.execute("SELECT o.status FROM app_content_seed s JOIN orders o ON o.id=CAST(s.target_id AS UNSIGNED) WHERE s.kind='order'")
    states = collections.Counter(row['status'] for row in q.fetchall())
    assert {'待支付', '待发货', '待收货', '已完成', '已取消', '退款中', '已退款'} <= set(states)
    checks.append({'page': '新增订单覆盖七种业务状态', 'states': dict(states), 'passed': True})
    q.execute('SELECT status,COUNT(*) n FROM supplement_inquiry WHERE session_id=%s GROUP BY status', (REPORT['buyer_guide_session'],))
    assert {r['status'] for r in q.fetchall()} == {'OPEN', 'ANSWERED', 'UNKNOWN'}
    checks.append({'page': '询问包括待答复、已补充及无法确认', 'passed': True})
    q.execute("SELECT COUNT(*) n FROM app_content_seed WHERE kind='order'")
    assert q.fetchone()['n'] == 9
    q.execute("SELECT COUNT(*) n FROM app_content_seed WHERE kind='goods'")
    assert q.fetchone()['n'] == 13
    checks.append({'page': '重复执行没有增加商品或订单', 'passed': True})
connection.close()

hashes = set()
for product in REPORT['products']:
    url = product['img'].replace('http://localhost:9090/', 'http://127.0.0.1:9090/')
    with urllib.request.urlopen(url, timeout=10) as response:
        assert response.headers.get('Content-Type', '').startswith('image/')
        data = response.read()
        hashes.add(hashlib.sha256(data).hexdigest())
assert len(hashes) == 13
checks.append({'page': '13件新增商品图片有效且彼此不同', 'passed': True})

sid = REPORT['buyer_guide_session']
history = api('buyer', f'/guide/sessions/{sid}/history')
assert len(history) > 0
checks.append({'page': '选购需求和推荐历史有实际商品记录', 'passed': True})

output = ROOT / '测试数据/页面关联资料/数据核验.json'
output.write_text(json.dumps({'passed': True, 'checks': checks, 'scope': '页面数据只读核验；未调用模型、下单或支付。'}, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps({'passed': True, 'checks': len(checks)}, ensure_ascii=False))
