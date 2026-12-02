package com.example.service;

import cn.hutool.core.util.ObjectUtil;
import com.example.common.Constants;
import com.example.common.enums.ResultCodeEnum;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.Admin;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * 管理员业务处理
 **/
@Service
public class AdminService {
    @Resource private com.example.admin.RoleAccess roleAccess;
    @Resource private org.springframework.jdbc.core.JdbcTemplate db;

    @Resource
    private AdminMapper adminMapper;

    /**
     * 新增
     */
    public void add(Admin admin) {
        admin.setId(null);
        if(admin.getUsername()==null||admin.getUsername().trim().isEmpty())throw new CustomException("400","请填写登录账号");
        Admin dbAdmin = adminMapper.selectByUsername(admin.getUsername());
        if (ObjectUtil.isNotNull(dbAdmin)) {
            throw new CustomException(ResultCodeEnum.USER_EXIST_ERROR);
        }
        if (ObjectUtil.isEmpty(admin.getPassword())) {
            admin.setPassword(Constants.USER_DEFAULT_PASSWORD);
        }
        if (ObjectUtil.isEmpty(admin.getName())) {
            admin.setName(admin.getUsername());
        }
        admin.setRole(RoleEnum.ADMIN.name());
        admin.setPassword(com.example.utils.Passwords.hash(admin.getPassword()));
        adminMapper.insert(admin);
    }

    /**
     * 删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteById(Integer id) {
        com.example.guide.Access.admin();
        if(db.queryForObject("select count(*) from app_account_role ar join app_role r on r.id=ar.role_id where ar.account_type='ADMIN' and ar.account_id=? and r.code='SUPER_ADMIN'",Integer.class,id)>0)throw new CustomException("409","请先转移系统管理员角色，再删除账号");
        if(java.util.Objects.equals(id,com.example.guide.Access.account().getId()))throw new CustomException("409","不能删除当前登录管理员");
        if(db.queryForObject("select count(*) from admin",Integer.class)<=1)throw new CustomException("409","至少保留一名管理员");

        adminMapper.deleteById(id);
        db.update("delete from app_account_role where account_type='ADMIN' and account_id=?",id);
        db.update("delete from app_account_status where account_type='ADMIN' and account_id=?",id);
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
    public void updateById(Admin admin) {
        com.example.entity.Account current=com.example.guide.Access.account();
        if(!java.util.Objects.equals(current.getId(),admin.getId()))roleAccess.require("security");
        else {admin.setUsername(null);admin.setRole(null);admin.setPassword(null);}
        admin.setRole(null);
        if(admin.getPassword()!=null)admin.setPassword(com.example.utils.Passwords.hash(admin.getPassword()));
        adminMapper.updateById(admin);
    }

    /**
     * 根据ID查询
     */
    public Admin selectById(Integer id) {
        return adminMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<Admin> selectAll(Admin admin) {
        return adminMapper.selectAll(admin);
    }

    /**
     * 分页查询
     */
    public PageInfo<Admin> selectPage(Admin admin, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Admin> list = adminMapper.selectAll(admin);
        return PageInfo.of(list);
    }

    /**
     * 登录
     */
    public Account login(Account account) {
        Account dbAdmin = adminMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbAdmin)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!com.example.utils.Passwords.matches(account.getPassword(),dbAdmin.getPassword())) {
            throw new CustomException(ResultCodeEnum.USER_ACCOUNT_ERROR);
        }
        roleAccess.enabled(dbAdmin);
        if(!com.example.utils.Passwords.encoded(dbAdmin.getPassword())){
            dbAdmin.setPassword(com.example.utils.Passwords.hash(account.getPassword()));
            db.update("update admin set password=? where id=?",dbAdmin.getPassword(),dbAdmin.getId());
        }
        // 生成token
        String tokenData = dbAdmin.getId() + "-" + RoleEnum.ADMIN.name();
        String token = TokenUtils.createToken(tokenData, dbAdmin.getPassword());
        dbAdmin.setToken(token);
        return dbAdmin;
    }

    /**
     * 注册
     */
    public void register(Account account) {
        Admin admin = new Admin();
        BeanUtils.copyProperties(account, admin);
        add(admin);
    }

    /**
     * 修改密码
     */
    public void updatePassword(Account account) {
        Admin dbAdmin = adminMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbAdmin)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!com.example.utils.Passwords.matches(account.getPassword(),dbAdmin.getPassword())) {
            throw new CustomException(ResultCodeEnum.PARAM_PASSWORD_ERROR);
        }
        dbAdmin.setPassword(com.example.utils.Passwords.hash(account.getNewPassword()));
        adminMapper.updateById(dbAdmin);
    }

}