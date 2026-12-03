// 登录用现有本机账号；注册、重复注册及注册账号登录仅访问独立测试库。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert'),
  crypto = require('crypto')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..'),
  cfg = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/登录注册改版验收')
fs.mkdirSync(out, { recursive: true })
const checks = [],
  errors = []
const pass = (name) => {
  checks.push({ name, passed: true })
  console.log('PASS', name)
}
async function shot(page, name) {
  await page.waitForLoadState('networkidle')
  await page.screenshot({ path: path.join(out, name + '.png'), fullPage: true })
  const size = await page.evaluate(() => ({
    width: innerWidth,
    scroll: document.documentElement.scrollWidth,
  }))
  assert(size.scroll <= size.width + 1, name + '不应横向溢出')
  pass(name)
}
;(async () => {
  const browser = await chromium.launch({
    executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  try {
    const c = await browser.newContext({ viewport: { width: 1440, height: 900 } }),
      p = await c.newPage()
    p.on('pageerror', (e) => errors.push(e.message))
    let loginCalls = 0
    p.on('request', (r) => {
      if (r.url().endsWith('/login') && r.method() === 'POST') loginCalls++
    })
    await p.goto('http://localhost:8080/login')
    await p.getByRole('heading', { name: '登录', exact: true }).waitFor()
    assert(await p.locator('input.el-radio-button__orig-radio[value=USER]').isChecked())
    pass('默认用户身份')
    await p.waitForFunction(
      () =>
        document.querySelector('.auth-illustration').complete &&
        document.querySelector('.auth-illustration').naturalWidth > 0
    )
    pass('商品场景照片正常加载')
    await shot(p, '登录-桌面')
    await p.getByRole('button', { name: '登录', exact: true }).click()
    await p.getByText('输入账号', { exact: true }).waitFor()
    assert.equal(loginCalls, 0)
    pass('空表单不发起登录请求')
    await p.locator('#login-username').fill('unknown_ui_account')
    await p.locator('#login-password').fill('ExamplePasswordOnly')
    assert.equal(await p.locator('#login-password').getAttribute('type'), 'password')
    await p.getByRole('button', { name: '显示密码', exact: true }).click()
    assert.equal(await p.locator('#login-password').getAttribute('type'), 'text')
    await p.getByRole('button', { name: '隐藏密码', exact: true }).click()
    assert.equal(await p.locator('#login-password').getAttribute('type'), 'password')
    pass('密码显示及隐藏')
    await p.locator('#login-password').press('Enter')
    await p.locator('.auth-error').waitFor()
    assert.equal(loginCalls, 1)
    assert.equal(await p.locator('#login-username').inputValue(), 'unknown_ui_account')
    assert(await p.getByRole('button', { name: '登录', exact: true }).isEnabled())
    pass('回车登录及错误账号行内反馈')
    for (const [width, height] of [
      [390, 844],
      [320, 568],
      [768, 900],
    ]) {
      await p.setViewportSize({ width, height })
      await p.goto('http://localhost:8080/login')
      await shot(p, '登录-' + width)
      await p.getByRole('link', { name: '注册', exact: true }).click()
      await p.getByRole('heading', { name: '创建账号', exact: true }).waitFor()
      await shot(p, '注册-' + width)
      await p.getByRole('link', { name: '登录', exact: true }).click()
      await p.waitForURL('**/login')
    }
    await p.setViewportSize({ width: 1440, height: 900 })
    await p.goto('http://localhost:8080/register')
    await shot(p, '注册-桌面')
    let registerCalls = 0
    p.on('request', (r) => {
      if (r.url().endsWith('/register') && r.method() === 'POST') registerCalls++
    })
    await p.locator('#register-username').fill('validation_only')
    await p.locator('#register-password').fill('ExampleA')
    await p.locator('#register-confirm').fill('ExampleB')
    await p.getByRole('button', { name: '注册', exact: true }).click()
    await p.getByText('两次输入的密码不一致', { exact: true }).waitFor()
    assert.equal(registerCalls, 0)
    await p.locator('#register-password').fill('ExampleB')
    await p.locator('#register-password').blur()
    await p.waitForFunction(
      () =>
        ![...document.querySelectorAll('.el-form-item__error')].some((el) =>
          el.textContent.includes('不一致')
        )
    )
    pass('确认密码校验及修改后重新核对')
    await c.close()
    for (const actor of [
      { name: 'buyer', role: 'USER', password: cfg.buyer_password, url: '/front/home' },
      { name: 'seller', role: 'USER', password: cfg.seller_password, url: '/front/home' },
      { name: 'admin', role: 'ADMIN', password: cfg.admin_password, url: '/home' },
    ]) {
      const ctx = await browser.newContext(),
        page = await ctx.newPage()
      page.on('pageerror', (e) => errors.push(e.message))
      await page.goto('http://localhost:8080/login')
      await page.locator('#login-username').fill(actor.name)
      await page.locator('#login-password').fill(actor.password)
      if (actor.role === 'ADMIN') await page.getByText('管理员', { exact: true }).click()
      await page.locator('#login-password').press('Enter')
      await page.waitForURL('**' + actor.url)
      const role = await page.evaluate((role) => JSON.parse(localStorage.getItem(role === 'ADMIN' ? 'xm-user-admin' : 'xm-user-front')).role, actor.role)
      assert.equal(role, actor.role)
      pass(actor.name + '真实账号登录及身份跳转')
      await ctx.close()
    }
    const test = await browser.newContext()
    await test.route(/http:\/\/localhost:9090\//, (r) =>
      r.continue({ url: r.request().url().replace('localhost:9090', 'localhost:9091') })
    )
    const tp = await test.newPage()
    tp.on('pageerror', (e) => errors.push(e.message))
    const username = 'auth_ui_' + Date.now(),
      password = 'Ui-' + crypto.randomBytes(12).toString('hex')
    await tp.goto('http://localhost:8080/register')
    await tp.locator('#register-username').fill(username)
    await tp.locator('#register-password').fill(password)
    await tp.locator('#register-confirm').fill(password)
    await tp.locator('#register-confirm').press('Enter')
    await tp.waitForURL('**/login')
    pass('独立库真实注册并返回登录')
    await tp.locator('#login-username').fill(username)
    await tp.locator('#login-password').fill(password)
    await tp.getByRole('button', { name: '登录', exact: true }).click()
    await tp.waitForURL('**/front/home')
    assert.equal(await tp.evaluate(() => JSON.parse(localStorage.getItem('xm-user-front')).role), 'USER')
    pass('新注册账号可登录且仅为普通用户')
    await tp.goto('http://localhost:8080/register')
    await tp.locator('#register-username').fill(username)
    await tp.locator('#register-password').fill(password)
    await tp.locator('#register-confirm').fill(password)
    await tp.getByRole('button', { name: '注册', exact: true }).click()
    await tp.locator('.auth-error').waitFor()
    pass('重复账号注册反馈')
    await test.close()
    const failure = await browser.newContext()
    let pending
    let failureCalls = 0
    await failure.route('**/login', async (route) => {
      if (route.request().method() !== 'POST') return route.continue()
      failureCalls++
      await new Promise((r) => {
        pending = r
      })
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: '500', msg: '服务暂时不可用' }),
      })
    })
    const fp = await failure.newPage()
    await fp.goto('http://localhost:8080/login')
    await fp.locator('#login-username').fill('loading_check')
    await fp.locator('#login-password').fill('NotARealCredential')
    await fp.getByRole('button', { name: '登录', exact: true }).click()
    await fp.locator('.auth-submit.is-loading').waitFor()
    assert(await fp.locator('#login-username').isDisabled())
    await fp.locator('form').evaluate((form) => {
      form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
      form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    })
    assert.equal(failureCalls, 1)
    pending()
    await fp.locator('.auth-error').waitFor()
    assert(await fp.getByRole('button', { name: '登录', exact: true }).isEnabled())
    pass('加载时阻止重复提交、失败后可重试')
    await failure.close()
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    const report = {
      checks,
      errors,
      passed: errors.length === 0,
      scope: '真实本机买家/卖家/管理员登录；注册只访问独立库；390/320/768及1440布局；不保存密码或令牌',
    }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify({ passed: report.passed, checks: checks.length, errors }, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
