package com.example.admin;
import com.example.service.PaymentGateway;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:admin_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
 "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:test-schema.sql,classpath:admin-test-schema.sql",
 "mybatis.configuration.log-impl=org.apache.ibatis.logging.nologging.NoLoggingImpl",
 "mybatis.mapper-locations=classpath:mapper/*.xml","mybatis.configuration.map-underscore-to-camel-case=true",
 "guide.model.url=","guide.model.key=","guide.model.name=","logging.level.root=WARN"})
class AdminOperationsTest {
 @Autowired TestRestTemplate http;@Autowired JdbcTemplate db;@Autowired ObjectMapper json;
 @MockBean PaymentGateway payment;
 Map<Integer,String> tokens=new HashMap<>();
 @BeforeEach void seed(){
  db.update("delete from app_account_role");db.update("delete from app_account_status");db.update("delete from app_role where builtin=0");
  for(String t:Arrays.asList("admin_review_log","admin_operation_log","guide_call_log","trade_reservation","goods_profile","goods","posts","help","feedback","orders","address","comment","category","circles","admin","user"))db.update("delete from "+t);
  db.update("insert into admin(id,username,password,name,role) values(1,'administrator','unit-password','管理员','ADMIN')");
  db.update("insert into app_account_role(account_type,account_id,role_id) select 'ADMIN',1,id from app_role where code='SUPER_ADMIN'");
  for(int id=1;id<=2;id++)db.update("insert into user(id,username,password,name,role) values(?,?,?,?,?)",id,"person"+id,"unit-password","成员"+id,"USER");
  db.update("insert into goods(id,name,price,category,user_id,status,sale_status,archived) values(100,'学习电脑',2200,'电脑与配件',2,'待审核','上架',0)");
  db.update("insert into goods(id,name,price,category,user_id,status,sale_status,archived) values(101,'阅读图书',60,'图书与学习用品',2,'通过','上架',0)");
  db.update("insert into posts(id,title,content,user_id,status) values(200,'学习交流','正文',2,'待审核')");
  db.update("insert into help(id,title,content,user_id,status) values(300,'求购图书','预算60元',2,'待审核')");
  for(int i=0;i<3;i++){JsonNode login=call(-1,"POST","/login","{\"username\":\""+(i==0?"administrator":"person"+i)+"\",\"password\":\"unit-password\",\"role\":\""+(i==0?"ADMIN":"USER")+"\"}");ok(login);tokens.put(i,login.at("/data/token").asText());}
 }
 JsonNode call(int actor,String method,String path,String data){HttpHeaders h=new HttpHeaders();h.setContentType(MediaType.APPLICATION_JSON);if(actor>=0)h.set("token",tokens.get(actor));String result=http.exchange(path,HttpMethod.valueOf(method),new HttpEntity<>(data,h),String.class).getBody();try{return json.readTree(result);}catch(Exception e){throw new AssertionError(result,e);}}
 void ok(JsonNode r){assertEquals("200",r.path("code").asText(),r.toString());}
 @Test void filtersAndCountsUseDatabaseAndRequireAdmin(){
  assertEquals("403",call(1,"GET","/admin/ops/overview",null).path("code").asText());
  JsonNode r=call(0,"GET","/admin/ops/resources/goods?status=待审核&category=电脑与配件&pageSize=1",null);ok(r);assertEquals(1,r.at("/data/total").asInt());assertEquals(100,r.at("/data/list/0/id").asInt());
  ok(call(0,"GET","/admin/ops/overview",null));assertEquals("400",call(0,"GET","/admin/ops/resources/user",null).path("code").asText());
 }
 @Test void reviewsHaveReasonsHistoryAndOptimisticConcurrency(){
  String path="/admin/ops/resources/goods/100/review";
  assertEquals("400",call(0,"POST",path,"{\"expectedStatus\":\"待审核\",\"decision\":\"拒绝\"}").path("code").asText());
  ok(call(0,"POST",path,"{\"expectedStatus\":\"待审核\",\"decision\":\"拒绝\",\"reason\":\"请补充清晰照片\",\"price\":1}"));
  assertEquals(2200,db.queryForObject("select price from goods where id=100",Integer.class));
  assertEquals("409",call(0,"POST",path,"{\"expectedStatus\":\"待审核\",\"decision\":\"通过\"}").path("code").asText());
  ok(call(0,"POST",path,"{\"expectedStatus\":\"拒绝\",\"decision\":\"通过\"}"));
  JsonNode history=call(2,"GET","/reviews/goods/100",null);ok(history);assertEquals(2,history.path("data").size());assertEquals("请补充清晰照片",history.at("/data/1/reason").asText());
  assertEquals("403",call(1,"GET","/reviews/goods/100",null).path("code").asText());
  assertEquals(1,db.queryForObject("select count(*) from admin_operation_log where result_code='409'",Integer.class));
 }
 @Test void activeTradeBlocksReviewAndOldUpdateCannotBypassAudit(){
  db.update("insert into trade_reservation(goods_id,order_no,created_at) values(100,'trade','2026-11-28')");
  assertEquals("409",call(0,"POST","/admin/ops/resources/goods/100/review","{\"expectedStatus\":\"待审核\",\"decision\":\"通过\"}").path("code").asText());
  assertEquals("400",call(0,"PUT","/goods/update","{\"id\":100,\"status\":\"通过\"}").path("code").asText());
  assertEquals(0,db.queryForObject("select count(*) from admin_review_log",Integer.class));
 }
 @Test void postsAndWantedRespectOwnershipAndReview(){
  assertEquals("403",call(1,"PUT","/posts/update","{\"id\":200,\"title\":\"篡改\"}").path("code").asText());
  assertEquals("403",call(1,"DELETE","/help/delete/300",null).path("code").asText());
  assertEquals("403",call(1,"GET","/posts/selectById/200",null).path("code").asText());
  ok(call(0,"POST","/admin/ops/resources/posts/200/review","{\"expectedStatus\":\"待审核\",\"decision\":\"通过\"}"));
  ok(call(1,"GET","/posts/selectById/200",null));
  ok(call(2,"PUT","/posts/update","{\"id\":200,\"title\":\"更新内容\",\"userId\":1}"));
  assertEquals(2,db.queryForObject("select user_id from posts where id=200",Integer.class));assertEquals("待审核",db.queryForObject("select status from posts where id=200",String.class));
 }
 @Test void monitoringReturnsOnlyOperationalFields(){
  db.update("insert into guide_call_log(operation,status,error_code,elapsed_ms,created_at) values('DRAFT','FAILED','HTTP_429',200,'2026-11-28')");
  JsonNode r=call(0,"GET","/admin/ops/monitor/model?status=FAILED",null);ok(r);assertEquals(1,r.at("/data/total").asInt());assertFalse(r.at("/data/list/0").has("key"));
  ok(call(0,"GET","/admin/ops/monitor/inquiries",null));ok(call(0,"GET","/admin/ops/monitor/operations",null));
 }

