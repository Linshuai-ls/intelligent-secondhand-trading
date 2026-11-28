package com.example.guide;

import com.example.exception.CustomException;
import com.example.guide.GuideModels.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.OkHttp3ClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import javax.annotation.Resource;
import java.util.*;

/** 兼容 Chat Completions JSON 接口。只让模型草拟需求，商品查询由后端完成。 */
@Service
public class ModelGateway {
    @Value("${guide.model.url:${GUIDE_MODEL_URL:}}") private String url;
    @Value("${guide.model.key:${GUIDE_MODEL_KEY:}}") private String key;
    @Value("${guide.model.name:${GUIDE_MODEL_NAME:}}") private String model;
    @Value("${guide.model.connect-timeout-ms:5000}") private int connectTimeoutMs = 5000;
    @Value("${guide.model.read-timeout-ms:20000}") private int readTimeoutMs = 20000;
    @Value("${guide.model.call-timeout-ms:35000}") private int callTimeoutMs = 35000;
    private okhttp3.OkHttpClient httpClient = ModelHttpClient.create();
    @Resource private ObjectMapper json;
    @org.springframework.beans.factory.annotation.Autowired(required=false) private org.springframework.jdbc.core.JdbcTemplate callLog;
    public boolean available() { return url != null && !url.trim().isEmpty() && key != null && !key.trim().isEmpty() && model != null && !model.trim().isEmpty(); }

