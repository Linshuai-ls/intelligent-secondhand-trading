import Vue from 'vue'
import VueRouter from 'vue-router'
import { allowed, moduleForPath } from '@/utils/adminAccess'
import axios from 'axios'
import { ADMIN_SESSION, FRONT_SESSION, clearSession, getSession, sessionScopeForRoute } from '@/utils/session'
import { Message } from 'element-ui'
Vue.use(VueRouter)

// 解决导航栏或者底部导航tabBar中的vue-router在3.0版本以上频繁点击菜单报错的问题。
const originalPush = VueRouter.prototype.push
VueRouter.prototype.push = function push(location) {
  return originalPush.call(this, location).catch((err) => {
    if (VueRouter.isNavigationFailure(err, VueRouter.NavigationFailureType.duplicated)) return err
    throw err
  })
}

const routes = [
  {
    path: '/',
    name: 'Manager',
    component: () => import('../views/Manager.vue'),
    children: [
      { path: 'roles', meta: { name: '角色与权限' }, component: () => import('../views/manager/RoleAccess') },
      {
        path: '403',
        name: 'NoAuth',
        meta: { name: '无权限' },
        component: () => import('../views/manager/403'),
      },
      {
        path: 'home',
        name: 'Home',
        meta: { name: '工作台' },
        component: () => import('../views/manager/Home'),
      },
      {
        path: 'admin',
        name: 'Admin',
        meta: { name: '管理员信息' },
        component: () => import('../views/manager/Admin'),
      },
      {
        path: 'adminPerson',
        name: 'AdminPerson',
        meta: { name: '个人信息' },
        component: () => import('../views/manager/AdminPerson'),
      },
      {
        path: 'password',
        name: 'Password',
        meta: { name: '修改密码' },
        component: () => import('../views/manager/Password'),
      },
      {
        path: 'notice',
        name: 'Notice',
        meta: { name: '公告管理' },
        component: () => import('../views/manager/Notice'),
      },
      {
        path: 'user',
        name: 'User',
        meta: { name: '用户管理' },
        component: () => import('../views/manager/User'),
      },
      {
        path: 'category',
        name: 'Category',
        meta: { name: '分类管理' },
        component: () => import('../views/manager/Category'),
      },
      {
        path: 'goods',
        meta: { name: '商品审核' },
        component: () => import('../components/admin/ModerationBoard'),
        props: { kind: 'goods' },
      },
      {
        path: 'circles',
        name: 'Circles',
        meta: { name: '圈子管理' },
        component: () => import('../views/manager/Circles'),
      },
      {
        path: 'posts',
        meta: { name: '社区帖子' },
        component: () => import('../components/admin/ModerationBoard'),
        props: { kind: 'posts' },
      },
      {
        path: 'help',
        meta: { name: '求购信息' },
        component: () => import('../components/admin/ModerationBoard'),
        props: { kind: 'help' },
      },
      {
        path: 'address',
        name: 'Address',
        meta: { name: '地址管理' },
        component: () => import('../views/manager/Address'),
      },
      {
        path: 'feedback',
        name: 'Feedback',
        meta: { name: '反馈信息' },
        component: () => import('../views/manager/Feedback'),
      },
      {
        path: 'inquiryMonitor',
        meta: { name: '信息补全' },
        component: () => import('../views/manager/Monitor'),
        props: { kind: 'inquiries' },
      },
      {
        path: 'modelMonitor',
        meta: { name: '模型调用' },
        component: () => import('../views/manager/Monitor'),
        props: { kind: 'model' },
      },
      {
        path: 'operationLogs',
        meta: { name: '操作日志' },
        component: () => import('../views/manager/Monitor'),
        props: { kind: 'operations' },
      },
      {
        path: 'comment',
        name: 'Comment',
        meta: { name: '评论管理' },
        component: () => import('../views/manager/Comment'),
      },
      {
        path: 'orders',
        name: 'Orders',
        meta: { name: '订单管理' },
        component: () => import('../views/manager/Orders'),
      },
    ],
  },
  {
    path: '/front',
    name: 'Front',
    component: () => import('../views/Front.vue'),
    children: [
      { path: 'home', component: () => import('../views/front/Home') },
      { path: 'guide', component: () => import('../views/front/Guide') },
      { path: 'supplements', component: () => import('../views/front/Supplements') },
      { path: 'person', component: () => import('../views/front/Person') },
      { path: 'goodsDetail', component: () => import('../views/front/GoodsDetail') },
      { path: 'collect', component: () => import('../views/front/Collect') },
      { path: 'notice', component: () => import('../views/front/Notice') },
      { path: 'addGoods', component: () => import('../views/front/AddGoods') },
      { path: 'goods', component: () => import('../views/front/Goods') },
      { path: 'address', component: () => import('../views/front/Address') },
      { path: 'orders', component: () => import('../views/front/Orders') },
      { path: 'payment', component: () => import('../views/front/Payment') },
      { path: 'posts', component: () => import('../views/front/Posts') },
      { path: 'userPosts', component: () => import('../views/front/UserPosts') },
      { path: 'postsDetail', component: () => import('../views/front/PostsDetail') },
      { path: 'help', component: () => import('../views/front/Help') },
      { path: 'userHelp', component: () => import('../views/front/UserHelp') },
      { path: 'feedback', component: () => import('../views/front/Feedback') },
      { path: 'userFeedback', component: () => import('../views/front/UserFeedback') },
      { path: 'chat', name: 'Chat', component: () => import('../views/front/Chat') },
      { path: 'search', name: 'Search', component: () => import('../views/front/Search.vue') },
    ],
  },
  { path: '/login', name: 'Login', meta: { name: '登录' }, component: () => import('../views/Login.vue') },
  {
    path: '/register',
    name: 'Register',
    meta: { name: '注册' },
    component: () => import('../views/Register.vue'),
  },
  { path: '*', name: 'NotFound', meta: { name: '无法访问' }, component: () => import('../views/404.vue') },
]