 @Test void feedbackFiltersAndRepliesRequireAdmin(){
  db.update("insert into feedback(id,title,content,user_id) values(1,'图片显示','图片打不开',1)");
  JsonNode pending=call(0,"GET","/admin/ops/feedback?status=pending",null);ok(pending);assertEquals(1,pending.at("/data/total").asInt());
  assertEquals("400",call(0,"PUT","/feedback/update","{\"id\":1,\"reply\":\" \"}").path("code").asText());
  assertEquals("403",call(1,"PUT","/feedback/update","{\"id\":1,\"reply\":\"冒充回复\"}").path("code").asText());
  ok(call(0,"PUT","/feedback/update","{\"id\":1,\"reply\":\"已检查图片地址，请刷新重试\"}"));
  assertEquals(0,call(0,"GET","/admin/ops/feedback?status=pending",null).at("/data/total").asInt());
  assertEquals(1,call(0,"GET","/admin/ops/feedback?status=replied",null).at("/data/total").asInt());
 }
 @Test void protectsReferencedRecordsAndCurrentAdministrator(){
  db.update("insert into category(id,name) values(1,'电脑与配件')");
  assertEquals("409",call(0,"DELETE","/category/delete/1",null).path("code").asText());
  assertEquals("409",call(0,"DELETE","/user/delete/2",null).path("code").asText());
  assertEquals("409",call(0,"DELETE","/admin/delete/1",null).path("code").asText());
 }
 @Test void administratorCanInspectPaymentsWithoutTakingBuyerActions(){
  db.update("insert into orders(id,order_no,goods_name,total,user_id,sale_id,status) values(1,'order-read','学习电脑',2200,1,2,'待发货')");
  ok(call(0,"GET","/orders/1/payment-records",null));
  assertEquals("403",call(0,"POST","/orders/1/pay","{}").path("code").asText());
  assertEquals("待发货",db.queryForObject("select status from orders where id=1",String.class));
 }
 @Test void commentsKeepAuthorAndPreventDeletingOthers(){
  ok(call(1,"POST","/comment/add","{\"content\":\"请问有电源吗\",\"userId\":2,\"fid\":101,\"module\":\"goods\"}"));
  int id=db.queryForObject("select id from comment limit 1",Integer.class);assertEquals(1,db.queryForObject("select user_id from comment where id=?",Integer.class,id));
  assertEquals("403",call(2,"DELETE","/comment/delete/"+id,null).path("code").asText());
  ok(call(1,"PUT","/comment/update","{\"id\":"+id+",\"content\":\"电源是否附带\",\"userId\":2}"));
  assertEquals(1,db.queryForObject("select user_id from comment where id=?",Integer.class,id));
 }

