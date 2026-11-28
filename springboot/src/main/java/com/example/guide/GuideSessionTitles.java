package com.example.guide;

import com.example.guide.GuideModels.Demand;
import java.util.ArrayList;
import java.util.List;

/** 用已确认的需求生成列表名称，不使用会话编号或某一轮修改指令。 */
final class GuideSessionTitles {
    private GuideSessionTitles() {}

    static String from(Demand demand) {
        List<String> parts = new ArrayList<>();
        String subject = clean(demand.keyword);
        if (subject.isEmpty()) subject = clean(demand.category);
        if (subject.isEmpty()) subject = clean(demand.purpose);
        parts.add(subject.isEmpty() ? "商品选购" : shorten(subject, 32));
        if (demand.maxPrice != null) parts.add("预算" + demand.maxPrice.stripTrailingZeros().toPlainString() + "元");
        return shorten(String.join(" · ", parts), 60);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private static String shorten(String value, int length) {
        return value.codePointCount(0, value.length()) <= length ? value
                : value.substring(0, value.offsetByCodePoints(0, length - 1)) + "…";
    }
}
