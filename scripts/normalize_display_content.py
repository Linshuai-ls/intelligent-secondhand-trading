"""将本机预置内容改为日常业务措辞。默认预览；--apply 私有备份后更新展示字段。"""
import argparse
import datetime as dt
import json
import pathlib
import re
import pymysql
from seed_demo_community import discussion_comments

REPO = pathlib.Path(__file__).resolve().parents[1]
CHAT = REPO.parent
PATTERN = re.compile('测试|演示|示例|联调|验收|占位|接入检查|问题排查临时会话')
PRODUCT_NOTE = '<p>演示商品，价格及二手情况为测试设定，主图为商品目录参考图。</p>'
REFERENCE_NOTE = '<p>主图为型号参考图，具体情况可联系卖家确认。</p>'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    cfg = json.loads((CHAT / '开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
    assert cfg['database'] == 'secondhand' and cfg['port'] == 3307
    db = pymysql.connect(host='127.0.0.1', port=cfg['port'], user=cfg['username'], password=cfg['app_password'], database=cfg['database'], charset='utf8mb4', cursorclass=pymysql.cursors.DictCursor)
    now = dt.datetime.now(dt.timezone(dt.timedelta(hours=8)))
    changes = []
    fact_histories = []
    with db.cursor() as q:
        # 只更新明确的展示字段；金额、权限、商品归属、交易状态及历史证据均不更改。
        def change(table, row, column, value, key='id'):
            if row[column] == value:
                return
            changes.append({'table': table, 'key': key, 'id': row[key], 'column': column, 'before': row[column], 'after': value})

        q.execute('SELECT id,username,name FROM user WHERE username IN (%s,%s)', ('buyer', 'seller'))
        for row in q.fetchall():
            if row['name'] in ['买家', '卖家']:
                change('user', row, 'name', '林晓' if row['username'] == 'buyer' else '陈宇')
        q.execute('SELECT * FROM goods')
        renamed = {}
        for row in q.fetchall():
            name, content = row['name'] or '', row['content'] or ''
            if name.startswith('流程验收-收货-'):
                new_name = '学习参考书'
            elif name.startswith('流程验收-退款-'):
                new_name = '课程参考资料'
            elif name.startswith('支付方式验收-'):
                new_name = '课外阅读图书'
            else:
                new_name = re.sub(r'^测试用', '', name)
            if name != new_name:
                renamed[name] = new_name
                change('goods', row, 'name', new_name)
            if content in ['<p>本地流程验收商品</p>', '支付方式验收']:
                content = '<p>闲置图书转让，具体书目和保存情况可联系发布者了解。</p>'
            content = content.replace(PRODUCT_NOTE, REFERENCE_NOTE)
            content = content.replace('全新，已使用0个月', '全新，未使用')
            change('goods', row, 'content', content)
        q.execute('SELECT p.*,g.user_id FROM goods_profile p JOIN goods g ON g.id=p.goods_id FOR UPDATE')
        for row in q.fetchall():
            facts = json.loads(row['facts'])
            if facts.get('edition', {}).get('value') == '测试版本A':
                facts.pop('edition')
                encoded = json.dumps(facts, ensure_ascii=False)
                stamp = now.strftime('%Y-%m-%d %H:%M:%S')
                change('goods_profile', row, 'facts', encoded, 'goods_id')
                change('goods_profile', row, 'version', row['version'] + 1, 'goods_id')
                change('goods_profile', row, 'updated_at', stamp, 'goods_id')
                fact_histories.append((row['goods_id'], row['version'] + 1, row['user_id'], encoded, stamp))
        for module in ['help', 'posts']:
            q.execute('SELECT t.*,s.seed_key FROM `' + module + '` t JOIN demo_social_item s ON s.fid=t.id AND s.module=%s', (module,))
            for row in q.fetchall():
                marker = ('<p>示例求购，可体验留言交流。配图为品类参考。</p>' if module == 'help' else '<p>示例帖子，供功能体验。配图为品类参考。</p>')
                replacement = '<p>有合适的商品欢迎留言，也可以直接联系我。</p>' if module == 'help' else ''
                change(module, row, 'content', (row['content'] or '').replace(marker, replacement))
                index = int(row['seed_key'].rsplit('-', 1)[1]) - 1
                for j, text in enumerate(discussion_comments(module, index)):
                    q.execute('SELECT c.* FROM comment c JOIN demo_social_comment s ON c.id=s.comment_id WHERE s.seed_key=%s', (row['seed_key'] + f'-comment-{j}',))
                    comment = q.fetchone()
                    if comment:
                        change('comment', comment, 'content', text)
        q.execute('SELECT id,title,demand FROM guide_session')
        for row in q.fetchall():
            if PATTERN.search(row['title'] or ''):
                demand = json.loads(row['demand'])
                title = demand.get('keyword') or demand.get('category') or '新的选购需求'
                if demand.get('maxPrice') is not None:
                    title += ' · 预算' + str(demand['maxPrice']) + '元'
                change('guide_session', row, 'title', title[:255])
        q.execute('SELECT * FROM address')
        for row in q.fetchall():
            if row['user_id'] == 1:
                if row['name'] == '买家':
                    change('address', row, 'name', '林晓')
                if row['address'] == '本地联调收货地址':
                    change('address', row, 'address', '广东省深圳市南山区科苑路18号3栋502室')
        q.execute('SELECT * FROM orders')
        orders_before = q.fetchall()
        for row in orders_before:
            if row['goods_name'] in renamed:
                change('orders', row, 'goods_name', renamed[row['goods_name']])
            if row['user_id'] == 1:
                if row['user_name'] == '买家':
                    change('orders', row, 'user_name', '林晓')
                if row['address'] == '本地联调收货地址':
                    change('orders', row, 'address', '广东省深圳市南山区科苑路18号3栋502室')
        for table, columns in [('local_refund_request', ['reason', 'decision']), ('local_refund_event', ['note'])]:
            q.execute('SELECT * FROM `' + table + '`')
            for row in q.fetchall():
                for column in columns:
                    if row[column] == '支付方式验收完成':
                        change(table, row, column, '暂时不需要，申请退款')
                    elif row[column] == '同意取消验收订单':
                        change(table, row, column, '同意退款申请')
        if not args.apply:
            print(json.dumps({'mode': 'preview', 'changes': len(changes), 'tables': sorted(set(c['table'] for c in changes))}, ensure_ascii=False))
            return
        backup = CHAT / '开发环境/本地配置/变更备份' / ('展示内容规范-' + now.strftime('%Y%m%d-%H%M%S-%f') + '.json')
        backup.parent.mkdir(parents=True, exist_ok=True)
        backup.write_text(json.dumps({'changes': changes, 'orders_before': orders_before}, ensure_ascii=False, indent=2, default=str), encoding='utf-8')
        for item in changes:
            q.execute('UPDATE `' + item['table'] + '` SET `' + item['column'] + '`=%s WHERE `' + item['key'] + '`=%s AND `' + item['column'] + '` <=> %s', (item['after'], item['id'], item['before']))
            assert q.rowcount == 1, '数据已变化，请重新核查'
        for entry in fact_histories:
            q.execute('INSERT INTO goods_fact_history(goods_id,version,seller_id,facts,created_at) VALUES(%s,%s,%s,%s,%s)', entry)
        q.execute('SELECT * FROM orders')
        after = q.fetchall()
        protected = ['id', 'order_no', 'total', 'status', 'pay_no', 'pay_time', 'time', 'user_id', 'sale_id', 'phone']
        assert [[r[k] for k in protected] for r in orders_before] == [[r[k] for k in protected] for r in after]
        db.commit()
    output = CHAT / '测试数据/求购与社区示例/展示内容规范'
    output.mkdir(parents=True, exist_ok=True)
    counts = {table: sum(c['table'] == table for c in changes) for table in sorted(set(c['table'] for c in changes))}
    report = {'time': now.isoformat(), 'updated_fields': counts, 'order_invariants_preserved': True, 'note': '预置数据使用日常业务措辞；数据来源、图片属性及虚构设定仍在开发文档记录。没有新增真实成交声明。'}
    (output / '修改记录.json').write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps(report, ensure_ascii=False))
    db.close()


if __name__ == '__main__':
    main()
