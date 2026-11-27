"""对独立MySQL测试后端执行v2导购用例。拒绝连接业务库或9090端口。"""
import sys,pathlib,json,urllib.request,urllib.error,time,copy,concurrent.futures,datetime
sys.path.insert(0,r'C:/Users/lishu/.codex/visualizations/2026/11/20/01a1f7a5-888f-7d73-8c9c-a41f5a91f84d/implementation-tools/parquet-libs')
import pymysql
repo=pathlib.Path(__file__).resolve().parents[1];chat=repo.parent;data=chat/'测试数据/智能二手交易测试集-v2';ptr=json.loads((chat/'开发环境/本地配置/v2测试环境.json').read_text(encoding='utf-8'));cfg=json.loads(pathlib.Path(ptr['credentials_file']).read_text(encoding='utf-8'))
assert cfg['database'].startswith('secondhand_v2_') and cfg['api_port']==9091
conn=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['password'],database=cfg['database'],charset='utf8mb4',autocommit=True)
read=lambda name:json.loads((data/name).read_text(encoding='utf-8'));mapping=json.loads((pathlib.Path(cfg['folder'])/'id_mapping.json').read_text());reverse={v:k for k,v in mapping.items()};products=read('products.json');byid={p['id']:p for p in products};results=[];tokens={}
def api(actor,method,url,body=None,code='200'):
 headers={'Content-Type':'application/json'}
 if actor in tokens:headers['token']=tokens[actor]
 req=urllib.request.Request('http://127.0.0.1:9091'+url,data=None if body is None else json.dumps(body,ensure_ascii=False).encode('utf-8'),headers=headers,method=method)
 try:
  with urllib.request.urlopen(req,timeout=25) as r:out=json.load(r)
 except urllib.error.HTTPError as e:out=json.load(e)
 assert out.get('code')==code,url+' => '+str(out.get('code'))+' '+str(out.get('msg'))
 return out.get('data')
for name,role in [('v2_buyer','USER'),('v2_other','USER'),('v2_admin','ADMIN')]+[('v2_seller_%02d'%i,'USER') for i in range(1,11)]:tokens[name]=api(None,'POST','/login',{'username':name,'password':cfg['login_password'],'role':role})['token']

def reset_scope(ids,overrides=None):
 with conn.cursor() as c:
  c.execute("DELETE FROM trade_reservation")
  c.execute("UPDATE goods SET sale_status='下架',status='通过'")
  for key in ids:
   p=byid[key];sid=1100+int(p['seller_id'].split('-')[1]);visible={**p['facts'],**p['category_attributes']}
   for change in overrides or []:
    if change['goods_id']==key:
     for field in change.get('remove_fields',[]):visible.pop(field,None)
   facts={k:{'value':str(v),'sellerId':sid,'updatedAt':p['updated_at'],'inquiryId':None} for k,v in visible.items()}
   # 所有前置描述均只从可见字段生成，避免隐藏字段通过旧文案泄漏。
   content=p['name']+'，售价'+str(p['price'])+'元。'+'；'.join(k+':'+str(v) for k,v in visible.items())
   c.execute("UPDATE goods SET sale_status='上架',price=%s,content=%s WHERE id=%s",(p['price'],content,mapping[key]))
   c.execute('UPDATE goods_profile SET version=1,facts=%s,updated_at=%s WHERE goods_id=%s',(json.dumps(facts,ensure_ascii=False),p['updated_at'],mapping[key]))

def seller_for(key):return 'v2_seller_%02d'%int(byid[key]['seller_id'].split('-')[1])
def compare(actual,expected,strict_order=True):
 ids=[reverse[x['product']['id']] for x in actual['candidates']];want=expected['ordered_ids']
 assert set(ids)==set(want),'candidate mismatch actual='+str(ids)+' expected='+str(want)
 if strict_order:assert ids==want,'order mismatch actual='+str(ids)+' expected='+str(want)
 else:
  expected_scores={x['id']:x['score'] for x in expected['candidates']}
  metadata={reverse[x['product']['id']]:x['product'] for x in actual['candidates']}
  dynamic=sorted(want,key=lambda k:(expected_scores[k],metadata[k].get('updatedAt') or '',metadata[k]['id']),reverse=True)
  assert ids==dynamic,'更新后排序与得分及实际更新时间不一致'
 ex={p['id']:p for p in expected['candidates']}
 for x in actual['candidates']:
  key=reverse[x['product']['id']];e=ex[key]
  assert set(x['missingFields'])==set(e['missing_fields']),'gaps mismatch '+key
  assert abs(x['score']-e['score'])<1e-8,'score mismatch '+key
  for evidence in e['evidence']:
   f=x['product']['facts'][evidence['field']];assert str(f['value']).lower()==str(evidence['value']).lower(),'fact mismatch '+key
   assert f['sellerId']==1100+int(byid[key]['seller_id'].split('-')[1]);assert f['updatedAt']
 return len(ids)
