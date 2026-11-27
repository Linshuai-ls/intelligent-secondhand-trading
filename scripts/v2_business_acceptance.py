import v2_api_acceptance as t
import json,time,pathlib,concurrent.futures
api=t.api;cur=t.conn.cursor();rows=[];data=t.data

def scalar(sql,args=()):cur.execute(sql,args);return cur.fetchone()[0]
def prepare(index):
 key=t.products[index]['id'];t.reset_scope([key]);return key,t.mapping[key]
def checkout(gid,user='v2_buyer',**extras):
 api(user,'POST','/orders/add',{'goodsId':gid,'addressId':1001 if user=='v2_buyer' else 1002,**extras});return scalar('SELECT MAX(id) FROM orders WHERE user_id=%s',(1001 if user=='v2_buyer' else 1002,))
def intent(oid):return api('v2_buyer','POST','/orders/'+str(oid)+'/pay',{})['paymentToken']
def finish(oid,token,outcome='SUCCESS',method='ALIPAY'):
 return api('v2_buyer','POST','/orders/'+str(oid)+'/pay/confirm',{'paymentToken':token,'outcome':outcome,'paymentMethod':method})
def paid(gid):oid=checkout(gid);token=intent(oid);finish(oid,token);return oid,token
def inquiry(key,gid):
 sid=api('v2_buyer','POST','/guide/sessions',{'text':'业务测试'})['id'];api('v2_buyer','POST','/guide/sessions/'+sid+'/confirm',{'version':0,'demand':{'criteria':[{'field':'usageMonths','op':'LTE','value':'12','required':True,'weight':1}]}})
 body={'sessionId':sid,'goodsId':gid,'field':'usageMonths','question':'请确认使用月数'};return sid,body,api('v2_buyer','POST','/guide/inquiries',body)['id']
