"""60组×3轮真实模型条件提取评估，使用现有配置与独立库；无自动模型重试。"""
import pathlib,json,urllib.request,urllib.error,time,concurrent.futures,sys,os
chat=pathlib.Path(__file__).resolve().parents[2];data=chat/'测试数据/智能二手交易测试集-v2';ptr=json.loads((chat/'开发环境/本地配置/v2测试环境.json').read_text(encoding='utf-8'));cfg=json.loads(pathlib.Path(ptr['credentials_file']).read_text(encoding='utf-8'));tokens={}
def api(actor,method,path,body=None):
 headers={'Content-Type':'application/json'}
 if actor in tokens:headers['token']=tokens[actor]
 req=urllib.request.Request('http://127.0.0.1:9093'+path,data=None if body is None else json.dumps(body,ensure_ascii=False).encode(),headers=headers,method=method)
 try:
  with urllib.request.urlopen(req,timeout=30) as r:out=json.load(r)
 except urllib.error.HTTPError as e:out=json.load(e)
 if out.get('code')!='200':raise RuntimeError(str(out.get('code'))+':'+str(out.get('msg')))
 return out['data']
import socket
for _ in range(40):
 try:
  with socket.create_connection(('127.0.0.1',9093),timeout=1):break
 except OSError:time.sleep(1)
actors=['v2_buyer','v2_other']+['v2_seller_%02d'%i for i in range(1,11)]
for actor in actors:tokens[actor]=api(None,'POST','/login',{'username':actor,'password':cfg['login_password'],'role':'USER'})['token']
cats=list(dict.fromkeys(p['category'] for p in json.loads((data/'products.json').read_text(encoding='utf-8'))));accessories={'电脑与配件':'电源线','手机与平板':'充电线','图书与学习用品':'防护书套','数码影音':'收纳袋','家用电器':'使用说明书','家具':'安装工具','运动与户外':'收纳袋','服饰与鞋包':'防尘袋','兴趣与娱乐':'收纳盒','家居日用':'外包装盒'}
def check(d,cat,budget,checks):
 assert d.get('category')==cat,'分类未保持或未映射到平台分类：'+str(d.get('category'))
 assert d.get('maxPrice')==budget,'预算不符：'+str(d.get('maxPrice'))
 cs=d.get('criteria',[])
 for field,test in checks.items():
  found=[c for c in cs if c['field']==field]
  if test is None:assert not found,'已撤销条件仍保留：'+field
  else:assert any(test(c) for c in found),'条件缺失或语义不符：'+field
 if checks.get('_empty',False):assert not cs,'用途表达引入了未明确条件'
