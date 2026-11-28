const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const root = path.resolve(__dirname, '../..')
const cfg = JSON.parse(fs.readFileSync(path.join(root, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = path.join(root, '测试数据/后台与前台改版验收')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const browser = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const checks = [],
    errors = []
  let current = ''
  try {
    const ctx = await browser.newContext({ viewport: { width: 1440, height: 960 } })
    const auth = await (
      await ctx.request.post('http://127.0.0.1:9090/login', {
        data: { username: 'admin', password: cfg.admin_password, role: 'ADMIN' },
      })
    ).json()
    assert.equal(auth.code, '200')
    await ctx.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), auth.data)
    const p = await ctx.newPage()
    p.on('pageerror', (e) => errors.push(current + ': ' + e.message))
    p.on('response', async (r) => {
      if (r.url().includes(':9090/') && r.request().resourceType() === 'xhr') {
        try {
          const j = await r.json()
          if (j.code && j.code !== '200')
            errors.push(current + ': ' + new URL(r.url()).pathname + ' ' + j.code)
        } catch (_) {}
      }
    })
    for (const route of [
      'home',
      'goods',
      'posts',
      'help',
      'orders',
      'category',
      'user',
      'admin',
      'feedback',
      'notice',
      'comment',
      'circles',
      'address',
      'inquiryMonitor',
      'modelMonitor',
      'operationLogs',
      'adminPerson',
      'password',
    ]) {
      current = route
      await p.goto('http://localhost:8080/' + route)
      await p.waitForLoadState('networkidle')
      assert(await p.locator('.admin-page-heading h1').count())
      assert(
        await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
        route + ' overflow'
      )
      if (['home', 'goods', 'modelMonitor'].includes(route))
        await p.screenshot({ path: path.join(out, '后台-' + route + '.png'), fullPage: true })
      checks.push(route)
    }
    current = 'goods-detail'
    await p.goto('http://localhost:8080/goods')
    await p
      .locator('.title-button')
      .filter({ hasText: /Kosdeg/i })
      .first()
      .click()
    await p.getByText('审核记录', { exact: true }).waitFor()
    await p.waitForLoadState('networkidle')
    assert(await p.getByText('商品属性', { exact: true }).count())
    await p.screenshot({ path: path.join(out, '审核详情.png'), fullPage: true })
    checks.push('审核详情与属性加载')
    current = 'order-records'
    await p.goto('http://localhost:8080/orders')
    await p.getByRole('button', { name: '查看详情', exact: true }).first().click()
    await p.getByText('支付与退款记录', { exact: true }).waitFor()
    await p.waitForLoadState('networkidle')
    assert.equal(await p.getByRole('button', { name: '删除', exact: true }).count(), 0)
    checks.push('订单详情及支付退款记录只读展示')
    current = 'category-validation'
    await p.goto('http://localhost:8080/category')
    await p.getByRole('button', { name: /新增\s*分类/ }).click()
    await p.getByRole('button', { name: '保存', exact: true }).click()
    await p.getByText('请填写分类名称', { exact: true }).waitFor()
    await p.getByRole('button', { name: '关闭', exact: true }).click()
    checks.push('基础资料空表单阻止提交')
    await p.setViewportSize({ width: 390, height: 893 })
    for (const route of ['home', 'goods', 'orders', 'feedback', 'modelMonitor', 'adminPerson', 'password']) {
      current = 'mobile-' + route
      await p.goto('http://localhost:8080/' + route)
      await p.waitForLoadState('networkidle')
      assert(await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1), current)
      await p.screenshot({ path: path.join(out, current + '.png'), fullPage: true })
      checks.push(current)
    }
    current='admin-front-view';await p.goto('http://localhost:8080/front/home');await p.waitForLoadState('networkidle');assert.equal(await p.getByRole('button',{name:'发布',exact:true}).count(),0);assert.equal(await p.locator('.site-nav').getByText('智能导购',{exact:true}).count(),0);checks.push('管理员前台浏览不展示买卖操作');
    current='admin-private-route';await p.goto('http://localhost:8080/front/guide');await p.waitForURL('**/home');assert(await p.locator('.admin-page-heading').count());checks.push('管理员进入用户专属页面返回控制台');
  } catch (e) {
    errors.push(current + ': ' + e.stack)
  } finally {
    await browser.close()
    const r = { passed: !errors.length, checks, errors }
    fs.writeFileSync(path.join(out, '后台页面结果.json'), JSON.stringify(r, null, 2))
    console.log(JSON.stringify(r, null, 2))
    process.exitCode = r.passed ? 0 : 1
  }
})()
