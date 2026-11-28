"""在临时本机模型替身及9092进程上注入故障；不访问真实模型。"""
import v2_api_acceptance as t
import json,pathlib,urllib.request,urllib.error,time,threading,subprocess,http.server,os
folder=pathlib.Path(t.cfg['folder']);mode=['invalid'];stop=threading.Event()
class Handler(http.server.BaseHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_POST(self):
  self.rfile.read(int(self.headers.get('Content-Length','0')))
  if mode[0]=='timeout':time.sleep(24)
  content='not-json'
  if mode[0]=='field':content=json.dumps({'reply':'非法字段','draft':{'criteria':[{'field':'SQL','value':'select'}]}})
  if mode[0]=='valid':content=json.dumps({'reply':'请确认预算','draft':{'maxPrice':100,'criteria':[]}})
  raw=json.dumps({'choices':[{'finish_reason':'stop','message':{'content':content}}]}).encode()
  try:self.send_response(200);self.send_header('Content-Type','application/json');self.end_headers();self.wfile.write(raw)
  except (BrokenPipeError,ConnectionResetError,ConnectionAbortedError):pass
server=http.server.ThreadingHTTPServer(('127.0.0.1',19091),Handler);server.daemon_threads=True;threading.Thread(target=server.serve_forever,daemon=True).start()
props=(folder/'application.properties').read_text(encoding='utf-8')+'\nserver.port=9092\nguide.model.url=http://127.0.0.1:19091/chat/completions\nguide.model.key=test-fixture-only\nguide.model.name=test-fixture\n';(folder/'fault.properties').write_text(props,encoding='utf-8')
deps=pathlib.Path(r'C:/Users/lishu/.codex/visualizations/2026/11/20/01a1f7a5-888f-7d73-8c9c-a41f5a91f84d/implementation-tools/test-classpath.txt').read_text().strip();cp=str(t.repo/'springboot/target/classes')+';'+deps
log=(folder/'fault-backend.log').open('w',encoding='utf-8');proc=subprocess.Popen([t.cfg['java'],'-Dfile.encoding=UTF-8','-cp',cp,'com.example.SpringbootApplication','--spring.config.location=file:'+(folder/'fault.properties').as_posix()],cwd=folder,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
token=None

def request(method,path,body=None,code='200'):
 headers={'Content-Type':'application/json'}
 if token:headers['token']=token
 req=urllib.request.Request('http://127.0.0.1:9092'+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
 try:
  with urllib.request.urlopen(req,timeout=30) as r:d=json.load(r)
 except urllib.error.HTTPError as e:d=json.load(e)
 assert d['code']==code,str(d.get('msg'));return d.get('data')
results=[]
try:
 deadline=time.time()+45
 while True:
  try:token=request('POST','/login',{'username':'v2_buyer','password':t.cfg['login_password'],'role':'USER'})['token'];break
  except Exception:
   if time.time()>deadline:raise
   time.sleep(1)
 sid=request('POST','/guide/sessions',{'text':'模型故障注入'})['id'];request('POST','/guide/sessions/'+sid+'/confirm',{'version':0,'demand':{'maxPrice':100,'criteria':[]}})
 for name in ['invalid','field','timeout']:
  mode[0]=name;start=time.perf_counter();request('POST','/guide/sessions/'+sid+'/draft',{'text':'预算100元'},'502');state=request('GET','/guide/sessions/'+sid);assert state['version']==1 and state['demand']['maxPrice']==100;assert state['modelBudget']['DRAFT']['used']==0
  results.append({'fault':name,'passed':True,'elapsed_ms':round((time.perf_counter()-start)*1000,2),'confirmed_demand_preserved':True,'session_quota_preserved':True});print('FAULT',name,'通过',flush=True)
 mode[0]='valid';draft=request('POST','/guide/sessions/'+sid+'/draft',{'text':'预算100元'});assert draft['draft']['maxPrice']==100;results.append({'fault':'恢复后重试','passed':True})
 (t.data/'测试运行/模型故障注入结果.json').write_text(json.dumps({'results':results,'real_provider_called':False},ensure_ascii=False,indent=2),encoding='utf-8')
except Exception as e:
 (t.data/'测试运行/模型故障注入结果.json').write_text(json.dumps({'results':results,'error':str(e),'real_provider_called':False},ensure_ascii=False,indent=2),encoding='utf-8');raise
finally:
 proc.terminate();proc.wait(timeout=15);log.close();server.shutdown()
