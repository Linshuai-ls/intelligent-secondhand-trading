package com.example.service;

import com.auth0.jwt.JWT;
import com.example.entity.Account;
import com.example.utils.TokenUtils;
import org.springframework.stereotype.Component;
import com.example.common.config.SocketConfigurator;
import javax.annotation.Resource;
import javax.websocket.*;
import javax.websocket.server.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** 连接须验签；消息内容通过带权限校验的 HTTP 接口读取，不向全站广播。 */
@Component
@ServerEndpoint(value="/chatServer/{userId}", configurator=SocketConfigurator.class)
public class WebSocketServer {
    public static final Map<Integer, Session> sessionMap = new ConcurrentHashMap<>();
    @Resource private UserService users;
    @Resource private com.example.admin.RoleAccess roleAccess;
    @OnOpen public void open(Session session, @PathParam("userId") Integer id) throws java.io.IOException {
        try {
            List<String> tokens = session.getRequestParameterMap().get("token");
            if (tokens == null || tokens.size() != 1) throw new IllegalArgumentException();
            String token = tokens.get(0), audience = JWT.decode(token).getAudience().get(0);
            if (!(id + "-USER").equals(audience)) throw new IllegalArgumentException();
            Account user = users.selectById(id);
            if (user == null) throw new IllegalArgumentException();
            TokenUtils.verify(token, user.getPassword());
            roleAccess.enabled(user);
            session.getUserProperties().put("userId", id);
            Session old = sessionMap.put(id, session);
            if (old != null && old.isOpen()) old.close();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(WebSocketServer.class).debug("聊天连接校验未通过", e);
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Authentication required"));
        }
    }
    @OnClose public void close(Session session) {
        Object id = session.getUserProperties().get("userId");
        if (id instanceof Integer) sessionMap.remove(id, session);
    }
    @OnMessage public void message(String ignored) { /* 只接收服务端发出的更新通知。 */ }
    @OnError public void error(Session session, Throwable error) {
        org.slf4j.LoggerFactory.getLogger(WebSocketServer.class).warn("聊天连接处理失败", error);
        if (session != null) close(session);
    }
    public static void notifyUser(Integer user) {
        Session session = sessionMap.get(user);
        if (session != null && session.isOpen()) session.getAsyncRemote().sendText("聊天消息");
    }
}
