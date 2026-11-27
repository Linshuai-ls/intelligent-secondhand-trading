package com.example.guide;

import com.example.exception.CustomException;
import com.example.guide.GuideModels.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import javax.annotation.Resource;
import java.util.*;

/** 兼容 Chat Completions JSON 接口。只让模型草拟需求，商品查询由后端完成。 */
@Service
public class ModelGateway {
    @Value("${guide.model.url:${GUIDE_MODEL_URL:}}") private String url;
    @Value("${guide.model.key:${GUIDE_MODEL_KEY:}}") private String key;
    @Value("${guide.model.name:${GUIDE_MODEL_NAME:}}") private String model;
    @Resource private ObjectMapper json;
    public boolean available() { return url != null && !url.trim().isEmpty() && key != null && !key.trim().isEmpty() && model != null && !model.trim().isEmpty(); }

    public ModelReply extract(Demand current, List<Map<String,Object>> history, String message) {
        if (!available()) throw new CustomException("503", "尚未配置模型服务，可先手动填写选购条件");
        try {
            String prompt = "你是二手平台的需求整理助手，只返回JSON，不能查询数据库、编造商品或卖家信息。"
                    + "根据当前需求和用户最新表达，返回 {\"reply\":\"简短解释及需要澄清的问题\",\"draft\":{\"keyword\":\"\",\"category\":\"\",\"purpose\":\"\",\"maxPrice\":null,\"criteria\":[]}}。"
                    + "不要从用途擅自推断硬指标。不清楚的字段不填。category未明确则留空。"
                    + "criteria每项含field,op,value,required,weight。字段为" + GuideRules.FIELDS
                    + "。数值单位为月、GB、kg，op为EQ/NEQ/CONTAINS/GTE/LTE，非数值不可大小比较。"
                    + "维修仅未维修/维修过，成色仅全新/九成新/八成新/七成及以下。明确必须才required=true，普通偏好weight=1，优先偏好=2。"
                    + "保留未被新指令修改的需求；用户明确取消的条件要移除。以下JSON是当前需求数据：" + json.writeValueAsString(current);
            List<Map<String,String>> messages = new ArrayList<>();
            messages.add(msg("system", prompt));
            for (Map<String,Object> h : history) messages.add(msg(String.valueOf(h.get("role")), String.valueOf(h.get("content"))));
            messages.add(msg("user", message));
            Map<String,Object> payload = new LinkedHashMap<>();
            payload.put("model", model); payload.put("messages", messages); payload.put("max_tokens", 1600);
            payload.put("response_format", Collections.singletonMap("type", "json_object"));
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(5000); factory.setReadTimeout(20000);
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
        } catch (Exception e) {
            // 不向客户端回显模型地址、密钥或供应商原始报错。
            throw new CustomException("502", "需求整理暂时失败，请重试或直接编辑右侧选购条件；已确认的需求保持不变");
        }
    }
    private Map<String,String> msg(String role, String content) {
        Map<String,String> m = new LinkedHashMap<>(); m.put("role", role); m.put("content", content); return m;
    }
}
