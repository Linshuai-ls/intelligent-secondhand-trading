package com.example.guide;
import com.example.guide.GuideModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ReportAcceptanceTest {
    Criterion rule(String field,String op,String value,boolean required) { Criterion c=new Criterion();c.field=field;c.op=op;c.value=value;c.required=required;return c; }
    @Test void rejectsContradictoryHardBoundsAndEqualityButAllowsNegotiablePreferences() {
        Demand d=new Demand();d.criteria.add(rule("memoryGb","GTE","32",true));d.criteria.add(rule("memoryGb","LTE","16",true));
        assertThrows(RuntimeException.class,()->GuideRules.demand(d));
        d.criteria.get(1).required=false;assertDoesNotThrow(()->GuideRules.demand(d));
        d.criteria.clear();d.criteria.add(rule("brand","EQ","A",true));d.criteria.add(rule("brand","NEQ","a",true));assertThrows(RuntimeException.class,()->GuideRules.demand(d));
        d.criteria.clear();d.criteria.add(rule("memoryGb","EQ","16.0",true));d.criteria.add(rule("memoryGb","NEQ","16",true));assertThrows(RuntimeException.class,()->GuideRules.demand(d));
    }
    @Test void evaluatesThirtyProductsAcrossTwentyDemandsAndSellerSupplement() {
        MatchingEngine engine=new MatchingEngine();List<Product> goods=new ArrayList<>();
        for(int i=1;i<=30;i++) { Product p=new Product();p.id=i;p.name="测试电脑";p.price=BigDecimal.valueOf(i*100);p.updatedAt="2026-11-27";
            if(i%3!=0){Fact f=new Fact();f.value=i%3==1?"未维修":"维修过";f.updatedAt="2026-11-27";p.facts.put("repairHistory",f);}goods.add(p); }
        for(int n=1;n<=20;n++) { Demand d=new Demand();d.maxPrice=BigDecimal.valueOf(n*100);d.criteria.add(rule("repairHistory","EQ","未维修",true));
            List<Candidate> actual=engine.match(d,goods);Set<Integer> expected=new HashSet<>();for(int i=1;i<=n;i++) if(i%3!=2)expected.add(i);
            Set<Integer> ids=new HashSet<>();for(Candidate c:actual){ids.add(c.product.id);assertEquals(c.product.id%3==0,c.missingFields.contains("repairHistory"));assertEquals(c.product.id%3==0?0:1,c.product.facts.size());}assertEquals(expected,ids);
            Product missing=goods.get(2);Fact supplied=new Fact();supplied.value="维修过";supplied.sellerId=2;supplied.updatedAt="2026-11-28";supplied.inquiryId="seller-confirmation";missing.facts.put("repairHistory",supplied);
            assertFalse(engine.match(d,goods).stream().anyMatch(c->c.product.id==3));missing.facts.clear();
        }
    }
    @Test void explainsChangedSellerFactsAndRemovedCandidates() throws Exception {
        ObjectMapper json=new ObjectMapper();Map<String,Object> before=json.readValue("{\"demand\":{},\"candidates\":[{\"product\":{\"id\":1,\"name\":\"电脑\",\"facts\":{}}}]}",Map.class);
        Map<String,Object> after=json.readValue("{\"demand\":{},\"candidates\":[{\"product\":{\"id\":1,\"name\":\"电脑\",\"facts\":{\"repairHistory\":{\"value\":\"未维修\"}}}}]}",Map.class);
        assertTrue(RecommendationChanges.compare(before,after).stream().anyMatch(x->x.contains("未填写 → 未维修")));
        after.put("candidates",Collections.emptyList());assertTrue(RecommendationChanges.compare(before,after).get(0).contains("移出"));
    }
    @Test void namesCategorySpecificFieldsInChangeHistory() throws Exception {
        ObjectMapper json=new ObjectMapper();
        Map<String,Object> before=json.readValue("{\"candidates\":[{\"product\":{\"id\":1,\"name\":\"图书\",\"facts\":{}}}]}",Map.class);
        Map<String,Object> after=json.readValue("{\"candidates\":[{\"product\":{\"id\":1,\"name\":\"图书\",\"facts\":{\"missingPages\":{\"value\":\"无缺页\"}}}}]}",Map.class);
        assertTrue(RecommendationChanges.compare(before,after).contains("图书 · 缺页情况：未填写 → 无缺页"));
    }
}
