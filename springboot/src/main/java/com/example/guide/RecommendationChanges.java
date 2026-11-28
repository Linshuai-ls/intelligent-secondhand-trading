package com.example.guide;
import java.util.*;
/** 对比保存的完整依据快照，不使用模型推测变化原因。 */
public final class RecommendationChanges {
    private RecommendationChanges() {}
    @SuppressWarnings("unchecked")
    private static Map<String,Map<String,Object>> items(Map<String,Object> snapshot) {
        Map<String,Map<String,Object>> out = new LinkedHashMap<>();
        if (snapshot != null && snapshot.get("candidates") instanceof List) for (Object o : (List<?>)snapshot.get("candidates")) {
            Map<String,Object> c = (Map<String,Object>)o;
            Map<String,Object> p = (Map<String,Object>)c.get("product"); out.put(String.valueOf(p.get("id")),c);
        }
        return out;
    }
    @SuppressWarnings("unchecked")
    public static List<String> compare(Map<String,Object> old, Map<String,Object> current) {
        List<String> changes = new ArrayList<>();
        if (old == null) { changes.add("首次记录推荐依据"); return changes; }
        if (!Objects.equals(old.get("demand"), current.get("demand"))) changes.add("买家调整了选购条件，已按新条件重新筛选");
        Map<String,Map<String,Object>> before=items(old), after=items(current);
        for (String id : before.keySet()) if (!after.containsKey(id)) changes.add(((Map<?,?>)before.get(id).get("product")).get("name") + "：已移出本次候选范围（条件、在售状态或前50名范围发生变化）");
        for (String id : after.keySet()) {
            Map<String,Object> b=before.get(id), a=after.get(id); Map<String,Object> p=(Map<String,Object>)a.get("product");
            if (b==null) { changes.add(p.get("name") + "：进入本次候选范围"); continue; }
            Map<String,Object> bp=(Map<String,Object>)b.get("product");
            Map<String,Object> facts=(Map<String,Object>)p.get("facts"), oldFacts=(Map<String,Object>)bp.get("facts");
            Set<String> fields=new LinkedHashSet<>(); if(facts!=null) fields.addAll(facts.keySet()); if(oldFacts!=null) fields.addAll(oldFacts.keySet());
            for(String f:fields) if(!Objects.equals(facts==null?null:facts.get(f),oldFacts==null?null:oldFacts.get(f))) {
                Object ov=oldFacts==null?null:oldFacts.get(f), nv=facts==null?null:facts.get(f);
                changes.add(p.get("name") + " · " + GuideRules.ALL_FIELDS.getOrDefault(f,f) + "：" + (ov==null?"未填写":((Map<?,?>)ov).get("value")) + " → " + (nv==null?"未填写":((Map<?,?>)nv).get("value")));
            }
            if(!Objects.equals(bp.get("price"),p.get("price"))) changes.add(p.get("name")+"：价格从"+bp.get("price")+"变为"+p.get("price"));
            if(!Objects.equals(b.get("score"),a.get("score"))) changes.add(p.get("name")+"：偏好得分从"+b.get("score")+"变为"+a.get("score"));
        }
        if(changes.isEmpty() && !old.equals(current)) changes.add("商品信息版本或排序发生变化，已重新核对推荐依据");
        return changes;
    }
}
