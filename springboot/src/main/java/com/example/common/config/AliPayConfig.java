package com.example.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "alipay")
public class AliPayConfig {

    private String appId;
    private String appPrivateKey;
    private String alipayPublicKey;
    private String notifyUrl;
    @org.springframework.beans.factory.annotation.Value("${alipay.gateway-url:${ALIPAY_GATEWAY_URL:https://openapi.alipay.com/gateway.do}}")
    private String gatewayUrl = "https://openapi.alipay.com/gateway.do";
    @org.springframework.beans.factory.annotation.Value("${alipay.return-url:${ALIPAY_RETURN_URL:http://localhost:8080/front/orders}}")
    private String returnUrl = "http://localhost:8080/front/orders";
    @org.springframework.beans.factory.annotation.Value("${alipay.seller-id:${ALIPAY_SELLER_ID:}}")
    private String sellerId;

    public String getGatewayUrl() { return gatewayUrl; }
    public void setGatewayUrl(String value) { gatewayUrl = value; }
    public String getReturnUrl() { return returnUrl; }
    public void setReturnUrl(String value) { returnUrl = value; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(String value) { sellerId = value; }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppPrivateKey() {
        return appPrivateKey;
    }

    public void setAppPrivateKey(String appPrivateKey) {
        this.appPrivateKey = appPrivateKey;
    }

    public String getAlipayPublicKey() {
        return alipayPublicKey;
    }

    public void setAlipayPublicKey(String alipayPublicKey) {
        this.alipayPublicKey = alipayPublicKey;
    }

    public String getNotifyUrl() {
        return notifyUrl;
    }

    public void setNotifyUrl(String notifyUrl) {
        this.notifyUrl = notifyUrl;
    }
}
