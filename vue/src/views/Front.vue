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
        <form class="header-search" role="search" @submit.prevent="searchGoods">
          <input
            v-model.trim="searchTerm"
            type="search"
            aria-label="搜索闲置商品"
            placeholder="搜索闲置商品"
          />
          <button type="submit" aria-label="搜索闲置商品"><i class="el-icon-search" /></button>
        </form>
        <nav class="site-nav" aria-label="主导航">
          <router-link
            v-for="item in visibleMenus"
            :key="item.path"
            :to="item.path"
            :class="{ active: $route.path === item.path }"
            >{{ item.text }}</router-link
          >
        </nav>
        <div class="site-actions">
          <el-button
            v-if="user.role !== 'ADMIN'"
            class="publish-action"
            type="primary"
            icon="el-icon-plus"
            @click="$router.push('/front/addGoods')"
            >发布</el-button
          ><router-link
            v-if="user.role !== 'ADMIN'"
            class="message-action"
            to="/front/chat"
            aria-label="聊天消息"
            ><i class="el-icon-chat-dot-round" /><span>消息</span></router-link
          >
          <template v-if="!user.username"
            ><el-button @click="$router.push('/login')">登录</el-button
            ><router-link class="register-action" to="/register">注册</router-link></template
          >
          <el-dropdown v-else trigger="click"
            ><button class="account-action" aria-label="个人中心">
              <UserAvatar :size="28" :src="user.avatar" :name="user.name || user.username" /><span
                >个人中心</span
              ><i class="el-icon-arrow-down" /></button
            ><el-dropdown-menu slot="dropdown"
              ><el-dropdown-item v-for="item in visibleAccountMenus" :key="item.path"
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
import { getSession, clearSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import UserAvatar from '@/components/market/UserAvatar'
export default {
  name: 'FrontLayout',
  components: { UserAvatar },
  data: () => ({
    top: '',
    searchTerm: '',
    user: getSession(frontScope()),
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
  computed: {
    visibleMenus() {
      return this.user.role === 'ADMIN' ? this.menus.filter((m) => m.path !== '/front/guide') : this.menus
    },
    visibleAccountMenus() {
      return this.user.role === 'ADMIN'
        ? [
            { text: '管理控制台', path: '/home' },
            { text: '管理员资料', path: '/adminPerson' },
          ]
        : this.accountMenus
    },
  },
  mounted() {
    this.$request
      .get('/notice/selectAll')
      .then((r) => {
        if (r.code === '200' && r.data && r.data.length) this.top = r.data[0].title
      })
      .catch(() => {})
  },
  methods: {
    searchGoods() {
      this.$router.push({ path: '/front/search', query: this.searchTerm ? { name: this.searchTerm } : {} })
    },
    updateUser() {
      this.user = getSession(frontScope())
    },
    logout() {
      clearSession(frontScope())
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
  border-bottom: 1px solid #e5e7eb;
}
.site-header-inner {
  max-width: 1344px;
  margin: auto;
  padding: 0 32px;
  min-height: 110px;
  display: flex;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  padding-top: 18px;
}
.site-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #22262e;
  font-size: 23px;
  font-weight: 700;
  flex-shrink: 0;
}
.brand-mark {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  background: #2459a9;
  border-radius: 6px;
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
  gap: 32px;
  flex: 0 0 100%;
  order: 3;
  min-height: 44px;
  margin-top: -6px;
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
  color: #2459a9;
  font-weight: 600;
  border-color: #2459a9;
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
  background: #edf1f7;
  color: #526579;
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
  margin: 36px auto 0;
  border-top: 1px solid #e5e7eb;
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
    border-radius: 6px;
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

.header-search {
  display: flex;
  flex: 1;
  max-width: 460px;
  min-width: 120px;
  border: 1px solid #c7cdd6;
  border-radius: 4px;
  height: 38px;
  margin-left: 20px;
  background: #fafbfc;
}
.header-search:focus-within {
  border-color: #2459a9;
  outline: 1px solid #2459a9;
}
.header-search input {
  font: inherit;
  font-size: 13px;
  border: 0;
  outline: 0;
  min-width: 0;
  width: 100%;
  background: transparent;
  padding: 0 12px;
  color: #22262e;
}
.header-search button {
  border: 0;
  background: transparent;
  width: 44px;
  flex-shrink: 0;
  cursor: pointer;
  font-size: 18px;
  color: #4d535d;
}
.site-actions {
  margin-left: auto;
}
.site-brand {
  color: #22262e;
}
.site-nav > a {
  color: #4d535d;
}
.site-nav > a.active {
  color: #2459a9;
  border-color: #2459a9;
}
.message-action,
.account-action,
.register-action {
  color: #4d535d;
}
.site-notice {
  background: #f0f2f5;
}
.site-notice a {
  color: #6c7480;
}
.site-footer,
.site-footer a {
  color: #737b88;
}
@media (max-width: 1000px) {
  .header-search {
    max-width: none;
    margin-left: 0;
    order: 3;
    flex: 0 0 100%;
  }
  .site-nav {
    order: 4;
    margin-top: 0;
  }
}
@media (max-width: 600px) {
  .site-header-inner {
    gap: 10px;
  }
  .header-search {
    height: 36px;
  }
  .site-brand {
    font-size: 18px;
  }
  .site-nav {
    min-height: 40px;
  }
  .site-nav > a {
    font-size: 13px;
  }
}
</style>
