package com.example.service;

import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.Address;
import com.example.mapper.AddressMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;
import com.example.guide.Access;
import com.example.exception.CustomException;
import java.util.Objects;

/**
 * 收货地址业务处理
 **/
@Service
public class AddressService {
    @Resource private org.springframework.jdbc.core.JdbcTemplate db;

    @Resource
    private AddressMapper addressMapper;

    /**
     * 新增
     */
    @org.springframework.transaction.annotation.Transactional
    public void add(Address address) {
        Access.userId(); address.setId(null);
        validate(address);
        Account currentUser = TokenUtils.getCurrentUser();
        address.setUserId(currentUser.getId());
        lock(currentUser.getId());
        boolean first=db.queryForObject("select count(*) from address where user_id=?",Integer.class,currentUser.getId())==0;
        address.setIsDefault(first || Integer.valueOf(1).equals(address.getIsDefault())?1:0);
        if(address.getIsDefault()==1)db.update("update address set is_default=0 where user_id=?",currentUser.getId());
        addressMapper.insert(address);
    }

    /**
     * 删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteById(Integer id) {
        Address original=selectById(id);
        Access.userId();lock(original.getUserId());
        addressMapper.deleteById(id);
        if(Integer.valueOf(1).equals(original.getIsDefault()))db.update("update address set is_default=1 where id=(select x.id from (select min(id) id from address where user_id=?) x)",original.getUserId());
    }

    /**
     * 批量删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            deleteById(id);
        }
    }

    /**
     * 修改
     */
    @org.springframework.transaction.annotation.Transactional
    public void updateById(Address address) {
        Address original=selectById(address.getId());
        Access.userId();lock(original.getUserId());
        if(Integer.valueOf(1).equals(address.getIsDefault()))db.update("update address set is_default=0 where user_id=?",original.getUserId());
        else address.setIsDefault(original.getIsDefault());
        validate(address);
        address.setUserId(null);
        addressMapper.updateById(address);
    }

    /**
     * 根据ID查询
     */
    public Address selectById(Integer id) {
        Address a = addressMapper.selectById(id);
        if (a == null) throw new CustomException("404", "地址不存在");
        if (!"ADMIN".equals(Access.account().getRole()) && !Objects.equals(a.getUserId(), Access.userId())) Access.denied();
        return a;
    }

    /**
     * 查询所有
     */
    public List<Address> selectAll(Address address) {
        Account currentUser = TokenUtils.getCurrentUser();
        if(RoleEnum.USER.name().equals(currentUser.getRole())){
            address.setUserId(currentUser.getId());
        }
        return addressMapper.selectAll(address);
    }

    /**
     * 分页查询
     */
    public PageInfo<Address> selectPage(Address address, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if(RoleEnum.USER.name().equals(currentUser.getRole())){
            address.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Address> list = addressMapper.selectAll(address);
        return PageInfo.of(list);
    }

    private void lock(int userId){db.queryForObject("select id from user where id=? for update",Integer.class,userId);}
    @org.springframework.transaction.annotation.Transactional
    public void setDefault(int id){Address a=selectById(id);Access.userId();lock(a.getUserId());db.update("update address set is_default=0 where user_id=?",a.getUserId());db.update("update address set is_default=1 where id=?",id);}

    private void validate(Address a){
        if(a.getName()==null||a.getName().trim().isEmpty()||a.getName().length()>50)throw new CustomException("400","请填写1至50字收货人姓名");
        if(a.getAddress()==null||a.getAddress().trim().isEmpty()||a.getAddress().length()>200)throw new CustomException("400","请填写完整收货地址，最多200字");
        if(a.getPhone()==null||!a.getPhone().matches("1[0-9]{10}"))throw new CustomException("400","请填写11位手机号码");
        a.setName(a.getName().trim());a.setAddress(a.getAddress().trim());
    }
}
