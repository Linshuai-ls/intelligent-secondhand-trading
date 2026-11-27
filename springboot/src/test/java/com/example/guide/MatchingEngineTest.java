package com.example.guide;

import com.example.guide.GuideModels.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MatchingEngineTest {
    private final MatchingEngine engine = new MatchingEngine();
    private Product product(int id, String repair, String memory) {
        Product p = new Product(); p.id = id; p.name="学习笔记本"; p.price=new BigDecimal("2500"); p.updatedAt="2026-11-27 10:00:00";
        if (repair!=null) { Fact f=new Fact(); f.value=repair; f.updatedAt="2026-11-27"; p.facts.put("repairHistory",f); }
        if (memory!=null) { Fact f=new Fact(); f.value=memory; f.updatedAt="2026-11-27"; p.facts.put("memoryGb",f); }
        return p;
    }
    private Criterion rule(String field,String op,String value,boolean required,int weight) {
        Criterion c=new Criterion();c.field=field;c.op=op;c.value=value;c.required=required;c.weight=weight;return c;
    }
    @Test void excludesKnownHardConflictButDoesNotInventMissingFacts() {
        Demand d=new Demand();d.maxPrice=new BigDecimal("3000");d.criteria.add(rule("repairHistory","EQ","未维修",true,1));
        List<Candidate> result=engine.match(d,Arrays.asList(product(1,"维修过","16"),product(2,null,"16"),product(3,"未维修","8")));
        assertEquals(2,result.size());
        Candidate missing=result.stream().filter(c->c.product.id==2).findFirst().get();
        assertEquals(Collections.singletonList("repairHistory"),missing.missingFields);
        assertTrue(missing.reasons.stream().anyMatch(r->r.contains("尚未填写")));
        assertFalse(missing.product.facts.containsKey("repairHistory"));
    }
    @Test void weightsPreferencesAndSeparatesUnknownFromConflict() {
        Demand d=new Demand();d.criteria.add(rule("memoryGb","GTE","16",false,2));d.criteria.add(rule("repairHistory","NEQ","维修过",false,1));
        List<Candidate> result=engine.match(d,Arrays.asList(product(1,"未维修","8"),product(2,null,"16")));
        assertEquals(2,result.get(0).product.id);assertEquals(2d/3,result.get(0).score,0.00001);
        assertEquals(1d/3,result.get(1).score,0.00001);
        assertTrue(result.get(1).reasons.stream().anyMatch(r->r.contains("不符合该偏好")));
    }
    @Test void breaksTiesByLatestProductThenId() {
        Product a=product(1,null,null),b=product(2,null,null);a.updatedAt="2026-11-28";
        assertEquals(1,engine.match(new Demand(),Arrays.asList(b,a)).get(0).product.id);
        a.updatedAt=b.updatedAt;assertEquals(2,engine.match(new Demand(),Arrays.asList(a,b)).get(0).product.id);
    }
    @Test void rejectsUnsafeOrInvalidConditions() {
        Demand d=new Demand();d.criteria.add(rule("select * from user","EQ","x",true,1));
        assertThrows(RuntimeException.class,()->engine.match(d,Collections.emptyList()));
        d.criteria.clear();d.criteria.add(rule("memoryGb","GTE","not-a-number",true,1));
        assertThrows(RuntimeException.class,()->engine.match(d,Collections.emptyList()));
    }
    @Test void enforcesBudgetAndTitleWithoutInferringFromDescription() {
        Demand d=new Demand();d.maxPrice=new BigDecimal("2000");assertTrue(engine.match(d,Arrays.asList(product(1,null,null))).isEmpty());
        d.maxPrice=null;d.keyword="手机";assertTrue(engine.match(d,Arrays.asList(product(1,null,null))).isEmpty());
    }
}
