package com.example.utils;

import cn.hutool.core.date.DateUtil;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.example.entity.Account;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.util.Date;

public final class TokenUtils {
    // 开发时自动产生，部署时通过 JWT_SECRET 为各实例配置同一强密钥。
    private static final String SECRET = System.getenv("JWT_SECRET") == null || System.getenv("JWT_SECRET").trim().isEmpty()
            ? java.util.UUID.randomUUID().toString() + java.util.UUID.randomUUID() : System.getenv("JWT_SECRET");
    private TokenUtils() {}
    public static String createToken(String data, String sign) {
        return JWT.create().withAudience(data).withExpiresAt(DateUtil.offsetHour(new Date(), 2))
                .sign(Algorithm.HMAC256(SECRET + ":" + sign));
    }
    public static void verify(String token, String password) {
        JWT.require(Algorithm.HMAC256(SECRET + ":" + password)).build().verify(token);
    }
    /** 身份只能由 JwtInterceptor 验签后放入请求上下文。 */
    public static Account getCurrentUser() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) return new Account();
        Object account = attributes.getRequest().getAttribute("authenticatedAccount");
        return account instanceof Account ? (Account) account : new Account();
    }
}