def run_acceptance():
 answers={x['case_id']:x for x in read('private/导购预期答案.json')}
 for case in read('guide_cases.json'):
  record={'case_id':case['id'],'family':case['family'],'steps':[],'passed':False}
  try:
   reset_scope(case['candidate_scope'],case.get('fixture_overrides'));session=api('v2_buyer','POST','/guide/sessions',{'text':case['id']})['id'];version=0;inquiry=None;active_order=None;changed=False
   for step,expected in zip(case['steps'],answers[case['id']]['steps']):
    action=step['action'];start=time.perf_counter();body=None
    if action=='confirm_demand':
     actual=api('v2_buyer','POST','/guide/sessions/'+session+'/confirm',{'version':version,'demand':step['demand'],'text':step['text']});version=actual['version'];changed=False
    elif action=='recommend':actual=api('v2_buyer','POST','/guide/sessions/'+session+'/confirm',{'version':version,'demand':step['demand'],'text':step['text']});version=actual['version']
    elif action=='reject_conflicting_demand':
     api('v2_buyer','POST','/guide/sessions/'+session+'/confirm',{'version':version,'demand':step['submitted_demand']},'400');actual=api('v2_buyer','POST','/guide/sessions/'+session+'/recommend',{})
     assert api('v2_buyer','GET','/guide/sessions/'+session)['version']==version
    elif action=='send_inquiry':
     inquiry=api('v2_buyer','POST','/guide/inquiries',{'sessionId':session,'goodsId':mapping[step['goods_id']],'field':step['field'],'question':step['text']})['id'];actual=api('v2_buyer','POST','/guide/sessions/'+session+'/recommend',{})
    elif action in ['seller_answer','seller_correct']:
     key=step['goods_id'];gid=mapping[key];seller=seller_for(key);profile=api(seller,'GET','/guide/goods/'+str(gid)+'/facts');was=profile['version']
     if action=='seller_answer':api(seller,'POST','/guide/inquiries/'+inquiry+'/answer',{'version':was,'value':step.get('value'),'unknown':step.get('unknown',False)})
     else:api(seller,'PUT','/guide/goods/'+str(gid)+'/facts',{'version':was,'facts':{step['field']:str(step['value'])}})
     updated=api(seller,'GET','/guide/goods/'+str(gid)+'/facts');assert updated['version']==step['expected_version']
     if not step.get('unknown'):assert api('v2_buyer','GET','/guide/sessions/'+session+'/update-status')['pending']
     actual=api('v2_buyer','POST','/guide/sessions/'+session+'/recommend',{});changed=not step.get('unknown')
     assert len(api('v2_buyer','GET','/guide/sessions/'+session+'/history'))>=1
    else:
     key=step['goods_id'];gid=mapping[key]
     if action in ['off_shelf','on_shelf']:
      api('v2_admin','PUT','/goods/update',{'id':gid,'saleStatus':'下架' if action=='off_shelf' else '上架','status':'通过'})
     elif action=='reserve':
      api('v2_buyer','POST','/orders/add',{'goodsId':gid,'addressId':1001})
      with conn.cursor() as c:c.execute('SELECT id FROM orders WHERE user_id=%s ORDER BY id DESC LIMIT 1',(1001,));active_order=c.fetchone()[0]
     elif action=='cancel_order':api('v2_buyer','PUT','/orders/update',{'id':active_order,'status':'已取消'})
     elif action=='sold':
      api('v2_buyer','POST','/orders/add',{'goodsId':gid,'addressId':1001})
      with conn.cursor() as c:c.execute('SELECT id FROM orders WHERE user_id=%s ORDER BY id DESC LIMIT 1',(1001,));oid=c.fetchone()[0]
      pay=api('v2_buyer','POST','/orders/'+str(oid)+'/pay',{});api('v2_buyer','POST','/orders/'+str(oid)+'/pay/confirm',{'paymentToken':pay['paymentToken'],'outcome':'SUCCESS','paymentMethod':'WECHAT'})
     assert api('v2_buyer','GET','/guide/sessions/'+session+'/update-status')['pending'];actual=api('v2_buyer','POST','/guide/sessions/'+session+'/recommend',{});changed=True
    count=compare(actual,expected['result'],strict_order=not changed)
    record['steps'].append({'step':step['step'],'action':action,'passed':True,'candidates':count,'elapsed_ms':round((time.perf_counter()-start)*1000,2),'order_assertion':'完整顺序（同分项采用实际商品更新时间）' if changed else '完整顺序'})
   record['passed']=True
  except Exception as e:record['error']=str(e)[:1300]
  results.append(record);print(case['id'],record['passed'],record.get('error',''),flush=True)
 # 类别扩展用例通过真实确认接口；字段被平铺到统一facts中。
 ext_answers={x['case_id']:x for x in read('private/类别属性预期答案.json')}
 for case in read('类别属性专项用例.json'):
  rec={'case_id':case['id'],'family':'类别属性','passed':False}
  try:
   reset_scope(case['candidate_scope']);sid=api('v2_buyer','POST','/guide/sessions',{'text':case['id']})['id'];field=case['field'].split('.')[-1]
   actual=api('v2_buyer','POST','/guide/sessions/'+sid+'/confirm',{'version':0,'demand':{'category':case['category'],'criteria':[{'field':field,'op':case['op'],'value':str(case['value']),'required':True,'weight':1}]}})
   ids={reverse[x['product']['id']] for x in actual['candidates']};expected=ext_answers[case['id']];assert ids==set(expected['candidate_ids'])
   for p in actual['candidates']:
    key=reverse[p['product']['id']];assert set(p['missingFields'])=={x.split('.')[-1] for x in expected['missing_fields'].get(key,[])}
   rec['passed']=True
  except Exception as e:rec['error']=str(e)[:1000]
  results.append(rec)
 reset_scope(list(byid))
 report={'run_id':cfg['run_id'],'database':cfg['database'],'cases':len(results),'passed':sum(r['passed'] for r in results),'failed':sum(not r['passed'] for r in results),'details':results,'scope':'真实HTTP+JWT+独立MySQL；结构化需求确认、规则匹配、卖家答复、类别字段、订单状态；未调用真实模型理解需求'}
 (data/'测试运行/接口验收结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8');print('RESULT',report['passed'],report['failed'],flush=True)

if __name__=='__main__':run_acceptance()