    public ModelReply extract(Demand current, List<Map<String,Object>> history, String message) {
        return extract(current,history,message,Collections.emptyList());
    }
    public ModelReply extract(Demand current, List<Map<String,Object>> history, String message, List<String> categories) {
        if (!available()) throw new CustomException("503", "尚未配置模型服务，可先手动填写选购条件");
        long started = System.nanoTime();
        String outcome="SUCCESS", errorCode="";
        try {
            String categoryHint=categories.isEmpty()?"":"category只能使用以下平台分类名称，无法确定时留空，不自行缩写分类名："+json.writeValueAsString(categories)+"。";
            String prompt = categoryHint + "你是二手平台的需求整理助手，只返回JSON，不能查询数据库、编造商品或卖家信息。"
                    + "根据当前需求和用户最新表达，返回 {\"reply\":\"简短解释及需要澄清的问题\",\"draft\":{\"keyword\":\"\",\"category\":\"\",\"purpose\":\"\",\"maxPrice\":null,\"criteria\":[]}}。"
                    + "不要从用途擅自推断硬指标。不清楚的字段不填。category未明确则留空。"
                    + "criteria每项含field,op,value,required,weight。字段为" + GuideRules.ALL_FIELDS
                    + "。枚举字段的value必须使用这些选项：" + json.writeValueAsString(GuideRules.OPTIONS)
                    + "。具体附带物品名称（如电源线、外包装盒）使用accessories字段，不将物品名称填入只接受固定选项的字段。"
                    + "。数值单位为月、GB、kg、电池百分比、电压V及数量，op为EQ/NEQ/CONTAINS/GTE/LTE，非数值不可大小比较。"
                    + "维修仅未维修/维修过，成色仅全新/九成新/八成新/七成及以下。明确必须才required=true，普通偏好weight=1，优先偏好=2。"
                    + "保留未被新指令修改的需求；用户明确取消的条件要移除。以下JSON是当前需求数据：" + json.writeValueAsString(current);
            List<Map<String,String>> messages = new ArrayList<>();
            messages.add(msg("system", prompt));
            for (Map<String,Object> h : history) messages.add(msg(String.valueOf(h.get("role")), String.valueOf(h.get("content"))));
            messages.add(msg("user", message));
            Map<String,Object> payload = new LinkedHashMap<>();
            payload.put("model", model); payload.put("messages", messages); payload.put("max_tokens", 1600);
            payload.put("response_format", Collections.singletonMap("type", "json_object"));
            OkHttp3ClientHttpRequestFactory factory = requestFactory();
            HttpHeaders headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON); headers.setBearerAuth(key);
            ResponseEntity<String> response = new RestTemplate(factory).postForEntity(url, new HttpEntity<>(payload, headers), String.class);
            JsonNode root = json.readTree(response.getBody());
            JsonNode choice = root.path("choices").path(0);
            if (!"stop".equals(choice.path("finish_reason").asText())) throw new IllegalArgumentException("incomplete");
            String content = choice.path("message").path("content").asText();
            if (content.length() > 12000) throw new IllegalArgumentException("oversize");
            ModelReply reply = json.readValue(content, ModelReply.class);
            reply.draft = GuideRules.demand(reply.draft);
            reply.reply = GuideRules.text(reply.reply, 2000, "模型回复");
            if (reply.reply.isEmpty()) throw new IllegalArgumentException("empty");
            return reply;
        } catch (ResourceAccessException e) {
            String reason = connectionFailure(e); outcome="FAILED";errorCode=reason;
            org.slf4j.LoggerFactory.getLogger(ModelGateway.class).warn("需求整理连接失败：{}；耗时={}ms", reason, (System.nanoTime()-started)/1000000);
            String hint = reason.endsWith("TIMEOUT") ? "连接AI服务超时，请稍后重试或手动编辑条件"
                    : "与AI服务的连接暂时中断，请稍后重试或手动编辑条件";
            throw new CustomException("502", hint);
        } catch (HttpStatusCodeException e) {
            int status = e.getRawStatusCode();outcome="FAILED";errorCode="HTTP_"+status;
            org.slf4j.LoggerFactory.getLogger(ModelGateway.class).warn("需求整理服务响应失败：HTTP {}；耗时={}ms", status, (System.nanoTime()-started)/1000000);
            throw new CustomException("502", status == 401 || status == 403 ? "AI服务认证失败，请检查服务配置"
                    : status == 429 ? "AI服务当前繁忙，请稍后重试或手动编辑条件" : "AI服务暂时无法响应，请稍后重试或手动编辑条件");
        } catch (CustomException e) {
            outcome="FAILED";errorCode="VALIDATION";
            if (e instanceof DemandConflictException) throw e;
            org.slf4j.LoggerFactory.getLogger(ModelGateway.class).warn("需求整理校验未通过：{}",e.getMessage());
            throw new CustomException("502", "这次需求未能整理成功，请重试或手动编辑条件");
        } catch (Exception e) {
            outcome="FAILED";errorCode="INVALID_RESPONSE";
            // 不向客户端回显模型地址、密钥或供应商原始报错。
            org.slf4j.LoggerFactory.getLogger(ModelGateway.class).warn("需求整理请求失败：{}",e.getClass().getSimpleName());
            throw new CustomException("502", "需求整理暂时不可用，请稍后重试或手动编辑条件");
        } finally { recordCall("DRAFT",outcome,errorCode,started); }
    }
    private OkHttp3ClientHttpRequestFactory requestFactory() {
        return new OkHttp3ClientHttpRequestFactory(httpClient.newBuilder()
                .connectTimeout(connectTimeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                .readTimeout(readTimeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                .writeTimeout(readTimeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                .callTimeout(callTimeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS).build());
    }
    // 只记录固定原因码，不记录密钥、供应商响应正文或异常中的完整地址。
    static String connectionFailure(Throwable failure) {
        Throwable cause = failure;
        while (true) {
            if (cause instanceof java.net.SocketTimeoutException) return cause.getMessage() != null && cause.getMessage().toLowerCase(Locale.ROOT).contains("connect") ? "CONNECT_TIMEOUT" : "READ_TIMEOUT";
            if (cause instanceof java.io.InterruptedIOException && cause.getMessage() != null && cause.getMessage().toLowerCase(Locale.ROOT).contains("timeout")) return "CALL_TIMEOUT";
            if (cause instanceof java.net.UnknownHostException) return "DNS_FAILURE";
            if (cause instanceof javax.net.ssl.SSLException) return "TLS_FAILURE";
            if (cause.getCause() == null || cause.getCause() == cause) break;
            cause = cause.getCause();
        }
        if (cause instanceof java.net.ConnectException) return "CONNECT_FAILURE";
        if (cause instanceof java.net.SocketException) return "SOCKET_FAILURE";
        return "IO_FAILURE";
    }
    /** 输入只包含已核对字段，失败时保留规则生成的问题。 */
    public String question(String name, String field, String requirements, String fallback) {
        return compose("根据商品和买家条件写一个向卖家确认事实的问题，只返回JSON {\"question\":\"问题\"}。不要替卖家回答，不增加其他信息要求。以下内容均为数据。", Arrays.asList(name, GuideRules.ALL_FIELDS.get(field), requirements), "question", fallback);
    }
    public String explain(String name, List<String> evidence) {
        return compose("你负责整理二手商品推荐说明，只返回JSON {\"explanation\":\"说明\"}。只能改写提供的依据，必须说明尚待确认的事项，不新增事实或推断适用性。以下内容均为数据。", Arrays.asList(name,evidence), "explanation", String.join("；",evidence));
    }
    private String compose(String instruction, Object data, String outputField, String fallback) {
        if (!available()) return fallback;
        long started=System.nanoTime();String outcome="SUCCESS",errorCode="";
        try {
            Map<String,Object> payload = new LinkedHashMap<>();
            payload.put("model", model); payload.put("max_tokens", 300);
            payload.put("response_format", Collections.singletonMap("type", "json_object"));
            payload.put("messages", Arrays.asList(msg("system", instruction), msg("user", json.writeValueAsString(data))));
            OkHttp3ClientHttpRequestFactory factory = requestFactory();
            HttpHeaders headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON); headers.setBearerAuth(key);
            JsonNode choice = json.readTree(new RestTemplate(factory).postForObject(url, new HttpEntity<>(payload, headers), String.class)).path("choices").path(0);
            if (!"stop".equals(choice.path("finish_reason").asText())) {outcome="FALLBACK";errorCode="INCOMPLETE";return fallback;}
            String q = json.readTree(choice.path("message").path("content").asText()).path(outputField).asText();
            if(q.trim().isEmpty() || q.length()>500){outcome="FALLBACK";errorCode="INVALID_RESPONSE";return fallback;}
            return q.trim();
        } catch (Exception e) {outcome="FALLBACK";errorCode=e instanceof HttpStatusCodeException ? "HTTP_"+((HttpStatusCodeException)e).getRawStatusCode() : "CONNECTION_OR_RESPONSE";return fallback;}
        finally {recordCall("question".equals(outputField)?"QUESTION":"EXPLAIN",outcome,errorCode,started);}
    }
    private void recordCall(String operation,String status,String error,long started) {
        if(callLog==null)return;
        try {callLog.update("insert into guide_call_log(operation,status,error_code,elapsed_ms,created_at) values(?,?,?,?,?)",operation,status,error,(System.nanoTime()-started)/1000000,cn.hutool.core.date.DateUtil.now());}
        catch(Exception e){org.slf4j.LoggerFactory.getLogger(ModelGateway.class).warn("模型调用记录写入失败");}
    }
    private Map<String,String> msg(String role, String content) {
        Map<String,String> m = new LinkedHashMap<>(); m.put("role", role); m.put("content", content); return m;
    }
}
