package com.example.common.config;

import cn.hutool.core.util.ObjectUtil;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.example.common.Constants;
import com.example.common.enums.ResultCodeEnum;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.exception.CustomException;
import com.example.service.AdminService;
import com.example.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * jwt拦截器
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(JwtInterceptor.class);

    @Resource
    private AdminService adminService;
    @Resource private com.example.admin.RoleAccess roleAccess;
   /* @Resource
    private BusinessService businessService;*/
    @Resource
    private UserService userService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if("GET".equals(request.getMethod()) && request.getServletPath().startsWith("/files/"))return true;
        // 1. 从http请求的header中获取token
        String token = request.getHeader(Constants.TOKEN);
        if (ObjectUtil.isEmpty(token)) {
            // 如果没拿到，从参数里再拿一次
            token = request.getParameter(Constants.TOKEN);
        }
        // 2. 开始执行认证
        if (ObjectUtil.isEmpty(token)) {
            throw new CustomException(ResultCodeEnum.TOKEN_INVALID_ERROR);
        }
        Account account = null;
        try {
            // 解析token获取存储的数据
            String userRole = JWT.decode(token).getAudience().get(0);
            String userId = userRole.split("-")[0];
            String role = userRole.split("-")[1];
            // 根据userId查询数据库
            if (RoleEnum.ADMIN.name().equals(role)) {
                account = adminService.selectById(Integer.valueOf(userId));
            }/*else if (RoleEnum.BUSINESS.name().equals(role)) {
                account = businessService.selectById(Integer.valueOf(userId));
            }*/else if (RoleEnum.USER.name().equals(role)) {
                account = userService.selectById(Integer.valueOf(userId));
            }
        } catch (Exception e) {
            log.debug("登录身份解析失败", e);
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        if (ObjectUtil.isNull(account)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        try {
            // 用户密码加签验证 token
            com.example.utils.TokenUtils.verify(token, account.getPassword());
        } catch (JWTVerificationException e) {
            log.debug("登录令牌校验失败", e);
            throw new CustomException(ResultCodeEnum.TOKEN_CHECK_ERROR);
        }
        request.setAttribute("authenticatedAccount", account);
        // 管理入口只允许管理员；商品、订单和私人记录另做资源归属校验。
        String path = request.getServletPath();
        boolean adminPath = path.startsWith("/admin/")
                || ((path.startsWith("/category/") || path.startsWith("/notice/") || path.startsWith("/circles/"))
                    && !path.contains("/select"))
                || (path.startsWith("/user/") && !path.equals("/user/update") && !path.startsWith("/user/selectById/"));
        if (adminPath && !RoleEnum.ADMIN.name().equals(account.getRole())) throw new CustomException("403", "仅管理员可以操作");
        roleAccess.check(account, path);
        return true;
    }
}
