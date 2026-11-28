"""归档本次浏览器验收创建的会话；不删除消息、推荐及订单。"""
import pathlib,json,datetime,pymysql
chat=pathlib.Path(__file__).resolve().parents[2]
out=chat/'测试数据/智能二手交易测试集-v2/测试运行/用户问题修复验收'
ids=set()
for file in ['待归档会话.json','结果.json']:
 p=out/file
 if p.exists():
  value=json.loads(p.read_text(encoding='utf-8'));ids.update(value if isinstance(value,list) else value.get('created_session_ids',[]))
cfg=json.loads((chat/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'));assert cfg['database']=='secondhand'
con=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['app_password'],database=cfg['database'],charset='utf8mb4',autocommit=False,cursorclass=pymysql.cursors.DictCursor)
try:
 with con.cursor() as c:
  # 首次验收使用过现已移除的教材，仅归档该明确的验证记录。
  c.execute("SELECT s.id,r.result FROM guide_session s JOIN guide_recommendation r ON s.id=r.session_id WHERE s.buyer_id=1 AND s.title='软件工程、价格低于100' AND s.archived=0")
  for row in c.fetchall():
   result=json.loads(row['result'])
   if any(x['product']['id']==20 for x in result.get('candidates',[])):ids.add(row['id'])
  saved=[]
  for sid in ids:
   c.execute('SELECT * FROM guide_session WHERE id=%s FOR UPDATE',(sid,));row=c.fetchone()
   assert row and row['buyer_id']==1
   if row['title'] not in ['新的选购需求','软件工程、价格低于100']:
    c.execute("SELECT COUNT(*) AS total FROM guide_message WHERE session_id=%s AND role='user' AND content=%s",(sid,'软件工程、价格低于100'))
    assert c.fetchone()['total']>0, '明确测试ID还需匹配本次验收原句，避免归档其他需求'
   saved.append(row)
  backup=chat/'开发环境/本地配置/变更备份'/('反馈验收会话_'+datetime.datetime.now().strftime('%Y%m%d_%H%M%S')+'.json')
  backup.write_text(json.dumps(saved,ensure_ascii=False,indent=2),encoding='utf-8')
  for row in saved:c.execute('UPDATE guide_session SET archived=1 WHERE id=%s',(row['id'],))
 con.commit()
except Exception:con.rollback();raise
finally:con.close()
print(json.dumps({'archived_verification_sessions':len(ids)},ensure_ascii=False))
