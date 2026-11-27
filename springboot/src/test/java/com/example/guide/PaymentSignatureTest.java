package com.example.guide;

import com.alipay.api.internal.util.AlipaySignature;
import com.example.common.config.AliPayConfig;
import com.example.service.PaymentGateway;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.security.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PaymentSignatureTest {
    @Test void acceptsValidSignatureAndRejectsTamperingOrWrongMerchant() throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);KeyPair pair=generator.generateKeyPair();
        String publicKey=Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        String privateKey=Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        AliPayConfig config=new AliPayConfig();config.setAppId("test-app");config.setSellerId("test-seller");config.setAlipayPublicKey(publicKey);config.setAppPrivateKey(privateKey);config.setNotifyUrl("https://example.invalid/alipay/notify");
        PaymentGateway gateway=new PaymentGateway();ReflectionTestUtils.setField(gateway,"config",config);
        Map<String,String> p=new HashMap<>();p.put("app_id","test-app");p.put("seller_id","test-seller");p.put("out_trade_no","test-order");p.put("trade_no","test-pay");p.put("total_amount","2500.00");p.put("trade_status","TRADE_SUCCESS");
        p.put("sign",AlipaySignature.rsaSign(AlipaySignature.getSignContent(p),privateKey,"UTF-8","RSA2"));p.put("sign_type","RSA2");
        assertTrue(gateway.verify(p));p.put("total_amount","1.00");assertFalse(gateway.verify(p));p.put("seller_id","other");assertFalse(gateway.verify(p));
        assertFalse(gateway.verify(Collections.emptyMap()));
    }
}
