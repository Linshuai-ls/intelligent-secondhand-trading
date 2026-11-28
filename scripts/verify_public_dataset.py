"""Read-only smoke checks for an installation initialized with data/seed.json."""
import argparse
import concurrent.futures
import hashlib
import json
import pathlib
import urllib.request


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--api-url', default='http://localhost:9090')
    a = parser.parse_args()
    api = a.api_url.rstrip('/')
    repo = pathlib.Path(__file__).resolve().parents[1]
    checks = []

    def request(method, route, token=None, body=None):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['token'] = token
        raw = None if body is None else json.dumps(body).encode()
        with urllib.request.urlopen(urllib.request.Request(api+route, data=raw, headers=headers, method=method), timeout=30) as response:
            result = json.load(response)
        assert result['code'] == '200', route + ': ' + str(result.get('msg'))
        return result.get('data')

    tokens = {}
    for actor in ['admin', 'buyer', 'seller'] + ['demo_member_'+str(i).zfill(2) for i in range(1,11)]:
        password = {'admin':'DemoAdmin@2026','buyer':'DemoBuyer@2026','seller':'DemoSeller@2026'}.get(actor,'DemoMember@2026')
        user = request('POST', '/login', body={'username':actor, 'password':password, 'role':'ADMIN' if actor=='admin' else 'USER'})
        assert user.get('token') and 'password' not in user
        tokens[actor] = user['token']
        checks.append('login:'+actor)
    for route in ['/category/selectAll','/goods/selectPage?pageNum=1&pageSize=10','/posts/selectPage?pageNum=1&pageSize=10',
                  '/help/selectPage?pageNum=1&pageSize=10','/notice/selectAll','/address/selectAll','/collect/selectPage?pageNum=1&pageSize=10',
                  '/orders/selectPage?pageNum=1&pageSize=10','/guide/sessions','/guide/inquiries?seller=false']:
        data = request('GET', route, tokens['buyer'])
        assert data, route + ' is empty'
        if isinstance(data, dict) and 'list' in data:
            assert data['list'], route + ' list is empty'
        checks.append('buyer:'+route)
    for route in ['/admin/access/me','/admin/access/roles','/admin/access/accounts','/admin/ops/overview',
                  '/admin/ops/resources/goods','/admin/ops/monitor/inquiries','/admin/ops/monitor/operations']:
        assert request('GET', route, tokens['admin'])
        checks.append('admin:'+route)
    images = json.loads((repo/'data/sources.json').read_text(encoding='utf-8'))['assets']

    def picture(item):
        with urllib.request.urlopen(api+'/files/'+item['file'],timeout=15) as response:
            assert response.headers.get('Content-Type','').startswith('image/')
            assert hashlib.sha256(response.read()).hexdigest() == item['sha256']
        return 'image:'+item['file']

    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        checks.extend(pool.map(picture,images))
    print(json.dumps({'passed':len(checks),'accounts':len(tokens),'images':len(images),'api_url':api},ensure_ascii=False))


if __name__ == '__main__':
    main()
