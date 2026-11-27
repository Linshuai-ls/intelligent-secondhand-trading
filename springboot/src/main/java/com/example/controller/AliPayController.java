package com.example.controller;

import com.example.common.Result;
import com.example.service.OrdersService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.*;

@RestController
@RequestMapping("/alipay")
public class AliPayController {
    @Resource private OrdersService orders;
    public static class Pay { public String orderNo; }
    @PostMapping("/pay") public Result pay(@RequestBody Pay body) { return Result.success(orders.paymentForm(body.orderNo)); }
    @PostMapping(value="/notify", produces="text/plain;charset=UTF-8")
    public String notifyPayment(HttpServletRequest request) {
        Map<String,String> params = new HashMap<>();
        request.getParameterMap().forEach((key, values) -> { if (values.length == 1) params.put(key, values[0]); });
        return orders.paymentNotify(params) ? "success" : "failure";
    }
}
