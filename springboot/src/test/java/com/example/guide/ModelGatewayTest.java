package com.example.guide;

import com.example.guide.GuideModels.*;
import com.example.exception.CustomException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ModelGatewayTest {
    @Test void fallsBackBeforeSendingAndNeverReplaysAnAcceptedRequest() throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        java.util.concurrent.atomic.AtomicInteger received=new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/success", exchange -> {
            received.incrementAndGet();
            String content="{\"reply\":\"请确认预算\",\"draft\":{\"maxPrice\":2500,\"criteria\":[]}}";
            byte[] body=new ObjectMapper().writeValueAsBytes(Collections.singletonMap("choices",Collections.singletonList(new LinkedHashMap<String,Object>() {{put("finish_reason","stop");put("message",Collections.singletonMap("content",content));}})));
            exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();
        });
        server.createContext("/busy", exchange -> {
            received.incrementAndGet();exchange.getResponseHeaders().add("Retry-After","0");
            exchange.sendResponseHeaders(503,0);exchange.close();
        });
        server.createContext("/disconnect", exchange -> {received.incrementAndGet();exchange.close();});
        server.start();
        try {
            ModelGateway gateway=new ModelGateway();
            ReflectionTestUtils.setField(gateway,"json",new ObjectMapper());ReflectionTestUtils.setField(gateway,"key","test-only-key");ReflectionTestUtils.setField(gateway,"model","test-model");
            okhttp3.OkHttpClient client=ModelHttpClient.create().newBuilder().dns(host -> Arrays.asList(java.net.InetAddress.getByName("127.0.0.2"),java.net.InetAddress.getByName("127.0.0.1"))).build();
            ReflectionTestUtils.setField(gateway,"httpClient",client);
            String base="http://model.test:"+server.getAddress().getPort();
            ReflectionTestUtils.setField(gateway,"url",base+"/success");
            assertEquals(2500,gateway.extract(new Demand(),Collections.emptyList(),"预算2500元").draft.maxPrice.intValue());
            assertEquals(1,received.get(),"首个地址连接失败后应切换地址，只发送一次正文");
            ReflectionTestUtils.setField(gateway,"url",base+"/busy");
            assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"预算2500元"));
            assertEquals(2,received.get(),"503不自动重放模型请求");
            ReflectionTestUtils.setField(gateway,"url",base+"/disconnect");
            assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"预算2500元"));
            assertEquals(3,received.get(),"服务端收到请求后断连也不自动重放");
        } finally {server.stop(0);}
    }
    @Test void distinguishesTransportTimeoutAndProviderAuthenticationWithoutLeakingResponse() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/auth", exchange -> {
            byte[] body="private-provider-error-body".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401,body.length);exchange.getResponseBody().write(body);exchange.close();
        });
        server.createContext("/slow", exchange -> {
            try {Thread.sleep(600);} catch(InterruptedException e){Thread.currentThread().interrupt();}
            try {exchange.sendResponseHeaders(200,0);exchange.close();} catch(java.io.IOException ignored){}
        });
        server.start();
        try {
            ModelGateway gateway=new ModelGateway();
            ReflectionTestUtils.setField(gateway,"json",new ObjectMapper());ReflectionTestUtils.setField(gateway,"key","test-only-key");ReflectionTestUtils.setField(gateway,"model","test-model");
            ReflectionTestUtils.setField(gateway,"url","http://127.0.0.1:"+server.getAddress().getPort()+"/auth");
            CustomException auth=assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"预算100元"));
            assertEquals("502",auth.getCode());assertTrue(auth.getMsg().contains("认证失败"));assertFalse(auth.getMsg().contains("private-provider"));
            ReflectionTestUtils.setField(gateway,"url","http://127.0.0.1:"+server.getAddress().getPort()+"/slow");ReflectionTestUtils.setField(gateway,"readTimeoutMs",100);
            CustomException timeout=assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"预算100元"));
            assertTrue(timeout.getMsg().contains("超时"));
            ReflectionTestUtils.setField(gateway,"readTimeoutMs",5000);ReflectionTestUtils.setField(gateway,"callTimeoutMs",100);
            CustomException deadline=assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"预算100元"));
            assertTrue(deadline.getMsg().contains("超时"),"整个调用达到时限时也应提示超时");
        } finally {server.stop(0);}
    }
    @Test void validatesModelJsonAndNeverCreatesProductsOrRunsSql() throws Exception {
        ObjectMapper json = new ObjectMapper();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        String[] content = {"{\"reply\":\"请确认预算\",\"draft\":{\"maxPrice\":3000,\"criteria\":[]}}"};
        server.createContext("/chat/completions", exchange -> {
            assertEquals("Bearer test-only-key",exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes=json.writeValueAsBytes(Collections.singletonMap("choices",Collections.singletonList(new LinkedHashMap<String,Object>() {{
                put("finish_reason","stop");put("message",Collections.singletonMap("content",content[0]));
            }})));
            exchange.getResponseHeaders().set("Content-Type","application/json;charset=UTF-8");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });
        server.start();
        try {
            ModelGateway gateway=new ModelGateway();
            ReflectionTestUtils.setField(gateway,"json",json);ReflectionTestUtils.setField(gateway,"url","http://127.0.0.1:"+server.getAddress().getPort()+"/chat/completions");
            ReflectionTestUtils.setField(gateway,"key","test-only-key");ReflectionTestUtils.setField(gateway,"model","test-model");
            ModelReply r=gateway.extract(new Demand(),Collections.emptyList(),"3000元买电脑");
            assertEquals(3000,r.draft.maxPrice.intValue());assertEquals("请确认预算",r.reply);
            content[0]="{\"reply\":\"错误内容\",\"draft\":{\"criteria\":[{\"field\":\"SQL\",\"value\":\"select * from user\"}]}}";
            CustomException invalid=assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"x"));assertEquals("502",invalid.getCode());
            content[0]="{\"question\":\"请问电脑是否维修过？\"}";
            assertEquals("请问电脑是否维修过？",gateway.question("电脑","repairHistory","未维修","默认问题"));
            content[0]="{\"explanation\":\"卖家已声明未维修。\"}";
            assertEquals("卖家已声明未维修。",gateway.explain("电脑",Collections.singletonList("卖家声明：未维修")));
            content[0]="not json";
            assertEquals("默认问题",gateway.question("电脑","repairHistory","未维修","默认问题"));
            assertThrows(CustomException.class,()->gateway.extract(new Demand(),Collections.emptyList(),"x"));
        } finally {server.stop(0);}
    }
}
