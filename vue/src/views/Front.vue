<template>
  <div class="front-app">
    <div v-if="top" class="site-notice">
      <router-link to="/front/notice"><i class="el-icon-bell" /> {{ top }}</router-link>
    </div>
    <header class="site-header">
      <div class="site-header-inner">
        <router-link class="site-brand" to="/front/home"
          ><span class="brand-mark"><i class="el-icon-goods" /></span><span>智能二手交易</span></router-link
        >
        <nav class="site-nav" aria-label="主导航">
          <router-link
            v-for="item in menus"
            :key="item.path"
            :to="item.path"
            :class="{ active: $route.path === item.path }"
            >{{ item.text }}</router-link
          >
        </nav>
        <div class="site-actions">
          <el-button
            class="publish-action"
            type="primary"
            icon="el-icon-plus"
            @click="$router.push('/front/addGoods')"
            >发布</el-button
          ><router-link class="message-action" to="/front/chat" aria-label="聊天消息"
            ><i class="el-icon-chat-dot-round" /><span>消息</span></router-link
          >
          <template v-if="!user.username"
            ><el-button @click="$router.push('/login')">登录</el-button
            ><router-link class="register-action" to="/register">注册</router-link></template
          >
          <el-dropdown v-else trigger="click"
            ><button class="account-action">
              <UserAvatar :size="28" :src="user.avatar" :name="user.name || user.username" /><span>{{
                user.name || user.username
              }}</span
              ><i class="el-icon-arrow-down" /></button
            ><el-dropdown-menu slot="dropdown"
              ><el-dropdown-item v-for="item in accountMenus" :key="item.path"
                ><router-link :to="item.path">{{ item.text }}</router-link></el-dropdown-item
              ><el-dropdown-item divided
                ><button class="logout-action" @click="logout">退出登录</button></el-dropdown-item
              ></el-dropdown-menu
            ></el-dropdown
          >
        </div>
      </div>
    </header>
    <div class="main-body"><router-view class="route-content" ref="child" @update:user="updateUser" /></div>
    <footer class="site-footer">
      <span>智能二手交易</span>
      <div>
        <router-link to="/front/notice">公告</router-link><router-link to="/front/feedback">反馈</router-link
        ><router-link to="/front/supplements">信息补充</router-link>
      </div>
    </footer>
  </div>
