package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.common.enums.RoleEnum;
import com.example.common.enums.StatusEnum;
import com.example.entity.Account;
import com.example.entity.Help;
import com.example.mapper.HelpMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 求购信息业务处理
 **/
@Service
public class HelpService {

    @Resource
    private HelpMapper helpMapper;

    /**
     * 新增
     */
    public void add(Help help) {
        com.example.guide.Access.userId();
        help.setId(null);
        validate(help);
        if(help.getContent()==null||help.getContent().trim().isEmpty())throw new com.example.exception.CustomException("400","请填写求购内容");
        if(help.getSolved()==null)help.setSolved("未解决");
        Account currentUser = TokenUtils.getCurrentUser();
        help.setUserId(currentUser.getId());
        help.setStatus("待审核");
        help.setTime(DateUtil.now());
        helpMapper.insert(help);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        owned(id);
        helpMapper.deleteById(id);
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
    public void updateById(Help help) {
        Help old=owned(help.getId());
        if("ADMIN".equals(com.example.guide.Access.account().getRole()) && help.getStatus()!=null && !java.util.Objects.equals(old.getStatus(),help.getStatus())) throw new com.example.exception.CustomException("400","请使用内容审核入口");
        if(help.getTitle()!=null) validate(help);
        help.setUserId(null); help.setTime(null);
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            help.setStatus(StatusEnum.NOT_AUDIT.value);
        }
        helpMapper.updateById(help);
    }

    /**
     * 根据ID查询
     */
    public Help selectById(Integer id) {
        Help item=helpMapper.selectById(id);
        if(item==null)throw new com.example.exception.CustomException("404","内容不存在");
        Account a=com.example.guide.Access.account();
        if(!"通过".equals(item.getStatus())&&!"ADMIN".equals(a.getRole())&&!java.util.Objects.equals(a.getId(),item.getUserId()))com.example.guide.Access.denied();
        return item;
    }

    /**
     * 查询所有
     */
    public List<Help> selectAll(Help help) {
        if(!"ADMIN".equals(com.example.guide.Access.account().getRole()))help.setUserId(com.example.guide.Access.userId());
        return helpMapper.selectAll(help);
    }

    /**
     * 分页查询
     */
    public PageInfo<Help> selectPage(Help help, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            help.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Help> list = helpMapper.selectAll(help);
        return PageInfo.of(list);
    }

    public PageInfo<Help> selectFrontPage(Help help, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Help> list = helpMapper.selectFrontAll(help);
        return PageInfo.of(list);
    }

    private Help owned(Integer id) {
        Help item=helpMapper.selectById(id);
        if(item==null)throw new com.example.exception.CustomException("404","内容不存在");
        Account a=com.example.guide.Access.account();
        if(!"ADMIN".equals(a.getRole())&&!java.util.Objects.equals(a.getId(),item.getUserId()))com.example.guide.Access.denied();
        return item;
    }
    private void validate(Help item) {
        if(item.getContent()!=null && item.getContent().length()>255)throw new com.example.exception.CustomException("400","求购内容过长，请缩短描述");
        if(item.getSolved()!=null && !java.util.Arrays.asList("未解决","已解决").contains(item.getSolved()))throw new com.example.exception.CustomException("400","求购进展无效");
        if(item.getTitle()==null||item.getTitle().trim().isEmpty()||item.getTitle().length()>200)throw new com.example.exception.CustomException("400","标题需为1至200字");
    }
}