 @Test void addressValidationAndOwnershipMatchFrontForm(){
  assertEquals("400",call(1,"POST","/address/add","{\"name\":\"林晓\"}").path("code").asText());
  ok(call(1,"POST","/address/add","{\"name\":\"林晓\",\"address\":\"深圳市南山区科苑路18号\",\"phone\":\"13000000000\",\"userId\":2}"));
  int id=db.queryForObject("select max(id) from address where user_id=1",Integer.class);
  assertEquals("403",call(2,"PUT","/address/update","{\"id\":"+id+",\"name\":\"其他人\",\"address\":\"其他地址\",\"phone\":\"13000000000\"}").path("code").asText());
 }
 @Test void feedbackSubmissionUsesCurrentAuthorAndChecksContent(){
  assertEquals("400",call(1,"POST","/feedback/add","{\"title\":\"图片问题\"}").path("code").asText());
  ok(call(1,"POST","/feedback/add","{\"title\":\"图片问题\",\"content\":\"请协助检查图片\",\"phone\":\"13000000000\",\"userId\":2,\"reply\":\"伪造回复\"}"));
  assertEquals(1,db.queryForObject("select user_id from feedback limit 1",Integer.class));assertNull(db.queryForObject("select reply from feedback limit 1",String.class));
 }

 @Test void defaultAddressesAreOwnedAndRemainUnique(){
  ok(call(1,"POST","/address/add","{\"name\":\"林晓\",\"phone\":\"13900000001\",\"address\":\"广东省深圳市南山区学府路18号\"}"));
  int first=call(1,"GET","/address/selectAll",null).at("/data/0/id").asInt();
  assertEquals(1,call(1,"GET","/address/selectAll",null).at("/data/0/isDefault").asInt());
  ok(call(1,"POST","/address/add","{\"name\":\"林晓\",\"phone\":\"13900000001\",\"address\":\"广东省深圳市南山区学府路20号\"}"));
  int second=db.queryForObject("select max(id) from address",Integer.class);
  assertEquals("403",call(2,"PUT","/address/"+second+"/default",null).path("code").asText());
  ok(call(1,"PUT","/address/"+second+"/default",null));
  assertEquals(second,call(1,"GET","/address/selectAll",null).at("/data/0/id").asInt());
  assertEquals(1,db.queryForObject("select count(*) from address where user_id=1 and is_default=1",Integer.class));
  ok(call(1,"DELETE","/address/delete/"+second,null));
  assertEquals(first,call(1,"GET","/address/selectAll",null).at("/data/0/id").asInt());
  assertEquals(1,db.queryForObject("select is_default from address where id=?",Integer.class,first));
 }
 @Test void rolesEnforceBackendPermissionsAndCannotBeBypassed(){
  assertEquals("403",call(1,"GET","/admin/access/roles",null).path("code").asText());
  ok(call(0,"POST","/admin/access/roles","{\"name\":\"商品审核员\",\"permissions\":[\"goods\"]}"));
  int role=db.queryForObject("select id from app_role where name='商品审核员'",Integer.class);
  db.update("insert into admin(id,username,password,name,role) values(2,'reviewer','unit-password','审核员','ADMIN')");
  ok(call(0,"PUT","/admin/access/accounts","{\"accountType\":\"ADMIN\",\"id\":2,\"enabled\":true,\"roleIds\":["+role+"]}"));
  JsonNode login=call(-1,"POST","/login","{\"username\":\"reviewer\",\"password\":\"unit-password\",\"role\":\"ADMIN\"}");ok(login);tokens.put(3,login.at("/data/token").asText());
  ok(call(3,"GET","/admin/ops/resources/goods",null));
  assertEquals("403",call(3,"GET","/user/selectAll",null).path("code").asText());
  assertEquals("403",call(3,"GET","/admin/access/roles",null).path("code").asText());
  assertEquals("403",call(3,"PUT","/admin/update","{\"id\":1,\"name\":\"篡改\"}").path("code").asText());
  assertEquals("409",call(0,"DELETE","/admin/access/roles/"+role,null).path("code").asText());
  assertEquals("400",call(0,"POST","/admin/access/roles","{\"name\":\"无效\",\"permissions\":[\"*\"]}").path("code").asText());
 }
 @Test void disabledAccountsRejectLoginAndExistingToken(){
  ok(call(0,"PUT","/admin/access/accounts","{\"accountType\":\"USER\",\"id\":1,\"enabled\":false,\"roleIds\":[]}"));
  assertEquals("403",call(1,"GET","/address/selectAll",null).path("code").asText());
  assertEquals("403",call(-1,"POST","/login","{\"username\":\"person1\",\"password\":\"unit-password\",\"role\":\"USER\"}").path("code").asText());
  assertEquals("409",call(0,"PUT","/admin/access/accounts","{\"accountType\":\"ADMIN\",\"id\":1,\"enabled\":false}").path("code").asText());
 }
 @Test void anonymousFileWritesAreRejected(){
  assertNotEquals("200",call(-1,"DELETE","/files/unowned.png",null).path("code").asText());
  assertEquals("403",call(1,"DELETE","/files/unowned.png",null).path("code").asText());
 }


