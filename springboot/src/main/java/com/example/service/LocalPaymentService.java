package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.entity.Orders;
import com.example.exception.CustomException;
import com.example.guide.Access;
import com.example.guide.GuideRules;
import com.example.mapper.OrdersMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.*;

/** 本地记账渠道，不调用外部收款服务；LOCAL 记录不能作为外部资金到账凭证。 */
@Service
public class LocalPaymentService {
    @Resource private JdbcTemplate db;
    @Resource private OrdersMapper orders;

    public Map<String,Object> open(Orders o) {
        buyer(o);
        if (db.queryForObject("select count(*) from trade_payment_attempt where order_no=?",Integer.class,o.getOrderNo()) > 0) fail("该订单已发起外部支付，请核对原支付结果");
        String token=UUID.randomUUID().toString();
        db.update("insert into local_payment_intent(id,order_id,buyer_id,amount,created_at) values(?,?,?,?,?)",token,o.getId(),o.getUserId(),o.getTotal(),DateUtil.now());
        Map<String,Object> r=new LinkedHashMap<>();r.put("orderId",o.getId());r.put("orderNo",o.getOrderNo());r.put("amount",o.getTotal());r.put("status",o.getStatus());
        r.put("paymentToken",token);r.put("paymentUrl","/front/payment?id="+o.getId()+"&paymentToken="+token);
        r.put("channel","LOCAL");r.put("canCharge",false);
        r.put("expiresAt",DateUtil.formatDateTime(DateUtil.offsetMinute(DateUtil.parseDateTime(o.getTime()),15)));return r;
    }
    private Orders lock(int id) {
        if(db.queryForList("select id from orders where id=? for update",id).isEmpty()) throw new CustomException("404","订单不存在");
        return orders.selectById(id);
    }
    private void buyer(Orders o) { if(!Objects.equals(o.getUserId(),Access.userId())) Access.denied(); }
    private void participant(Orders o) { int uid=Access.userId();if(!Objects.equals(o.getUserId(),uid)&&!Objects.equals(o.getSaleId(),uid)) Access.denied(); }
    private void fail(String text) {throw new CustomException("409",text);}
    @Transactional
    public Map<String,Object> complete(int id,String token,String outcome,String paymentMethod) {
        Orders o=lock(id);buyer(o);
        if(!Arrays.asList("ALIPAY","WECHAT").contains(paymentMethod)) throw new CustomException("400","请选择支付宝支付或微信支付");
        if(!Arrays.asList("SUCCESS","FAILED","CANCELLED").contains(outcome)) throw new CustomException("400","支付结果参数无效");
        List<Map<String,Object>> list=db.queryForList("select * from local_payment_intent where id=? and order_id=? and buyer_id=? for update",token,id,Access.userId());
        if(list.isEmpty()) throw new CustomException("404","支付请求不存在，请重新发起");
        Map<String,Object> intent=list.get(0);
        if("已取消".equals(o.getStatus())) fail("订单已取消，无法继续支付");
        if(!"PENDING".equals(intent.get("status"))) return result(o,String.valueOf(intent.get("status")));
        if(o.getPayNo()!=null && o.getPayNo().startsWith("LOCAL-")) {
            db.update("update local_payment_intent set status='SUCCESS',finished_at=? where id=?",DateUtil.now(),token);return result(o,"SUCCESS");
        }
        if(!"待支付".equals(o.getStatus())) fail("订单状态已变化，请刷新后查看");
        if(DateUtil.date().after(DateUtil.offsetMinute(DateUtil.parseDateTime(o.getTime()),15))) fail("支付时限已过，请取消订单后重新下单");
        if(((BigDecimal)intent.get("amount")).compareTo(o.getTotal())!=0) fail("订单金额已变化，请重新发起支付");
        List<Map<String,Object>> held=db.queryForList("select goods_id from trade_reservation where order_no=?",o.getOrderNo());
        if(held.isEmpty()) fail("商品占用已失效，请重新下单");
        if(db.queryForObject("select count(*) from trade_payment_attempt where order_no=?",Integer.class,o.getOrderNo())>0) fail("订单已有外部支付请求");
        String now=DateUtil.now();
        if("SUCCESS".equals(outcome)) {
            String no="LOCAL-"+UUID.randomUUID().toString().replace("-","");
            db.update("insert into local_payment(order_id,trade_no,buyer_id,amount,status,paid_at,payment_method) values(?,?,?,?,?,?,?)",id,no,o.getUserId(),o.getTotal(),"SUCCESS",now,paymentMethod);
            db.update("update orders set status='待发货',pay_no=?,pay_time=? where id=?",no,now,id);
            db.update("update goods set sale_status='已售出' where id=?",held.get(0).get("goods_id"));
        }
        db.update("update local_payment_intent set status=?,finished_at=? where id=?",outcome,now,token);
        return result(orders.selectById(id),outcome);
    }
    private Map<String,Object> result(Orders o,String outcome) {
        Map<String,Object> r=new LinkedHashMap<>();r.put("orderId",o.getId());r.put("outcome",outcome);r.put("status",o.getStatus());r.put("amount",o.getTotal());r.put("tradeNo",o.getPayNo());r.put("paidAt",o.getPayTime());r.put("channel","LOCAL");
        List<Map<String,Object>> saved=db.queryForList("select payment_method from local_payment where order_id=?",o.getId());r.put("paymentMethod",saved.isEmpty()?null:saved.get(0).get("payment_method"));return r;
    }
    public boolean isLocal(int id) { return db.queryForObject("select count(*) from local_payment where order_id=?",Integer.class,id)>0; }
    public Map<String,Object> records(int id) {
        Orders o=orders.selectById(id);if(o==null) throw new CustomException("404","订单不存在");if(!"ADMIN".equals(Access.account().getRole()))participant(o);
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("attempts",db.queryForList("select status,amount,created_at,finished_at from local_payment_intent where order_id=? order by created_at,id",id));
        r.put("payments",db.queryForList("select trade_no,amount,status,channel,payment_method,paid_at,refund_no,refund_at from local_payment where order_id=?",id));
        r.put("refunds",db.queryForList("select id,reason,status,requested_at,processed_at,decision from local_refund_request where order_id=?",id));
        r.put("refundEvents",db.queryForList("select action,note,created_at from local_refund_event where order_id=? order by id",id));return r;
    }
    @Transactional
    public void requestRefund(int id,String reason) {
        Orders o=lock(id);buyer(o);
        if("退款中".equals(o.getStatus())||"已退款".equals(o.getStatus())) return;
        if(!isLocal(id)) fail("请使用原支付渠道申请退款");
        if(!"待发货".equals(o.getStatus())) fail("仅未发货订单支持取消并退款");
        String text=GuideRules.text(reason,500,"退款原因");if(text.isEmpty()) throw new CustomException("400","请填写退款原因");
        db.update("insert into local_refund_request(id,order_id,buyer_id,seller_id,reason,status,previous_status,requested_at) values(?,?,?,?,?,?,?,?) on duplicate key update reason=values(reason),status='PENDING',requested_at=values(requested_at),processed_at=null,decision=null",
                UUID.randomUUID().toString(),id,o.getUserId(),o.getSaleId(),text,"PENDING",o.getStatus(),DateUtil.now());
        db.update("update orders set status='退款中' where id=?",id);
        db.update("insert into local_refund_event(order_id,action,actor_id,note,created_at) values(?,?,?,?,?)",id,"REQUESTED",Access.userId(),text,DateUtil.now());
    }
    @Transactional
    public void decideRefund(int id,boolean approved,String decision) {
        Orders o=lock(id);if(!Objects.equals(o.getSaleId(),Access.userId())) Access.denied();
        List<Map<String,Object>> rows=db.queryForList("select * from local_refund_request where order_id=? for update",id);
        if(rows.isEmpty()) fail("退款申请不存在");
        Map<String,Object> request=rows.get(0);
        if(!"PENDING".equals(request.get("status"))) {
            if((approved && "APPROVED".equals(request.get("status")))||(!approved && "REJECTED".equals(request.get("status")))) return;
            fail("退款申请已处理");
        }
        if(!"退款中".equals(o.getStatus())) fail("订单退款状态已变化");
        String note=GuideRules.text(decision,500,"处理说明");String now=DateUtil.now();
        if(!approved && note.isEmpty()) throw new CustomException("400","请填写拒绝原因");
        if(approved) {
            if(db.update("update local_payment set status='REFUNDED',refund_no=?,refund_at=? where order_id=? and status='SUCCESS'","LOCAL-RF-"+o.getOrderNo(),now,id)!=1) fail("付款记录状态异常，请核对");
            db.update("insert into trade_refund(order_no,request_no,status,updated_at) values(?,?,?,?)",o.getOrderNo(),"LOCAL-RF-"+o.getOrderNo(),"SUCCESS",now);
            db.update("update orders set status='已退款' where id=?",id);
            db.update("update goods set sale_status='下架' where id in(select goods_id from trade_reservation where order_no=?)",o.getOrderNo());
            db.update("delete from trade_reservation where order_no=?",o.getOrderNo());
        } else db.update("update orders set status=? where id=?",request.get("previous_status"),id);
        db.update("update local_refund_request set status=?,processed_at=?,decision=? where order_id=?",approved?"APPROVED":"REJECTED",now,note,id);
        db.update("insert into local_refund_event(order_id,action,actor_id,note,created_at) values(?,?,?,?,?)",id,approved?"APPROVED":"REJECTED",Access.userId(),note,now);
    }
}
