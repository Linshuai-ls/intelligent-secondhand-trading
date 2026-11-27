package com.example.service;

import cn.hutool.core.date.DateField;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.RandomUtil;
import com.example.common.enums.OrderStatusEnum;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.Address;
import com.example.entity.Goods;
import com.example.entity.Orders;
import com.example.mapper.OrdersMapper;
import com.example.exception.CustomException;
import com.example.guide.Access;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.dao.DuplicateKeyException;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 订单信息业务处理
 **/
@Service
public class OrdersService {

    @Resource
    private OrdersMapper ordersMapper;
    @Resource
    GoodsService goodsService;
    @Resource
    AddressService addressService;
    @Resource private JdbcTemplate db;
    @Resource private PaymentGateway payment;
    @Resource private LocalPaymentService localPayment;
    @Resource private PlatformTransactionManager transactionManager;

    /**
     * 新增
     */
    @Transactional
    public void add(Orders orders) {
        int buyer = Access.userId();
        Integer goodsId = orders.getGoodsId();
        if (goodsId == null || orders.getAddressId() == null) throw new CustomException("400", "请选择商品和收货地址");
        if (db.queryForList("select id from goods where id=? for update", goodsId).isEmpty()) throw new CustomException("404", "商品不存在");
        Goods goods = goodsService.selectById(goodsId);
        if (!"通过".equals(goods.getStatus()) || !"上架".equals(goods.getSaleStatus())) throw new CustomException("409", "商品已不可购买");
        if (Objects.equals(goods.getUserId(), buyer)) throw new CustomException("400", "不能购买自己的商品");
        if (goods.getPrice() == null || goods.getPrice().signum() <= 0) throw new CustomException("400", "商品价格无效");
        orders.setId(null); orders.setPayNo(null); orders.setPayTime(null);
        orders.setGoodsName(goods.getName());
        orders.setGoodsImg(goods.getImg());
        orders.setSaleId(goods.getUserId());  //卖家用户ID
        orders.setTotal(goods.getPrice());

        Integer addressId = orders.getAddressId();
        Address address = addressService.selectById(addressId);
        if (address == null || !Objects.equals(address.getUserId(), buyer)) throw new CustomException("403", "请选择自己的收货地址");
        orders.setUserName(address.getName());
        orders.setAddress(address.getAddress());
        orders.setPhone(address.getPhone());

        Account currentUser = TokenUtils.getCurrentUser();
        orders.setUserId(currentUser.getId());  //下单人的ID
        orders.setStatus(OrderStatusEnum.NO_PAY.getValue()); // 订单默认是待支付
        orders.setOrderNo(System.currentTimeMillis() + RandomUtil.randomNumbers(7)); // 20位的订单号
        orders.setTime(DateUtil.now());

        try {
            db.update("insert into trade_reservation(goods_id,order_no,created_at) values(?,?,?)", goodsId, orders.getOrderNo(), DateUtil.now());
        } catch (DuplicateKeyException e) { throw new CustomException("409", "商品已被其他订单锁定，请选择其他商品"); }
        ordersMapper.insert(orders);
        db.update("update trade_reservation set order_id=? where goods_id=?", orders.getId(), goodsId);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        throw new CustomException("400", "订单需保留用于支付和售后核对");
    }

