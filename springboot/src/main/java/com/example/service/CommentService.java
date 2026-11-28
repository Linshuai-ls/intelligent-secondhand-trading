package com.example.service;

import cn.hutool.core.date.DateUtil;
import com.example.entity.Comment;
import com.example.mapper.CommentMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 评论表业务处理
 **/
@Service
public class CommentService {

    @Resource
    private CommentMapper commentMapper;

    /**
     * 新增
     */
    @org.springframework.transaction.annotation.Transactional
    public void add(Comment comment) {
        comment.setId(null);comment.setUserId(com.example.guide.Access.userId());
        if(comment.getContent()==null||comment.getContent().trim().isEmpty()||comment.getContent().length()>500)throw new com.example.exception.CustomException("400","评论需为1至500字");
        if(!java.util.Arrays.asList("goods","posts","help").contains(comment.getModule()))throw new com.example.exception.CustomException("400","评论板块无效");
        if(comment.getPid()!=null){Comment parent=commentMapper.selectById(comment.getPid());if(parent==null||!java.util.Objects.equals(parent.getFid(),comment.getFid())||!java.util.Objects.equals(parent.getModule(),comment.getModule()))throw new com.example.exception.CustomException("400","回复对象不属于当前内容");}
        comment.setTime(DateUtil.now());
        commentMapper.insert(comment);

        Integer id = comment.getId();
        // 更新root_id
        if (comment.getPid() == null) {
            comment.setRootId(id);
        } else {
            Comment parentComment = commentMapper.selectById(comment.getPid());
            comment.setRootId(parentComment.getRootId());
        }
        commentMapper.updateById(comment);
    }

    /**
     * 删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteById(Integer id) {
        owned(id);
        deepDelete(id);
    }

    /**
     * 递归删除
     */
    @org.springframework.transaction.annotation.Transactional
    public void deleteDeep(Integer id) {
        owned(id);
        this.deepDelete(id);
    }

    private void deepDelete(Integer pid) {
        List<Comment> children = commentMapper.selectByPid(pid);
        commentMapper.deleteById(pid);
        for (Comment child : children) {
            this.deepDelete(child.getId());
        }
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
    public void updateById(Comment comment) {
        owned(comment.getId());
        if(comment.getContent()==null||comment.getContent().trim().isEmpty()||comment.getContent().length()>500)throw new com.example.exception.CustomException("400","评论需为1至500字");
        Comment update=new Comment();update.setId(comment.getId());update.setContent(comment.getContent());
        commentMapper.updateById(update);
    }

    /**
     * 根据ID查询
     */
    public Comment selectById(Integer id) {
        return commentMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<Comment> selectAll(Comment comment) {
        return commentMapper.selectAll(comment);
    }

    /**
     * 分页查询
     */
    public PageInfo<Comment> selectPage(Comment comment, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Comment> list = commentMapper.selectAll(comment);
        return PageInfo.of(list);
    }

    public PageInfo<Comment> selectTree(Integer fid, String module, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Comment> rootList = commentMapper.selectRoot(fid, module);
        PageInfo<Comment> pageInfo = PageInfo.of(rootList);
        for (Comment root : rootList) {
            Integer rootId = root.getRootId();
            List<Comment> children = commentMapper.selectByRootId(rootId);
            root.setChildren(children);
        }
        return pageInfo;
    }

    public Integer selectCount(Integer fid, String module) {
        return commentMapper.selectCount(fid,module);
    }
    private void owned(Integer id){
        Comment c=commentMapper.selectById(id);
        if(c==null)throw new com.example.exception.CustomException("404","评论不存在");
        if(!"ADMIN".equals(com.example.guide.Access.account().getRole())&&!java.util.Objects.equals(c.getUserId(),com.example.guide.Access.userId()))com.example.guide.Access.denied();
    }
}