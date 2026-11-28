package com.example.guide;

import java.util.*;

/** 商品分类使用业务大类，兼容早期数据中的具体物品名称。 */
public final class CategoryCatalog {
    private CategoryCatalog() {}
    public static final Map<String,String> ALIASES;
    static {
        Map<String,String> m=new LinkedHashMap<>();
        m.put("图书","图书与学习用品");m.put("耳机音箱","数码影音");m.put("乐器","兴趣与娱乐");
        for(String s:Arrays.asList("篮球","足球","自行车","电动车"))m.put(s,"运动与户外");
        m.put("手机","手机与平板");m.put("笔记本平板","电脑与配件");m.put("电脑","电脑与配件");
        m.put("家居","家居日用");m.put("穿搭","服饰与鞋包");
        ALIASES=Collections.unmodifiableMap(m);
    }
    public static String normalize(String name) {
        String value=name==null?"":name.trim();return ALIASES.getOrDefault(value,value);
    }
}
