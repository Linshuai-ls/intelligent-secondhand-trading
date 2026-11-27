"""创建全新独立测试库，仅复制表结构；保留业务库。凭证只写聊天开发环境目录。"""
import pathlib,sys,json,secrets,datetime,shutil
sys.path.insert(0,r'C:/Users/lishu/.codex/visualizations/2026/11/20/01a1f7a5-888f-7d73-8c9c-a41f5a91f84d/implementation-tools/parquet-libs')
import pymysql
repo=pathlib.Path(__file__).resolve().parents[1];chat=repo.parent
keys=json.loads((chat/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8'));settings=json.loads((chat/'开发环境/本地配置/运行配置.json').read_text(encoding='utf-8'))
run=datetime.datetime.now().strftime('%Y%m%d_%H%M%S');dbname='secondhand_v2_'+run;username='v2_'+secrets.token_hex(4);password=secrets.token_urlsafe(24)
conn=pymysql.connect(host='127.0.0.1',port=keys['port'],user='root',password=keys['root_password'],charset='utf8mb4',autocommit=True)
source=keys['database'];assert source=='secondhand';assert dbname.startswith('secondhand_v2_') and dbname!=source
with conn.cursor() as c:
 before={}
 for t in ['goods','orders','user']:
  c.execute('SELECT COUNT(*) FROM `'+source+'`.`'+t+'`');before[t]=c.fetchone()[0]
 c.execute('CREATE DATABASE `'+dbname+'` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci')
 c.execute('SHOW TABLES FROM `'+source+'`');tables=[x[0] for x in c.fetchall()]
 for t in tables:
  assert t.replace('_','').isalnum();c.execute('CREATE TABLE `'+dbname+'`.`'+t+'` LIKE `'+source+'`.`'+t+'`')
 c.execute('CREATE USER %s@%s IDENTIFIED BY %s',(username,'127.0.0.1',password));c.execute('GRANT ALL PRIVILEGES ON `'+dbname+'`.* TO %s@%s',(username,'127.0.0.1'))
conn.close()
folder=chat/'开发环境/测试运行'/run;folder.mkdir(parents=True);(folder/'files').mkdir()
state={'run_id':run,'database':dbname,'username':username,'password':password,'port':keys['port'],'api_port':9091,'folder':str(folder),'java':settings['java'],'business_counts_before':before}
(folder/'credentials.json').write_text(json.dumps(state,ensure_ascii=False,indent=2),encoding='utf-8');pointer=chat/'开发环境/本地配置/v2测试环境.json';pointer.write_text(json.dumps({'credentials_file':str(folder/'credentials.json')},ensure_ascii=False),encoding='utf-8')
props={'server.port':'9091','server.address':'127.0.0.1','spring.datasource.url':'jdbc:mysql://127.0.0.1:'+str(keys['port'])+'/'+dbname+'?useUnicode=true&characterEncoding=utf-8&useSSL=false&serverTimezone=GMT%2b8&allowPublicKeyRetrieval=true','spring.datasource.username':username,'spring.datasource.password':password,'spring.datasource.driver-class-name':'com.mysql.cj.jdbc.Driver','spring.sql.init.mode':'never','mybatis.mapper-locations':'classpath:mapper/*.xml','mybatis.configuration.map-underscore-to-camel-case':'true','mybatis.configuration.log-impl':'org.apache.ibatis.logging.nologging.NoLoggingImpl','guide.model.url':'','guide.model.key':'','guide.model.name':'','logging.level.root':'WARN','ip':'localhost'}
(folder/'application.properties').write_text('\n'.join(k+'='+v for k,v in props.items())+'\n',encoding='utf-8')
data=chat/'测试数据/智能二手交易测试集-v2';goods=json.loads((data/'products.json').read_text(encoding='utf-8'))
c=pymysql.connect(host='127.0.0.1',port=keys['port'],user=username,password=password,database=dbname,charset='utf8mb4',autocommit=True)
testpass=secrets.token_urlsafe(16);state['login_password']=testpass
with c.cursor() as cur:
 for id,name,role in [(1001,'v2_buyer','USER'),(1002,'v2_other','USER')]+[(1101+i,'v2_seller_%02d'%(i+1),'USER') for i in range(10)]:
  cur.execute('INSERT INTO user(id,username,password,name,role) VALUES(%s,%s,%s,%s,%s)',(id,name,testpass,name,role))
 cur.execute('INSERT INTO admin(id,username,password,name,role) VALUES(2001,%s,%s,%s,%s)',('v2_admin',testpass,'测试管理员','ADMIN'))
 for i in [1001,1002]:cur.execute('INSERT INTO address(id,name,address,phone,user_id) VALUES(%s,%s,%s,%s,%s)',(i,'测试收件人','测试地址，仅用于验收','13000000000',i))
 for i,category in enumerate(dict.fromkeys(p['category'] for p in goods),1):cur.execute('INSERT INTO category(id,name) VALUES(%s,%s)',(i,category))
 mapping={}
 for i,p in enumerate(goods,1):
  sid=1100+int(p['seller_id'].split('-')[1]);mapping[p['id']]=i
  image=data/p['images'][0];image_name='v2-'+image.name;dst=folder/'files'/image_name
  if not dst.exists():shutil.copy2(image,dst)
  cur.execute('INSERT INTO goods(id,name,price,content,address,img,date,status,category,user_id,sale_status,read_count) VALUES(%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,0)',(i,p['name'],p['price'],p['description'],'测试自提点','http://localhost:9091/files/'+image_name,'2026-11-27','通过',p['category'],sid,'上架'))
  facts={k:{'value':str(v),'sellerId':sid,'updatedAt':p['updated_at'],'inquiryId':None} for k,v in {**p['facts'],**p['category_attributes']}.items()}
  cur.execute('INSERT INTO goods_profile(goods_id,version,facts,updated_at) VALUES(%s,1,%s,%s)',(i,json.dumps(facts,ensure_ascii=False),p['updated_at']))
 c.commit()
(folder/'credentials.json').write_text(json.dumps(state,ensure_ascii=False,indent=2),encoding='utf-8');(folder/'id_mapping.json').write_text(json.dumps(mapping,indent=2),encoding='utf-8')
(data/'测试运行').mkdir(exist_ok=True);(data/'测试运行/环境摘要.json').write_text(json.dumps({'run_id':run,'database':dbname,'api_port':9091,'goods_imported':len(goods),'tables':len(tables),'business_database':source,'business_counts_before':before},ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'database':dbname,'imported':len(goods),'tables':len(tables),'port':9091},ensure_ascii=False))