    /**
     * 批量删除
     */
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            deleteById(id);
        }
    }

    /**
     * 修改
     */
    @Transactional
    public void updateById(Orders orders) {
        Orders old = locked(orders.getId());
        int user = Access.userId();
        String next = orders.getStatus();
        if ("待支付".equals(old.getStatus()) && "已取消".equals(next) && Objects.equals(old.getUserId(), user)) {
            if (db.queryForObject("select count(*) from trade_payment_attempt where order_no=?", Integer.class, old.getOrderNo()) > 0) payment.close(old);
            db.update("delete from trade_reservation where order_no=?", old.getOrderNo());
            db.update("update local_payment_intent set status='CANCELLED',finished_at=? where order_id=? and status='PENDING'",DateUtil.now(),old.getId());
        } else if ("待发货".equals(old.getStatus()) && "待收货".equals(next) && Objects.equals(old.getSaleId(), user)) {
            // 只有卖家可发货。
        } else if ("待收货".equals(old.getStatus()) && "已完成".equals(next) && Objects.equals(old.getUserId(), user)) {
            // 只有买家可确认收货。
        } else throw new CustomException("409", "当前订单状态或操作身份不允许此操作");
        db.update("update orders set status=? where id=?", next, old.getId());
    }

    /**
     * 根据ID查询
     */
    public Orders selectById(Integer id) {
        Orders o = ordersMapper.selectById(id); checkOwner(o); return o;
    }

    /**
     * 查询所有
     */
    public List<Orders> selectAll(Orders orders) {
        if (!"ADMIN".equals(Access.account().getRole())) {
            if (orders == null) orders = new Orders();
            orders.setUserId(Access.userId());
        }
        return ordersMapper.selectAll(orders);
    }
    public Orders selectByOrderNo(String orderNo) {
        Orders o = ordersMapper.selectByOrderNo(orderNo); checkOwner(o); return o;
    }

    private Orders locked(Integer id) {
        if (id == null || db.queryForList("select id from orders where id=? for update", id).isEmpty()) throw new CustomException("404", "订单不存在");
        return ordersMapper.selectById(id);
    }
    private void checkOwner(Orders o) {
        if (o == null) throw new CustomException("404", "订单不存在");
        Account a = Access.account();
        if (!"ADMIN".equals(a.getRole()) && !Objects.equals(o.getUserId(), a.getId()) && !Objects.equals(o.getSaleId(), a.getId())) Access.denied();
    }
    @Transactional
    public Map<String,Object> preparePayment(Integer id) {
        Orders order = locked(id);
        validatePayable(order);
        return localPayment.open(order);
    }
    private void validatePayable(Orders order) {
        if (!Objects.equals(order.getUserId(), Access.userId())) Access.denied();
        if (!"待支付".equals(order.getStatus())) throw new CustomException("409", "订单不是待支付状态");
        if (order.getTotal() == null || order.getTotal().signum() <= 0) throw new CustomException("409", "订单金额无效");
        if (DateUtil.date().after(DateUtil.offsetMinute(DateUtil.parseDateTime(order.getTime()), 15))) throw new CustomException("409", "支付时限已过，请取消订单后重新下单");
        if (db.queryForObject("select count(*) from trade_reservation where order_no=?", Integer.class, order.getOrderNo()) != 1) throw new CustomException("409", "旧订单缺少商品占用记录，请取消后重新下单");
    }
    @Transactional
    public String paymentForm(String orderNo) {
        Orders original = ordersMapper.selectByOrderNo(orderNo);
        if (original == null) throw new CustomException("404", "订单不存在");
        Orders order = locked(original.getId());
        validatePayable(order);
        if (db.queryForObject("select count(*) from local_payment_intent where order_id=?",Integer.class,order.getId())>0) throw new CustomException("409","订单已使用站内支付流程，请继续原支付流程");
        String form = payment.page(order);
        db.update("insert into trade_payment_attempt(order_no,created_at) values(?,?) on duplicate key update order_no=values(order_no)", orderNo, DateUtil.now());
        return form;
    }
    @Transactional
    public boolean paymentNotify(Map<String,String> params) {
        if (!payment.verify(params)) return false;
        return applyPayment(params);
    }
    private boolean applyPayment(Map<String,String> params) {
        if (!Arrays.asList("TRADE_SUCCESS", "TRADE_FINISHED").contains(params.get("trade_status"))) return true;
        Orders original = ordersMapper.selectByOrderNo(params.get("out_trade_no"));
        if (original == null) return false;
        Orders order = locked(original.getId());
        try { if (new BigDecimal(params.get("total_amount")).compareTo(order.getTotal()) != 0) return false; }
        catch (Exception e) { return false; }
        String tradeNo = params.get("trade_no");
        if (tradeNo == null || tradeNo.trim().isEmpty()) return false;
        if (order.getPayNo() != null && !order.getPayNo().isEmpty()) return tradeNo.equals(order.getPayNo());
        if (!"待支付".equals(order.getStatus())) return false;
        List<Map<String,Object>> reservations = db.queryForList("select goods_id from trade_reservation where order_no=?", order.getOrderNo());
        if (reservations.isEmpty()) return false;
        db.update("update orders set status='待发货',pay_no=?,pay_time=? where id=?", tradeNo, DateUtil.now(), order.getId());
        db.update("update goods set sale_status='已售出' where id=?", reservations.get(0).get("goods_id"));
        return true;
    }
    @Transactional
    public String paymentStatus(Integer id) {
        Orders order = locked(id); checkOwner(order);
        if ("待支付".equals(order.getStatus()) && db.queryForObject("select count(*) from trade_payment_attempt where order_no=?",Integer.class,order.getOrderNo())>0) {
            Map<String,String> status = payment.query(order);
            if (status != null && !applyPayment(status)) throw new CustomException("409", "支付结果与订单不一致，请联系平台核对");
        }
        return ordersMapper.selectById(id).getStatus();
    }
    public void expireUnpaid() {
        List<Integer> ids = db.queryForList("select id from orders where status='待支付' and time<? order by id limit 30", Integer.class,
                DateUtil.formatDateTime(DateUtil.offsetMinute(new Date(), -16)));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        for (Integer id : ids) {
            try {
                tx.execute(status -> {
                    Orders o = locked(id);
                    if (!"待支付".equals(o.getStatus())) return null;
                    if (db.queryForObject("select count(*) from trade_payment_attempt where order_no=?", Integer.class, o.getOrderNo()) > 0) payment.close(o);
                    db.update("update orders set status='已取消' where id=?", id);
                    db.update("update local_payment_intent set status='CANCELLED',finished_at=? where order_id=? and status='PENDING'",DateUtil.now(),id);
                    db.update("delete from trade_reservation where order_no=?", o.getOrderNo());return null;
                });
            } catch (RuntimeException ignored) {
                // 网络或支付状态不确定时保留占用，下轮继续核对。
            }
        }
    }
    // 先单独提交“退款中”，远程响应不确定时也不会允许卖家继续发货。
    public void refund(Integer id) {
        if (localPayment.isLocal(id)) { localPayment.requestRefund(id,"申请取消未发货订单");return; }
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Orders order = tx.execute(status -> {
            Orders o = locked(id);
            if (!Objects.equals(o.getUserId(), Access.userId())) Access.denied();
            if ("已退款".equals(o.getStatus())) return o;
            if (!Arrays.asList("待发货", "退款中").contains(o.getStatus())) throw new CustomException("409", "仅未发货订单支持此退款操作");
            if (!payment.available()) throw new CustomException("503", "支付服务尚未配置");
            db.update("insert into trade_refund(order_no,request_no,status,updated_at) values(?,?,?,?) on duplicate key update updated_at=values(updated_at)", o.getOrderNo(), "RF" + o.getOrderNo(), "PROCESSING", DateUtil.now());
            db.update("update orders set status='退款中' where id=?", id); return o;
        });
        if (order == null || "已退款".equals(order.getStatus())) return;
        payment.refund(order, "RF" + order.getOrderNo());
        tx.execute(status -> {
            Orders o = locked(id);
            if ("已退款".equals(o.getStatus())) return null;
            if (!"退款中".equals(o.getStatus())) throw new CustomException("409", "退款状态已变化，请核对");
            db.update("update orders set status='已退款' where id=?", id);
            db.update("update trade_refund set status='SUCCESS',updated_at=? where order_no=?", DateUtil.now(), o.getOrderNo());
            db.update("update goods set sale_status='下架' where id in(select goods_id from trade_reservation where order_no=?)", o.getOrderNo());
            db.update("delete from trade_reservation where order_no=?", o.getOrderNo()); return null;
        });
    }
    /**
     * 分页查询
     */
    public PageInfo<Orders> selectPage(Orders orders, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            orders.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Orders> list = ordersMapper.selectAll(orders);
        return PageInfo.of(list);
    }



    public PageInfo<Orders> selectSalePage(Orders orders, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            orders.setSaleId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Orders> list = ordersMapper.selectAll(orders);
        return PageInfo.of(list);
    }

    public List<Dict> selectLine() {
        Access.admin();
        List<Dict> dictList = new ArrayList<>();
        // 所有已完成的订单
        List<Orders> ordersList = ordersMapper.selectAll(null).stream().filter(orders ->
                OrderStatusEnum.DONE.getValue().equals(orders.getStatus())).collect(Collectors.toList());
        Date date = new Date();
        DateTime start = DateUtil.offsetDay(date, -8);
        DateTime end = DateUtil.offsetDay(date, -1);
        List<DateTime> dateTimes = DateUtil.rangeToList(start, end, DateField.DAY_OF_YEAR);
        List<String> dateList = dateTimes.stream().map(DateUtil::formatDate).sorted(Comparator.naturalOrder()).collect(Collectors.toList());
        for (String day : dateList) {
            BigDecimal total = ordersList.stream().filter(orders -> orders.getTime().contains(day)).map(Orders::getTotal).reduce(BigDecimal::add).orElse(BigDecimal.ZERO);
            Dict dict = Dict.create().set("name", day).set("value", total);
            dictList.add(dict);
        }
        return dictList;
    }

    public List<Dict> selectBar() {
        Access.admin();
        List<Dict> dictList = new ArrayList<>();
        // 所有已完成的订单
        List<Orders> ordersList = ordersMapper.selectAll(null).stream().filter(orders ->
                OrderStatusEnum.DONE.getValue().equals(orders.getStatus())).collect(Collectors.toList());
        Set<String> saleList = ordersList.stream().map(Orders::getSaleName).collect(Collectors.toSet());
        for (String sale : saleList) {
            BigDecimal total = ordersList.stream().filter(orders -> orders.getSaleName().equals(sale)).map(Orders::getTotal).reduce(BigDecimal::add).orElse(BigDecimal.ZERO);
            Dict dict = Dict.create().set("name", sale).set("value", total);
            dictList.add(dict);
        }
        return dictList;
    }
}
