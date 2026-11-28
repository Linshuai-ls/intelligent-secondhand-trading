package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.common.enums.RoleEnum;
import com.example.common.enums.StatusEnum;
import com.example.entity.Account;
import com.example.entity.Collect;
import com.example.entity.Goods;
import com.example.entity.Likes;
import com.example.mapper.CollectMapper;
import com.example.mapper.GoodsMapper;
import com.example.mapper.LikesMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Objects;
import com.example.exception.CustomException;
import com.example.guide.Access;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * 二手商品业务处理
 **/
@Service
public class GoodsService {

    @Resource
    private GoodsMapper goodsMapper;
    @Resource
    private LikesMapper likesMapper;
    @Resource
    private CollectMapper collectMapper;
    @Resource private JdbcTemplate db;

    /**
     * 新增
     */
    public void add(Goods goods) {
        Access.userId();
        validate(goods);
        goods.setId(null);
        goods.setDate(DateUtil.today());
        Account currentUser = TokenUtils.getCurrentUser();
        goods.setUserId(currentUser.getId());
        goods.setStatus(StatusEnum.NOT_AUDIT.value);
        goods.setReadCount(0);
        goodsMapper.insert(goods);
    }

    /**
     * 删除
     */
    @Transactional
    public void deleteById(Integer id) {
        if (db.queryForList("select id from goods where id=? for update", id).isEmpty()) throw new CustomException("404", "商品不存在");
        owned(id);
        if (db.queryForObject("select count(*) from trade_reservation where goods_id=?", Integer.class, id) > 0) throw new CustomException("409", "商品关联未结束的交易，不能删除");
        if (db.queryForObject("select count(*) from supplement_inquiry where goods_id=?", Integer.class, id) > 0) throw new CustomException("409", "商品存在信息询问记录，请使用下架操作保留记录");
        goodsMapper.deleteById(id);
    }

    /**
     * 批量删除
     */
    @Transactional
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            deleteById(id);
        }
    }

    /**
     * 修改
     */
    @Transactional
    public void updateById(Goods goods) {
        if (goods.getId() == null || db.queryForList("select id from goods where id=? for update", goods.getId()).isEmpty()) throw new CustomException("404", "商品不存在");
        Goods old=owned(goods.getId());
        if("ADMIN".equals(Access.account().getRole()) && goods.getStatus()!=null && !Objects.equals(old.getStatus(),goods.getStatus())) throw new CustomException("400","请使用商品审核入口");
        if (db.queryForObject("select count(*) from trade_reservation where goods_id=?", Integer.class, goods.getId()) > 0) throw new CustomException("409", "商品已有交易订单，暂不能修改");
        goods.setUserId(null); goods.setDate(null); goods.setReadCount(null);
        if (!"ADMIN".equals(Access.account().getRole())) goods.setStatus(StatusEnum.NOT_AUDIT.value);
        if (goods.getPrice() != null) validatePrice(goods.getPrice());
        if (goods.getName() != null && goods.getName().trim().isEmpty()) throw new CustomException("400", "商品名称不能为空");
        if (goods.getSaleStatus() != null && !java.util.Arrays.asList("上架", "下架").contains(goods.getSaleStatus())) throw new CustomException("400", "请选择上架或下架");
        if (goods.getStatus() != null && !java.util.Arrays.asList("待审核", "通过", "拒绝").contains(goods.getStatus())) throw new CustomException("400", "审核状态无效");
        goodsMapper.updateById(goods);
        db.update("insert into goods_profile(goods_id,version,facts,updated_at) values(?,1,'{}',?) on duplicate key update version=version+1,updated_at=values(updated_at)", goods.getId(), DateUtil.now());
    }

    /**
     * 根据ID查询
     */
    public Goods selectById(Integer id) {
        Goods goods = goodsMapper.selectById(id);
        if (goods == null) throw new CustomException("404", "商品不存在");
        Account currentUser = TokenUtils.getCurrentUser();

        if (!"通过".equals(goods.getStatus()) && !"ADMIN".equals(currentUser.getRole()) && !Objects.equals(currentUser.getId(), goods.getUserId())) throw new CustomException("404", "商品暂未公开");
        Likes likes = likesMapper.selectByUserIdAndFid(currentUser.getId(), id);
        goods.setUserLikes(likes!=null);
        int likesCount = likesMapper.selectCountByFid(id);
        goods.setLikesCount(likesCount);

        Collect collect = collectMapper.selectByUserIdAndFid(currentUser.getId(), id);
        goods.setUserCollect(collect!=null);
        int collectCount = collectMapper.selectCountByFid(id);
        goods.setCollectCount(collectCount);
        return goods;
    }

    /**
     * 查询所有
     */
    public List<Goods> selectAll(Goods goods) {
        if (!"ADMIN".equals(Access.account().getRole())) {
            if (goods == null) goods = new Goods();
            goods.setUserId(Access.userId());
        }
        return goodsMapper.selectAll(goods);
    }

    /**
     * 分页查询
     */
    public PageInfo<Goods> selectPage(Goods goods, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if(RoleEnum.USER.name().equals(currentUser.getRole())){
            goods.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Goods> list = goodsMapper.selectAll(goods);
        return PageInfo.of(list);
    }

    /**
     * service
     */
    public PageInfo<Goods> selectFrontPage(Goods goods, Integer pageNum, Integer pageSize) {
        if ((goods.getMinPrice()!=null && goods.getMinPrice().signum()<0)
                || (goods.getMaxPrice()!=null && goods.getMaxPrice().signum()<0)
                || (goods.getMinPrice()!=null && goods.getMaxPrice()!=null && goods.getMinPrice().compareTo(goods.getMaxPrice())>0))
            throw new CustomException("400", "请填写有效的价格范围");
        Account currentUser = TokenUtils.getCurrentUser();
        if(RoleEnum.USER.name().equals(currentUser.getRole())){
            goods.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Goods> list = goodsMapper.selectFrontAll(goods);
        for (Goods g : list) {
            int likeCount = likesMapper.selectCountByFid(g.getId());
            g.setLikesCount(likeCount);
        }
        return PageInfo.of(list);
    }

    public void updateReadCount(Integer id) {
        goodsMapper.updateReadCount(id);
    }

    private Goods owned(Integer id) {
        Goods old = goodsMapper.selectById(id);
        if (old == null) throw new CustomException("404", "商品不存在");
        Account a = Access.account();
        if (!"ADMIN".equals(a.getRole()) && !Objects.equals(a.getId(), old.getUserId())) Access.denied();
        return old;
    }
    private void validate(Goods g) {
        if (g.getName() == null || g.getName().trim().isEmpty() || g.getName().length() > 200) throw new CustomException("400", "请填写有效商品名称");
        validatePrice(g.getPrice());
        if (g.getCategory() == null || g.getCategory().trim().isEmpty()) throw new CustomException("400", "请选择商品分类");
        if (!java.util.Arrays.asList("上架", "下架").contains(g.getSaleStatus())) throw new CustomException("400", "请选择上架或下架");
    }
    private void validatePrice(java.math.BigDecimal price) {
        if (price == null || price.compareTo(new java.math.BigDecimal("0.01")) < 0 || price.compareTo(new java.math.BigDecimal("99999999.99")) > 0 || price.stripTrailingZeros().scale() > 2)
            throw new CustomException("400", "价格须为0.01至99999999.99元，最多两位小数");
    }
}
