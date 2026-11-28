"""只为独立库内的专用 UI 会话设置用尽额度，不修改业务库。"""
import json,pathlib,pymysql,os
chat=pathlib.Path(__file__).resolve().parents[2]
ptr=json.loads((chat/'开发环境/本地配置/v2测试环境.json').read_text(encoding='utf-8'))
cfg=json.loads(pathlib.Path(ptr['credentials_file']).read_text(encoding='utf-8'))
fixture_path=pathlib.Path(os.environ.get('UI_QUOTA_FIXTURE',str(chat/'测试数据/智能二手交易测试集-v2/测试运行/页面截图/quota-session.json'))).resolve()
assert fixture_path.is_relative_to((chat/'测试数据/智能二手交易测试集-v2/测试运行').resolve())
fixture=json.loads(fixture_path.read_text(encoding='utf-8'))
assert cfg['database'].startswith('secondhand_v2_') and fixture['buyer_id']==3001
with pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['password'],database=cfg['database'],autocommit=True) as conn:
 with conn.cursor() as c:
  c.execute('SELECT buyer_id FROM guide_session WHERE id=%s',(fixture['session_id'],));assert c.fetchone()==(3001,)
  c.execute('INSERT INTO guide_model_budget(budget_key,used) VALUES(%s,10) ON DUPLICATE KEY UPDATE used=10',('SESSION:'+fixture['session_id']+':DRAFT',))
print('UI quota fixture ready')
