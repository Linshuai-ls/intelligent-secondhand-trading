package com.example.guide;

import com.example.exception.CustomException;
import com.example.guide.GuideModels.*;
import java.math.BigDecimal;
import java.util.*;

/** 模型、表单与卖家补充使用同一字段白名单；模型不能执行 SQL。 */
public final class GuideRules {
    public static final Map<String, String> FIELDS;
    public static final Set<String> NUMERIC = new HashSet<>(Arrays.asList("usageMonths", "memoryGb", "storageGb", "weightKg"));
    static {
        Map<String,String> m = new LinkedHashMap<>();
        m.put("condition", "成色"); m.put("repairHistory", "维修情况"); m.put("accessories", "配件");
        m.put("usageMonths", "使用月数"); m.put("brand", "品牌"); m.put("memoryGb", "内存（GB）");
        m.put("storageGb", "存储容量（GB）"); m.put("weightKg", "重量（kg）");
        FIELDS = Collections.unmodifiableMap(m);
    }
    private GuideRules() {}
    public static String text(String value, int limit, String label) {
        String s = value == null ? "" : value.trim();
        if (s.length() > limit) fail(label + "过长");
        return s;
    }
    public static String fact(String field, String value) {
        if (!FIELDS.containsKey(field)) fail("不支持的商品信息字段");
        String v = text(value, 200, "商品信息");
        if (NUMERIC.contains(field) && !v.isEmpty()) {
            try {
                BigDecimal n = new BigDecimal(v);
                if (n.signum() < 0 || n.compareTo(new BigDecimal("1000000")) > 0) fail("数值超出范围");
                return n.stripTrailingZeros().toPlainString();
            } catch (NumberFormatException e) { fail(FIELDS.get(field) + "须填写数字"); }
        }
        if ("repairHistory".equals(field) && !v.isEmpty() && !Arrays.asList("未维修", "维修过").contains(v)) fail("请选择维修情况");
        if ("condition".equals(field) && !v.isEmpty() && !Arrays.asList("全新", "九成新", "八成新", "七成及以下").contains(v)) fail("请选择成色");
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
            if (conflict) throw new DemandConflictException(FIELDS.get(a.field) + "的必需条件相互矛盾，请调整后再确认");
        }
        return d;
    }
    public static void fail(String message) { throw new CustomException("400", message); }
}
