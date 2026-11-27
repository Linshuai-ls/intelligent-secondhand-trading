package com.example.guide;

import com.example.guide.GuideModels.*;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.*;

/** 硬条件排除明确冲突；缺失字段保留为询问项，偏好按权重排序。 */
@Component
public class MatchingEngine {
    public List<Candidate> match(Demand demand, List<Product> products) {
        GuideRules.demand(demand);
        List<Candidate> result = new ArrayList<>();
        for (Product p : products) {
            if (p.price == null || p.price.signum() <= 0) continue;
            if (demand.maxPrice != null && p.price.compareTo(demand.maxPrice) > 0) continue;
            if (!demand.keyword.isEmpty() && !contains(p.name, demand.keyword)) continue;
            if (!demand.category.isEmpty() && !demand.category.equals(p.category)) continue;
            Candidate c = new Candidate(); c.product = p;
            if (demand.maxPrice != null) c.reasons.add("售价" + p.price + "元，在预算内");
            int total = 0, earned = 0; boolean excluded = false;
            for (Criterion rule : demand.criteria) {
                Fact f = p.facts.get(rule.field);
                String label = GuideRules.ALL_FIELDS.get(rule.field);
                if (!rule.required) total += rule.weight;
                if (f == null || f.value == null || f.value.trim().isEmpty()) {
                    if (!c.missingFields.contains(rule.field)) c.missingFields.add(rule.field);
                    c.reasons.add(label + "尚未填写，需询问卖家" + (rule.required ? "（必需条件）" : "（偏好暂不计分）"));
                } else {
                    boolean supports = supports(f.value, rule);
                    if (rule.required && !supports) { excluded = true; break; }
                    if (!rule.required && supports) earned += rule.weight;
                    c.reasons.add(label + "：" + f.value + (supports ? "，符合条件" : "，不符合该偏好") + "；卖家声明于" + f.updatedAt);
                }
            }
            if (!excluded) { c.score = total == 0 ? 0 : (double) earned / total; result.add(c); }
        }
        result.sort(Comparator.comparingDouble((Candidate c) -> c.score).reversed()
                .thenComparing(c -> c.product.updatedAt == null ? "" : c.product.updatedAt, Comparator.reverseOrder())
                .thenComparing(c -> c.product.id, Comparator.reverseOrder()));
        return result;
    }
    private boolean contains(String a, String b) { return a != null && a.toLowerCase(Locale.ROOT).contains(b.toLowerCase(Locale.ROOT)); }
    private boolean supports(String value, Criterion c) {
        switch (c.op) {
            case "NEQ": return !value.equalsIgnoreCase(c.value);
            case "CONTAINS": return contains(value, c.value);
            case "GTE": return new BigDecimal(value).compareTo(new BigDecimal(c.value)) >= 0;
            case "LTE": return new BigDecimal(value).compareTo(new BigDecimal(c.value)) <= 0;
            default: return value.equalsIgnoreCase(c.value);
        }
    }
}