for spec in t.read('business_cases.json'):
 index=int(spec['id'].split('-')[1]);
 if len(t.sys.argv)>1 and index not in [int(x) for x in t.sys.argv[1:]]:continue
 record={'id':spec['id'],'name':spec['name'],'status':'未执行'}
 try:
  key,gid=prepare(index);seller=t.seller_for(key)
  if index==1:
   sid=api('v2_buyer','POST','/guide/sessions',{'text':'私有会话'})['id'];api('v2_other','GET','/guide/sessions/'+sid,code='403')
  elif index==2:
   sid,body,iid=inquiry(key,gid);profile=api(seller,'GET','/guide/goods/'+str(gid)+'/facts');api('v2_other','POST','/guide/inquiries/'+iid+'/answer',{'version':profile['version'],'value':'6'},'403');assert api(seller,'GET','/guide/goods/'+str(gid)+'/facts')==profile
  elif index==3:api('v2_other','PUT','/address/update',{'id':1001,'address':'越权修改'},'403')
  elif index==4:
   api('v2_buyer','POST','/collect/add',{'fid':gid,'module':'goods'});cid=scalar('SELECT MAX(id) FROM collect WHERE user_id=1001');
   if cid is None:
    api('v2_buyer','POST','/collect/add',{'fid':gid,'module':'goods'});cid=scalar('SELECT MAX(id) FROM collect WHERE user_id=1001')
   api('v2_other','DELETE','/collect/delete/'+str(cid),code='403');assert scalar('SELECT COUNT(*) FROM collect WHERE id=%s',(cid,))==1
  elif index==5:api('v2_buyer','POST','/category/add',{'name':'越权分类'},'403')
  elif index==6:
   api('v2_buyer','POST','/feedback/add',{'title':'测试反馈','content':'仅本人和管理员可见','phone':'13000000000'});fid=scalar('SELECT MAX(id) FROM feedback');api('v2_other','GET','/feedback/selectById/'+str(fid),code='403')
  elif index==7:
   def attempt(user):
    try:checkout(gid,user);return True
    except AssertionError:return False
   with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:r=list(pool.map(attempt,['v2_buyer','v2_other']))
   assert sum(r)==1 and scalar('SELECT COUNT(*) FROM trade_reservation WHERE goods_id=%s',(gid,))==1
  elif index==8:
   oid=checkout(gid,total=.01,saleId=1002);assert float(scalar('SELECT total FROM orders WHERE id=%s',(oid,)))==t.byid[key]['price']
  elif index==9:
   oid=checkout(gid);api('v2_buyer','PUT','/orders/update',{'id':oid,'status':'已取消'});checkout(gid,'v2_other')
  elif index==10:
   oid=checkout(gid);cur.execute("UPDATE orders SET time='2020-01-01 00:00:00' WHERE id=%s",(oid,));api('v2_buyer','POST','/orders/'+str(oid)+'/pay',{},'409')
   deadline=time.time()+75
   while scalar('SELECT COUNT(*) FROM trade_reservation WHERE goods_id=%s',(gid,)) and time.time()<deadline:time.sleep(1)
   assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='已取消';checkout(gid,'v2_other')
  elif index==11:
   oid,token=paid(gid);api(seller,'PUT','/orders/update',{'id':oid,'status':'待收货'});api('v2_buyer','PUT','/orders/update',{'id':oid,'status':'已完成'});assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='已完成';assert scalar('SELECT COUNT(*) FROM local_payment WHERE order_id=%s',(oid,))==1
  elif index==12:
   oid=checkout(gid);finish(oid,intent(oid),'FAILED');assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='待支付';finish(oid,intent(oid));assert scalar('SELECT COUNT(*) FROM local_payment WHERE order_id=%s',(oid,))==1
  elif index==13:
   oid=checkout(gid);finish(oid,intent(oid),'CANCELLED');assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='待支付';intent(oid)
  elif index==14:
   oid=checkout(gid);token=intent(oid)
   with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:list(pool.map(lambda _:finish(oid,token),range(2)))
   assert scalar('SELECT COUNT(*) FROM local_payment WHERE order_id=%s',(oid,))==1
  elif index==15:
   oid=checkout(gid);token=intent(oid);finish(oid,token,method='WECHAT');finish(oid,token,method='ALIPAY');assert scalar('SELECT payment_method FROM local_payment WHERE order_id=%s',(oid,))=='WECHAT'
  elif index in [16,17,18]:
   oid,token=paid(gid);api('v2_buyer','POST','/orders/'+str(oid)+'/refund/request',{'reason':'测试申请'})
   decision={'approved':index!=17,'decision':'测试已协商' if index!=17 else '测试拒绝原因'};api(seller,'POST','/orders/'+str(oid)+'/refund/decision',decision)
   if index==17:assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='待发货'
   else:
    assert scalar('SELECT status FROM orders WHERE id=%s',(oid,))=='已退款'
    if index==18:api(seller,'POST','/orders/'+str(oid)+'/refund/decision',decision)
    assert scalar('SELECT COUNT(*) FROM trade_refund WHERE order_no=%s',(scalar('SELECT order_no FROM orders WHERE id=%s',(oid,)),))==1
  elif index in [19,20]:
   record['status']='待故障注入';record['reason']='需要本机模型替身模拟超时及错误JSON；未调用外部模型';rows.append(record);continue
  elif index==21:
   p=api(seller,'GET','/guide/goods/'+str(gid)+'/facts');api(seller,'PUT','/guide/goods/'+str(gid)+'/facts',{'version':p['version'],'facts':{'usageMonths':'6'}});api(seller,'PUT','/guide/goods/'+str(gid)+'/facts',{'version':p['version'],'facts':{'usageMonths':'12'}},'409')
  elif index==22:
   sid,body,iid=inquiry(key,gid);assert api('v2_buyer','POST','/guide/inquiries',body)['id']==iid
  elif index==23:
   p=api('v2_buyer','GET','/guide/goods/'+str(gid)+'/facts');api('v2_buyer','PUT','/guide/goods/'+str(gid)+'/facts',{'version':p['version'],'facts':{'usageMonths':'6'}},'403')
  elif index==24:
   record['status']='条件未满足';record['reason']='当前范围不配置外部商户和真实收退款；外部通知已有单元测试，未计入本轮MySQL验收';rows.append(record);continue
  record['status']='通过'
 except Exception as e:record['status']='失败';record['error']=str(e)[:1000]
 rows.append(record);print(record['id'],record['status'],record.get('error',''),flush=True)
t.reset_scope(list(t.byid))
if len(t.sys.argv)>1 and (data/'测试运行/业务验收结果.json').exists():
 prior=json.loads((data/'测试运行/业务验收结果.json').read_text(encoding='utf-8'))['results'];merged={r['id']:r for r in prior};merged.update({r['id']:r for r in rows});rows=list(merged.values())
summary={'results':rows,'passed':sum(r['status']=='通过' for r in rows),'failed':sum(r['status']=='失败' for r in rows),'pending':sum(r['status'] not in ['通过','失败'] for r in rows),'scope':'HTTP+JWT+独立MySQL；不发起真实资金交易'}
(data/'测试运行/业务验收结果.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf-8');print('BUSINESS_RESULT',summary['passed'],summary['failed'],summary['pending'],flush=True)
