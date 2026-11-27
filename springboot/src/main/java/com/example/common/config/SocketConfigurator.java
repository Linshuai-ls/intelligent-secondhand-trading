package com.example.common.config;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import javax.websocket.server.ServerEndpointConfig;

/** 内嵌 Tomcat 每个连接创建独立端点，并由当前 Spring 容器注入业务服务。 */
@Component
public class SocketConfigurator extends ServerEndpointConfig.Configurator implements ApplicationContextAware {
    private static volatile ApplicationContext context;
    @Override public void setApplicationContext(ApplicationContext value) { context = value; }
    @Override public <T> T getEndpointInstance(Class<T> type) throws InstantiationException {
        if (context == null) throw new InstantiationException("Application is not ready");
        return context.getAutowireCapableBeanFactory().createBean(type);
    }
}
