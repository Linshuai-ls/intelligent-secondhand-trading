package com.example.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.json.JSONObject;
import com.alipay.api.*;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.*;
import com.alipay.api.response.*;
import com.example.common.config.AliPayConfig;
import com.example.entity.Orders;
import com.example.exception.CustomException;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Map;

/** 所有资金操作均调用支付宝接口，不在本地伪造成功。 */
@Service
public class PaymentGateway {
    @Resource private AliPayConfig config;
    public boolean available() { return filled(config.getAppId()) && filled(config.getAppPrivateKey()) && filled(config.getAlipayPublicKey()) && filled(config.getSellerId()) && filled(config.getNotifyUrl()); }
    private boolean filled(String s) { return s != null && !s.trim().isEmpty(); }
    private AlipayClient client() {
        if (!available()) throw new CustomException("503", "支付服务尚未配置商户信息");
        return new DefaultAlipayClient(config.getGatewayUrl(), config.getAppId(), config.getAppPrivateKey(), "JSON", "UTF-8", config.getAlipayPublicKey(), "RSA2");
    }
    public String page(Orders order) {
        try {
            AlipayTradePagePayRequest r = new AlipayTradePagePayRequest();
            r.setNotifyUrl(config.getNotifyUrl()); r.setReturnUrl(config.getReturnUrl());
            r.setBizContent(new JSONObject().set("out_trade_no",order.getOrderNo()).set("total_amount",order.getTotal())
                    .set("subject",order.getGoodsName()).set("product_code","FAST_INSTANT_TRADE_PAY")
                    .set("time_expire", DateUtil.formatDateTime(DateUtil.offsetMinute(DateUtil.parseDateTime(order.getTime()), 15))).toString());
            return client().pageExecute(r).getBody();
        } catch (AlipayApiException e) { throw new CustomException("502", "支付请求失败，请稍后重试"); }
    }
    public void close(Orders order) {
        try {
            AlipayTradeCloseRequest r = new AlipayTradeCloseRequest();
            r.setBizContent(new JSONObject().set("out_trade_no", order.getOrderNo()).toString());
            AlipayTradeCloseResponse response = client().execute(r);
            boolean expired = DateUtil.date().after(DateUtil.offsetMinute(DateUtil.parseDateTime(order.getTime()), 16));
            if (response.isSuccess() || "ACQ.TRADE_HAS_CLOSE".equals(response.getSubCode()) || (expired && "ACQ.TRADE_NOT_EXIST".equals(response.getSubCode()))) return;
            throw new CustomException("409", "支付平台尚未确认交易关闭，请稍后重试；已付款的订单请等待支付结果更新");
        } catch (AlipayApiException e) { throw new CustomException("502", "暂时无法确认交易关闭，请稍后重试"); }
    }
    public void refund(Orders order, String requestNo) {
        try {
            AlipayTradeRefundRequest r = new AlipayTradeRefundRequest();
            r.setBizContent(new JSONObject().set("out_trade_no", order.getOrderNo()).set("refund_amount", order.getTotal())
                    .set("out_request_no", requestNo).set("refund_reason", "买家申请取消未发货订单").toString());
            AlipayTradeRefundResponse response = client().execute(r);
            if (!response.isSuccess() || response.getRefundFee() == null || new BigDecimal(response.getRefundFee()).compareTo(order.getTotal()) != 0)
                throw new CustomException("502", "退款尚未确认，请使用同一订单重试");
        } catch (AlipayApiException e) { throw new CustomException("502", "退款结果暂未确认，请稍后重试"); }
    }
    public boolean verify(Map<String,String> params) {
        if (!available() || !config.getAppId().equals(params.get("app_id")) || !config.getSellerId().equals(params.get("seller_id"))) return false;
        try { return AlipaySignature.rsaCheckV1(params, config.getAlipayPublicKey(), "UTF-8", "RSA2"); }
        catch (Exception e) { return false; }
    }
    public Map<String,String> query(Orders order) {
        try {
            AlipayTradeQueryRequest r = new AlipayTradeQueryRequest();
            r.setBizContent(new JSONObject().set("out_trade_no",order.getOrderNo()).toString());
            AlipayTradeQueryResponse response = client().execute(r);
            if ("ACQ.TRADE_NOT_EXIST".equals(response.getSubCode())) return null;
            if (!response.isSuccess()) throw new CustomException("502", "暂时无法核对支付结果，请稍后重试");
            Map<String,String> result = new java.util.HashMap<>();
            result.put("out_trade_no",order.getOrderNo()); result.put("trade_no",response.getTradeNo());
            result.put("trade_status",response.getTradeStatus()); result.put("total_amount",response.getTotalAmount());
            return result;
        } catch (AlipayApiException e) { throw new CustomException("502", "暂时无法核对支付结果，请稍后重试"); }
    }
}