</template>
<script>
import UserAvatar from '@/components/market/UserAvatar'
export default {
  name: 'FrontLayout',
  components: { UserAvatar },
  data: () => ({
    top: '',
    user: JSON.parse(localStorage.getItem('xm-user') || '{}'),
    menus: [
      { text: '发现', path: '/front/home' },
      { text: '智能导购', path: '/front/guide' },
      { text: '求购', path: '/front/help' },
      { text: '社区', path: '/front/posts' },
    ],
    accountMenus: [
      { text: '我的订单', path: '/front/orders' },
      { text: '我的商品', path: '/front/goods' },
      { text: '信息补充', path: '/front/supplements' },
      { text: '我的收藏', path: '/front/collect' },
      { text: '收货地址', path: '/front/address' },
      { text: '个人信息', path: '/front/person' },
      { text: '我的发帖', path: '/front/userPosts' },
      { text: '我的求购', path: '/front/userHelp' },
      { text: '我的反馈', path: '/front/userFeedback' },
    ],
  }),
  mounted() {
    this.$request
      .get('/notice/selectAll')
      .then((r) => {
        if (r.code === '200' && r.data && r.data.length) this.top = r.data[0].content
      })
      .catch(() => {})
  },
  methods: {
    updateUser() {
      this.user = JSON.parse(localStorage.getItem('xm-user') || '{}')
    },
    logout() {
      localStorage.removeItem('xm-user')
      this.$router.push('/login')
    },
  },
}
</script>
<style scoped>
.site-notice {
  padding: 8px 24px;
  background: #edf2eb;
  text-align: center;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.site-notice a {
  color: #63775f;
}
.site-header {
  background: #fff;
  border-bottom: 1px solid #e0e8e2;
}
.site-header-inner {
  max-width: 1344px;
  margin: auto;
  padding: 0 32px;
  min-height: 82px;
  display: flex;
  align-items: center;
  gap: 36px;
}
.site-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #274c35;
  font-size: 23px;
  font-weight: 700;
  flex-shrink: 0;
}
.brand-mark {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  background: #2d7153;
  border-radius: 13px;
  color: #fff;
  font-size: 25px;
}
.brand-caption {
  display: block;
  font-size: 10px;
  font-weight: 400;
  letter-spacing: 1px;
  margin-top: 2px;
  color: #7a8c7d;
}
.site-nav {
  display: flex;
  align-self: stretch;
  gap: 28px;
  flex: 1;
}
.site-nav > a {
  display: flex;
  align-items: center;
  font-size: 14px;
  color: #67776e;
  border-bottom: 3px solid transparent;
  padding-top: 3px;
  white-space: nowrap;
}
.site-nav > a.active {
  color: #2d7153;
  font-weight: 600;
  border-color: #2d7153;
}
.site-actions {
  display: flex;
  align-items: center;
  gap: 20px;
}
.message-action {
  color: #65776b;
  display: flex;
  gap: 6px;
  align-items: center;
  font-size: 13px;
  white-space: nowrap;
}
.message-action > i {
  font-size: 20px;
}
.account-action {
  display: flex;
  gap: 8px;
  align-items: center;
  border: 0;
  background: none;
  font: inherit;
  color: #3f5646;
  cursor: pointer;
  max-width: 170px;
}
.account-action > span:not(.el-avatar) {
  white-space: nowrap;
  max-width: 90px;
  overflow: hidden;
  text-overflow: ellipsis;
}
.el-avatar {
  background: #e4eee4;
  color: #4c7053;
}
.register-action {
  color: #4f6b57;
  font-size: 13px;
}
.logout-action {
  font: inherit;
  border: 0;
  background: none;
  color: inherit;
  cursor: pointer;
}
.main-body {
  min-height: calc(100vh - 210px);
}
.site-footer {
  max-width: 1280px;
  margin: 48px auto 0;
  border-top: 1px solid #e0e8e2;
  padding: 26px 0 32px;
  display: flex;
  justify-content: space-between;
  gap: 20px;
  color: #829083;
  font-size: 12px;
}
.site-footer div {
  display: flex;
  gap: 24px;
}
.site-footer a {
  color: #6e8170;
}
.el-dropdown-menu a {
  display: block;
  color: inherit;
}
@media (max-width: 1000px) {
  .site-header-inner {
    gap: 24px;
    flex-wrap: wrap;
    padding-top: 16px;
  }
  .site-nav {
    order: 3;
    flex-basis: 100%;
    gap: 28px;
    min-height: 48px;
  }
  .site-actions {
    margin-left: auto;
  }
  .site-footer {
    margin-left: 24px;
    margin-right: 24px;
  }
}
@media (max-width: 600px) {
  .site-header-inner {
    padding: 14px 12px 0;
    gap: 12px;
    min-height: 0;
  }
  .site-brand {
    font-size: 20px;
    gap: 8px;
  }
  .brand-mark {
    width: 34px;
    height: 34px;
    font-size: 22px;
    border-radius: 10px;
  }
  .brand-caption {
    font-size: 9px;
  }
  .site-actions {
    gap: 12px;
  }
  .message-action span,
  .account-action > span:not(.el-avatar) {
    display: none;
  }
  .account-action {
    gap: 4px;
  }
  .site-actions .el-button {
    padding: 8px 10px;
  }
  .site-nav {
    justify-content: space-between;
    gap: 12px;
    min-height: 46px;
  }
  .site-nav > a {
    font-size: 13px;
  }
  .site-footer {
    padding-top: 20px;
    flex-wrap: wrap;
    margin: 32px 12px 0;
  }
  .site-footer div {
    gap: 18px;
  }
  .site-notice {
    padding: 6px 12px;
  }
}
</style>
