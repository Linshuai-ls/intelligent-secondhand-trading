import axios from 'axios'
import router from '@/router'
import { Message } from 'element-ui'
import { clearSession, getSession, sessionScopeForRoute } from '@/utils/session'
let expiryNotified = false
function expireSession(config) {
  const scope = config && config.sessionScope
  if (!scope || !config.headers.token || getSession(scope).token !== config.headers.token) return
  clearSession(scope)
  if (sessionScopeForRoute(router.currentRoute) !== scope) return
  if (!expiryNotified) {
    Message.warning('登录已失效，请重新登录')
    expiryNotified = true
    setTimeout(() => {
      expiryNotified = false
    }, 3000)
  }
  if (router.currentRoute.path !== '/login') router.replace('/login')
}

// 创建可一个新的axios对象
const request = axios.create({
  baseURL: process.env.VUE_APP_BASEURL, // 后端的接口地址  ip:port
  timeout: 30000, // 30s请求超时
})

// request 拦截器
// 可以自请求发送前对请求做一些处理
// 比如统一加token，对请求参数统一加密
request.interceptors.request.use(
  (config) => {
    config.headers['Content-Type'] = 'application/json;charset=utf-8' // 设置请求头格式
    const scope = sessionScopeForRoute(router.currentRoute)
    if (scope) {
      config.sessionScope = scope
      config.headers['token'] = getSession(scope).token
    }

    return config
  },
  (error) => {
    console.error('request error: ' + error) // for debug
    return Promise.reject(error)
  }
)

// response 拦截器
// 可以在接口响应后统一处理结果
request.interceptors.response.use(
  (response) => {
    let res = response.data

    // 兼容服务端返回的字符串数据
    if (typeof res === 'string') {
      res = res ? JSON.parse(res) : res
    }
    if (res.code === '401' && response.config.sessionScope) {
      expireSession(response.config)
      return Promise.reject(new Error('登录已失效，请重新登录'))
    }
    return res
  },
  (error) => {
    if (error.response && error.response.status === 401) expireSession(error.config)
    console.error('response error: ' + error) // for debug
    return Promise.reject(error)
  }
)

export default request