 @Test void passwordMigrationAndPasswordChangesKeepTheVerifiedIdentity(){
  String stored=db.queryForObject("select password from user where id=1",String.class);
  assertTrue(com.example.utils.Passwords.encoded(stored));assertTrue(com.example.utils.Passwords.matches("unit-password",stored));
  String other=db.queryForObject("select password from user where id=2",String.class);
  ok(call(1,"PUT","/updatePassword","{\"username\":\"person2\",\"role\":\"ADMIN\",\"password\":\"unit-password\",\"newPassword\":\"NewSecure@2026\"}"));
  assertEquals(other,db.queryForObject("select password from user where id=2",String.class));
  assertEquals("401",call(1,"GET","/address/selectAll",null).path("code").asText());
  ok(call(-1,"POST","/login","{\"username\":\"person1\",\"password\":\"NewSecure@2026\",\"role\":\"USER\"}"));
 }
 @Test void postsStripUnsafeHtmlOnWriteAndOldContentOnRead(){
  ok(call(2,"PUT","/posts/update","{\"id\":200,\"title\":\"更新内容\",\"content\":\"<p><strong>说明</strong></p><img src='/files/image.png' onerror='alert(1)'><script>alert(2)</script>\"}"));
  String stored=db.queryForObject("select content from posts where id=200",String.class);assertFalse(stored.contains("onerror"));assertFalse(stored.contains("<script"));assertTrue(stored.contains("<strong>"));
  db.update("update posts set content='<img src=x onerror=alert(1)>' where id=200");
  JsonNode read=call(2,"GET","/posts/selectById/200",null);ok(read);assertFalse(read.at("/data/content").asText().contains("onerror"));
 }
}
