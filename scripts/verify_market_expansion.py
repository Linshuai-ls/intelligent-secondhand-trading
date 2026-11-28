"""核对本机多卖家演示目录；只创建并归档专用验收会话，不下单。"""
import collections, concurrent.futures, hashlib, json, pathlib, urllib.parse, urllib.request
import pymysql

repo=pathlib.Path(__file__).resolve().parents[1];chat=repo.parent
cfg=json.loads((chat/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8'))
accounts=json.loads((chat/'开发环境/本地配置/多卖家演示账号.json').read_text(encoding='utf-8'))
assert cfg['database']=='secondhand' and cfg['port']==3307
out=chat/'测试数据/多卖家演示商品';checks=[];sessions=[];tokens={}
def api(actor,method,path,body=None):
    req=urllib.request.Request('http://127.0.0.1:9090'+path,data=None if body is None else json.dumps(body).encode(),headers={'Content-Type':'application/json',**({'token':tokens[actor]} if actor in tokens else {})},method=method)
    with urllib.request.urlopen(req,timeout=20) as response:r=json.load(response)
    assert r['code']=='200',path+': '+str(r.get('msg'))
    return r['data']
def passed(name):checks.append({'name':name,'passed':True})
con=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['app_password'],database=cfg['database'],charset='utf8mb4',autocommit=False,cursorclass=pymysql.cursors.DictCursor)
try:
    tokens['buyer']=api(None,'POST','/login',{'username':'buyer','password':cfg['buyer_password'],'role':'USER'})['token']
    tokens['seller']=api(None,'POST','/login',{'username':'seller','password':cfg['seller_password'],'role':'USER'})['token']
    listing=api('buyer','GET','/goods/selectFrontPage?pageNum=1&pageSize=200')
    goods=listing['list'];assert listing['total']>=150 and len(goods)==listing['total']
    passed('买家可查询至少150件在售商品')
    groups=collections.defaultdict(list)
    for g in goods:groups[g['category']].append(g)
    assert len(groups)==10 and all(len(items)>=15 for items in groups.values())
    assert all(len({g['userId'] for g in items})>=6 for items in groups.values())
    passed('10个大类各至少15件，同类至少6名不同发布者')
    assert len({g['userId'] for g in goods})==11
    passed('商品由原卖家及10个新增普通用户发布')
    def image_hash(g):
        with urllib.request.urlopen(g['img'].replace('http://localhost:9090/','http://127.0.0.1:9090/'),timeout=10) as response:
            assert response.headers['Content-Type'].startswith('image/');raw=response.read()
        assert len(raw)>200;return hashlib.sha256(raw).hexdigest()
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:hashes=set(pool.map(image_hash,goods))
    assert len(hashes)==len(goods)
    passed('所有在售商品图片均可访问，文件内容互不重复')
    with con.cursor() as c:
        c.execute('SELECT g.id,g.user_id,p.facts FROM demo_market_item d JOIN goods g ON g.id=d.goods_id JOIN goods_profile p ON p.goods_id=g.id');added=c.fetchall()
    assert len(added)==100
    config=api('buyer','GET','/guide/config')
    for g in added:
        facts=json.loads(g['facts'])
        for field,fact in facts.items():
            assert field in config['fields'],field
            assert fact['sellerId']==g['user_id']
            if field in config['options']:assert fact['value'] in config['options'][field],field+': '+fact['value']
        if facts['condition']['value']=='全新':assert facts['usageMonths']['value']=='0' and facts.get('repairHistory',{'value':'未维修'})['value']=='未维修'
    passed('100件新增商品属性合法，声明来源与发布者一致')
    filtered=api('buyer','GET','/goods/selectFrontPage?'+urllib.parse.urlencode({'name':'笔记本','category':'电脑与配件','maxPrice':2500,'pageSize':100}))
    assert filtered['total']>=5 and len({g['userId'] for g in filtered['list']})>=3
    passed('2500元以内笔记本搜索返回多件商品及不同发布者')
    first=api('buyer','GET','/goods/selectFrontPage?pageNum=1&pageSize=12')
    assert len({g['category'] for g in first['list']})>=8
    passed('首页首屏新品覆盖多个类别')
    seller_view=api('seller','GET','/goods/selectFrontPage?pageNum=1&pageSize=200')
    assert seller_view['total']>=100 and all(g['userId']!=2 for g in seller_view['list'])
    passed('原卖家也能浏览其他用户新发布的商品')
    for account in accounts:
        user=api(None,'POST','/login',{'username':account['username'],'password':account['password'],'role':'USER'});tokens[account['username']]=user['token']
        own=api(account['username'],'GET','/goods/selectPage?pageNum=1&pageSize=100')
        assert own['total']==10 and all(g['userId']==user['id'] for g in own['list'])
    passed('10个新增账号均可登录且我的商品只显示自己的10件')
    actor=accounts[0]['username']
    session=api(actor,'POST','/guide/sessions',{'text':'多卖家目录验收'});sessions.append((session['id'],accounts[0]['id']))
    result=api(actor,'POST','/guide/sessions/'+session['id']+'/confirm',{'version':0,'demand':{'keyword':'笔记本','category':'电脑与配件','maxPrice':2500,'criteria':[]}})
    candidates=result['candidates'];assert len(candidates)>=5 and len({r['product']['sellerId'] for r in candidates})>=3
    assert all(r['product']['sellerId']!=accounts[0]['id'] for r in candidates)
    passed('导购真实查询多个卖家商品，并排除自己的商品')
    report={'passed':True,'checks':checks,'online_goods':listing['total'],'unique_images':len(hashes),'publishers':11,'categories':{cat:{'goods':len(items),'publishers':len({g['userId'] for g in items})} for cat,items in groups.items()},'notebook_search_count':filtered['total'],'guide_candidate_count':len(candidates),'scope':'本机HTTP、JWT与MySQL；未调用模型或下单；专用验收会话随后归档'}
    (out/'验收结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8');print(json.dumps({k:v for k,v in report.items() if k not in ['checks','categories']},ensure_ascii=False))
finally:
    with con.cursor() as c:
        for sid,uid in sessions:c.execute('UPDATE guide_session SET archived=1 WHERE id=%s AND buyer_id=%s',(sid,uid))
    con.commit();con.close()
