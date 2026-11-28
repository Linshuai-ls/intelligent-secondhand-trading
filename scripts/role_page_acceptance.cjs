// 角色页面检查：所有接口重定向到独立测试后端，只执行登录与查询。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const ptr = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/v2测试环境.json'), 'utf8'))
const cfg = JSON.parse(fs.readFileSync(ptr.credentials_file, 'utf8'))
const out =
  process.env.ROLE_REPORT_DIR || path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/角色页面验收')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const b = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const checks = [],
    errors = [],
    responses = []
  const pass = (name) => {
    checks.push({ name, passed: true })
    console.log('PASS', name)
  }
  let active = ''
  try {
    async function actor(username, role) {
      const c = await b.newContext({ viewport: { width: 1440, height: 900 } })
      await c.route(/http:\/\/(localhost|127\.0\.0\.1):9090\//, (r) =>
        r.continue({ url: r.request().url().replace(':9090/', ':9091/') })
      )
      const response = await c.request.post('http://127.0.0.1:9091/login', {
        data: { username, password: cfg.login_password, role },
      })
      const u = await response.json()
      assert.equal(u.code, '200')
      await c.addInitScript((user) => localStorage.setItem('xm-user', JSON.stringify(user)), u.data)
      const p = await c.newPage()
      p.on('pageerror', (e) => errors.push(active + ': ' + e.message))
      p.on('response', async (r) => {
        if (!/:909[01]\//.test(r.url()) || r.request().resourceType() !== 'xhr') return
        try {
          const data = await r.json()
          if (data.code && data.code !== '200')
            responses.push({ page: active, path: new URL(r.url()).pathname, code: data.code })
        } catch (_) {}
      })
      return { c, p }
    }
    const admin = await actor('v2_admin', 'ADMIN')
    for (const route of [
      'home',
      'goods',
      'orders',
      'category',
      'user',
      'admin',
      'feedback',
      'notice',
      'posts',
      'help',
      'address',
      'comment',
      'circles',
    ]) {
      active = 'admin/' + route
      await admin.p.goto('http://localhost:8080/' + route)
      await admin.p.waitForLoadState('networkidle')
      assert.equal(new URL(admin.p.url()).pathname, '/' + route)
      assert(await admin.p.locator('.manager-main-right').isVisible())
      assert.equal(responses.length, 0, JSON.stringify(responses))
      if (route === 'goods')
        await admin.p.screenshot({ path: path.join(out, '管理员商品页.png'), fullPage: true })
      pass(active + ' 页面和查询接口正常')
    }
    await admin.p.waitForFunction(() => {
      const avatar = document.querySelector('.manager-header-right img')
      return avatar && avatar.complete && avatar.naturalWidth > 0
    })
    pass('管理员默认头像可加载')
    await admin.c.close()
    for (const [username, label] of [
      ['v2_buyer', '买家'],
      ['v2_seller_01', '卖家'],
    ]) {
      const { c, p } = await actor(username, 'USER')
      active = label + ' 后台隔离'
      await p.goto('http://localhost:8080/goods')
      await p.waitForLoadState('networkidle')
      assert.equal(new URL(p.url()).pathname, '/front/home', label + '应返回前台')
      assert.equal(await p.locator('.manager-container').count(), 0)
      pass(active)
      await c.close()
    }
    const anon = await b.newContext(),
      p = await anon.newPage()
    active = '未登录后台隔离'
    await p.goto('http://localhost:8080/goods')
    await p.waitForURL('**/login')
    pass(active)
    await anon.close()
  } catch (e) {
    errors.push(active + ': ' + e.stack)
  } finally {
    await b.close()
    const report = { passed: errors.length === 0 && responses.length === 0, checks, errors, responses }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
