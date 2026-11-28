package com.example.guide;
import com.example.exception.CustomException;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
/** 持久化调用预算，先原子预占再请求模型，重启不会清零会话次数。 */
@Service
public class GuideCallBudget {
 @Resource private JdbcTemplate db;
 public static final int DRAFT_LIMIT=10, QUESTION_LIMIT=6, EXPLAIN_LIMIT=10;
 private int limit(String kind){if("DRAFT".equals(kind))return DRAFT_LIMIT;if("QUESTION".equals(kind))return QUESTION_LIMIT;if("EXPLAIN".equals(kind))return EXPLAIN_LIMIT;throw new IllegalArgumentException("unknown model action");}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void acquire(int user,String session,String kind){
  long now=System.currentTimeMillis();
  // 固定加锁顺序，跨会话仍共享用户的限额。
  take("DAY:"+user+":"+Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Shanghai")).toLocalDate(),100,"今日模型调用已达上限，请明天再试或手动编辑条件");
  take("MIN:"+user+":"+(now/60000),20,"操作过于频繁，请稍后重试");
  take("SESSION:"+session+":"+kind,limit(kind),"本会话模型调用次数已达上限，可继续手动编辑条件或查看已有结果");
 }
 private void take(String key,int max,String message){
  db.update("insert ignore into guide_model_budget(budget_key,used) values(?,0)",key);
  Integer used=db.queryForObject("select used from guide_model_budget where budget_key=? for update",Integer.class,key);
  if(used>=max)throw new CustomException("429",message);
  db.update("update guide_model_budget set used=used+1 where budget_key=?",key);
 }
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void releaseSession(String session,String kind){
  db.update("update guide_model_budget set used=case when used>0 then used-1 else 0 end where budget_key=?","SESSION:"+session+":"+kind);
 }
 public Map<String,Object> status(String session){
  Map<String,Object> out=new LinkedHashMap<>();
  for(String kind:Arrays.asList("DRAFT","QUESTION","EXPLAIN")){
   List<Integer> rows=db.queryForList("select used from guide_model_budget where budget_key=?",Integer.class,"SESSION:"+session+":"+kind);
   int used=rows.isEmpty()?0:rows.get(0);Map<String,Integer> item=new LinkedHashMap<>();item.put("used",used);item.put("limit",limit(kind));item.put("remaining",Math.max(0,limit(kind)-used));out.put(kind,item);
  }
  return out;
 }
}
