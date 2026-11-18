package com.example.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.example.common.enums.ResultCodeEnum;
import com.example.common.enums.RoleEnum;
import com.example.entity.Account;
import com.example.entity.ChatGroup;
import com.example.entity.ChatInfo;
import com.example.exception.CustomException;
import com.example.mapper.ChatInfoMapper;
import com.example.utils.TokenUtils;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/**
 * 聊天信息业务处理
 **/
@Service
public class ChatInfoService {

    @Resource
    private ChatInfoMapper chatInfoMapper;
    @Resource
    private ChatGroupService chatGroupService;

    /**
     * 新增
     */
    @Transactional(rollbackFor = Exception.class)
    public void add(ChatInfo chatInfo) {
        if (StrUtil.isBlank(chatInfo.getText())) {
            throw new CustomException("400", "请输入消息内容");
        }
        ChatGroup group = new ChatGroup();
        group.setChatUserId(chatInfo.getChatUserId());
        // 对方关闭过会话时，收到新消息后也能重新出现在会话列表中。
        chatGroupService.add(group);
        chatInfo.setId(null);
        chatInfo.setUserId(group.getUserId());
        chatInfo.setIsread("否");
        chatInfo.setTime(DateUtil.now());
        chatInfoMapper.insert(chatInfo);
    }

    /**
     * 删除
     */
    public void deleteById(Integer id) {
        chatInfoMapper.deleteById(id);
    }

    /**
     * 批量删除
     */
    public void deleteBatch(List<Integer> ids) {
        for (Integer id : ids) {
            chatInfoMapper.deleteById(id);
        }
    }

    /**
     * 修改
     */
    public void updateById(ChatInfo chatInfo) {
        chatInfoMapper.updateById(chatInfo);
    }

    /**
     * 根据ID查询
     */
    public ChatInfo selectById(Integer id) {
        return chatInfoMapper.selectById(id);
    }

    /**
     * 查询所有
     */
    public List<ChatInfo> selectAll(ChatInfo chatInfo) {
        return chatInfoMapper.selectAll(chatInfo);
    }

    /**
     * 分页查询
     */
    public PageInfo<ChatInfo> selectPage(ChatInfo chatInfo, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<ChatInfo> list = chatInfoMapper.selectAll(chatInfo);
        return PageInfo.of(list);
    }

    public Integer selectUnReadChatNum(Integer userId, Integer chatUserId) {
        return chatInfoMapper.selectUnReadChatNum(userId, chatUserId);
    }

    public List<ChatInfo> selectUserChat(Integer chatUserId) {
        return chatInfoMapper.selectUserChat(currentUserId(), chatUserId);
    }

    public void updateRead(Integer chatUserId) {
        chatInfoMapper.updateRead(currentUserId(), chatUserId);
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

}
