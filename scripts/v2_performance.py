import v2_api_acceptance as t
import pathlib,json,time,statistics,concurrent.futures,math
cur=t.conn.cursor();results=[]
# 只操作独立测试库，额外压测商品使用20000以上编号。
assert t.cfg['database'].startswith('secondhand_v2_');t.reset_scope(list(t.byid))
load=[]
with (t.data/'load_only/products-10000.jsonl').open(encoding='utf-8') as f:
 for line in f:
  load.append(json.loads(line))
  if len(load)==9850:break
rows=[];profiles=[]
for i,p in enumerate(load):
 gid=20000+i;sid=1100+int(p['seller_id'].split('-')[1]);rows.append((gid,p['name'],p['price'],p['description'],'压测数据','', '2026-11-27','通过',p['category'],sid,'下架',0))
 facts={k:{'value':str(v),'sellerId':sid,'updatedAt':p['updated_at'],'inquiryId':None} for k,v in {**p['facts'],**p['category_attributes']}.items()};profiles.append((gid,json.dumps(facts,ensure_ascii=False),p['updated_at']))
for start in range(0,len(rows),500):
 cur.executemany('INSERT INTO goods(id,name,price,content,address,img,date,status,category,user_id,sale_status,read_count) VALUES('+','.join(['%s']*12)+') ON DUPLICATE KEY UPDATE sale_status=VALUES(sale_status)',rows[start:start+500])
 cur.executemany('INSERT INTO goods_profile(goods_id,version,facts,updated_at) VALUES(%s,1,%s,%s) ON DUPLICATE KEY UPDATE facts=VALUES(facts),updated_at=VALUES(updated_at)',profiles[start:start+500])
print('LOAD_IMPORTED',len(rows),flush=True)
try:
 for size in [150,1500,10000]:
  cur.execute("UPDATE goods SET sale_status='下架' WHERE id>=20000")
  if size>150:cur.execute("UPDATE goods SET sale_status='上架' WHERE id>=20000 AND id<%s",(20000+size-150,))
  sessions=[]
  for _ in range(20):
   sid=t.api('v2_buyer','POST','/guide/sessions',{'text':'负载测量'})['id'];t.api('v2_buyer','POST','/guide/sessions/'+sid+'/confirm',{'version':0,'demand':{'criteria':[]}});sessions.append(sid)
  for workers in [1,5,20]:
   for kind in ['商品分页','规则推荐']:
    n=max(10,workers)
    def request(i):
     begin=time.perf_counter()
     try:
      if kind=='商品分页':t.api('v2_buyer','GET','/goods/selectFrontPage?pageNum=1&pageSize=20')
      else:t.api('v2_buyer','POST','/guide/sessions/'+sessions[i%20]+'/recommend',{})
      return (time.perf_counter()-begin)*1000,None
     except Exception as e:return (time.perf_counter()-begin)*1000,str(e)[:100]
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:samples=list(pool.map(request,range(n)))
    times=sorted(x[0] for x in samples);errors=[x[1] for x in samples if x[1]];r={'online_goods':size,'database_goods':10000,'concurrency':workers,'requests':n,'operation':kind,'success':n-len(errors),'p50_ms':round(statistics.median(times),2),'p95_ms':round(times[math.ceil(.95*n)-1],2),'max_ms':round(max(times),2),'errors':errors};results.append(r);print(json.dumps(r,ensure_ascii=False),flush=True)
finally:
 cur.execute("UPDATE goods SET sale_status='下架' WHERE id>=20000");t.reset_scope(list(t.byid))
(t.data/'测试运行/性能测量结果.json').write_text(json.dumps({'results':results,'limitations':['单机开发环境短时测量，每条件10至20次请求，不是稳定容量或生产SLA','数据库始终含10000条，其中在线商品按150、1500、10000切换','规则推荐不调用外部模型，不代表DeepSeek延迟','每个并发请求使用不同导购会话，避免同会话行锁串行'],'real_model_called':False},ensure_ascii=False,indent=2),encoding='utf-8')
