"""补充求购、社区及留言示例。默认预览；--apply 先备份再幂等导入，不改商品或订单。"""
import argparse
import datetime as dt
import html
import json
import pathlib
import pymysql

REPO = pathlib.Path(__file__).resolve().parents[1]
CHAT = REPO.parent
OUT = CHAT / '测试数据/求购与社区示例'
# 标题、分类、预算、用途/条件、留言建议；金额均为人民币。
WANTED = [
 ('求购学习用笔记本，预算2500元', '电脑与配件', 2500, '主要写报告和上网课，内存至少16GB，希望卖家说明维修经历、电池情况和是否附带电源。深圳可面交。', '可以先确认内存容量和电池续航，再约时间看机。'),
 ('求购备用手机，预算800元', '手机与平板', 800, '用于接电话、导航和扫码，屏幕无裂痕，希望提供电池健康和维修情况。广州可自提。', '建议确认是否有网络锁，以及充电和通话是否正常。'),
 ('求购英文阅读书，预算60元', '图书与学习用品', 60, '想找适合日常阅读的英文小说，接受少量划线，但不要缺页。支持邮寄。', '可以请卖家补拍目录和书脊，确认有没有缺页。'),
 ('求购降噪耳机，预算700元', '数码影音', 700, '在宿舍学习使用，希望左右声道正常、耳罩完好，附带充电线和收纳盒。', '耳罩和电池是重点，可以询问连续播放时长。'),
 ('求购小型吸尘器，预算400元', '家用电器', 400, '用于出租屋清洁，要求吸力和充电正常，请说明电池使用时间及滤芯情况。', '看配件是否齐全，尤其是充电器和常用刷头。'),
 ('求购办公椅，预算300元', '家具', 300, '希望靠背透气、升降正常，深圳支持自提，请说明尺寸和有无破损。', '建议提前确认座椅高度和拆装方式。'),
 ('求购露营帐篷，预算350元', '运动与户外', 350, '周末两人露营使用，要求帐杆、地钉和外帐齐全，请说明有无破洞和漏水。', '可以要求展开后的照片，并核对配件数量。'),
 ('求购通勤双肩包，预算100元', '服饰与鞋包', 100, '需能放下14英寸笔记本，拉链正常，肩带无开线。接受清洁后的轻微使用痕迹。', '请确认电脑隔层的实际宽高。'),
 ('求购家庭桌游，预算150元', '兴趣与娱乐', 150, '供三到四人周末使用，希望说明书和卡牌齐全，请说明是否有缺件。', '可以按说明书清点卡牌和配件。'),
 ('求购保温水瓶，预算60元', '家居日用', 60, '通勤使用，希望瓶盖密封正常、内胆无异味，请说明容量和配件情况。', '建议询问瓶盖密封圈有没有破损。'),
 ('求购外接显示器，预算800元', '电脑与配件', 800, '写代码使用，24至27英寸，需要HDMI接口，无明显坏点，附带电源和底座。', '可请卖家拍纯色屏幕，核对接口和电源规格。'),
 ('求购入门木吉他，预算400元', '兴趣与娱乐', 400, '初学练习使用，琴颈无明显变形，琴桥牢固，希望附带琴包，广州可面交。', '面交时可以检查弦距和各品是否打品。'),
]
# 圈子、标题、封面分类、两段正文、讨论问题。
POSTS = [
 ('数码交流', '买二手笔记本前，我会先问这几项', '电脑与配件', '同型号电脑的内存、硬盘和电池情况可能不同。我选购时会先列预算和用途，再确认具体配置。', '维修经历、屏幕情况和电源适配器也值得单独问清。遇到描述里没写的内容，可以先联系卖家补充。', '你会优先确认内存还是电池？'),
 ('数码交流', '二手手机面交前的检查清单', '手机与平板', '先核对型号、存储容量和外观，再检查通话、充电、摄像头与屏幕触控。电池健康和维修经历需要卖家说明。', '面交时给自己留足检查时间，确认账号退出和设备功能后再决定是否交易。', '还需要补充哪些检查项？'),
 ('数码交流', '宿舍耳机怎么选：先列用途和预算', '数码影音', '在宿舍学习、通勤和运动，对降噪、佩戴与防水的要求不同。先确定主要场景，更容易缩小候选范围。', '二手耳机还要关注耳罩、充电盒和电池状态。卖家没有填写的配件信息，可以在购买前询问。', '你更在意降噪还是佩戴舒适？'),
 ('读书与学习', '转让图书时，把缺页和划线说清楚', '图书与学习用品', '图书除了书名与版本，买家通常还关心有无缺页、笔记和附件。发布时补充这些信息，可以减少来回询问。', '封面照之外，目录、书脊和典型内页也很有参考价值。照片应对应实际转让的书。', '你买二手书时最想看哪张照片？'),
 ('读书与学习', '英文阅读入门，如何挑选二手读物', '图书与学习用品', '可以按阅读难度、篇幅和题材缩小范围，再结合预算比较候选图书。套装需要确认册数。', '如果想做阅读笔记，提前问清内页划线情况会更合适；如果是送人，也要注意封面与书角。', '你喜欢小说还是短篇故事？'),
 ('读书与学习', '学习桌面整理：先确认尺寸再买配件', '家具', '选书桌和显示器支架时，先量桌面宽深、走线空间和插座位置，避免尺寸不合适。', '二手家具还需要确认运输与安装方式，能否拆装、是否附带螺丝和工具，最好在交易前沟通。', '你的桌面最缺哪一种收纳？'),
 ('居家生活', '租房添置二手电器，先核对使用条件', '家用电器', '购买前先确认电压、插头和摆放空间，再了解功能、清洁及配件情况。不能仅凭外观判断是否合适。', '吸尘器等充电电器还需了解电池续航；需要耗材的设备可以问清型号和更换方式。', '你会先问配件还是使用年限？'),
 ('居家生活', '办公椅自提前，和卖家确认什么', '家具', '升降、靠背和滚轮是否正常，都可以请卖家先说明。尺寸与重量关系到能否放进车内或电梯。', '约自提前确认时间、搬运条件和能否拆装，现场检查后再完成交易。', '你搬运家具时遇到过什么问题？'),
 ('居家生活', '保温瓶和饭盒的配件不要漏看', '家居日用', '密封圈、瓶盖、分隔板这些小配件会影响日常使用，商品描述里最好写清是否齐全。', '选购前还可以确认容量、材质和清洁情况。对卫生有特殊要求时，应先与卖家沟通。', '你会要求卖家提供哪些细节？'),
 ('运动与兴趣', '露营装备清点：帐篷配件逐项核对', '运动与户外', '帐篷除了外帐与内帐，帐杆、地钉、防风绳和收纳袋也要清点。使用人数与搭建尺寸需符合出行计划。', '有无破洞、接缝状态和历史漏水情况，最好在购买前询问，并结合展开照片判断。', '你会随身带哪些备用配件？'),
 ('运动与兴趣', '二手桌游，先查配件再约局', '兴趣与娱乐', '桌游的卡牌、棋子与说明书是否齐全，会直接影响能否游玩。可以对照配件清单逐项确认。', '选购时也要考虑人数、语言和单局时长。描述不清楚的版本信息，可以请卖家补充。', '你更喜欢策略类还是聚会类？'),
 ('运动与兴趣', '通勤背包怎么判断是否合适', '服饰与鞋包', '背包标注的尺寸不一定等于电脑隔层尺寸，最好确认实际宽高，并留意拉链和肩带状态。', '日常通勤还要考虑重量、防水和隔层需求。可以先说明自己的使用场景，再询问对应细节。', '你最常用到哪个隔层？'),
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    if not args.apply:
        print(json.dumps({'wanted': len(WANTED), 'posts': len(POSTS), 'comments': 72, 'mode': 'preview'}, ensure_ascii=False))
        return
    cfg = json.loads((CHAT / '开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
    db = pymysql.connect(host='127.0.0.1', port=cfg['port'], user=cfg['username'], password=cfg['app_password'], database=cfg['database'], charset='utf8mb4', cursorclass=pymysql.cursors.DictCursor)
    now = dt.datetime.now(dt.timezone(dt.timedelta(hours=8)))
    backup = CHAT / '开发环境/本地配置/变更备份' / ('社区补充-' + now.strftime('%Y%m%d-%H%M%S-%f') + '.json')
    backup.parent.mkdir(parents=True, exist_ok=True)
    with db.cursor() as q:
        snapshot = {}
        for table in ['help', 'posts', 'circles', 'comment']:
            q.execute('SELECT * FROM `' + table + '`')
            snapshot[table] = q.fetchall()
        backup.write_text(json.dumps(snapshot, ensure_ascii=False, indent=2), encoding='utf-8')
        q.execute('SELECT id,username FROM user WHERE username LIKE %s ORDER BY username', ('demo_member_%',))
        owners = q.fetchall()
        assert len(owners) >= 10, '需要已有的演示用户'
        # 不依赖商品上下架字段的具体取值，以已导出的演示目录限定封面来源。
        catalog = json.loads((CHAT / '测试数据/多卖家演示商品/平台商品数据.json').read_text(encoding='utf-8'))
        ids = [x['id'] for x in catalog]
        q.execute('SELECT id,img FROM goods WHERE id IN (' + ','.join(['%s'] * len(ids)) + ')', ids)
        images = {r['id']: r['img'] for r in q.fetchall()}
        covers = {}
        for item in catalog:
            if item['id'] in images:
                covers.setdefault(item['category'], images[item['id']])
        def cover(category, title):
            title = title.replace('保温瓶', '水瓶').replace('双肩包', '背包').replace('学习桌面', '书桌')
            keywords = ['笔记本', '显示器', '办公椅', '帐篷', '耳机', '水瓶', '背包', '吉他', '吸尘器', '桌游', '书桌']
            keyword = next((word for word in keywords if word in title), None)
            if keyword:
                match = next((item for item in catalog if item['category'] == category and keyword in item['name'] and item['id'] in images), None)
                if match:
                    return images[match['id']]
            return covers[category]
        assert all(x[1] in covers for x in WANTED)
        q.execute('CREATE TABLE IF NOT EXISTS demo_social_item (seed_key VARCHAR(80) PRIMARY KEY, module VARCHAR(16) NOT NULL, fid INT NOT NULL)')
        q.execute('CREATE TABLE IF NOT EXISTS demo_social_comment (seed_key VARCHAR(100) PRIMARY KEY, comment_id INT NOT NULL)')
        db.commit()
        manifest = []
        added = {'help': 0, 'posts': 0, 'comments': 0, 'circles': 0}
        for circle, _, category, *_ in POSTS:
            q.execute('SELECT id FROM circles WHERE name=%s', (circle,))
            if not q.fetchone():
                q.execute('INSERT INTO circles(name,img) VALUES(%s,%s)', (circle, covers[category]))
                added['circles'] += 1
        for module, rows in [('help', WANTED), ('posts', POSTS)]:
            for i, row in enumerate(rows):
                key = f'community-v1-{module}-{i+1:02d}'
                stamp = (now - dt.timedelta(minutes=len(rows) - i)).strftime('%Y-%m-%d %H:%M:%S')
                owner = owners[i % len(owners)]['id']
                if module == 'help':
                    title, category, budget, requirements, discussion = row
                    content = f'<p>预算：¥{budget}。{html.escape(requirements)}</p><p>示例求购，可体验留言交流。配图为品类参考。</p>'
                else:
                    circle, title, category, first, second, discussion = row
                    content = ''.join('<p>' + html.escape(s) + '</p>' for s in [first, second, discussion, '示例帖子，供功能体验。配图为品类参考。'])
                q.execute('SELECT fid FROM demo_social_item WHERE seed_key=%s', (key,))
                image = cover(category, title)
                old = q.fetchone()
                if old:
                    fid = old['fid']
                    q.execute('SELECT id FROM `' + module + '` WHERE id=%s', (fid,))
                    assert q.fetchone(), f'示例记录已删除，请核查后再导入：{key}'
                    q.execute('UPDATE `' + module + '` SET img=%s WHERE id=%s', (image, fid))
                else:
                    if module == 'help':
                        q.execute('INSERT INTO help(title,content,img,status,user_id,time,solved) VALUES(%s,%s,%s,%s,%s,%s,%s)', (title, content, image, '通过', owner, stamp, '已解决' if i in [2,5,8] else '未解决'))
                    else:
                        q.execute('INSERT INTO posts(title,content,img,user_id,time,circle,descr,read_count,status) VALUES(%s,%s,%s,%s,%s,%s,%s,0,%s)', (title, content, image, owner, stamp, circle, first, '通过'))
                    fid = q.lastrowid
                    q.execute('INSERT INTO demo_social_item VALUES(%s,%s,%s)', (key, module, fid))
                    added[module] += 1
                comments = ([discussion, '谢谢提醒，我会把这些项目逐项确认后再决定。', '同类商品也可以比较配件和交付方式，别只看价格。'] if module == 'help' else [discussion.replace('？', '值得先确认。'), '我也会先列清单，再根据卖家补充的信息比较。', '还可以把关注的问题写在留言里，方便继续交流。'])
                root = None
                for j, text in enumerate(comments):
                    ck = key + f'-comment-{j}'
                    q.execute('SELECT comment_id FROM demo_social_comment WHERE seed_key=%s', (ck,))
                    existing = q.fetchone()
                    if existing:
                        cid = existing['comment_id']
                    else:
                        author = owner if j == 1 else owners[(i+j+1) % len(owners)]['id']
                        q.execute('INSERT INTO comment(content,user_id,pid,time,fid,module,root_id) VALUES(%s,%s,%s,%s,%s,%s,%s)', (text, author, root if j == 1 else None, stamp, fid, module, root if j == 1 else None))
                        cid = q.lastrowid
                        if j != 1:
                            q.execute('UPDATE comment SET root_id=%s WHERE id=%s', (cid, cid))
                        q.execute('INSERT INTO demo_social_comment VALUES(%s,%s)', (ck, cid))
                        added['comments'] += 1
                    if j == 0:
                        root = cid
                manifest.append({'module': module, 'id': fid, 'title': title, 'image': image})
        db.commit()
        OUT.mkdir(parents=True, exist_ok=True)
        report = {'created_at': now.isoformat(), 'added': added, 'items': manifest, 'note': '虚构的功能体验内容；封面复用演示目录图片；未改动商品、订单与已有用户内容。重复运行不重复插入。'}
        (OUT / '导入结果.json').write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding='utf-8')
        print(json.dumps({'added': added, 'items': len(manifest), 'output': str(OUT)}, ensure_ascii=False))
    db.close()


if __name__ == '__main__':
    main()
