package com.example.service;

import com.example.entity.Category;
import com.example.mapper.CategoryMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * 分类业务处理
 **/
@Service
public class CategoryService {

    @Resource
    private CategoryMapper categoryMapper;

    /**
     * 新增
     */
    public void add(Category category) {
        com.example.guide.Access.admin();
        validate(category);
        categoryMapper.insert(category);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        com.example.guide.Access.admin();
        categoryMapper.deleteById(id);
    }

    /**
     * 批量删除
     */
    public void deleteBatch(List<Integer> ids) {
        com.example.guide.Access.admin();
        for (Integer id : ids) {
            categoryMapper.deleteById(id);
        }
    }

    /**
     * 修改
     */
    public void updateById(Category category) {
        com.example.guide.Access.admin();
        validate(category);
        categoryMapper.updateById(category);
    }

    /**
     * 根据ID查询
     */
    public Category selectById(Integer id) {
        return categoryMapper.selectById(id);
    }
    private void validate(Category category) {
        String name=category.getName()==null?"":category.getName().trim();
        if(name.isEmpty()||name.length()>80)throw new com.example.exception.CustomException("400","请填写商品大类名称");
        String broad=com.example.guide.CategoryCatalog.normalize(name);
        if(!broad.equals(name))throw new com.example.exception.CustomException("400",name+"应归入“"+broad+"”，分类请使用大类名称");
        category.setName(name);
        for(Category existing:categoryMapper.selectAll(null))if(name.equals(existing.getName())&&!java.util.Objects.equals(existing.getId(),category.getId()))
            throw new com.example.exception.CustomException("409","该分类已存在");
    }

    /**
     * 查询所有
     */
    public List<Category> selectAll(Category category) {
        return categoryMapper.selectAll(category);
    }

    /**
     * 分页查询
     */
    public PageInfo<Category> selectPage(Category category, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Category> list = categoryMapper.selectAll(category);
        return PageInfo.of(list);
    }

}
