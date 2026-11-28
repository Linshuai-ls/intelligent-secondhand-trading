"""修复本机演示目录。需显式 --apply；先备份，不连接独立验收库。图片不提交Git。"""
import argparse,datetime,hashlib,html,json,pathlib,shutil
import pymysql

repo=pathlib.Path(__file__).resolve().parents[1];chat=repo.parent
parser=argparse.ArgumentParser();parser.add_argument('--apply',action='store_true');args=parser.parse_args()
cfg=json.loads((chat/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
assert cfg['database']=='secondhand' and cfg['port']==3307,'仅允许明确的本机演示库'
data=chat/'测试数据/智能二手交易测试集-v2'
items=json.loads((data/'products.json').read_text(encoding='utf-8'))
canonical=['电脑与配件','手机与平板','图书与学习用品','数码影音','家用电器','家具','运动与户外','服饰与鞋包','兴趣与娱乐','家居日用']
aliases={'图书':'图书与学习用品','耳机音箱':'数码影音','乐器':'兴趣与娱乐','篮球':'运动与户外','足球':'运动与户外','自行车':'运动与户外','电动车':'运动与户外','手机':'手机与平板','笔记本平板':'电脑与配件','电脑':'电脑与配件','家居':'家居日用','穿搭':'服饰与鞋包'}
selected={};hashes=set()
for p in items:
 if p['source_group'] in selected:continue
 image=(data/p['images'][0]).resolve();assert image.is_relative_to(data.resolve()) and image.is_file()
 digest=hashlib.sha256(image.read_bytes()).hexdigest()
 if digest in hashes:continue
 selected[p['source_group']]=(p,image,digest);hashes.add(digest)
assert len(selected)==50 and len({p[0]['category'] for p in selected.values()})==10
if not args.apply:
 print(json.dumps({'unique_products':len(selected),'categories':10,'unique_images':len(hashes),'apply':False}));raise SystemExit

folder=chat/'开发环境/本地配置/变更备份'/datetime.datetime.now().strftime('%Y%m%d_%H%M%S')
folder.mkdir(parents=True,exist_ok=False)
con=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['app_password'],database=cfg['database'],charset='utf8mb4',autocommit=False,cursorclass=pymysql.cursors.DictCursor)
backup={}
with con.cursor() as c:
 for table in ['goods','category','goods_profile','guide_session']:
  c.execute('SELECT * FROM `'+table+'`');backup[table]=c.fetchall()
(folder/'修改前数据.json').write_text(json.dumps(backup,ensure_ascii=False,indent=2,default=str),encoding='utf-8')
uploads=(repo/'springboot/files').resolve();assert uploads.is_relative_to(repo.resolve());uploads.mkdir(exist_ok=True)
with con.cursor() as c:
 c.execute('CREATE TABLE IF NOT EXISTS demo_catalog_item(source_group VARCHAR(40) PRIMARY KEY,goods_id INT NOT NULL,image_hash VARCHAR(64) NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4')
try:
 now=datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S');new=0;archived=0;manifest=[]
 with con.cursor() as c:
  for old,new_name in aliases.items():
   c.execute('UPDATE goods SET category=%s WHERE category=%s',(new_name,old))
  occupied={}
  for row in backup['category']:
   name=aliases.get(row['name'],row['name'])
   if name in occupied:c.execute('DELETE FROM category WHERE id=%s',(row['id'],))
   else:c.execute('UPDATE category SET name=%s WHERE id=%s',(name,row['id']));occupied[name]=row['id']
  for name in canonical:
   if name not in occupied:c.execute('INSERT INTO category(name) VALUES(%s)',(name,))
  for row in backup['guide_session']:
   if any(word in row['title'] for word in ['接入检查','接口测试','功能验收','本次问题排查临时会话']):
    c.execute('UPDATE guide_session SET archived=1 WHERE id=%s',(row['id'],));archived+=1
   demand=json.loads(row['demand']);old=demand.get('category','')
   if old in aliases:demand['category']=aliases[old];c.execute('UPDATE guide_session SET demand=%s WHERE id=%s',(json.dumps(demand,ensure_ascii=False),row['id']))
  for i,(group,(p,image,digest)) in enumerate(selected.items()):
   target=uploads/('demo-'+image.name);assert target.parent==uploads;shutil.copy2(image,target)
   url='http://localhost:9090/files/'+target.name
   c.execute('SELECT goods_id FROM demo_catalog_item WHERE source_group=%s',(group,));existing=c.fetchone()
   if existing:
    c.execute('SELECT id FROM goods WHERE id=%s',(existing['goods_id'],))
    if c.fetchone():
     manifest.append({'goods_id':existing['goods_id'],'source_group':group,'source_id':p['source_id'],'image_sha256':digest,'image':url,'category':p['category']});continue
   visible={**p['facts'],**p['category_attributes']}
   if visible.get('edition')=='测试版本A':visible.pop('edition')
   if i%3==0:visible.pop('accessories',None)
   content='<p>'+html.escape(p['name'])+'。</p><p>成色：'+html.escape(str(visible.get('condition','待确认')))+'；已使用'+str(visible.get('usageMonths','待确认'))+'个月。</p>'
   if 'accessories' in visible:content+='<p>附带物品：'+html.escape(str(visible['accessories']))+'。</p>'
   content+='<p>主图为型号参考图，具体情况可联系卖家确认。</p>'
   c.execute("INSERT INTO goods(name,price,content,address,img,date,status,category,user_id,sale_status,read_count) VALUES(%s,%s,%s,'广州',%s,%s,'通过',%s,2,'上架',0)",(p['name'],p['price'],content,url,now[:10],p['category']));gid=c.lastrowid
   facts={k:{'value':str(v),'sellerId':2,'updatedAt':now,'inquiryId':None} for k,v in visible.items()}
   c.execute('INSERT INTO goods_profile(goods_id,version,facts,updated_at) VALUES(%s,1,%s,%s)',(gid,json.dumps(facts,ensure_ascii=False),now))
   c.execute('INSERT INTO demo_catalog_item(source_group,goods_id,image_hash) VALUES(%s,%s,%s) ON DUPLICATE KEY UPDATE goods_id=VALUES(goods_id),image_hash=VALUES(image_hash)',(group,gid,digest));new+=1
   manifest.append({'goods_id':gid,'source_group':group,'source_id':p['source_id'],'image_sha256':digest,'image':url,'category':p['category']})
  # 为原来没有图片的演示商品生成明确标注的示意封面，不拿别的商品照片冒充。
  for row in backup['goods']:
   if row['img'] or row['name'].startswith(('流程验收','支付方式验收')):continue
   title=html.escape(row['name']);filename='demo-cover-'+str(row['id'])+'.svg'
   (uploads/filename).write_text('<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#e7eee4"/><rect x="110" y="70" width="420" height="300" rx="18" fill="#63866b"/><text x="320" y="220" text-anchor="middle" fill="white" font-size="32" font-family="sans-serif">'+title+'</text><text x="320" y="285" text-anchor="middle" fill="#e6eee3" font-size="20" font-family="sans-serif">商品示意图</text></svg>',encoding='utf-8')
   c.execute('UPDATE goods SET img=%s WHERE id=%s',('http://localhost:9090/files/'+filename,row['id']))
 con.commit()
except Exception:
 con.rollback();raise
finally:con.close()
report_path=chat/'测试数据/智能二手交易测试集-v2/测试运行/演示目录修复结果.json'
previous=json.loads(report_path.read_text(encoding='utf-8')) if report_path.exists() else {}
report={'initial_backup_folder':previous.get('initial_backup_folder',previous.get('backup_folder',str(folder))),'added':new,'archived_sessions':archived,'unique_source_images':50,'categories':canonical,'manifest':manifest,'backup_folder':str(folder)}
(folder/'变更结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
(chat/'测试数据/智能二手交易测试集-v2/测试运行/演示目录修复结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({k:v for k,v in report.items() if k!='manifest'},ensure_ascii=False))
