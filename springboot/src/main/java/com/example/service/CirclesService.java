package com.example.service;

import com.example.entity.Circles;
import com.example.mapper.CirclesMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 圈子业务处理
 **/
@Service
public class CirclesService {
    @Resource private org.springframework.jdbc.core.JdbcTemplate db;

    @Resource
    private CirclesMapper circlesMapper;

    /**
     * 新增
     */
    public void add(Circles circles) {
        com.example.guide.Access.admin();
        if(circles.getName()==null||circles.getName().trim().isEmpty())throw new com.example.exception.CustomException("400","请填写圈子名称");
        circlesMapper.insert(circles);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        com.example.guide.Access.admin();
        Circles old=circlesMapper.selectById(id);
        if(old==null)throw new com.example.exception.CustomException("404","记录不存在");
        if(db.queryForObject("select count(*) from posts where circle=?",Integer.class,old.getName())>0)throw new com.example.exception.CustomException("409","该记录仍被使用，请先调整关联内容");
        circlesMapper.deleteById(id);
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
    public void updateById(Circles circles) {
        com.example.guide.Access.admin();
        Circles old=circlesMapper.selectById(circles.getId());
        if(old==null)throw new com.example.exception.CustomException("404","记录不存在");
        if(!java.util.Objects.equals(old.getName(),circles.getName()) && db.queryForObject("select count(*) from posts where circle=?",Integer.class,old.getName())>0)throw new com.example.exception.CustomException("409","该名称仍被使用，暂不能修改");
        circlesMapper.updateById(circles);
    }

    /**
     * 根据ID查询
     */
    public Circles selectById(Integer id) {
        return circlesMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<Circles> selectAll(Circles circles) {
        return circlesMapper.selectAll(circles);
    }

    /**
     * 分页查询
     */
    public PageInfo<Circles> selectPage(Circles circles, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Circles> list = circlesMapper.selectAll(circles);
        return PageInfo.of(list);
    }

}