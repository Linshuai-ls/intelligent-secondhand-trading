package com.example.guide;

import cn.hutool.core.date.DateUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.example.entity.ChatInfo;
import com.example.exception.CustomException;
import com.example.guide.GuideModels.*;
import com.example.service.ChatInfoService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.*;

@Service
public class GuideService {
    @Resource private JdbcTemplate db;
    @Resource private ObjectMapper json;
    @Resource private MatchingEngine engine;
    @Resource private ModelGateway model;
    @Resource private ChatInfoService chat;
    @Resource private GuideCallBudget budget;

    public String encode(Object o) {
        try { return json.writeValueAsString(o); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private <T> T decode(Object value, Class<T> type) {
        try { return json.readValue(String.valueOf(value), type); } catch (Exception e) { throw new IllegalStateException("保存的数据无法读取", e); }
    }
    private Map<String, Fact> facts(Object value) {
        if (value == null) return new LinkedHashMap<>();
        try { return json.readValue(String.valueOf(value), new TypeReference<LinkedHashMap<String,Fact>>() {}); }
        catch (Exception e) { throw new IllegalStateException("商品信息无法读取", e); }
    }
    private Map<String,Object> row(String sql, Object... args) {
        List<Map<String,Object>> rows = db.queryForList(sql, args);
        if (rows.isEmpty()) throw new CustomException("404", "记录不存在");
        return rows.get(0);
    }
    private int number(Object n) { return ((Number)n).intValue(); }
    private Map<String,Object> session(String id, boolean lock) {
        Map<String,Object> s = row("select * from guide_session where id=?" + (lock ? " for update" : ""), id);
        if (number(s.get("buyer_id")) != Access.userId()) Access.denied();
        return s;
    }
    public List<Map<String,Object>> sessions() {
        List<Map<String,Object>> saved = db.queryForList("select id,title,demand,version,updated_at from guide_session where buyer_id=? and archived=0 and version>0 order by updated_at desc limit 100", Access.userId());
        for (Map<String,Object> item : saved) item.put("title", GuideSessionTitles.from(decode(item.remove("demand"), Demand.class)));
        return saved;
    }
    public Map<String,Object> create(String title) {
        String id = UUID.randomUUID().toString(), now = DateUtil.now();
        String t = GuideRules.text(title, 120, "会话名称");
        db.update("insert into guide_session(id,buyer_id,title,demand,created_at,updated_at) values(?,?,?,?,?,?)", id, Access.userId(), t.isEmpty() ? "新的选购需求" : t, encode(new Demand()), now, now);
        return detail(id);
    }
    public Map<String,Object> detail(String id) {
        Map<String,Object> s = session(id, false);
        s.put("modelBudget",budget.status(id));
        Demand demand = decode(s.get("demand"), Demand.class);
        s.put("demand", demand);
        s.put("title", number(s.get("version")) > 0 ? GuideSessionTitles.from(demand) : "新的选购需求");
        s.put("messages", db.queryForList("select role,content,created_at from (select id,role,content,created_at from guide_message where session_id=? order by id desc limit 100) m order by id", id));
        return s;
    }
    // 外部模型调用不占用数据库行锁；版本检查防止旧回复覆盖并发修改。
    public ModelReply draft(String id, String message) {
        Map<String,Object> s = session(id, false);
        String text = GuideRules.text(message, 2000, "需求描述");
        if (text.isEmpty()) GuideRules.fail("请描述选购需求");
        List<Map<String,Object>> h = db.queryForList("select role,content from (select id,role,content from guide_message where session_id=? order by id desc limit 12) m order by id", id);
        if (!model.available()) throw new CustomException("503", "尚未配置模型服务，可先手动填写选购条件");
        budget.acquire(Access.userId(),id,"DRAFT");
        try {
            return model.extract(decode(s.get("demand"), Demand.class), h, text, db.queryForList("select name from category order by id",String.class));
        } catch(RuntimeException e) {budget.releaseSession(id,"DRAFT");throw e;}
    }
    @Transactional
    public Map<String,Object> confirm(String id, int expectedVersion, Demand demand, String userText) {
        Map<String,Object> s = session(id, true);
        if (number(s.get("version")) != expectedVersion) throw new CustomException("409", "需求已在其他页面修改，请刷新后确认");
        GuideRules.demand(demand); String now = DateUtil.now(); int version = expectedVersion + 1;
        String text = GuideRules.text(userText, 2000, "需求描述");
        String title = GuideSessionTitles.from(demand);
        db.update("update guide_session set demand=?,version=?,title=?,updated_at=? where id=?", encode(demand), version,title, now, id);
        db.update("insert into guide_demand_history(session_id,version,demand,created_at) values(?,?,?,?)", id, version, encode(demand), now);
        db.update("insert into guide_message(session_id,role,content,created_at) values(?,?,?,?)", id, "user", text.isEmpty() ? "手动调整了选购条件" : text, now);
        db.update("insert into guide_message(session_id,role,content,created_at) values(?,?,?,?)", id, "assistant", "选购条件已确认，已根据当前在售商品重新筛选。", now);
        return recommend(id);
    }
    private Product product(Map<String,Object> r) {
        Product p = new Product(); p.id = number(r.get("id")); p.sellerId = number(r.get("user_id"));
        p.name = (String) r.get("name"); p.category = (String) r.get("category"); p.img = (String) r.get("img");
        p.address = (String) r.get("address"); p.price = (java.math.BigDecimal) r.get("price");
        p.version = r.get("version") == null ? 0 : number(r.get("version"));
        p.updatedAt = r.get("updated_at") == null ? String.valueOf(r.get("date")) : String.valueOf(r.get("updated_at"));
        p.facts = facts(r.get("facts")); return p;
    }
    @Transactional
    public Map<String,Object> recommend(String id) {
        Map<String,Object> s = session(id, true);
        if (number(s.get("version")) == 0) GuideRules.fail("请先确认选购条件");
        Demand demand = decode(s.get("demand"), Demand.class);
        // 参数化 SQL 查询真实商品，模型无法传入 SQL、表名或商品ID。
        List<Product> products = new ArrayList<>();
        StringBuilder sql = new StringBuilder("select g.*,p.facts,p.version,p.updated_at from goods g left join goods_profile p on p.goods_id=g.id where g.archived=0 and g.status='通过' and g.sale_status='上架' and g.user_id<>? and not exists(select 1 from trade_reservation t where t.goods_id=g.id)");
        List<Object> args = new ArrayList<>(); args.add(Access.userId());
        if (!demand.keyword.isEmpty()) { sql.append(" and g.name like ? escape '!' "); args.add("%" + demand.keyword.replace("!","!!").replace("%","!%").replace("_","!_") + "%"); }
        if (!demand.category.isEmpty()) { sql.append(" and g.category=?"); args.add(demand.category); }
        if (demand.maxPrice != null) { sql.append(" and g.price<=?"); args.add(demand.maxPrice); }
        for (Map<String,Object> r : db.queryForList(sql.toString(), args.toArray())) products.add(product(r));
        List<Candidate> candidates = engine.match(demand, products);
        int count = candidates.size();
        if (count > 50) candidates = new ArrayList<>(candidates.subList(0, 50));
        Map<String,Object> result = new LinkedHashMap<>(); result.put("demand", demand); result.put("version", s.get("version"));
        result.put("candidates", candidates); result.put("total", count); result.put("catalogSignature", catalogSignature());
        String encoded = encode(result), fingerprint = DigestUtil.sha256Hex(encoded);
        List<Map<String,Object>> previous = db.queryForList("select fingerprint,result,created_at from guide_recommendation where session_id=? order by id desc limit 1", id);
        boolean changed = previous.isEmpty() || !fingerprint.equals(previous.get(0).get("fingerprint"));
        if (changed) db.update("insert into guide_recommendation(session_id,demand_version,fingerprint,result,created_at) values(?,?,?,?,?)", id, s.get("version"), fingerprint, encoded, DateUtil.now());
        Map<String,Object> old = previous.isEmpty() ? null : decode(previous.get(0).get("result"), Map.class);
        result.put("changes", RecommendationChanges.compare(old, decode(encoded, Map.class)));
        result.put("changed", changed); result.put("checkedAt", DateUtil.now());
        return result;
    }
    private String catalogSignature() {
        return DigestUtil.sha256Hex(encode(db.queryForList("select g.id,g.name,g.price,g.category,g.status,g.sale_status,p.version,case when t.goods_id is null then 0 else 1 end occupied from goods g left join goods_profile p on p.goods_id=g.id left join trade_reservation t on t.goods_id=g.id where g.user_id<>? order by g.id", Access.userId())));
    }
    public Map<String,Object> updateStatus(String id) {
        Map<String,Object> s=session(id,false); Map<String,Object> result=new LinkedHashMap<>();
        List<Map<String,Object>> records=db.queryForList("select demand_version,result from guide_recommendation where session_id=? order by id desc limit 1",id);
        boolean pending=false;
        if(!records.isEmpty()) {
            Map<String,Object> stored=decode(records.get(0).get("result"),Map.class);
            pending=number(s.get("version"))!=number(records.get(0).get("demand_version")) || !catalogSignature().equals(stored.get("catalogSignature"));
        }
        result.put("pending",pending);result.put("version",s.get("version"));return result;
    }
    public Map<String,Object> explanation(String id, int goodsId) {
        Map<String,Object> result = recommend(id);
        @SuppressWarnings("unchecked") List<Candidate> candidates=(List<Candidate>)result.get("candidates");
        Candidate item=candidates.stream().filter(c -> c.product.id==goodsId).findFirst().orElseThrow(() -> new CustomException("409","商品已不在当前候选范围，请刷新"));
        Map<String,Object> out=new LinkedHashMap<>();if(model.available())budget.acquire(Access.userId(),id,"EXPLAIN");out.put("text",model.explain(item.product.name,item.reasons));out.put("evidence",item.reasons);out.put("productVersion",item.product.version);out.put("demandVersion",result.get("version"));return out;
    }
    public List<Map<String,Object>> questions(String id) {
        Map<String,Object> result = recommend(id);
        Demand demand = (Demand) result.get("demand");
        @SuppressWarnings("unchecked") List<Candidate> candidates = (List<Candidate>) result.get("candidates");
        List<Map<String,Object>> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<Criterion> ordered = new ArrayList<>(demand.criteria);
        ordered.sort(Comparator.comparing(c -> !c.required));
        for (Criterion c : ordered) for (Candidate item : candidates) {
            String identity = item.product.id + ":" + c.field;
            if (!item.missingFields.contains(c.field) || !seen.add(identity)) continue;
            List<Map<String,Object>> prior = db.queryForList("select id,status,question,answer from supplement_inquiry where buyer_id=? and goods_id=? and field_name=? order by created_at desc limit 1", Access.userId(), item.product.id, c.field);
            // 未答复或无法确认的原记录仍可查看；不反复建议同一问题。
            if (!prior.isEmpty() && ("OPEN".equals(prior.get(0).get("status")) || "UNKNOWN".equals(prior.get(0).get("status")))) continue;
            Map<String,Object> q = new LinkedHashMap<>();
            q.put("goodsId", item.product.id); q.put("goodsName", item.product.name); q.put("field", c.field); q.put("required", c.required); q.put("sessionId", id);
            String requirements = encode(demand.criteria.stream().filter(x -> x.field.equals(c.field)).collect(java.util.stream.Collectors.toList()));
            String fallback = "您好，请确认“" + item.product.name + "”的" + GuideRules.ALL_FIELDS.get(c.field) + "，我的要求为" + c.value + "，请说明实际情况。";
            if(model.available())budget.acquire(Access.userId(),id,"QUESTION");
            q.put("question", model.question(item.product.name, c.field, requirements, fallback)); out.add(q);
            if (out.size() == 3) return out;
        }
        return out;
    }
    public List<Map<String,Object>> history(String id) {
        session(id, false);
        List<Map<String,Object>> rows = db.queryForList("select id,demand_version,result,created_at from guide_recommendation where session_id=? order by id desc limit 30", id);
        for (Map<String,Object> r : rows) r.put("result", decode(r.get("result"), Map.class));
        for (int i=0; i<rows.size(); i++) {
            @SuppressWarnings("unchecked") Map<String,Object> current = (Map<String,Object>) rows.get(i).get("result");
            @SuppressWarnings("unchecked") Map<String,Object> previous = i+1 < rows.size() ? (Map<String,Object>) rows.get(i+1).get("result") : null;
            rows.get(i).put("changes", RecommendationChanges.compare(previous, current));
        }
        return rows;
    }
    public Map<String,Object> profile(int goodsId) {
        Map<String,Object> goods = row("select id,user_id,status,category from goods where id=?", goodsId);
        com.example.entity.Account account = Access.account();
        if (!"通过".equals(goods.get("status")) && !"ADMIN".equals(account.getRole()) && number(goods.get("user_id")) != account.getId()) throw new CustomException("404", "商品暂未公开");
        List<Map<String,Object>> profiles = db.queryForList("select * from goods_profile where goods_id=?", goodsId);
        Map<String,Object> p = new LinkedHashMap<>(); p.put("version", profiles.isEmpty() ? 0 : profiles.get(0).get("version"));
        p.put("fields", GuideRules.fieldsFor(String.valueOf(goods.get("category"))));
        p.put("options",GuideRules.OPTIONS);
        p.put("facts", profiles.isEmpty() ? new LinkedHashMap<>() : facts(profiles.get(0).get("facts")));
        return p;
    }
    @Transactional
    public Map<String,Object> saveFacts(int goodsId, int expectedVersion, Map<String,String> input) {
        Map<String,Object> goods = row("select * from goods where id=? for update", goodsId);
        if (number(goods.get("user_id")) != Access.userId()) Access.denied();
        Map<String,Object> profile = profile(goodsId);
        if (number(profile.get("version")) != expectedVersion) throw new CustomException("409", "商品信息已更新，请刷新后再保存");
        if (input == null || input.size() > GuideRules.ALL_FIELDS.size()) GuideRules.fail("请填写商品信息");
        @SuppressWarnings("unchecked") Map<String,Fact> facts = (Map<String,Fact>)profile.get("facts");
        for (Map.Entry<String,String> entry : input.entrySet()) setFact(facts, entry.getKey(), entry.getValue(), null);
        persistFacts(goodsId, expectedVersion + 1, facts);
        return profile(goodsId);
    }
    private void setFact(Map<String,Fact> facts, String field, String value, String inquiry) {
        String v = GuideRules.fact(field, value);
        if (v.isEmpty()) facts.remove(field);
        else {
            Fact previous = facts.get(field);
            // 编辑其他字段时，不重写未变化内容的原确认来源和时间。
            if (inquiry == null && previous != null && v.equals(previous.value)) return;
            Fact f = new Fact(); f.value = v; f.sellerId = Access.userId(); f.updatedAt = DateUtil.now(); f.inquiryId = inquiry;
            facts.put(field, f);
        }
    }
    private void persistFacts(int goodsId, int version, Map<String,Fact> facts) {
        String data = encode(facts), now = DateUtil.now();
        db.update("insert into goods_profile(goods_id,version,facts,updated_at) values(?,?,?,?) on duplicate key update version=values(version),facts=values(facts),updated_at=values(updated_at)", goodsId, version, data, now);
        db.update("insert into goods_fact_history(goods_id,version,seller_id,facts,created_at) values(?,?,?,?,?)", goodsId, version, Access.userId(), data, now);
    }
    @Transactional
    public Map<String,Object> inquire(String sessionId, int goodsId, String field, String question) {
        Map<String,Object> s = session(sessionId, true);
        if (number(s.get("version")) == 0) GuideRules.fail("请先确认需求");
        Map<String,Object> g = row("select * from goods where id=? for update", goodsId);
        if (!"通过".equals(g.get("status")) || !"上架".equals(g.get("sale_status"))) GuideRules.fail("商品已不可购买");
        if (number(g.get("user_id")) == Access.userId()) GuideRules.fail("不能询问自己的商品");
        Demand demand = decode(s.get("demand"), Demand.class);
        GuideRules.fact(field, "");
        if (!demand.criteria.stream().anyMatch(c -> field.equals(c.field))) GuideRules.fail("请选择当前需求涉及的信息");
        GuideRules.fact(field, ""); String q = GuideRules.text(question, 1000, "询问内容");
        if (q.isEmpty()) GuideRules.fail("请输入询问内容");
        List<Map<String,Object>> pending = db.queryForList("select * from supplement_inquiry where buyer_id=? and goods_id=? and field_name=? and status='OPEN'", Access.userId(), goodsId, field);
        if (!pending.isEmpty()) return pending.get(0);
        String id = UUID.randomUUID().toString();
        db.update("insert into supplement_inquiry(id,session_id,goods_id,buyer_id,seller_id,field_name,question,demand_version,product_version,created_at) values(?,?,?,?,?,?,?,?,?,?)", id, sessionId, goodsId, Access.userId(), g.get("user_id"), field, q, s.get("version"), profile(goodsId).get("version"), DateUtil.now());
        ChatInfo message = new ChatInfo(); message.setChatUserId(number(g.get("user_id")));
        message.setText("【商品信息询问】" + g.get("name") + "：" + q + "。请到“信息补充”页面答复。"); chat.add(message);
        return row("select * from supplement_inquiry where id=?", id);
    }
    public List<Map<String,Object>> inquiries(boolean seller) {
        return db.queryForList("select i.*,g.name goods_name from supplement_inquiry i left join goods g on g.id=i.goods_id where i." + (seller ? "seller_id" : "buyer_id") + "=? order by i.created_at desc limit 200", Access.userId());
    }
    @Transactional
    public void answer(String id, String value, boolean unknown, int expectedVersion) {
        // 先锁商品再锁询问；与商品编辑使用相同加锁顺序。
        Map<String,Object> initial = row("select * from supplement_inquiry where id=?", id);
        int goodsId = number(initial.get("goods_id"));
        Map<String,Object> g = row("select * from goods where id=? for update", goodsId);
        Map<String,Object> i = row("select * from supplement_inquiry where id=? for update", id);
        if (number(i.get("seller_id")) != Access.userId() || number(g.get("user_id")) != Access.userId()) Access.denied();
        if (!"OPEN".equals(i.get("status"))) throw new CustomException("409", "该询问已答复，请通过商品编辑更正信息");
        Map<String,Object> p = profile(goodsId);
        if (number(p.get("version")) != expectedVersion) throw new CustomException("409", "商品信息已变化，请重新查看后答复");
        String answer = unknown ? "无法确认" : GuideRules.fact(String.valueOf(i.get("field_name")), value);
        if (answer.isEmpty()) GuideRules.fail("请填写答复或选择无法确认");
        if (!unknown) {
            @SuppressWarnings("unchecked") Map<String,Fact> facts = (Map<String,Fact>)p.get("facts");
            setFact(facts, String.valueOf(i.get("field_name")), answer, id);
            persistFacts(goodsId, expectedVersion + 1, facts);
        }
        db.update("update supplement_inquiry set answer=?,status=?,answered_at=? where id=?", answer, unknown ? "UNKNOWN" : "ANSWERED", DateUtil.now(), id);
        ChatInfo message = new ChatInfo(); message.setChatUserId(number(i.get("buyer_id")));
        message.setText("【卖家已答复】" + g.get("name") + "的" + GuideRules.ALL_FIELDS.get(i.get("field_name")) + "：" + answer + "。在智能导购中刷新可查看最新结果。"); chat.add(message);
    }
}
