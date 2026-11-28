package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.Feedback;
import com.example.mapper.FeedbackMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 反馈信息业务处理
 **/
@Service
public class FeedbackService {

    @Resource
    private FeedbackMapper feedbackMapper;

    /**
     * 新增
     */
    public void add(Feedback feedback) {
        com.example.guide.Access.userId();feedback.setId(null);
        if(feedback.getTitle()==null||feedback.getTitle().trim().isEmpty()||feedback.getTitle().length()>200)throw new com.example.exception.CustomException("400","请填写反馈主题，最多200字");
        if(feedback.getContent()==null||feedback.getContent().trim().isEmpty()||feedback.getContent().length()>2000)throw new com.example.exception.CustomException("400","请填写问题描述，最多2000字");
        if(feedback.getPhone()==null||feedback.getPhone().trim().isEmpty()||feedback.getPhone().length()>20)throw new com.example.exception.CustomException("400","请填写联系电话");
        Account currentUser = TokenUtils.getCurrentUser();
        feedback.setReply(null);
        feedback.setUserId(currentUser.getId());
        feedback.setCreatetime(DateUtil.now());
        feedbackMapper.insert(feedback);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        selectById(id);
        feedbackMapper.deleteById(id);
    }

    /**
     * 批量删除
     */
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            selectById(id);
        feedbackMapper.deleteById(id);
        }
    }

    /**
     * 修改
     */
    public void updateById(Feedback feedback) {
        com.example.guide.Access.admin();
        if(feedback.getReply()==null||feedback.getReply().trim().isEmpty()||feedback.getReply().length()>2000)throw new com.example.exception.CustomException("400","请填写1至2000字回复");
        Feedback old=feedbackMapper.selectById(feedback.getId());
        if(old==null) throw new com.example.exception.CustomException("404","反馈不存在");
        old.setReply(feedback.getReply()); feedbackMapper.updateById(old);
    }

    /**
     * 根据ID查询
     */
    public Feedback selectById(Integer id) {
        Feedback f=feedbackMapper.selectById(id);
        if(f==null) throw new com.example.exception.CustomException("404","反馈不存在");
        Account a=com.example.guide.Access.account();
        if(!"ADMIN".equals(a.getRole()) && !a.getId().equals(f.getUserId())) com.example.guide.Access.denied();
        return f;
    }

    /**
     * 查询所有
     */
    public List<Feedback> selectAll(Feedback feedback) {
        Account a=com.example.guide.Access.account();
        if(!"ADMIN".equals(a.getRole())) feedback.setUserId(a.getId());
        return feedbackMapper.selectAll(feedback);
    }

    /**
     * 分页查询
     */
    public PageInfo<Feedback> selectPage(Feedback feedback, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            feedback.setReply(null);
        feedback.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Feedback> list = feedbackMapper.selectAll(feedback);
        return PageInfo.of(list);
    }

}