const router = new VueRouter({
  mode: 'history',
  base: process.env.BASE_URL,
  routes,
})

router.beforeEach(async (to, from, next) => {
  const isFront = to.matched.some((record) => record.name === 'Front')
  if (isFront && to.query.preview !== 'admin' && from.query.preview === 'admin' &&
      sessionScopeForRoute(from) === ADMIN_SESSION && from.path.startsWith('/front')) {
    next({ path: to.path, query: { ...to.query, preview: 'admin' }, hash: to.hash })
    return
  }
  const scope = to.path === '/' && !getSession(ADMIN_SESSION).id ? FRONT_SESSION : sessionScopeForRoute(to)
  const user = scope ? getSession(scope) : {}
  const protectedRoute = Boolean(scope)
  if (protectedRoute && user.id && !user.token) {
    clearSession(scope)
    next('/login')
    return
  }
  if (protectedRoute && user.token) {
    const parts = user.token.split('.')
    let expiry = 0
    if (parts.length === 3) {
      try {
        expiry = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/'))).exp
      } catch (e) {
        if (!(e instanceof SyntaxError || e instanceof DOMException)) throw e
      }
    }
    if (!Number.isFinite(expiry) || expiry * 1000 <= Date.now()) {
      clearSession(scope)
      Message.warning('登录已失效，请重新登录')
      next('/login')
      return
    }
  }
  if (isFront && !user.id) {
    next('/login')
    return
  }
  if (
    user.role === 'ADMIN' &&
    to.path.startsWith('/front/') &&
    ![
      '/front/home',
      '/front/search',
      '/front/goodsDetail',
      '/front/posts',
      '/front/postsDetail',
      '/front/help',
      '/front/notice',
    ].includes(to.path)
  ) {
    next('/home')
    return
  }
  if (to.path === '/') {
    if (user.role) {
      if (user.role === 'USER') {
        next('/front/home')
      } else {
        next('/home')
      }
    } else {
      next('/login')
    }
  } else if (to.matched.some((record) => record.name === 'Manager')) {
    if (!user.id) {
      next(getSession(FRONT_SESSION).id ? '/front/home' : '/login')
    } else {
      try {
        const { data } = await axios.get((process.env.VUE_APP_BASEURL || '') + '/admin/access/me', {
          headers: { token: user.token },
        })
        if (data.code !== '200') {
          next('/login')
          return
        }
        if (to.path !== '/403' && !allowed(to.path, data.data.permissions)) {
          next(
            to.path === '/home'
              ? Object.keys(moduleForPath).find((p) => allowed(p, data.data.permissions)) || '/403'
              : '/403'
          )
          return
        }
      } catch (e) {
        next('/login')
        return
      }
      next()
    }
  } else {
    next()
  }
})

export default router
