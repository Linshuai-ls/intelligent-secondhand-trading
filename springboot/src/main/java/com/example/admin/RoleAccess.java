package com.example.admin;

import com.example.entity.Account;
import com.example.exception.CustomException;
import com.example.guide.Access;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.*;

@Service
public class RoleAccess {
 @Resource private JdbcTemplate db;
 public static final Map<String,String> CATALOG=new LinkedHashMap<>();
 static {CATALOG.put("overview","工作台");CATALOG.put("goods","商品与分类");CATALOG.put("orders","订单与支付");CATALOG.put("content","帖子、求购与评论");CATALOG.put("notice","公告");CATALOG.put("feedback","反馈");CATALOG.put("users","用户与收货信息");CATALOG.put("monitor","运行日志与信息补全");CATALOG.put("security","角色权限与账号状态");}
 public void enabled(Account a) {
  if(db.queryForObject("select count(*) from app_account_status where account_type=? and account_id=? and enabled=0",Integer.class,a.getRole(),a.getId())>0)
   throw new CustomException("403","该账号已停用，请联系管理员");
 }
 public Set<String> permissions(Account a) {
  Set<String> result=new LinkedHashSet<>();
  for(String text:db.queryForList("select r.permissions from app_role r join app_account_role ar on ar.role_id=r.id where ar.account_type=? and ar.account_id=?",String.class,a.getRole(),a.getId()))
   if(text!=null&&!text.isEmpty())result.addAll(Arrays.asList(text.split(",")));
  if(result.isEmpty() && "ADMIN".equals(a.getRole()) && Objects.equals(a.getId(),db.queryForObject("select min(id) from admin",Integer.class)) && db.queryForObject("select count(*) from app_account_role ar join app_role r on r.id=ar.role_id where r.code='SUPER_ADMIN'",Integer.class)==0)result.add("*");
  return result;
 }
 public void require(String permission) {
  Access.admin();Set<String> p=permissions(Access.account());
  if(!p.contains("*")&&!p.contains(permission))throw new CustomException("403","没有此功能的管理权限");
 }
 public void check(Account a,String path) {
  enabled(a);if(!"ADMIN".equals(a.getRole()))return;
  String module=null;
  if(path.startsWith("/admin/access/")&&!path.equals("/admin/access/me"))module="security";
  else if(path.startsWith("/admin/ops/overview"))module="overview";
  else if(path.startsWith("/admin/ops/monitor")||path.startsWith("/guide/inquiries"))module="monitor";
  else if(path.startsWith("/admin/ops/resources/")){String type=path.split("/")[4];module="goods".equals(type)?"goods":"content";}
  else if(path.startsWith("/admin/ops/feedback"))module="feedback";
  else if(path.startsWith("/reviews/"))module=path.startsWith("/reviews/goods/")?"goods":"content";
  else if(path.startsWith("/goods/")||path.startsWith("/category/"))module="goods";
  else if(path.startsWith("/orders/"))module="orders";
  else if(path.startsWith("/posts/")||path.startsWith("/help/")||path.startsWith("/circles/")||path.startsWith("/comment/"))module="content";
  else if(path.startsWith("/notice/"))module="notice";
  else if(path.startsWith("/feedback/"))module="feedback";
  else if(path.startsWith("/address/")||path.startsWith("/user/"))module="users";
  else if(path.startsWith("/admin/")&&!path.equals("/admin/access/me")) {
   // 修改自己的姓名、头像由个人资料接口处理；管理员账号增删改属于权限管理。
   if(!path.equals("/admin/update"))module="security";
  }
  if(module!=null){Set<String> p=permissions(a);if(!p.contains("*")&&!p.contains(module))throw new CustomException("403","没有此功能的管理权限");}
 }
 public Map<String,Object> me(){Map<String,Object> r=new LinkedHashMap<>();r.put("permissions",permissions(Access.account()));r.put("catalog",CATALOG);return r;}
 public List<Map<String,Object>> roles(){require("security");return db.queryForList("select * from app_role order by builtin desc,id");}
 @Transactional public void save(Map<String,Object> body) {
  require("security");String name=String.valueOf(body.getOrDefault("name","")).trim();
  if(name.isEmpty()||name.length()>60)throw new CustomException("400","请填写1至60字角色名称");
  Object values=body.get("permissions");if(!(values instanceof List))throw new CustomException("400","请选择权限");
  Set<String> items=new LinkedHashSet<>();for(Object value:(List<?>)values){String p=String.valueOf(value);if(!CATALOG.containsKey(p))throw new CustomException("400","权限项无效");items.add(p);}
  String permissions=String.join(",",items);
  if(body.get("id")==null){String code="CUSTOM_"+UUID.randomUUID().toString().replace("-","");db.update("insert into app_role(code,name,permissions,builtin) values(?,?,?,0)",code,name,permissions);}
  else {int id=number(body.get("id"));if(db.queryForObject("select count(*) from app_role where id=? and builtin=0",Integer.class,id)==0)throw new CustomException("409","内置角色不可修改");db.update("update app_role set name=?,permissions=? where id=?",name,permissions,id);}
 }
 @Transactional public void delete(int id){require("security");if(db.queryForObject("select count(*) from app_account_role where role_id=?",Integer.class,id)>0)throw new CustomException("409","角色已分配给账号，请先调整账号角色");if(db.update("delete from app_role where id=? and builtin=0",id)==0)throw new CustomException("409","内置角色不可删除");}
 public List<Map<String,Object>> accounts(){require("security");List<Map<String,Object>> rows=new ArrayList<>();for(String t:Arrays.asList("admin","user")){String type="admin".equals(t)?"ADMIN":"USER";List<Map<String,Object>> part=db.queryForList("select a.id,a.username,a.name,coalesce(s.enabled,1) as enabled from "+t+" a left join app_account_status s on s.account_type=? and s.account_id=a.id order by a.id",type);for(Map<String,Object> r:part){r.put("accountType",type);r.put("roleIds",db.queryForList("select role_id from app_account_role where account_type=? and account_id=?",Integer.class,type,r.get("id")));}rows.addAll(part);}return rows;}
 @Transactional public void account(Map<String,Object> body){
  require("security");db.queryForList("select id from app_role where code='SUPER_ADMIN' for update");String type=String.valueOf(body.get("accountType"));int id=number(body.get("id"));
  if(!Arrays.asList("ADMIN","USER").contains(type))throw new CustomException("400","账号身份无效");
  if(type.equals(Access.account().getRole())&&id==Access.account().getId())throw new CustomException("409","不能修改当前账号的状态或权限");
  List<?> ids=body.get("roleIds") instanceof List?(List<?>)body.get("roleIds"):Collections.emptyList();Set<Integer> roles=new LinkedHashSet<>();
  for(Object item:ids){int role=number(item);List<Map<String,Object>> found=db.queryForList("select code from app_role where id=?",role);if(found.isEmpty())throw new CustomException("400","角色不存在");boolean member="MEMBER".equals(found.get(0).get("code"));if(("USER".equals(type))!=member)throw new CustomException("400","角色与账号身份不匹配");roles.add(role);}
  // 锁定账号再更新关联，避免同一账号的状态及角色并发覆盖。
  String table="ADMIN".equals(type)?"admin":"user";
  if(db.queryForList("select id from "+table+" where id=? for update",id).isEmpty())throw new CustomException("404","账号不存在");
  Object state=body.get("enabled");if(!(state instanceof Boolean)&&!Integer.valueOf(0).equals(state)&&!Integer.valueOf(1).equals(state))throw new CustomException("400","请指定启用状态");
  if(!(body.get("roleIds") instanceof List))throw new CustomException("400","请指定角色列表");
  int enabled=Boolean.FALSE.equals(body.get("enabled"))||Integer.valueOf(0).equals(body.get("enabled"))?0:1;
  db.update("insert into app_account_status(account_type,account_id,enabled) values(?,?,?) on duplicate key update enabled=values(enabled)",type,id,enabled);
  db.update("delete from app_account_role where account_type=? and account_id=?",type,id);
  for(int role:roles)db.update("insert into app_account_role(account_type,account_id,role_id) values(?,?,?)",type,id,role);
  if(db.queryForObject("select count(*) from app_account_role ar join app_role r on r.id=ar.role_id join admin a on a.id=ar.account_id left join app_account_status s on s.account_type=ar.account_type and s.account_id=ar.account_id where ar.account_type='ADMIN' and r.code='SUPER_ADMIN' and coalesce(s.enabled,1)=1",Integer.class)==0)throw new CustomException("409","至少保留一个启用的系统管理员");
 }
 private int number(Object n){try{return Integer.parseInt(String.valueOf(n));}catch(Exception e){throw new CustomException("400","编号无效");}}
}
