package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.common.enums.RoleEnum;
import com.example.common.enums.StatusEnum;
import com.example.entity.Account;
import com.example.entity.Posts;
import com.example.mapper.PostsMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 帖子业务处理
 **/
@Service
public class PostsService {

    @Resource
    private PostsMapper postsMapper;

    /**
     * 新增
     */
    public void add(Posts posts) {
        com.example.guide.Access.userId();
        posts.setId(null);
        validate(posts);
        posts.setContent(com.example.utils.SafeHtml.clean(posts.getContent()));
        posts.setTime(DateUtil.now());  //当前的最新的时间
        Account currentUser = TokenUtils.getCurrentUser();
        posts.setUserId(currentUser.getId());
        posts.setStatus("待审核");
        postsMapper.insert(posts);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        owned(id);
        postsMapper.deleteById(id);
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
    public void updateById(Posts posts) {
        Posts old=owned(posts.getId());
        if("ADMIN".equals(com.example.guide.Access.account().getRole()) && posts.getStatus()!=null && !java.util.Objects.equals(old.getStatus(),posts.getStatus())) throw new com.example.exception.CustomException("400","请使用内容审核入口");
        if(posts.getTitle()!=null) validate(posts);
        posts.setUserId(null); posts.setTime(null); posts.setReadCount(null);
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            posts.setStatus(StatusEnum.NOT_AUDIT.value);
        }
        posts.setContent(com.example.utils.SafeHtml.clean(posts.getContent()));
        postsMapper.updateById(posts);
    }

    /**
     * 根据ID查询
     */
    public Posts selectById(Integer id) {
        Posts item=postsMapper.selectById(id);
        if(item==null)throw new com.example.exception.CustomException("404","内容不存在");
        Account a=com.example.guide.Access.account();
        if(!"通过".equals(item.getStatus())&&!"ADMIN".equals(a.getRole())&&!java.util.Objects.equals(a.getId(),item.getUserId()))com.example.guide.Access.denied();
        return item;
    }

    /**
     * 查询所有
     */
    public List<Posts> selectAll(Posts posts) {
        if(!"ADMIN".equals(com.example.guide.Access.account().getRole()))posts.setUserId(com.example.guide.Access.userId());
        return postsMapper.selectAll(posts);
    }

    /**
     * 分页查询
     */
    public PageInfo<Posts> selectPage(Posts posts, Integer pageNum, Integer pageSize) {
        Account currentUser = TokenUtils.getCurrentUser();
        if (RoleEnum.USER.name().equals(currentUser.getRole())) {
            posts.setUserId(currentUser.getId());
        }
        PageHelper.startPage(pageNum, pageSize);
        List<Posts> list = postsMapper.selectAll(posts);
        return PageInfo.of(list);
    }

    /**
     * 前台分页查询
     */
    public PageInfo<Posts> selectFrontPage(Posts posts, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Posts> list = postsMapper.selectFrontAll(posts);
        return PageInfo.of(list);
    }

    public void updateCount(Integer id) {
        postsMapper.updateCount(id);
    }
    private Posts owned(Integer id) {
        Posts item=postsMapper.selectById(id);
        if(item==null)throw new com.example.exception.CustomException("404","内容不存在");
        Account a=com.example.guide.Access.account();
        if(!"ADMIN".equals(a.getRole())&&!java.util.Objects.equals(a.getId(),item.getUserId()))com.example.guide.Access.denied();
        return item;
    }
    private void validate(Posts item) {
        if(item.getTitle()==null||item.getTitle().trim().isEmpty()||item.getTitle().length()>200)throw new com.example.exception.CustomException("400","标题需为1至200字");
    }
}