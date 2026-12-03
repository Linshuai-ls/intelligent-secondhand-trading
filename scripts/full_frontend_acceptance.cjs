const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const root = path.resolve(__dirname, '../..')
const cfg = JSON.parse(fs.readFileSync(path.join(root, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = path.join(root, '测试数据/后台与前台改版验收/前台')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const browser = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const checks = [],
    errors = []
  let current = '',
    expectedError = false
  try {
    const ctx = await browser.newContext({ viewport: { width: 1440, height: 960 } })
    const login = await (
      await ctx.request.post('http://127.0.0.1:9090/login', {
        data: { username: 'buyer', password: cfg.buyer_password, role: 'USER' },
      })
    ).json()
    assert.equal(login.code, '200')
    await ctx.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), login.data)
    const p = await ctx.newPage()
    p.on('pageerror', (e) => errors.push(current + ': ' + e.message))
    p.on('response', async (r) => {
      if (r.url().includes(':9090/') && r.request().resourceType() === 'xhr' && !expectedError) {
        try {
          const j = await r.json()
          if (j.code && j.code !== '200')
            errors.push(current + ': ' + new URL(r.url()).pathname + ' ' + j.code)
        } catch (_) {}
      }
    })
    const routes = [
      'home',
      'search?name=笔记本',
      'guide',
      'supplements',
      'person',
      'goods',
      'addGoods',
      'address',
      'orders',
      'collect',
      'help',
      'posts',
      'userPosts',
      'userHelp',
      'userFeedback',
      'feedback',
      'notice',
      'chat',
      'goodsDetail?id=173',
      'postsDetail?id=19',
      'payment?id=3',
    ]
    for (const width of [1440, 768, 390, 320]) {
      await p.setViewportSize({ width, height: 960 })
      for (const route of routes) {
        current = route + '-' + width
        await p.goto('http://localhost:8080/front/' + route)
        await p.waitForLoadState('networkidle')
        assert.equal(await p.locator('.route-content').count(), 1)
        assert(
          await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
          current + '横向溢出'
        )
        if (
          ['person', 'address', 'chat', 'userHelp', 'guide'].includes(route) &&
          (width === 1440 || width === 390)
        )
          await p.screenshot({ path: path.join(out, current.replace('?', '-') + '.png'), fullPage: true })
        checks.push(current)
      }
    }
    current = 'address-required'
    await p.goto('http://localhost:8080/front/address')
    await p.getByRole('button', { name: /新增\s*地址/ }).click()
    await p.getByRole('button', { name: '保存地址', exact: true }).click()
    await p.getByText('请填写收货人', { exact: true }).waitFor()
    await p.getByText('请填写详细地址', { exact: true }).waitFor()
    await p.getByRole('button', { name: '取消', exact: true }).click()
    checks.push(current)
    current = 'publish-post-validation'
    await p.goto('http://localhost:8080/front/posts')
    await p.getByRole('button', { name: '发布帖子', exact: true }).click()
    await p.locator('.content-editor [contenteditable="true"]').waitFor()
    await p.getByRole('button', { name: '提交审核', exact: true }).click()
    await p.getByText('请填写标题和内容', { exact: true }).waitFor()
    assert(await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
    await p.getByRole('button', { name: '取消', exact: true }).click()
    checks.push(current)
    current = 'wanted-required'
    await p.goto('http://localhost:8080/front/help')
    await p.getByRole('button', { name: '发布求购', exact: true }).click()
    await p.getByRole('button', { name: '提交审核', exact: true }).click()
    await p.getByText('请填写标题和内容', { exact: true }).waitFor()
    await p.getByRole('button', { name: '取消', exact: true }).click()
    checks.push(current)
    current = 'feedback-required'
    await p.goto('http://localhost:8080/front/feedback')
    await p.getByRole('button', { name: '提交反馈', exact: true }).click()
    await p.getByText('请填写主题', { exact: true }).waitFor()
    await p.getByText('请填写问题描述', { exact: true }).waitFor()
    checks.push(current)
    current = 'profile-password-validation'
    await p.goto('http://localhost:8080/front/person')
    await p.getByRole('button', { name: '修改密码', exact: true }).click()
    await p.getByRole('button', { name: '确认修改', exact: true }).click()
    await p.getByText('请填写原密码，新密码至少8位', { exact: true }).waitFor()
    const stored = await p.evaluate(() => JSON.parse(localStorage.getItem('xm-user-front')))
    assert(!stored.password && !stored.newPassword)
    await p.getByRole('button', { name: '取消', exact: true }).click()
    checks.push(current)
    current = 'address-retry'
    expectedError = true
    let first = true
    await p.route(/\/address\/selectPage/, (r) => {
      if (first) {
        first = false
        return r.fulfill({ json: { code: '500', msg: '服务暂时不可用' } })
      }
      return r.continue()
    })
    await p.goto('http://localhost:8080/front/address')
    await p.getByText('地址加载失败', { exact: true }).waitFor()
    await p.getByRole('button', { name: '重试', exact: true }).click()
    await p.locator('.address-card').first().waitFor()
    expectedError = false
    checks.push(current)
    current = 'reaction-submit-once'
    let reactionCalls = 0
    await p.route(/\/collect\/add$/, async (r) => {
      reactionCalls++
      await r.fulfill({ json: { code: '200' } })
    })
    await p.route(/\/goods\/selectById\/173$/, async (r) => {
      const response = await r.fetch()
      const body = await response.json()
      body.data.userCollect = reactionCalls > 0
      await r.fulfill({ response, json: body })
    })
    await p.goto('http://localhost:8080/front/goodsDetail?id=173')
    await p.getByRole('button', { name: '收藏', exact: true }).waitFor()
    await p.getByRole('button', { name: '收藏', exact: true }).evaluate((el) => {
      el.click()
      el.click()
    })
    await p.getByRole('button', { name: '已收藏', exact: true }).waitFor()
    assert.equal(reactionCalls, 1)
    checks.push(current)
  } catch (e) {
    errors.push(current + ': ' + e.stack)
  } finally {
    await browser.close()
    const result = {
      passed: !errors.length,
      checks,
      errors,
      note: '不提交表单、不发送聊天、不调用模型、不下单；打开内容会正常更新浏览数，打开会话会标记已读。',
    }
    fs.writeFileSync(path.join(out, '页面结果.json'), JSON.stringify(result, null, 2))
    console.log(JSON.stringify({ passed: result.passed, checks: checks.length, errors }, null, 2))
    process.exitCode = result.passed ? 0 : 1
  }
})()
