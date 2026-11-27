package com.example.service;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import javax.annotation.Resource;

@Configuration
@EnableScheduling
public class OrderMaintenance {
    @Resource private OrdersService orders;
    @Scheduled(initialDelay=60000, fixedDelay=60000)
    public void releaseExpiredOrders() { orders.expireUnpaid(); }
}
