package com.example.guide;

import com.example.exception.CustomException;
import com.example.guide.GuideModels.*;
import java.math.BigDecimal;
import java.util.*;

/** 模型、表单与卖家补充使用同一字段白名单；模型不能执行 SQL。 */
public final class GuideRules {
    public static final Map<String, String> FIELDS;
    public static final Map<String,String> ALL_FIELDS;
    public static final Set<String> NUMERIC = new HashSet<>(Arrays.asList("usageMonths", "memoryGb", "storageGb", "weightKg", "batteryHealth", "warrantyMonths", "voltage", "quantity"));
    static {
        Map<String,String> m = new LinkedHashMap<>();
        m.put("condition", "成色"); m.put("repairHistory", "维修情况"); m.put("accessories", "配件");
        m.put("usageMonths", "使用月数"); m.put("brand", "品牌"); m.put("memoryGb", "内存（GB）");
        m.put("storageGb", "存储容量（GB）"); m.put("weightKg", "重量（kg）");
        FIELDS = Collections.unmodifiableMap(m);
    }
    public static final Map<String,List<String>> OPTIONS;
    public static final Map<String,List<String>> CATEGORY_FIELDS;
    static {
        Map<String,String> extra=new LinkedHashMap<>(FIELDS);
        String[][] names={{"interface","接口"},{"screenCondition","屏幕情况"},{"powerAdapter","电源适配器"},{"batteryHealth","电池健康度（%）"},{"networkLock","网络锁"},{"annotations","页内划线"},{"missingPages","缺页情况"},{"edition","版次"},{"connection","连接方式"},{"functionalCondition","功能情况"},{"warrantyMonths","剩余保修（月）"},{"voltage","电压（V）"},{"cleanliness","清洁情况"},{"assembly","组装情况"},{"pickup","自提情况"},{"surfaceCondition","表面情况"},{"maintenance","保养情况"},{"wear","磨损情况"},{"stains","污渍情况"},{"packaging","包装情况"},{"partsComplete","部件完整性"},{"quantity","数量"},{"damage","破损情况"}};
        for(String[] n:names)extra.put(n[0],n[1]);
        ALL_FIELDS=Collections.unmodifiableMap(extra);
        Map<String,List<String>> opts=new LinkedHashMap<>();
        opts.put("condition",Arrays.asList("全新","九成新","八成新","七成及以下"));opts.put("repairHistory",Arrays.asList("未维修","维修过"));
        opts.put("screenCondition",Arrays.asList("无划痕","轻微划痕","明显划痕"));opts.put("powerAdapter",Arrays.asList("附带","无"));opts.put("networkLock",Arrays.asList("无锁","有锁"));
        opts.put("annotations",Arrays.asList("无划线","少量划线","多处划线"));opts.put("missingPages",Arrays.asList("无缺页","有缺页"));opts.put("connection",Arrays.asList("有线","无线"));
        opts.put("functionalCondition",Arrays.asList("正常","需维护"));opts.put("cleanliness",Arrays.asList("已清洁","需清洁","已清洗","未清洗"));opts.put("assembly",Arrays.asList("已组装","需组装"));
        opts.put("pickup",Arrays.asList("支持自提","不支持自提"));opts.put("surfaceCondition",Arrays.asList("无明显磕碰","轻微磕碰","明显磕碰"));opts.put("maintenance",Arrays.asList("已保养","未保养"));
        opts.put("wear",Arrays.asList("轻微磨损","明显磨损"));opts.put("stains",Arrays.asList("无污渍","有污渍"));opts.put("packaging",Arrays.asList("原包装","无原包装"));opts.put("partsComplete",Arrays.asList("齐全","不齐全"));opts.put("damage",Arrays.asList("无破损","有破损"));OPTIONS=Collections.unmodifiableMap(opts);
        Map<String,List<String>> groups=new LinkedHashMap<>();
        groups.put("电脑与配件",Arrays.asList("interface","screenCondition","powerAdapter"));groups.put("手机与平板",Arrays.asList("batteryHealth","screenCondition","networkLock"));
        groups.put("图书与学习用品",Arrays.asList("annotations","missingPages","edition"));groups.put("数码影音",Arrays.asList("connection","functionalCondition","warrantyMonths"));groups.put("家用电器",Arrays.asList("voltage","functionalCondition","cleanliness"));
        groups.put("家具",Arrays.asList("assembly","pickup","surfaceCondition"));groups.put("运动与户外",Arrays.asList("functionalCondition","maintenance","wear"));groups.put("服饰与鞋包",Arrays.asList("cleanliness","stains","wear"));groups.put("兴趣与娱乐",Arrays.asList("functionalCondition","packaging","partsComplete"));groups.put("家居日用",Arrays.asList("cleanliness","quantity","damage"));CATEGORY_FIELDS=Collections.unmodifiableMap(groups);
    }
    public static Map<String,String> fieldsFor(String category) {
        Map<String,String> out=new LinkedHashMap<>(FIELDS);
        for(String f:CATEGORY_FIELDS.getOrDefault(category,Collections.emptyList()))out.put(f,ALL_FIELDS.get(f));return out;
    }
    private GuideRules() {}
    public static String text(String value, int limit, String label) {
        String s = value == null ? "" : value.trim();
        if (s.length() > limit) fail(label + "过长");
        return s;
    }
    public static String fact(String field, String value) {
        if (!ALL_FIELDS.containsKey(field)) fail("不支持的商品信息字段");
        String v = text(value, 200, "商品信息");
        if (NUMERIC.contains(field) && !v.isEmpty()) {
            try {
                BigDecimal n = new BigDecimal(v);
                if (n.signum() < 0 || n.compareTo(new BigDecimal("1000000")) > 0) fail("数值超出范围");
                v = n.stripTrailingZeros().toPlainString();
            } catch (NumberFormatException e) { fail(ALL_FIELDS.get(field) + "须填写数字"); }
        }
        if ("repairHistory".equals(field) && !v.isEmpty() && !Arrays.asList("未维修", "维修过").contains(v)) fail("请选择维修情况");
        if ("condition".equals(field) && !v.isEmpty() && !Arrays.asList("全新", "九成新", "八成新", "七成及以下").contains(v)) fail("请选择成色");
        if (OPTIONS.containsKey(field) && !v.isEmpty() && !OPTIONS.get(field).contains(v)) fail("请选择有效的"+ALL_FIELDS.get(field));
        if ("batteryHealth".equals(field) && !v.isEmpty() && new BigDecimal(v).compareTo(new BigDecimal("100"))>0) fail("电池健康度不能超过100%");
        return v;
    }
    public static Demand demand(Demand d) {
        if (d == null) fail("请确认选购条件");
        d.keyword = text(d.keyword, 80, "关键词");
        d.category = text(d.category, 80, "分类");
        d.purpose = text(d.purpose, 500, "用途");
        if (d.maxPrice != null && (d.maxPrice.signum() <= 0 || d.maxPrice.compareTo(new BigDecimal("99999999")) > 0)) fail("预算须为合理的正数");
        if (d.criteria == null) d.criteria = new ArrayList<>();
        if (d.criteria.size() > 16) fail("最多设置16项条件");
        Set<String> seen = new HashSet<>();
        for (Criterion c : d.criteria) {
            if (c == null) fail("选购条件不能为空");
            c.value = fact(c.field, c.value);
            if (!d.category.isEmpty() && !FIELDS.containsKey(c.field) && !fieldsFor(d.category).containsKey(c.field)) fail("该类别不适用此商品字段");
            if (c.value.isEmpty()) fail("请填写选购条件的值");
            if (!Arrays.asList("EQ", "NEQ", "CONTAINS", "GTE", "LTE").contains(c.op)) fail("不支持的比较方式");
            if (("GTE".equals(c.op) || "LTE".equals(c.op)) && !NUMERIC.contains(c.field)) fail("只有数值字段支持大小比较");
            if (NUMERIC.contains(c.field) && "CONTAINS".equals(c.op)) fail("数值字段不能使用包含比较");
            if (c.weight != 1 && c.weight != 2) fail("偏好权重只能为1或2");
            if (!seen.add(c.field + ":" + c.op)) fail("存在重复选购条件");
        }
        for (Criterion a : d.criteria) for (Criterion b : d.criteria) {
            if (a == b || !a.required || !b.required || !a.field.equals(b.field)) continue;
            boolean conflict = false;
            if ("EQ".equals(a.op)) {
                if (NUMERIC.contains(a.field)) {
                    int cmp = new BigDecimal(a.value).compareTo(new BigDecimal(b.value));
                    conflict = ("EQ".equals(b.op) && cmp != 0) || ("NEQ".equals(b.op) && cmp == 0)
                        || ("GTE".equals(b.op) && cmp < 0) || ("LTE".equals(b.op) && cmp > 0);
                } else conflict = ("EQ".equals(b.op) && !a.value.equalsIgnoreCase(b.value))
                    || ("NEQ".equals(b.op) && a.value.equalsIgnoreCase(b.value))
                    || ("CONTAINS".equals(b.op) && !a.value.toLowerCase(Locale.ROOT).contains(b.value.toLowerCase(Locale.ROOT)));
            }
            if ("GTE".equals(a.op) && "LTE".equals(b.op)) {
                int cmp = new BigDecimal(a.value).compareTo(new BigDecimal(b.value));
                conflict = cmp > 0 || (cmp == 0 && d.criteria.stream().anyMatch(c -> c.required && c.field.equals(a.field) && "NEQ".equals(c.op) && new BigDecimal(c.value).compareTo(new BigDecimal(a.value)) == 0));
            }
            if (conflict) throw new DemandConflictException(ALL_FIELDS.get(a.field) + "的必需条件相互矛盾，请调整后再确认");
        }
        return d;
    }
    public static void fail(String message) { throw new CustomException("400", message); }
}
