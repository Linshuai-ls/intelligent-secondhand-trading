<template>
  <div class="manager-container" :class="{ 'nav-collapsed': collapsed }">
    <aside class="manager-sidebar">
      <router-link to="/home" class="admin-brand"
        ><i class="el-icon-s-shop" /><span>智能二手交易<small>管理控制台</small></span></router-link
      >
      <el-menu
        router
        :default-active="$route.path"
        :default-openeds="['trade', 'content', 'users', 'system']"
        :collapse="collapsed"
      >
        <el-menu-item v-if="can('/home')" index="/home"
          ><i class="el-icon-data-board" /><span slot="title">工作台</span></el-menu-item
        >
        <el-submenu v-for="group in visibleGroups" :key="group.key" :index="group.key"
          ><template slot="title"
            ><i :class="group.icon" /><span>{{ group.name }}</span></template
          ><el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">{{
            item.name
          }}</el-menu-item></el-submenu
        >
      </el-menu>
    </aside>
    <div v-if="!collapsed" class="admin-nav-mask" @click="collapsed = true" />
    <div class="admin-workspace">
      <header class="admin-topbar">
        <el-button
          class="nav-toggle"
          type="text"
          :aria-label="collapsed ? '展开导航' : '收起导航'"
          @click="collapsed = !collapsed"
          ><i :class="collapsed ? 'el-icon-s-unfold' : 'el-icon-s-fold'" /></el-button
        ><el-breadcrumb separator="/"
          ><el-breadcrumb-item :to="{ path: '/home' }">工作台</el-breadcrumb-item
          ><el-breadcrumb-item v-if="$route.path !== '/home'">{{
            $route.meta.name
          }}</el-breadcrumb-item></el-breadcrumb
        >
        <div class="admin-account">
          <router-link to="/front/home?preview=admin">查看前台</router-link
          ><el-dropdown
            ><button class="admin-user">
              <UserAvatar :src="user.avatar" :name="user.name" :size="30" /><span>{{
                user.name || '管理员'
              }}</span
              ><i class="el-icon-arrow-down" /></button
            ><el-dropdown-menu slot="dropdown"
              ><el-dropdown-item @click.native="$router.push('/adminPerson')">个人资料</el-dropdown-item
              ><el-dropdown-item @click.native="$router.push('/password')">修改密码</el-dropdown-item
              ><el-dropdown-item divided @click.native="logout">退出登录</el-dropdown-item></el-dropdown-menu
            ></el-dropdown
          >
        </div>
      </header>
      <main class="manager-main-right">
        <header class="admin-page-heading">
          <div>
            <p>{{ currentGroup }}</p>
            <h1>{{ $route.meta.name }}</h1>
          </div>
          <el-button icon="el-icon-refresh" @click="refreshPage">刷新</el-button>
        </header>
        <router-view :key="$route.fullPath + revision" @update:user="updateUser" />
      </main>
    </div>
  </div>
</template>
<script>
import { ADMIN_SESSION, getSession, clearSession } from '@/utils/session'
import UserAvatar from '@/components/market/UserAvatar'
import { allowed } from '@/utils/adminAccess'
export default {
  components: { UserAvatar },
  data: () => ({
    collapsed: window.innerWidth < 960,
    revision: 0,
    permissions: [],
    user: getSession(ADMIN_SESSION),
    groups: [
      {
        key: 'trade',
        name: '交易管理',
        icon: 'el-icon-goods',
        items: [
          { path: '/goods', name: '商品审核' },
          { path: '/orders', name: '交易订单' },
          { path: '/category', name: '商品分类' },
        ],
      },
      {
        key: 'content',
        name: '内容管理',
        icon: 'el-icon-document',
        items: [
          { path: '/posts', name: '社区帖子' },
          { path: '/help', name: '求购信息' },
          { path: '/comment', name: '评论管理' },
          { path: '/circles', name: '社区圈子' },
          { path: '/notice', name: '平台公告' },
          { path: '/feedback', name: '用户反馈' },
        ],
      },
      {
        key: 'users',
        name: '用户管理',
        icon: 'el-icon-user',
        items: [
          { path: '/user', name: '用户资料' },
          { path: '/address', name: '收货地址' },
          { path: '/admin', name: '管理员' },
          { path: '/roles', name: '角色与权限' },
        ],
      },
      {
        key: 'system',
        name: '运行管理',
        icon: 'el-icon-setting',
        items: [
          { path: '/inquiryMonitor', name: '信息补全' },
          { path: '/modelMonitor', name: '模型调用' },
          { path: '/operationLogs', name: '操作日志' },
        ],
      },
    ],
  }),
  created() {
    this.$request.get('/admin/access/me').then((r) => {
      if (r.code === '200') this.permissions = r.data.permissions
    })
  },
  computed: {
    visibleGroups() {
      return this.groups
        .map((g) => ({ ...g, items: g.items.filter((i) => this.can(i.path)) }))
        .filter((g) => g.items.length)
    },
    currentGroup() {
      return (
        this.groups.find((g) => g.items.some((i) => i.path === this.$route.path)) || { name: '平台概览' }
      ).name
    },
  },
  watch: {
    '$route.path'() {
      if (window.innerWidth < 960) this.collapsed = true
    },
  },
  methods: {
    can(path) {
      return allowed(path, this.permissions)
    },
    updateUser() {
      this.user = getSession(ADMIN_SESSION)
    },
    logout() {
      clearSession(ADMIN_SESSION)
      this.$router.push('/login')
    },
    refreshPage() {
      this.revision++
    },
  },
}
</script>
<style src="@/assets/css/manager.css"></style>
