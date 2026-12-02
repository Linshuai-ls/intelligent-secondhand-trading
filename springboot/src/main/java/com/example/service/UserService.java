package com.example.service;

import cn.hutool.core.util.ObjectUtil;
import com.example.common.enums.ResultCodeEnum;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.User;
import com.example.exception.CustomException;
import com.example.mapper.UserMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * 用户信息业务处理
 **/
@Service
public class UserService {
    @Resource private com.example.admin.RoleAccess roleAccess;
    @Resource private org.springframework.jdbc.core.JdbcTemplate db;

    @Resource
    private UserMapper userMapper;
    @Value("${server.port:9090}")
    private String port;

    @Value("${ip:localhost}")
    private String ip;

    /**
     * 新增
     */
    @org.springframework.transaction.annotation.Transactional
    public void add(User user) {
        user.setId(null);
        if(user.getUsername()==null||user.getUsername().trim().isEmpty())throw new CustomException("400","请填写登录账号");
        //  1. 校验你的用户名是否重复
        User dbUser = userMapper.selectByUsername(user.getUsername());
        if (ObjectUtil.isNotEmpty(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_EXIST_ERROR);
        }
        // 设置名称
        if (ObjectUtil.isEmpty(user.getName())) {
            user.setName(user.getUsername());
        }
        // 设置头像
        if(user.getAvatar()==null){
            String http = "https://" + ip + ":" + port + "/files/";
            user.setAvatar(http + "1720844558824-default.png");
        }
        // 设置默认密码
        if (ObjectUtil.isEmpty(user.getPassword())) {
            user.setPassword("123");
        }
        user.setRole(RoleEnum.USER.name());
        user.setPassword(com.example.utils.Passwords.hash(user.getPassword()));
        userMapper.insert(user);
        db.update("insert into app_account_role(account_type,account_id,role_id) select 'USER',?,id from app_role where code='MEMBER'",user.getId());
    }

    /**
     * 删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteById(Integer id) {
        com.example.guide.Access.admin();
        for(String sql:java.util.Arrays.asList("select count(*) from goods where user_id=?","select count(*) from orders where user_id=? or sale_id=?","select count(*) from posts where user_id=?","select count(*) from help where user_id=?","select count(*) from guide_session where buyer_id=?","select count(*) from chat_info where user_id=? or chat_user_id=?","select count(*) from feedback where user_id=?")) {
            int n=sql.contains(" or ")?db.queryForObject(sql,Integer.class,id,id):db.queryForObject(sql,Integer.class,id);
            if(n>0)throw new CustomException("409","该用户有关联业务记录，不能删除");
        }

        userMapper.deleteById(id);
        db.update("delete from app_account_role where account_type='USER' and account_id=?",id);
        db.update("delete from app_account_status where account_type='USER' and account_id=?",id);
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
    public void updateById(User user) {
        Account current = com.example.guide.Access.account();
        if (!RoleEnum.ADMIN.name().equals(current.getRole())) {
            if (!java.util.Objects.equals(user.getId(), current.getId())) com.example.guide.Access.denied();
            user.setUsername(null); user.setPassword(null); user.setRole(null);
        }
        user.setRole(null); // 身份不通过资料编辑修改，管理权限统一由角色分配维护。
        if(user.getPassword()!=null)user.setPassword(com.example.utils.Passwords.hash(user.getPassword()));
        userMapper.updateById(user);
    }

    /**
     * 根据ID查询
     */
    public User selectById(Integer id) {
        return userMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<User> selectAll(User user) {
        return userMapper.selectAll(user);
    }

    /**
     * 分页查询
     */
    public PageInfo<User> selectPage(User user, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<User> list = userMapper.selectAll(user);
        return PageInfo.of(list);
    }

    /**
     * 用户登录
     */
    public Account login(Account account) {
        Account dbUser = userMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!com.example.utils.Passwords.matches(account.getPassword(),dbUser.getPassword())) {
            throw new CustomException(ResultCodeEnum.USER_ACCOUNT_ERROR);
        }
        roleAccess.enabled(dbUser);
        if(!com.example.utils.Passwords.encoded(dbUser.getPassword())){
            dbUser.setPassword(com.example.utils.Passwords.hash(account.getPassword()));
            db.update("update user set password=? where id=?",dbUser.getPassword(),dbUser.getId());
        }
        // 生成token
        String tokenData = dbUser.getId() + "-" + RoleEnum.USER.name();
        String token = TokenUtils.createToken(tokenData, dbUser.getPassword());
        dbUser.setToken(token);
        return dbUser;
    }
    /**
     * 用户注册
     */
    public void register(Account account) {
        User user = new User();
        BeanUtils.copyProperties(account, user);  // 拷贝 账号和密码2个属性
        this.add(user);  // 添加账户信息
    }

    /**
     * 修改密码
     */
    public void updatePassword(Account account) {
        User dbUser = userMapper.selectByUsername(account.getUsername());
        if (ObjectUtil.isNull(dbUser)) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        if (!com.example.utils.Passwords.matches(account.getPassword(),dbUser.getPassword())) {
            throw new CustomException(ResultCodeEnum.PARAM_PASSWORD_ERROR);
        }
        dbUser.setPassword(com.example.utils.Passwords.hash(account.getNewPassword()));
        userMapper.updateById(dbUser);
    }
}
