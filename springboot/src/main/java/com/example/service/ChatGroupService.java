package com.example.service;

import com.example.entity.Account;
import com.example.entity.ChatGroup;
import com.example.common.enums.ResultCodeEnum;
import com.example.common.enums.RoleEnum;
import com.example.exception.CustomException;
import com.example.mapper.ChatGroupMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 聊天组业务处理
 **/
@Service
public class ChatGroupService {

    @Resource
    private ChatGroupMapper chatGroupMapper;
    @Resource
    UserService userService;

    /**
     * 新增
     */
    @Transactional(rollbackFor = Exception.class)
    public void add(ChatGroup chatGroup) {
        Integer userId = currentUserId();
        Integer chatUserId = chatGroup.getChatUserId();
        if (chatUserId == null || userId.equals(chatUserId)) {
            throw new CustomException("400", "请选择其他用户进行聊天");
        }
        if (userService.selectById(chatUserId) == null) {
            throw new CustomException(ResultCodeEnum.USER_NOT_EXIST_ERROR);
        }
        chatGroup.setUserId(userId);
        // 双方同时发起聊天时，按相同顺序创建会话，唯一键负责去重。
        Integer first = Math.min(userId, chatUserId);
        Integer second = Math.max(userId, chatUserId);
        createGroup(first, second);
        createGroup(second, first);
    }

    private void createGroup(Integer userId, Integer chatUserId) {
        ChatGroup group = new ChatGroup();
        group.setUserId(userId);
        group.setChatUserId(chatUserId);
        chatGroupMapper.insertIfAbsent(group);
    }

    private Integer currentUserId() {
        Account currentUser = TokenUtils.getCurrentUser();
        if (currentUser.getId() == null) {
            throw new CustomException(ResultCodeEnum.USER_NOT_LOGIN);
        }
        if (!RoleEnum.USER.name().equals(currentUser.getRole())) {
            throw new CustomException("400", "请使用普通用户账号聊天");
        }
        return currentUser.getId();
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        chatGroupMapper.deleteById(id);
    }

    /**
     * 批量删除
     */
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            chatGroupMapper.deleteById(id);
        }
    }

    /**
     * 修改
     */
    public void updateById(ChatGroup chatGroup) {
        chatGroupMapper.updateById(chatGroup);
    }

    /**
     * 根据ID查询
     */
    public ChatGroup selectById(Integer id) {
        return chatGroupMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<ChatGroup> selectAll(ChatGroup chatGroup) {
        return chatGroupMapper.selectAll(chatGroup);
    }

    /**
     * 分页查询
     */
    public PageInfo<ChatGroup> selectPage(ChatGroup chatGroup, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<ChatGroup> list = chatGroupMapper.selectAll(chatGroup);
        return PageInfo.of(list);
    }

    public List<ChatGroup> selectUserGroup() {
        return chatGroupMapper.selectByUserId(currentUserId());
    }

}
