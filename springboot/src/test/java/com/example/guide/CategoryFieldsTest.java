package com.example.guide;
import org.junit.jupiter.api.Test;
import com.example.guide.GuideModels.*;
import static org.junit.jupiter.api.Assertions.*;
class CategoryFieldsTest {
 @Test void validatesCategoryFieldsAndNumericalBounds(){
  assertTrue(GuideRules.fieldsFor("图书与学习用品").containsKey("missingPages"));
  assertFalse(GuideRules.fieldsFor("图书与学习用品").containsKey("voltage"));
  assertEquals("92",GuideRules.fact("batteryHealth","92.0"));
  assertThrows(RuntimeException.class,()->GuideRules.fact("batteryHealth","101"));
  assertThrows(RuntimeException.class,()->GuideRules.fact("missingPages","凭空值"));
  Demand d=new Demand();d.category="图书与学习用品";Criterion c=new Criterion();c.field="voltage";c.value="220";d.criteria.add(c);
  assertThrows(RuntimeException.class,()->GuideRules.demand(d));
 }
 @Test void usesBroadCategoriesForLegacyProductNames(){assertEquals("运动与户外",CategoryCatalog.normalize("篮球"));assertEquals("电脑与配件",CategoryCatalog.normalize("笔记本平板"));assertEquals("家具",CategoryCatalog.normalize("家具"));}
 @Test void supportsBookAndPhoneCriteria(){
  Demand d=new Demand();d.category="图书与学习用品";Criterion c=new Criterion();c.field="missingPages";c.value="无缺页";c.required=true;d.criteria.add(c);
  assertDoesNotThrow(()->GuideRules.demand(d));
  d.category="手机与平板";d.criteria.clear();c=new Criterion();c.field="batteryHealth";c.op="GTE";c.value="85";d.criteria.add(c);
  assertDoesNotThrow(()->GuideRules.demand(d));
 }
}