def run(item):
 index,cat,kind=item;actor=actors[index%len(actors)];res={'id':'LLM-%03d'%(index+1),'category':cat,'scenario':kind,'rounds':[],'passed':False}
 sid=api(actor,'POST','/guide/sessions',{'text':res['id']})['id'];res['session_id']=sid;version=0
 first='想买%s，预算不超过3000元。只整理明确提出的条件，不从用途推断配置。'%cat
 if kind==0:steps=[(first,3000,{}),('预算改为2500元，必须九成新。其他条件保持。',2500,{'condition':lambda c:c['value']=='九成新' and c['required']}),('取消成色要求，预算和商品类别保持。',2500,{'condition':None})]
 elif kind==1:steps=[(first,3000,{}),('增加必需条件：使用不超过12个月，预算和类别保持。',3000,{'usageMonths':lambda c:c['op']=='LTE' and float(c['value'])==12 and c['required']}),('使用时长改为不超过6个月，仍为必需条件，其他条件保持。',3000,{'usageMonths':lambda c:c['op']=='LTE' and float(c['value'])==6 and c['required']})]
 elif kind==2:steps=[(first,3000,{}),('成色九成新设为普通偏好；使用不超过12个月设为优先偏好。两项都不是必需条件，预算和类别不变。',3000,{'condition':lambda c:c['value']=='九成新' and not c['required'] and c['weight']==1,'usageMonths':lambda c:c['op']=='LTE' and float(c['value'])==12 and not c['required'] and c['weight']==2}),('撤销使用时长偏好，成色仍是普通偏好，其他条件不变。',3000,{'usageMonths':None,'condition':lambda c:c['value']=='九成新' and not c['required'] and c['weight']==1})]
 elif kind==3:steps=[(first,3000,{}),('必须附带%s，作为必需条件，预算和类别保持。'%accessories[cat],3000,{'accessories':lambda c:accessories[cat] in c['value'] and c['op'] in ['EQ','CONTAINS'] and c['required']}),('取消配件限制，预算和类别保持。',3000,{'accessories':None})]
 elif kind==4:
  electronic=cat in ['电脑与配件','手机与平板','数码影音','家用电器'];field='repairHistory' if electronic else 'condition';bad='维修过' if electronic else '七成及以下'
  steps=[(first,3000,{}),('必须排除%s的商品，其他条件保持。'%bad,3000,{field:lambda c:c['required'] and ((c['op']=='NEQ' and c['value']==bad) or (electronic and c['op']=='EQ' and c['value']=='未维修'))}),('撤销刚才的排除条件，预算和类别保持。',3000,{field:None})]
 else:steps=[(first,3000,{}),('用途是日常使用，不增加任何性能、配件或成色条件，预算和类别保持。',3000,{'_empty':True}),('取消预算上限，商品类别保持，不增加其他条件。',None,{'_empty':True})]
 try:
  for n,(text,budget,checks) in enumerate(steps,1):
   res['attempted_model_requests']=res.get('attempted_model_requests',0)+1;start=time.perf_counter();draft=api(actor,'POST','/guide/sessions/'+sid+'/draft',{'text':text});r={'round':n,'input':text,'draft':draft['draft'],'reply':draft['reply'],'elapsed_ms':round((time.perf_counter()-start)*1000,2),'passed':False};res['rounds'].append(r)
   checks=dict(checks);empty=checks.pop('_empty',False);check(draft['draft'],cat,budget,checks)
   if empty:assert not draft['draft'].get('criteria'), '用途导致凭空增加条件'
   confirmed=api(actor,'POST','/guide/sessions/'+sid+'/confirm',{'version':version,'demand':draft['draft'],'text':text});version=confirmed['version'];r['passed']=True
  res['passed']=True
 except Exception as e:res['error']=str(e)[:900]
 print(res['id'],res['passed'],res.get('error',''),flush=True);return res
items=[(ci*6+k,cat,k) for ci,cat in enumerate(cats) for k in range(6)]
if len(sys.argv)>1:
 selected={int(x) for x in sys.argv[1:]};items=[x for x in items if x[0]+1 in selected]
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:results=list(pool.map(run,items))
attempts=sum(api(actors[(int(x['id'].split('-')[1])-1)%len(actors)],'GET','/guide/sessions/'+x['session_id'])['modelBudget']['DRAFT']['used'] for x in results)
report={'cases':len(results),'passed':sum(x['passed'] for x in results),'failed':sum(not x['passed'] for x in results),'successful_model_responses':sum(len(x['rounds']) for x in results),'model_requests':sum(x.get('attempted_model_requests',0) for x in results),'session_quota_used':attempts,'results':results,'provider':'用户已配置的DeepSeek','automatic_model_retries':False,'scope':'独立三轮条件提取评估；失败用例复测单独保留，不覆盖首轮结果，不验证推荐满意度'}
filename=os.environ.get('MODEL_REPORT_NAME') or ('真实模型失败用例复测.json' if len(sys.argv)>1 else '真实模型多轮评估.json');assert pathlib.Path(filename).name==filename
(data/'测试运行'/filename).write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8');print('REAL_MODEL_RESULT',report['passed'],report['failed'],attempts,flush=True)
