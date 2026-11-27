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
