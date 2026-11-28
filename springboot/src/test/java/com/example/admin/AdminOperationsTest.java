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
  for(String t:Arrays.asList("admin_review_log","admin_operation_log","guide_call_log","trade_reservation","goods_profile","goods","posts","help","feedback","orders","admin","user"))db.update("delete from "+t);
  db.update("insert into admin(id,username,password,name,role) values(1,'administrator','unit-password','管理员','ADMIN')");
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
}
