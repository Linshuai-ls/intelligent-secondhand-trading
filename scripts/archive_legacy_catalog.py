"""按导入前备份移除旧商品的展示；保留订单、询问及推荐快照。"""
import pathlib,json,datetime,pymysql,time
repo=pathlib.Path(__file__).resolve().parents[1];chat=repo.parent
report_path=chat/'测试数据/智能二手交易测试集-v2/测试运行/演示目录修复结果.json'
report=json.loads(report_path.read_text(encoding='utf-8'))
backup=pathlib.Path(report.get('initial_backup_folder',report['backup_folder'])).resolve()
assert backup.is_relative_to((chat/'开发环境/本地配置/变更备份').resolve())
old=json.loads((backup/'修改前数据.json').read_text(encoding='utf-8'))['goods']
cfg=json.loads((chat/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
assert cfg['database']=='secondhand' and len(old)==5
con=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['app_password'],database=cfg['database'],charset='utf8mb4',autocommit=False,cursorclass=pymysql.cursors.DictCursor)
try:
 for attempt in range(40):
  with con.cursor() as c:c.execute("SHOW COLUMNS FROM goods LIKE 'archived'");ready=c.fetchone()
  if ready:break
  con.rollback()
  time.sleep(.5)
 else:raise RuntimeError('请等待新版后端完成商品字段迁移')
 with con.cursor() as c:
  before=[]
  for row in old:
   c.execute('SELECT * FROM goods WHERE id=%s FOR UPDATE',(row['id'],));actual=c.fetchone();assert actual and actual['name']==row['name']
   c.execute('SELECT count(*) total FROM demo_catalog_item WHERE goods_id=%s',(row['id'],));assert c.fetchone()['total']==0
   before.append(actual)
  target=backup/('移除旧商品前_'+datetime.datetime.now().strftime('%H%M%S')+'.json');target.write_text(json.dumps(before,ensure_ascii=False,indent=2,default=str),encoding='utf-8')
  for row in old:c.execute("UPDATE goods SET archived=1,sale_status='下架' WHERE id=%s",(row['id'],))
 con.commit()
except Exception:con.rollback();raise
finally:con.close()
print(json.dumps({'removed_from_catalog':[row['id'] for row in old],'preserved_order_history':True},ensure_ascii=False))
