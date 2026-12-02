package com.example.guide;

import com.example.service.PaymentGateway;
import com.example.exception.CustomException;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 使用独立内存数据库，经真实 HTTP、JWT、事务与 SQL 验证，不访问用户数据库或支付平台。 */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
 "spring.datasource.url=jdbc:h2:mem:guide_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
 "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
 "spring.sql.init.mode=always", "spring.sql.init.schema-locations=classpath:test-schema.sql",
 "mybatis.configuration.log-impl=org.apache.ibatis.logging.nologging.NoLoggingImpl",
 "mybatis.mapper-locations=classpath:mapper/*.xml", "mybatis.configuration.map-underscore-to-camel-case=true",
 "guide.model.url=", "guide.model.key=", "guide.model.name=", "logging.level.root=WARN"
})
class TradingFlowTest {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired com.example.service.OrdersService ordersService;
    @Autowired GuideCallBudget callBudget;
    @org.springframework.boot.web.server.LocalServerPort int port;
    @MockBean PaymentGateway payment;
    private final Map<Integer,String> tokens=new HashMap<>();
    @BeforeEach void seed() {
        reset(payment); tokens.clear();
        for(String t:Arrays.asList("guide_model_budget","local_refund_event","local_refund_request","local_payment","local_payment_intent","trade_payment_attempt","trade_refund","trade_reservation","guide_message","guide_recommendation","guide_demand_history","supplement_inquiry","guide_session","goods_fact_history","goods_profile","chat_info","chat_group","orders","address","goods","user")) db.update("delete from " + t);
        for(int id=1;id<=3;id++) {
            db.update("insert into user(id,username,password,name,role) values(?,?,?,?,?)",id,"user"+id,"test1234","用户"+id,"USER");
            db.update("insert into address(id,name,address,phone,user_id) values(?,?,?,?,?)",id,"用户"+id,"测试地址","13000000000",id);
        }
        db.update("insert into goods(id,name,price,category,user_id,status,sale_status,date,read_count) values(100,'学习笔记本',2500,'电脑',2,'通过','上架','2026-11-27',0)");
        for(int id=1;id<=3;id++) {
            JsonNode login=call(0,"POST","/login","{\"username\":\"user"+id+"\",\"password\":\"test1234\",\"role\":\"USER\"}");
            ok(login); assertFalse(login.path("data").has("password"));
            String token=login.path("data").path("token").asText();
            assertFalse(token.isEmpty(),login.toString());
            com.example.utils.TokenUtils.verify(token,db.queryForObject("select password from user where id=?",String.class,id));
            assertTrue(com.example.utils.Passwords.matches("test1234",db.queryForObject("select password from user where id=?",String.class,id)));
            tokens.put(id,token);
        }
    }
    private JsonNode call(int user,String method,String url,String body) {
        HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);
        if(user!=0) headers.set("token",tokens.get(user));
        String result=http.exchange(url,HttpMethod.valueOf(method),new HttpEntity<>(body,headers),String.class).getBody();
        try{return json.readTree(result);}catch(Exception e){throw new AssertionError(result,e);}
    }
    private void ok(JsonNode n){assertEquals("200",n.path("code").asText(),n.toString());}
    private String create(){JsonNode r=call(1,"POST","/guide/sessions","{\"text\":\"电脑选购\"}");ok(r);return r.path("data").path("id").asText();}
    private JsonNode checkout(int buyer) {return call(buyer,"POST","/orders/add","{\"goodsId\":100,\"addressId\":"+buyer+",\"total\":0.01,\"saleId\":3}");}
    private int orderId(){return db.queryForObject("select id from orders limit 1",Integer.class);}
    @Test void historyNamesDescribeConfirmedDemandAndSurviveFollowupInstructions() {
        String sid=create();
        JsonNode empty=call(1,"GET","/guide/sessions",null);ok(empty);assertEquals(0,empty.path("data").size());
        ok(call(1,"POST","/guide/sessions/"+sid+"/confirm","{\"version\":0,\"text\":\"想买HP笔记本\",\"demand\":{\"keyword\":\"HP Pavilion x360\",\"maxPrice\":2500}}"));
        JsonNode first=call(1,"GET","/guide/sessions",null);ok(first);assertEquals("HP Pavilion x360 · 预算2500元",first.at("/data/0/title").asText());
        ok(call(1,"POST","/guide/sessions/"+sid+"/confirm","{\"version\":1,\"text\":\"预算改成2000，其他不变\",\"demand\":{\"keyword\":\"HP Pavilion x360\",\"maxPrice\":2000}}"));
        JsonNode updated=call(1,"GET","/guide/sessions",null);ok(updated);assertEquals("HP Pavilion x360 · 预算2000元",updated.at("/data/0/title").asText());
        db.update("update guide_session set title=? where id=?",sid,sid);
        assertEquals("HP Pavilion x360 · 预算2000元",call(1,"GET","/guide/sessions",null).at("/data/0/title").asText());
        assertEquals("HP Pavilion x360 · 预算2000元",call(1,"GET","/guide/sessions/"+sid,null).at("/data/title").asText());
    }
    @Test void removedGoodsRemainStoredButDisappearFromCatalogAndGuide() {
        db.update("update goods set archived=1 where id=100");
        assertEquals(1,db.queryForObject("select count(*) from goods where id=100",Integer.class));
        assertEquals("404",call(1,"GET","/goods/selectById/100",null).path("code").asText());
        assertEquals(0,call(1,"GET","/goods/selectFrontPage",null).path("data").path("total").asInt());
        assertEquals(0,call(2,"GET","/goods/selectPage",null).path("data").path("total").asInt());
        String id=create();JsonNode result=call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":0,\"demand\":{\"maxPrice\":3000,\"criteria\":[]}}");ok(result);assertEquals(0,result.path("data").path("total").asInt());
    }
    @Test void draftSessionsAreHiddenAndConfirmedSessionsHaveReadableTitles() {
        String id=create();
        assertEquals(0,call(1,"GET","/guide/sessions",null).path("data").size());
        ok(call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":0,\"text\":\"软件工程，预算100元\",\"demand\":{\"keyword\":\"软件工程\",\"maxPrice\":100,\"criteria\":[]}}"));
        JsonNode sessions=call(1,"GET","/guide/sessions",null).path("data");assertEquals(1,sessions.size());assertEquals("软件工程 · 预算100元",sessions.get(0).path("title").asText());
        db.update("update guide_session set archived=1 where id=?",id);assertEquals(0,call(1,"GET","/guide/sessions",null).path("data").size());
    }
    @Test void failedDraftReleasesSessionQuotaButRetainsUserRateAccounting() {
        String id=create();callBudget.acquire(1,id,"DRAFT");callBudget.releaseSession(id,"DRAFT");
        assertEquals(0,((Map<?,?>)callBudget.status(id).get("DRAFT")).get("used"));
        assertEquals(1,db.queryForObject("select sum(used) from guide_model_budget where budget_key like 'DAY:1:%'",Integer.class));
    }
    @Test void catalogFiltersPricesBeforePaginationAndSortsResults() {
        for(int i=1;i<=3;i++) db.update("insert into goods(id,name,price,category,user_id,status,sale_status,date,read_count) values(?,? ,?,'图书与学习用品',2,'通过','上架','2026-11-28',0)",100+i,"筛选图书"+i,i*100);
        JsonNode low=call(1,"GET","/goods/selectFrontPage?name=筛选图书&minPrice=100&maxPrice=200&sort=价格升序&pageNum=1&pageSize=1",null);ok(low);
        assertEquals(2,low.path("data").path("total").asInt());assertEquals(101,low.path("data").path("list").get(0).path("id").asInt());
        JsonNode high=call(1,"GET","/goods/selectFrontPage?name=筛选图书&minPrice=100&maxPrice=200&sort=价格降序&pageNum=1&pageSize=1",null);ok(high);assertEquals(102,high.path("data").path("list").get(0).path("id").asInt());
        assertEquals("400",call(1,"GET","/goods/selectFrontPage?minPrice=201&maxPrice=200",null).path("code").asText());
        assertEquals("400",call(1,"GET","/goods/selectFrontPage?minPrice=-1",null).path("code").asText());
    }
    @Test void suggestionsPrioritizeRequiredFieldsLimitThreeAndReusePending() {
        String id=create();
        String demand="{\"version\":0,\"demand\":{\"criteria\":[{\"field\":\"brand\",\"value\":\"A\"},{\"field\":\"repairHistory\",\"value\":\"未维修\",\"required\":true},{\"field\":\"accessories\",\"value\":\"电源\",\"required\":true},{\"field\":\"memoryGb\",\"value\":\"16\"}]}}";
        ok(call(1,"POST","/guide/sessions/"+id+"/confirm",demand));
        JsonNode response=call(1,"POST","/guide/sessions/"+id+"/questions","{}"); ok(response);
        JsonNode qs=response.path("data"); assertEquals(3,qs.size());
        assertEquals("repairHistory",qs.get(0).path("field").asText());
        assertEquals("accessories",qs.get(1).path("field").asText());
        assertEquals("brand",qs.get(2).path("field").asText());
        String inquiry=qs.get(0).toString(); ok(call(1,"POST","/guide/inquiries",inquiry));
        JsonNode next=call(1,"POST","/guide/sessions/"+id+"/questions","{}"); ok(next);
        for(JsonNode q:next.path("data")) assertNotEquals("repairHistory",q.path("field").asText());
        assertEquals("403",call(3,"POST","/guide/sessions/"+id+"/questions","{}").path("code").asText());
    }
    @Test void updateStatusAndHistoryShowSellerChangeAndRejectConflictingDemand() {
        String id=create();
        ok(call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":0,\"demand\":{\"criteria\":[{\"field\":\"repairHistory\",\"value\":\"未维修\",\"required\":true}]}}"));
        assertFalse(call(1,"GET","/guide/sessions/"+id+"/update-status",null).at("/data/pending").asBoolean());
        ok(call(2,"PUT","/guide/goods/100/facts","{\"version\":0,\"facts\":{\"repairHistory\":\"未维修\"}}"));
        assertTrue(call(1,"GET","/guide/sessions/"+id+"/update-status",null).at("/data/pending").asBoolean());
        JsonNode result=call(1,"POST","/guide/sessions/"+id+"/recommend","{}");ok(result);
        assertTrue(result.at("/data/changes").toString().contains("未填写"));
        assertFalse(call(1,"GET","/guide/sessions/"+id+"/update-status",null).at("/data/pending").asBoolean());
        JsonNode explanation=call(1,"POST","/guide/sessions/"+id+"/explanation","{\"goodsId\":100}");ok(explanation);
        assertTrue(explanation.at("/data/text").asText().contains("未维修"));
        JsonNode invalid=call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":1,\"demand\":{\"criteria\":[{\"field\":\"memoryGb\",\"op\":\"GTE\",\"value\":\"32\",\"required\":true},{\"field\":\"memoryGb\",\"op\":\"LTE\",\"value\":\"16\",\"required\":true}]}}");
        assertEquals("400",invalid.path("code").asText());assertEquals(1,call(1,"GET","/guide/sessions/"+id,null).at("/data/version").asInt());
    }
    @Test void concurrentModelCallsStopAtSessionLimitAndManualConfirmationStillWorks() throws Exception {
        String sid=create();ExecutorService pool=Executors.newFixedThreadPool(12);
        try {
            List<Future<Boolean>> calls=new ArrayList<>();
            for(int i=0;i<12;i++) calls.add(pool.submit(()->{try{callBudget.acquire(1,sid,"DRAFT");return true;}catch(CustomException e){assertEquals("429",e.getCode());return false;}}));
            int accepted=0;for(Future<Boolean> f:calls)if(f.get())accepted++;
            assertEquals(10,accepted);
            assertEquals(10,db.queryForObject("select used from guide_model_budget where budget_key=?",Integer.class,"SESSION:"+sid+":DRAFT"));
            assertEquals(0,call(1,"GET","/guide/sessions/"+sid,null).at("/data/modelBudget/DRAFT/remaining").asInt());
            ok(call(1,"POST","/guide/sessions/"+sid+"/confirm","{\"version\":0,\"demand\":{\"maxPrice\":3000}}"));
        } finally {pool.shutdownNow();}
    }
    @Test void userMinuteAndDayLimitsCannotBeBypassedWithNewSessions() {
        String sid=create();
        long minute=System.currentTimeMillis()/60000;
        db.update("insert into guide_model_budget(budget_key,used) values(?,20)","MIN:1:"+minute);
        assertThrows(CustomException.class,()->callBudget.acquire(1,sid,"QUESTION"));
        db.update("delete from guide_model_budget");
        String day=java.time.Instant.now().atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate().toString();
        db.update("insert into guide_model_budget(budget_key,used) values(?,100)","DAY:1:"+day);
        assertThrows(CustomException.class,()->callBudget.acquire(1,sid,"EXPLAIN"));
        assertEquals(0,db.queryForObject("select count(*) from guide_model_budget where budget_key like 'SESSION:%'",Integer.class));
    }
    @Test void paymentApiValidatesOrderAndReturnsPageWithoutMerchantConfiguration() {
        ok(checkout(1));int id=orderId();
        JsonNode result=call(1,"POST","/orders/"+id+"/pay","{}");ok(result);
        assertTrue(result.at("/data/paymentUrl").asText().startsWith("/front/payment?id="+id+"&paymentToken="));
        assertEquals(2500,result.at("/data/amount").asInt());assertFalse(result.at("/data/canCharge").asBoolean());
        assertEquals("待支付",db.queryForObject("select status from orders",String.class));
        assertEquals(0,db.queryForObject("select count(*) from trade_payment_attempt",Integer.class));
        assertEquals("403",call(3,"POST","/orders/"+id+"/pay","{}").path("code").asText());
        db.update("update orders set time='2020-01-01 00:00:00' where id=?",id);
        assertEquals("409",call(1,"POST","/orders/"+id+"/pay","{}").path("code").asText());
        verifyNoInteractions(payment);
    }
    @Test void buyerSellerSupplementChangesRecommendationAndKeepsEvidence() {
        String id=create();
        JsonNode initial=call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":0,\"demand\":{\"maxPrice\":3000,\"criteria\":[{\"field\":\"repairHistory\",\"op\":\"EQ\",\"value\":\"未维修\",\"required\":true,\"weight\":1}]}}");
        ok(initial);assertEquals("repairHistory",initial.at("/data/candidates/0/missingFields/0").asText());
        JsonNode ask=call(1,"POST","/guide/inquiries","{\"sessionId\":\""+id+"\",\"goodsId\":100,\"field\":\"repairHistory\",\"question\":\"维修过吗？\"}");ok(ask);
        String inquiry=ask.at("/data/id").asText();
        assertEquals("403",call(3,"POST","/guide/inquiries/"+inquiry+"/answer","{\"version\":0,\"value\":\"未维修\"}").path("code").asText());
        ok(call(2,"POST","/guide/inquiries/"+inquiry+"/answer","{\"version\":0,\"value\":\"未维修\"}"));
        JsonNode updated=call(1,"POST","/guide/sessions/"+id+"/recommend","{}");ok(updated);
        assertEquals(0,updated.at("/data/candidates/0/missingFields").size());
        assertEquals(inquiry,updated.at("/data/candidates/0/product/facts/repairHistory/inquiryId").asText());
        ok(call(2,"PUT","/guide/goods/100/facts","{\"version\":1,\"facts\":{\"repairHistory\":\"维修过\"}}"));
        JsonNode removed=call(1,"POST","/guide/sessions/"+id+"/recommend","{}");ok(removed);assertEquals(0,removed.at("/data/total").asInt());
        JsonNode history=call(1,"GET","/guide/sessions/"+id+"/history",null);ok(history);assertEquals(3,history.path("data").size());
        assertEquals("未维修",history.at("/data/1/result/candidates/0/product/facts/repairHistory/value").asText());
        assertEquals("409",call(2,"PUT","/guide/goods/100/facts","{\"version\":1,\"facts\":{\"repairHistory\":\"未维修\"}}").path("code").asText());
        assertEquals(2,db.queryForObject("select count(*) from goods_fact_history",Integer.class));
    }
    @Test void rejectsCrossAccountOperationsAndUnconfirmedModelOutput() {
        String id=create();assertEquals("403",call(3,"GET","/guide/sessions/"+id,null).path("code").asText());
        assertEquals("403",call(1,"PUT","/guide/goods/100/facts","{\"version\":0,\"facts\":{\"brand\":\"X\"}}").path("code").asText());
        assertEquals("403",call(1,"PUT","/goods/update","{\"id\":100,\"price\":1}").path("code").asText());
        assertEquals("403",call(1,"DELETE","/address/delete/2",null).path("code").asText());
        assertEquals("503",call(1,"POST","/guide/sessions/"+id+"/draft","{\"text\":\"3000元买电脑\"}").path("code").asText());
        assertEquals(0,db.queryForObject("select version from guide_session where id=?",Integer.class,id));
        assertEquals("403",call(0,"POST","/register","{\"username\":\"bad\",\"password\":\"test1234\",\"role\":\"ADMIN\"}").path("code").asText());
    }
    @Test void concurrentCheckoutCannotSellTwiceAndCancelReleasesReservation() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start=new CountDownLatch(1);
            Future<JsonNode> first=pool.submit(()->{start.await();return checkout(1);});
            Future<JsonNode> second=pool.submit(()->{start.await();return checkout(3);});start.countDown();
            JsonNode a=first.get(15,TimeUnit.SECONDS),b=second.get(15,TimeUnit.SECONDS);
            assertTrue(("200".equals(a.path("code").asText()) && "409".equals(b.path("code").asText())) || ("409".equals(a.path("code").asText()) && "200".equals(b.path("code").asText())),a+" / "+b);
            assertEquals(1,db.queryForObject("select count(*) from orders",Integer.class));
            assertEquals(2500,db.queryForObject("select total from orders",Integer.class));
            int buyer=db.queryForObject("select user_id from orders",Integer.class),id=orderId();
            assertEquals("409",call(2,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"待发货\",\"total\":1}").path("code").asText());
            ok(call(buyer,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"已取消\"}"));
            assertEquals(0,db.queryForObject("select count(*) from trade_reservation",Integer.class));
            ok(checkout(buyer==1?3:1));
        } finally {pool.shutdownNow();}
    }
    private Map<String,String> notification(String amount) {
        Map<String,String> p=new HashMap<>();p.put("out_trade_no",db.queryForObject("select order_no from orders limit 1",String.class));p.put("trade_no","ALI_TEST_1");p.put("total_amount",amount);p.put("trade_status","TRADE_SUCCESS");return p;
    }
    @Test void signedNotificationAmountIdempotencyAndRefundRecovery() {
        ok(checkout(1));int id=orderId();
        when(payment.verify(anyMap())).thenReturn(true);
        assertEquals("failure",http.postForObject("/alipay/notify",form(notification("1")),String.class));
        assertEquals("待支付",db.queryForObject("select status from orders",String.class));
        assertEquals("success",http.postForObject("/alipay/notify",form(notification("2500")),String.class));
        assertEquals("success",http.postForObject("/alipay/notify",form(notification("2500")),String.class));
        assertEquals("已售出",db.queryForObject("select sale_status from goods where id=100",String.class));
        when(payment.available()).thenReturn(true);doThrow(new CustomException("502","暂未确认")).when(payment).refund(any(),anyString());
        assertEquals("502",call(1,"POST","/orders/"+id+"/refund","{}").path("code").asText());
        assertEquals("退款中",db.queryForObject("select status from orders",String.class));
        assertEquals("409",call(2,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"待收货\"}").path("code").asText());
        doNothing().when(payment).refund(any(),anyString());ok(call(1,"POST","/orders/"+id+"/refund","{}"));
        assertEquals("已退款",db.queryForObject("select status from orders",String.class));
        assertEquals("success",http.postForObject("/alipay/notify",form(notification("2500")),String.class));
        assertEquals("已退款",db.queryForObject("select status from orders",String.class));
        assertEquals(0,db.queryForObject("select count(*) from trade_reservation",Integer.class));
    }
    @Test void staleDemandAndUncertainAnswersDoNotOverwriteConfirmedFacts() {
        String id=create();
        String demand="{\"version\":0,\"demand\":{\"criteria\":[{\"field\":\"repairHistory\",\"op\":\"EQ\",\"value\":\"未维修\",\"required\":true}]}}";
        ok(call(1,"POST","/guide/sessions/"+id+"/confirm",demand));
        assertEquals("409",call(1,"POST","/guide/sessions/"+id+"/confirm",demand).path("code").asText());
        JsonNode ask=call(1,"POST","/guide/inquiries","{\"sessionId\":\""+id+"\",\"goodsId\":100,\"field\":\"repairHistory\",\"question\":\"请确认维修情况\"}");ok(ask);
        String inquiry=ask.at("/data/id").asText();
        ok(call(2,"POST","/guide/inquiries/"+inquiry+"/answer","{\"version\":0,\"unknown\":true}"));
        JsonNode result=call(1,"POST","/guide/sessions/"+id+"/recommend","{}");ok(result);
        assertEquals("repairHistory",result.at("/data/candidates/0/missingFields/0").asText());
        assertEquals(0,call(1,"GET","/guide/goods/100/facts",null).at("/data/facts").size());
    }
    @Test void editingAnotherFactPreservesOriginalSellerConfirmationSource() {
        String id=create();
        ok(call(1,"POST","/guide/sessions/"+id+"/confirm","{\"version\":0,\"demand\":{\"criteria\":[{\"field\":\"repairHistory\",\"value\":\"未维修\",\"required\":true}]}}"));
        JsonNode ask=call(1,"POST","/guide/inquiries","{\"sessionId\":\""+id+"\",\"goodsId\":100,\"field\":\"repairHistory\",\"question\":\"维修过吗\"}");ok(ask);
        String inquiry=ask.at("/data/id").asText();
        ok(call(2,"POST","/guide/inquiries/"+inquiry+"/answer","{\"version\":0,\"value\":\"未维修\"}"));
        String originalTime=call(1,"GET","/guide/goods/100/facts",null).at("/data/facts/repairHistory/updatedAt").asText();
        JsonNode saved=call(2,"PUT","/guide/goods/100/facts","{\"version\":1,\"facts\":{\"repairHistory\":\"未维修\",\"brand\":\"联想\"}}");ok(saved);
        assertEquals(inquiry,saved.at("/data/facts/repairHistory/inquiryId").asText());
        assertEquals(originalTime,saved.at("/data/facts/repairHistory/updatedAt").asText());
    }
    @Test void missingPaymentCallbackCanBeReconciledAndExpiredReservationsAreReleased() {
        ok(checkout(1));int id=orderId();
        db.update("insert into trade_payment_attempt(order_no,created_at) select order_no,time from orders where id=?",id);
        Map<String,String> remote=notification("2500");when(payment.query(any())).thenReturn(remote);
        ok(call(1,"POST","/orders/"+id+"/payment-status","{}"));
        assertEquals("待发货",db.queryForObject("select status from orders",String.class));
        assertEquals("403",call(3,"POST","/orders/"+id+"/payment-status","{}").path("code").asText());
        // 独立新商品，过期且未发起外部支付的订单可以直接释放。
        db.update("insert into goods(id,name,price,category,user_id,status,sale_status,date,read_count) values(101,'测试电脑',2000,'电脑',2,'通过','上架','2026-11-27',0)");
        ok(call(1,"POST","/orders/add","{\"goodsId\":101,\"addressId\":1}"));
        db.update("update orders set time='2020-01-01 00:00:00' where id<>?",id);
        ordersService.expireUnpaid();
        assertEquals(0,db.queryForObject("select count(*) from trade_reservation where goods_id=101",Integer.class));
        assertEquals("已取消",db.queryForObject("select status from orders where id<>?",String.class,id));
    }
    private String intent(int id) {JsonNode p=call(1,"POST","/orders/"+id+"/pay","{}");ok(p);return p.at("/data/paymentToken").asText();}
    private JsonNode finish(int user,int id,String token,String outcome) {return call(user,"POST","/orders/"+id+"/pay/confirm","{\"paymentToken\":\""+token+"\",\"outcome\":\""+outcome+"\"}");}
    @Test void selectedPaymentMethodIsValidatedSavedAndNotChangedByReplay() {
        ok(checkout(1));int id=orderId();String token=intent(id);
        assertEquals("400",call(1,"POST","/orders/"+id+"/pay/confirm","{\"paymentToken\":\""+token+"\",\"outcome\":\"SUCCESS\",\"paymentMethod\":\"UNKNOWN\"}").path("code").asText());
        ok(call(1,"POST","/orders/"+id+"/pay/confirm","{\"paymentToken\":\""+token+"\",\"outcome\":\"SUCCESS\",\"paymentMethod\":\"WECHAT\"}"));
        JsonNode replay=finish(1,id,token,"SUCCESS");ok(replay);assertEquals("WECHAT",replay.at("/data/paymentMethod").asText());
        JsonNode records=call(1,"GET","/orders/"+id+"/payment-records",null);ok(records);assertEquals("WECHAT",records.at("/data/payments/0/payment_method").asText());verifyNoInteractions(payment);
    }
    @Test void localPaymentFailureRetryShippingAndReceiptCompleteWithoutExternalCalls() {
        ok(checkout(1));int id=orderId();String first=intent(id);
        ok(finish(1,id,first,"FAILED"));assertEquals("待支付",db.queryForObject("select status from orders",String.class));
        String token=intent(id);assertEquals("403",finish(3,id,token,"SUCCESS").path("code").asText());
        ok(finish(1,id,token,"SUCCESS"));ok(finish(1,id,token,"SUCCESS"));
        assertEquals(1,db.queryForObject("select count(*) from local_payment",Integer.class));
        assertEquals("待发货",db.queryForObject("select status from orders",String.class));
        assertEquals("409",call(1,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"待收货\"}").path("code").asText());
        ok(call(2,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"待收货\"}"));
        ok(call(1,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"已完成\"}"));
        ok(finish(1,id,token,"SUCCESS"));assertEquals("已完成",db.queryForObject("select status from orders",String.class));
        verifyNoInteractions(payment);
    }
    @Test void localRefundRequiresSellerDecisionAndPreservesRecords() {
        ok(checkout(1));int id=orderId();ok(finish(1,id,intent(id),"SUCCESS"));
        ok(call(1,"POST","/orders/"+id+"/refund/request","{\"reason\":\"暂时不需要\"}"));
        assertEquals("409",call(2,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"待收货\"}").path("code").asText());
        assertEquals("403",call(1,"POST","/orders/"+id+"/refund/decision","{\"approved\":true}").path("code").asText());
        ok(call(2,"POST","/orders/"+id+"/refund/decision","{\"approved\":false,\"decision\":\"请先沟通确认\"}"));
        assertEquals("待发货",db.queryForObject("select status from orders",String.class));
        ok(call(1,"POST","/orders/"+id+"/refund/request","{\"reason\":\"已协商取消\"}"));
        ok(call(2,"POST","/orders/"+id+"/refund/decision","{\"approved\":true}"));
        ok(call(2,"POST","/orders/"+id+"/refund/decision","{\"approved\":true}"));
        assertEquals("已退款",db.queryForObject("select status from orders",String.class));
        assertEquals("REFUNDED",db.queryForObject("select status from local_payment",String.class));
        assertEquals(1,db.queryForObject("select count(*) from trade_refund",Integer.class));
        assertEquals(0,db.queryForObject("select count(*) from trade_reservation",Integer.class));
        assertEquals("下架",db.queryForObject("select sale_status from goods where id=100",String.class));
        JsonNode records=call(1,"GET","/orders/"+id+"/payment-records",null);ok(records);assertEquals("LOCAL",records.at("/data/payments/0/channel").asText());
        verifyNoInteractions(payment);
    }
    @Test void cancelledPaymentCanRetryButCancelledOrderCannotBePaid() {
        ok(checkout(1));int id=orderId();ok(finish(1,id,intent(id),"CANCELLED"));
        String next=intent(id);ok(call(1,"PUT","/orders/update","{\"id\":"+id+",\"status\":\"已取消\"}"));
        assertEquals("409",finish(1,id,next,"SUCCESS").path("code").asText());
        assertEquals(0,db.queryForObject("select count(*) from local_payment",Integer.class));verifyNoInteractions(payment);
    }
    @Test void websocketRejectsImpersonationAndOnlyNotifiesParticipants() throws Exception {
        javax.websocket.WebSocketContainer container=javax.websocket.ContainerProvider.getWebSocketContainer();
        java.util.concurrent.CountDownLatch closed=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger code=new java.util.concurrent.atomic.AtomicInteger();
        javax.websocket.Endpoint invalid=new javax.websocket.Endpoint(){
            @Override public void onOpen(javax.websocket.Session s,javax.websocket.EndpointConfig c) {}
            @Override public void onClose(javax.websocket.Session s,javax.websocket.CloseReason reason) {code.set(reason.getCloseCode().getCode());closed.countDown();}
        };
        javax.websocket.Session rejected=container.connectToServer(invalid,javax.websocket.ClientEndpointConfig.Builder.create().build(),new java.net.URI("ws://localhost:"+port+"/chatServer/2?token="+tokens.get(1)));
        assertTrue(closed.await(5,TimeUnit.SECONDS));assertTrue(code.get()==1008 || code.get()==1006);
        assertFalse(com.example.service.WebSocketServer.sessionMap.containsKey(2));rejected.close();
        java.util.concurrent.CountDownLatch received=new java.util.concurrent.CountDownLatch(1);
        javax.websocket.Endpoint valid=new javax.websocket.Endpoint(){
            @Override public void onOpen(javax.websocket.Session s,javax.websocket.EndpointConfig c) {s.addMessageHandler(new javax.websocket.MessageHandler.Whole<String>(){@Override public void onMessage(String m){if("聊天消息".equals(m))received.countDown();}});}
        };
        javax.websocket.Session accepted=container.connectToServer(valid,javax.websocket.ClientEndpointConfig.Builder.create().build(),new java.net.URI("ws://localhost:"+port+"/chatServer/2?token="+tokens.get(2)));
        long deadline=System.currentTimeMillis()+3000;
        while (!com.example.service.WebSocketServer.sessionMap.containsKey(2) && System.currentTimeMillis()<deadline) Thread.sleep(20);
        assertTrue(com.example.service.WebSocketServer.sessionMap.containsKey(2),"合法连接应在验签后登记");
        try {ok(call(1,"POST","/chatInfo/add","{\"chatUserId\":2,\"text\":\"测试消息\"}"));assertTrue(received.await(5,TimeUnit.SECONDS));}
        finally {accepted.close();}
    }
    private HttpEntity<org.springframework.util.MultiValueMap<String,String>> form(Map<String,String> p) {
        org.springframework.util.MultiValueMap<String,String> body=new org.springframework.util.LinkedMultiValueMap<>();p.forEach(body::add);
        HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);return new HttpEntity<>(body,headers);
    }
}
