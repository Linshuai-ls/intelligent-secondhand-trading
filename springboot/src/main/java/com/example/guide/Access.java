package com.example.guide;

import com.example.entity.Account;
import com.example.exception.CustomException;
import com.example.utils.TokenUtils;

public final class Access {
    private Access() {}
    public static Account account() {
        Account a = TokenUtils.getCurrentUser();
        if (a.getId() == null) throw new CustomException("401", "请先登录");
        return a;
    }
    public static int userId() {
        Account a = account();
        if (!"USER".equals(a.getRole())) throw new CustomException("403", "请使用买家或卖家账号");
        return a.getId();
    }
    public static void admin() {
        if (!"ADMIN".equals(account().getRole())) throw new CustomException("403", "仅管理员可以操作");
    }
    public static void denied() { throw new CustomException("403", "无权操作此记录"); }
}
