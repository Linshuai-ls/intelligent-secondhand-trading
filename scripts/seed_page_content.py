"""补齐本机页面业务资料。默认预览；--apply 先备份，再经现有接口创建关联记录。"""
import argparse
import collections
import datetime as dt
import html
import json
import pathlib
import shutil
import urllib.request
import pymysql
from expand_demo_market import PLANS, attributes

REPO = pathlib.Path(__file__).resolve().parents[1]
ROOT = REPO.parent
OUT = ROOT / '测试数据/页面关联资料'
TZ = dt.timezone(dt.timedelta(hours=8))


class ContentSeed:
    def __init__(self):
        self.cfg = json.loads((ROOT / '开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
        assert self.cfg['database'] == 'secondhand' and self.cfg['port'] == 3307
        self.db = pymysql.connect(host='127.0.0.1', port=self.cfg['port'], user=self.cfg['username'], password=self.cfg['app_password'], database=self.cfg['database'], charset='utf8mb4', autocommit=True, cursorclass=pymysql.cursors.DictCursor)
        self.tokens = {}
        self.members = json.loads((ROOT / '开发环境/本地配置/多卖家演示账号.json').read_text(encoding='utf-8-sig'))
        self.receipts = []
        self.issues = []

    def rows(self, sql, args=()):
        with self.db.cursor() as q:
            q.execute(sql, args)
            return q.fetchall()

    def write(self, sql, args=()):
        with self.db.cursor() as q:
            q.execute(sql, args)
            return q.lastrowid

    def api(self, actor, method, route, body=None):
        headers = {'Content-Type': 'application/json'}
        if actor in self.tokens:
            headers['token'] = self.tokens[actor]
        request = urllib.request.Request('http://127.0.0.1:9090' + route, data=None if body is None else json.dumps(body, ensure_ascii=False).encode(), headers=headers, method=method)
        with urllib.request.urlopen(request, timeout=55) as response:
            result = json.load(response)
        if result.get('code') != '200':
            raise RuntimeError(route + ': ' + str(result.get('code')) + ' ' + str(result.get('msg')))
        return result.get('data')

    def backup(self):
        tables = [next(iter(row.values())) for row in self.rows('SHOW TABLES')]
        snapshot = {table: self.rows('SELECT * FROM `' + table + '`') for table in tables}
        stamp = dt.datetime.now(TZ).strftime('%Y%m%d-%H%M%S-%f')
        file = ROOT / '开发环境/本地配置/变更备份' / ('页面资料补齐-' + stamp + '.json')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(snapshot, ensure_ascii=False, indent=2, default=str), encoding='utf-8')
        self.original_orders = snapshot['orders']
        self.write('CREATE TABLE IF NOT EXISTS app_content_seed (seed_key VARCHAR(100) PRIMARY KEY, kind VARCHAR(24) NOT NULL, target_id VARCHAR(100) NOT NULL, meta_json LONGTEXT, created_at VARCHAR(32) NOT NULL)')

    def login(self):
        for actor in ['buyer', 'seller', 'admin']:
            self.tokens[actor] = self.api(None, 'POST', '/login', {'username': actor, 'password': self.cfg[actor + '_password'], 'role': 'ADMIN' if actor == 'admin' else 'USER'})['token']
        for account in self.members:
            actor = account['username']
            self.tokens[actor] = self.api(None, 'POST', '/login', {'username': actor, 'password': account['password'], 'role': 'USER'})['token']

    def get(self, key):
        rows = self.rows('SELECT * FROM app_content_seed WHERE seed_key=%s', (key,))
        return rows[0] if rows else None

    def remember(self, key, kind, target, meta=None):
        self.write('INSERT INTO app_content_seed(seed_key,kind,target_id,meta_json,created_at) VALUES(%s,%s,%s,%s,%s)', (key, kind, str(target), json.dumps(meta, ensure_ascii=False) if meta is not None else None, dt.datetime.now(TZ).strftime('%Y-%m-%d %H:%M:%S')))
        self.receipts.append({'key': key, 'kind': kind, 'id': target})
        return target

    def once(self, key, kind, create):
        saved = self.get(key)
        if saved:
            return saved['target_id']
        target = create()
        return self.remember(key, kind, target)

    def actor_id(self, actor):
        if actor == 'admin':
            return 1
        return self.rows('SELECT id FROM user WHERE username=%s', (actor,))[0]['id']

    def find_id(self, table, title, actor=None):
        column = 'name' if table == 'goods' else 'title'
        sql = 'SELECT id FROM `' + table + '` WHERE `' + column + '`=%s'
        args = [title]
        if actor:
            sql += ' AND user_id=%s'
            args.append(self.actor_id(actor))
        found = self.rows(sql + ' ORDER BY id DESC LIMIT 1', args)
        return found[0]['id'] if found else None

    def reserve_products(self):
        catalog = json.loads((ROOT / '测试数据/多卖家演示商品/平台商品数据.json').read_text(encoding='utf-8'))
        used = {p['source_id'] for p in catalog}
        candidates = json.loads((ROOT / '测试数据/ESCI-SQID/processed/分类候选.json').read_text(encoding='utf-8'))
        selected = []
        counts = collections.Counter()
        for category in list(PLANS) + ['电脑与配件', '电脑与配件', '电脑与配件']:
            options = []
            for index, name, price in PLANS[category]:
                source = candidates[category][index]
                source_id = source['product_id']
                images = list((ROOT / '测试数据/多卖家演示商品/images').glob(source_id + '.*'))
                if source_id not in used and images:
                    options.append((source, name, price, images[0]))
            pick = options[counts[category]]
            counts[category] += 1
            source, name, price, image = pick
            if '笔记本' in name:
                price = 2300 if len(selected) == 0 else 2400
            selected.append({'source_id': source['product_id'], 'name': name, 'price': price, 'category': category, 'image': image, 'original_title': source['product_title'], 'brand': source.get('product_brand') or '', 'source_url': source['image_url']})
        return selected

    def review(self, kind, target, decision='通过', reason='', suffix=''):
        key = f'review:{kind}:{target}:{decision}' + suffix
        if self.get(key):
            return
        current = self.rows('SELECT status FROM `' + kind + '` WHERE id=%s', (target,))[0]['status']
        if current != decision:
            self.api('admin', 'POST', f'/admin/ops/resources/{kind}/{target}/review', {'expectedStatus': current, 'decision': decision, 'reason': reason})
        self.remember(key, 'review', target)

    def product(self, item, index):
        actor = 'buyer' if item['category'] in ['家具', '服饰与鞋包', '家居日用'] else 'seller'
        key = 'stock:' + item['source_id']
        target_image = (REPO / 'springboot/files' / ('market-life-' + item['image'].name)).resolve()
        assert target_image.is_relative_to((REPO / 'springboot/files').resolve())
        shutil.copy2(item['image'], target_image)
        image = 'http://localhost:9090/files/' + target_image.name
        facts = attributes(item, index % 10)
        facts.pop('edition', None)
        if index == 0:
            for field in ['memoryGb', 'repairHistory', 'accessories']:
                facts.pop(field, None)
        def create():
            existing = self.rows('SELECT id FROM goods WHERE img=%s AND user_id=%s', (image, self.actor_id(actor)))
            if existing:
                return existing[0]['id']
            description = '<p>' + html.escape(item['name']) + '，' + facts['condition'] + '。闲置转让，可先联系了解细节。</p><p>图片为型号参考，具体情况和附带物品以双方沟通确认为准。</p>'
            result = self.api(actor, 'POST', '/goods/add', {'name': item['name'], 'price': item['price'], 'category': item['category'], 'content': description, 'img': image, 'address': '深圳', 'saleStatus': '上架'})
            return result['id']
        gid = int(self.once(key, 'goods', create))
        if not self.get(key + ':facts'):
            profile = self.api(actor, 'GET', f'/guide/goods/{gid}/facts')
            self.api(actor, 'PUT', f'/guide/goods/{gid}/facts', {'version': profile['version'], 'facts': facts})
            self.remember(key + ':facts', 'facts', gid)
        if index == 11:
            pass  # 保留待审核商品。
        elif index == 12:
            self.review('goods', gid, '拒绝', '请补充屏幕和接口细节照片，并说明附带配件。')
        else:
            self.review('goods', gid)
        return {**item, 'id': gid, 'actor': actor, 'img': image}

    def profile_and_addresses(self):
        for actor, phone, email in [('buyer', '13000000000', 'linxiao@example.com'), ('seller', '13100000000', 'chenyu@example.com'), ('admin', '13900000000', 'service@example.com')]:
            table = 'admin' if actor == 'admin' else 'user'
            record = self.rows('SELECT id,name,phone,email FROM `' + table + '` WHERE username=%s', (actor,))[0]
            changes = {k: v for k, v in [('phone', phone), ('email', email)] if not record[k]}
            if changes:
                self.api(actor, 'PUT', '/' + table + '/update', {'id': record['id'], **changes})
            if actor != 'admin':
                address = {'name': record['name'], 'phone': phone, 'address': '广东省深圳市南山区科苑路18号3栋502室' if actor == 'buyer' else '广东省深圳市南山区学府路36号2栋603室'}
                def create(actor=actor, address=address):
                    found = self.rows('SELECT id FROM address WHERE user_id=%s AND address=%s', (self.actor_id(actor), address['address']))
                    if found:
                        return found[0]['id']
                    self.api(actor, 'POST', '/address/add', address)
                    return self.rows('SELECT id FROM address WHERE user_id=%s AND address=%s ORDER BY id DESC', (self.actor_id(actor), address['address']))[0]['id']
                self.once('address:' + actor, 'address', create)

    def notices_and_feedback(self):
        notices = [
            ('商品发布与信息填写说明', '<p>发布闲置时请填写商品名称、分类、价格及实际情况，上传清晰图片。无法确定的信息可以留空，通过信息询问与对方确认。</p><p>新发布或修改后的内容审核通过后展示，处理结果可在自己的发布记录中查看。</p>'),
            ('交易与收货信息核对提醒', '<p>下单前请核对商品、金额、收货人及地址。付款后可在订单中查看交易进展；卖家发货后请及时确认收货情况。</p><p>需要取消或退款时，请通过对应订单提交申请，并与卖家沟通处理。</p>'),
            ('社区交流与求购发布指南', '<p>求购内容建议写明预算、用途和关注的商品条件。社区帖子请围绕闲置选购、使用和交流展开。</p><p>留言与反馈请说明具体问题，便于对方理解并回复。</p>'),
        ]
        for i, (title, content) in enumerate(notices):
            def create(title=title, content=content):
                found = self.find_id('notice', title)
                if found:
                    return found
                self.api('admin', 'POST', '/notice/add', {'title': title, 'content': content})
                return self.find_id('notice', title)
            self.once(f'notice:{i}', 'notice', create)
        feedback = [
            ('buyer', '如何查看商品补充后的信息', '卖家补充商品情况后，希望了解在哪里查看新的推荐结果。', '可打开原来的选购需求，刷新候选结果后查看推荐变化及依据。'),
            ('buyer', '收货地址门牌号修改', '收货地址的门牌号需要调整，想确认在哪里修改。', '可进入个人中心的收货地址，点击编辑后保存。已生成订单中的地址不会自动跟随更改，请先与卖家确认。'),
            ('buyer', '希望求购增加预算筛选', '浏览求购时希望能按预算范围筛选，找同价位需求会更方便。', None),
            ('buyer', '建议显示商品配件清单', '不同卖家提供的配件不一样，希望详情页里能更容易看到完整清单。', None),
            ('seller', '发布图片顺序的建议', '希望发布多张商品图片时可以调整展示顺序，便于先展示整体再展示细节。', None),
            ('seller', '关于商品审核结果的查看', '想确认审核驳回后，在哪里查看需要补充的内容。', '请进入我的商品并打开审核记录，即可查看处理结果与驳回理由。'),
        ]
        for i, (actor, title, content, reply) in enumerate(feedback):
            def create(actor=actor, title=title, content=content):
                found = self.find_id('feedback', title, actor)
                if found:
                    return found
                self.api(actor, 'POST', '/feedback/add', {'title': title, 'content': content, 'phone': '13000000000' if actor == 'buyer' else '13100000000'})
                return self.find_id('feedback', title, actor)
            fid = int(self.once(f'feedback:{i}', 'feedback', create))
            if reply and not self.get(f'feedback-reply:{i}'):
                self.api('admin', 'PUT', '/feedback/update', {'id': fid, 'reply': reply})
                self.remember(f'feedback-reply:{i}', 'reply', fid)

    def posts_and_wanted(self, products):
        cover = products[0]['img']
        reference = self.rows("SELECT name,img FROM goods WHERE archived=0 AND status='通过'")
        earphone = next(r['img'] for r in reference if '耳机' in r['name'])
        organizer = next((r['img'] for r in reference if '收纳盒' in r['name']),None)
        if organizer is None:
            candidates=json.loads((ROOT/'测试数据/ESCI-SQID/processed/分类候选.json').read_text(encoding='utf-8'))
            index=next(index for index,name,_ in PLANS['家居日用'] if '收纳盒' in name)
            source_id=candidates['家居日用'][index]['product_id']
            source=next((ROOT/'测试数据/多卖家演示商品/images').glob(source_id+'.*'))
            destination=(REPO/'springboot/files'/('market-life-'+source.name)).resolve()
            assert destination.is_relative_to((REPO/'springboot/files').resolve())
            shutil.copy2(source,destination)
            organizer='http://localhost:9090/files/'+destination.name
        for kind in ['posts', 'help']:
            for actor in ['buyer', 'seller']:
                for n in range(2):
                    if kind == 'posts':
                        title = {('buyer', 0): '学习用笔记本，大家更看重哪些配置？', ('buyer', 1): '整理书桌时，如何挑选合适的显示器', ('seller', 0): '发布闲置前，我会先整理配件清单', ('seller', 1): '转让数码设备，哪些细节应该提前说明'}[(actor, n)]
                        body = {'title': title, 'descr': '先明确用途，再逐项确认配置、配件和使用情况。', 'content': '<p>同类商品的配置和使用情况可能不同，选购前可以先列出预算与用途，再逐项确认自己关心的信息。</p><p>没有写清楚的内容，可以通过留言或信息询问联系对方。你通常会优先确认哪些细节？</p>', 'circle': '数码交流', 'img': cover}
                    else:
                        title = {('buyer', 0): '求购学习用笔记本，预算2500元以内', ('buyer', 1): '求购27英寸显示器，预算800元', ('seller', 0): '求购通勤耳机，预算600元以内', ('seller', 1): '求购桌面收纳盒，预算80元'}[(actor, n)]
                        body = {'title': title, 'content': '日常学习和办公使用，接受轻微使用痕迹，希望功能正常、配件齐全。深圳可面交，也可沟通邮寄。请在留言中说明具体型号、价格和使用情况。', 'img': cover if actor == 'buyer' else products[3]['img'], 'solved': '未解决'}
                    if kind=='posts':
                        if actor=='buyer' and n==0:
                            body['content']='<p>平时主要写报告、上网课和整理资料，准备找一台预算2500元以内的笔记本。我更在意内存、电池和维修情况，也希望能附带电源。</p><p>如果商品描述没有写清，我会先联系卖家确认。大家选学习用笔记本时还会看哪些细节？</p>'
                        elif actor=='buyer':
                            body.update(img=products[11]['img'],content='<p>书桌空间有限，想找一台27英寸显示器。除了尺寸，我还会核对接口、底座和电源，避免买回来不方便连接。</p><p>面交时准备检查纯色画面和外观。长期写代码的话，大家更在意分辨率还是支架调节？</p>')
                        elif n==0:
                            body['content']='<p>准备转让数码设备时，我会先把电源、线材、包装和说明书放在一起，按清单逐项确认，再拍清楚照片。</p><p>没有找到的配件会直接在描述中说明，省得买家收到后发现遗漏。大家还会记录哪些内容？</p>'
                        else:
                            body['content']='<p>同型号设备的外观、电池和使用经历可能不一样。发布时把这些细节说清楚，买家更容易判断是否适合自己。</p><p>如果有暂时无法确认的信息，也可以先说明，再通过后续沟通补充。</p>'
                    else:
                        if actor=='buyer' and n==0:
                            body['content']='主要用于上网课和编写报告，预算2500元以内，内存希望至少16GB，附带电源适配器。请说明维修经历和电池情况，深圳可面交。'
                        elif actor=='buyer':
                            body.update(img=products[11]['img'],content='桌面办公使用，预算800元，想找27英寸显示器，要求HDMI接口、无明显坏点，附带电源和底座。深圳可自提。')
                        elif n==0:
                            body.update(img=earphone,content='上下班路上听音乐，预算600元以内，希望佩戴舒适、左右声道正常，附带充电线。请说明电池时长和耳罩情况。')
                        else:
                            body.update(img=organizer,content='整理书桌使用，预算80元以内，希望收纳盒干净、结构牢固。请提供尺寸，便于核对桌面空间，深圳可面交。')
                    key = f'{kind}:{actor}:{n}'
                    def create(actor=actor, kind=kind, body=body, title=title):
                        found = self.find_id(kind, title, actor)
                        if found:
                            return found
                        self.api(actor, 'POST', '/' + kind + '/add', body)
                        return self.find_id(kind, title, actor)
                    target = int(self.once(key, kind, create))
                    if not self.get(key+':content-v2'):
                        current=self.rows('SELECT content,img FROM `'+kind+'` WHERE id=%s',(target,))[0]
                        if current['content']!=body['content'] or current['img']!=body['img']:
                            self.api(actor,'PUT','/'+kind+'/update',{'id':target,**body})
                            if n==0:self.review(kind,target,suffix=':content-v2')
                        self.remember(key+':content-v2','content',target)
                    if n == 0:
                        self.review(kind, target)
                        other = 'seller' if actor == 'buyer' else 'buyer'
                        comment_key = key + ':comment'
                        if not self.get(comment_key):
                            text = '可以先确认维修经历和配件，再比较价格。' if kind == 'posts' else '可以再说明一下希望的尺寸或配置吗？'
                            self.api(other, 'POST', '/comment/add', {'fid': target, 'module': kind, 'content': text})
                            cid = self.rows('SELECT id FROM comment WHERE fid=%s AND module=%s AND user_id=%s ORDER BY id DESC LIMIT 1', (target, kind, self.actor_id(other)))[0]['id']
                            self.remember(comment_key, 'comment', cid)
                        cid = int(self.get(comment_key)['target_id'])
                        if not self.get(key + ':reply'):
                            self.api(actor, 'POST', '/comment/add', {'fid': target, 'module': kind, 'pid': cid, 'content': '好的，我会把关注的要求补充清楚，再和对方确认。'})
                            self.remember(key + ':reply', 'comment', target)

    def collections(self):
        for actor in ['buyer', 'seller']:
            chosen = []
            categories = set()
            for row in self.rows("SELECT id,category FROM goods WHERE archived=0 AND status='通过' AND sale_status='上架' AND user_id<>%s ORDER BY id", (self.actor_id(actor),)):
                if row['category'] not in categories:
                    categories.add(row['category'])
                    chosen.append(row['id'])
                if len(chosen) >= 5:
                    break
            for gid in chosen:
                if not self.rows('SELECT id FROM collect WHERE user_id=%s AND fid=%s', (self.actor_id(actor), gid)):
                    self.api(actor, 'POST', '/collect/add', {'fid': gid, 'module': 'goods'})

    def trade(self, key, buyer, seller, product, target_status):
        def create():
            held = self.rows('SELECT order_id FROM trade_reservation WHERE goods_id=%s', (product['id'],))
            if held and held[0]['order_id']:
                return held[0]['order_id']
            address_id = int(self.get('address:' + buyer)['target_id'])
            self.api(buyer, 'POST', '/orders/add', {'goodsId': product['id'], 'addressId': address_id})
            return self.rows('SELECT order_id FROM trade_reservation WHERE goods_id=%s', (product['id'],))[0]['order_id']
        oid = int(self.once('order:' + key, 'order', create))
        def status():
            return self.rows('SELECT status FROM orders WHERE id=%s', (oid,))[0]['status']
        if status() == target_status:
            return oid
        if target_status == '已取消':
            if status() == '待支付':
                self.api(buyer, 'PUT', '/orders/update', {'id': oid, 'status': '已取消'})
            return oid
        if target_status != '待支付' and status() == '待支付':
            payment = self.api(buyer, 'POST', f'/orders/{oid}/pay', {})
            if not payment.get('paymentToken'):
                raise RuntimeError('订单已进入外部渠道，未执行付款：' + str(oid))
            self.api(buyer, 'POST', f'/orders/{oid}/pay/confirm', {'paymentToken': payment['paymentToken'], 'outcome': 'SUCCESS', 'paymentMethod': 'ALIPAY' if oid % 2 else 'WECHAT'})
        if target_status in ['待收货', '已完成']:
            if status() == '待发货':
                self.api(seller, 'PUT', '/orders/update', {'id': oid, 'status': '待收货'})
            if target_status == '已完成' and status() == '待收货':
                self.api(buyer, 'PUT', '/orders/update', {'id': oid, 'status': '已完成'})
        if target_status in ['退款中', '已退款']:
            if status() == '待发货':
                self.api(buyer, 'POST', f'/orders/{oid}/refund/request', {'reason': '使用安排有变化，和卖家沟通后申请取消。'})
            if target_status == '已退款' and status() == '退款中':
                self.api(seller, 'POST', f'/orders/{oid}/refund/decision', {'approved': True, 'decision': '已沟通，同意取消并退款。'})
        assert status() == target_status, (oid, status(), target_status)
        return oid

    def guidance(self, laptop):
        text = '我想买笔记本，预算不超过2500元，内存必须至少16GB，必须未维修，并且要附带电源适配器。'
        sid = self.once('guide:buyer', 'guide', lambda: self.api('buyer', 'POST', '/guide/sessions', {'text': '学习办公笔记本选购'})['id'])
        if not self.get('guide:buyer:model'):
            try:
                result = self.api('buyer', 'POST', f'/guide/sessions/{sid}/draft', {'text': text})
                self.remember('guide:buyer:model', 'model', sid, {'reply': result['reply'], 'draft': result['draft']})
            except RuntimeError as exc:
                self.issues.append(str(exc))
                self.remember('guide:buyer:model', 'model', sid, {'available': False})
        demand = {'keyword': '笔记本', 'category': '电脑与配件', 'maxPrice': 2500, 'purpose': '学习和办公', 'criteria': [{'field': 'memoryGb', 'op': 'GTE', 'value': '16', 'required': True, 'weight': 1}, {'field': 'repairHistory', 'op': 'EQ', 'value': '未维修', 'required': True, 'weight': 1}, {'field': 'accessories', 'op': 'CONTAINS', 'value': '电源', 'required': True, 'weight': 1}]}
        session = self.api('buyer', 'GET', f'/guide/sessions/{sid}')
        if session['version'] == 0:
            self.api('buyer', 'POST', f'/guide/sessions/{sid}/confirm', {'version': 0, 'demand': demand, 'text': text})
        for field, question, answer, unknown in [('memoryGb', '请问这台笔记本的内存是多少GB？希望至少16GB。', '16', False), ('repairHistory', '请问这台笔记本有没有维修过？', '', True), ('accessories', '请问是否附带原装电源适配器？', None, False)]:
            key = 'inquiry:' + field
            inquiry = self.once(key, 'inquiry', lambda field=field, question=question: self.api('buyer', 'POST', '/guide/inquiries', {'sessionId': sid, 'goodsId': laptop['id'], 'field': field, 'question': question})['id'])
            current = self.rows('SELECT status FROM supplement_inquiry WHERE id=%s', (inquiry,))[0]['status']
            if answer is not None and current == 'OPEN':
                profile = self.api('seller', 'GET', f'/guide/goods/{laptop["id"]}/facts')
                self.api('seller', 'POST', f'/guide/inquiries/{inquiry}/answer', {'version': profile['version'], 'value': answer, 'unknown': unknown})
        self.api('buyer', 'POST', f'/guide/sessions/{sid}/recommend', {})
        if not self.get('guide:buyer:explanation'):
            try:
                self.api('buyer', 'POST', f'/guide/sessions/{sid}/explanation', {'goodsId': laptop['id']})
                self.remember('guide:buyer:explanation', 'model', sid)
            except RuntimeError as exc:
                self.issues.append(str(exc))
        seller_sid = self.once('guide:seller', 'guide', lambda: self.api('seller', 'POST', '/guide/sessions', {'text': '通勤耳机选购'})['id'])
        details = self.api('seller', 'GET', f'/guide/sessions/{seller_sid}')
        if details['version'] == 0:
            self.api('seller', 'POST', f'/guide/sessions/{seller_sid}/confirm', {'version': 0, 'demand': {'keyword': '耳机', 'category': '数码影音', 'maxPrice': 800, 'purpose': '通勤', 'criteria': []}, 'text': '想找通勤用耳机，预算800元以内。'})

    def conversations(self):
        known = {1: 'buyer', 2: 'seller', **{a['id']: a['username'] for a in self.members}}
        peers = self.rows('SELECT DISTINCT chat_user_id FROM chat_group WHERE user_id=1')
        for row in peers:
            peer_id = row['chat_user_id']
            if peer_id not in known:
                continue
            peer = known[peer_id]
            for n, (actor, target, content) in enumerate([('buyer', peer_id, '你好，想了解一下商品的使用情况和附带配件。'), (peer, 1, '你好，可以的。你关心哪些细节？我确认后补充给你。'), ('buyer', peer_id, '主要想确认描述里没有写清的部分，方便后续比较。')]):
                key = f'chat:{peer_id}:{n}'
                if not self.get(key):
                    self.api(actor, 'POST', '/chatInfo/add', {'chatUserId': target, 'text': content})
                    self.remember(key, 'chat', target)

    def run(self):
        self.backup()
        self.login()
        self.profile_and_addresses()
        self.notices_and_feedback()
        products = [self.product(item, i) for i, item in enumerate(self.reserve_products())]
        print('公告、反馈及13件关联商品已准备。', flush=True)
        self.posts_and_wanted(products)
        # 两个主要账号均可购买和出售；只操作本次新增商品。
        by_category = {p['category']: p for p in products[:10]}
        states = ['待支付', '待发货', '待收货', '已完成', '已取消', '退款中', '已退款']
        categories = ['手机与平板', '图书与学习用品', '数码影音', '家用电器', '运动与户外', '兴趣与娱乐']
        trade_goods = [by_category[c] for c in categories] + [products[10]]
        for state, product in zip(states, trade_goods):
            self.trade('buyer:' + state, 'buyer', 'seller', product, state)
        self.trade('seller:completed', 'seller', 'buyer', by_category['家具'], '已完成')
        self.trade('seller:pending', 'seller', 'buyer', by_category['服饰与鞋包'], '待支付')
        print('9笔订单已按业务流程形成不同状态。', flush=True)
        self.guidance(products[0])
        self.conversations()
        self.collections()
        protected = ['id', 'goods_name', 'order_no', 'total', 'status', 'user_id', 'sale_id', 'pay_no', 'pay_time']
        for before in self.original_orders:
            after = self.rows('SELECT * FROM orders WHERE id=%s', (before['id'],))[0]
            assert all(before[k] == after[k] for k in protected), '原有订单发生变化'
        OUT.mkdir(parents=True, exist_ok=True)
        report = {'created_at': dt.datetime.now(TZ).isoformat(), 'added_steps': self.receipts, 'issues': self.issues, 'products': [{k: str(v) if isinstance(v, pathlib.Path) else v for k, v in p.items()} for p in products], 'buyer_guide_session': self.get('guide:buyer')['target_id'], 'seller_guide_session': self.get('guide:seller')['target_id'], 'orders': [{'key':r['seed_key'],'id':int(r['target_id'])} for r in self.rows("SELECT seed_key,target_id FROM app_content_seed WHERE kind='order' ORDER BY seed_key")], 'original_orders_preserved': True, 'source_note': '项目预置业务资料：图片来自已下载且此前未使用的ESCI/SQID底稿；人民币价格、二手属性、交流和交易场景为本项目构造。支付只走当前已配置的本地业务流程，不调用外部商户收款。运行记录经实际接口生成。'}
        (OUT / '补充结果.json').write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding='utf-8')
        print(json.dumps({'created_steps': len(self.receipts), 'issues': self.issues, 'output': str(OUT)}, ensure_ascii=False))
        self.db.close()


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    if args.apply:
        ContentSeed().run()
    else:
        print(json.dumps({'mode': 'preview', 'new_products': 13, 'new_orders': 9, 'notices': 3, 'feedback': 6, 'posts': 4, 'wanted': 4, 'model_calls': '最多2次，实际请求后记录', 'existing_records': '保留'}, ensure_ascii=False))
