// 对本机预览验证用户反馈；仅创建一个可归档的导购会话，不下单或改变商品。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert'),
  crypto = require('crypto')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..'),
  cfg = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/用户问题修复验收')
fs.mkdirSync(out, { recursive: true })
const checks = [],
  errors = [],
  sessions = []
async function api(user, method, url, data) {
  const r = await fetch('http://127.0.0.1:9090' + url, {
    method,
    headers: { 'Content-Type': 'application/json', ...(user ? { token: user.token } : {}) },
    ...(data === undefined ? {} : { body: JSON.stringify(data) }),
  })
  const body = await r.json()
  assert.equal(body.code, '200', body.msg)
  return body.data
}
function pass(name) {
  checks.push({ name, passed: true })
  console.log('PASS', name)
}
;(async () => {
  const browser = await chromium.launch({
    executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  try {
    const buyer = await api(null, 'POST', '/login', {
      username: 'buyer',
      password: cfg.buyer_password,
      role: 'USER',
    })
    const cats = await api(buyer, 'GET', '/category/selectAll')
    assert.equal(cats.length, 10)
    assert(cats.every((c) => !['篮球', '足球', '图书', '手机', '耳机音箱'].includes(c.name)))
    pass('分类统一为10个商品大类')
    const goods = await api(buyer, 'GET', '/goods/selectFrontPage?pageNum=1&pageSize=100')
    assert(goods.total >= 50)
    assert.equal(new Set(goods.list.map((g) => g.category)).size, 10)
    const book = goods.list.find((g) => g.category === '图书与学习用品' && Number(g.price) <= 100)
    assert(book)
    const hashes = new Set()
    for (const g of goods.list) {
      assert(g.img)
      const r = await fetch(g.img)
      assert.equal(r.status, 200)
      assert(r.headers.get('content-type').startsWith('image/'))
      const bytes = Buffer.from(await r.arrayBuffer())
      assert(bytes.length > 200)
      hashes.add(crypto.createHash('sha256').update(bytes).digest('hex'))
    }
    assert(hashes.size >= 50)
    pass('至少50件在售商品、10类、图片均可访问且内容不同')
    const history = await api(buyer, 'GET', '/guide/sessions')
    assert(!history.some((s) => /验收|接口测试|接入检查/.test(s.title)))
    pass('测试会话不出现在用户历史需求中')
    const c = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
    await c.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), buyer)
    const p = await c.newPage()
    p.on('pageerror', (e) => errors.push(e.message))
    p.on('response', async (r) => {
      if (r.request().method() === 'POST' && r.url() === 'http://localhost:9090/guide/sessions') {
        try {
          sessions.push((await r.json()).data.id)
          const ledger = path.join(out, '待归档会话.json')
          const ids = fs.existsSync(ledger) ? JSON.parse(fs.readFileSync(ledger, 'utf8')) : []
          fs.writeFileSync(ledger, JSON.stringify([...new Set([...ids, ...sessions])]))
        } catch (e) {}
      }
    })
    await p.goto('http://localhost:8080/front/guide')
    await p.getByRole('button', { name: '编辑选购条件', exact: true }).waitFor()
    assert.equal(await p.locator('.bubble').count(), 0)
    assert.equal(await p.locator('.condition-tags').count(), 0)
    assert.equal(await p.locator('.candidate').count(), 0)
    assert.equal(sessions.length, 0)
    pass('进入导购默认空白且不自动创建会话')
    await p.locator('.conversation textarea').fill('软件工程、价格低于100')
    await p.getByRole('button', { name: '整理需求', exact: true }).click()
    await p.getByRole('button', { name: '确认条件并查询商品', exact: true }).waitFor({ timeout: 30000 })
    const d = await p.evaluate(() => document.querySelector('.guide-page').__vue__.demand)
    assert.equal(d.maxPrice, 100)
    assert(['', '图书与学习用品'].includes(d.category))
    assert(d.keyword.includes('软件工程'))
    assert.equal(d.criteria.length, 0)
    pass('用户原句真实DeepSeek整理成功且未带入光盘等旧条件')
    await p.locator('.conditions input').first().fill(book.name)
    await p.getByRole('button', { name: '确认条件并查询商品', exact: true }).click()
    await p.locator('.candidate').filter({ hasText: book.name }).waitFor()
    await p.getByRole('button', { name: '推荐记录', exact: true }).click()
    await p.locator('.history-record .product-card').waitFor()
    const content = await p.locator('.history-record').innerText()
    assert(
      content.includes(book.name) &&
        content.includes(Number(book.price).toFixed(2)) &&
        content.includes('推荐依据')
    )
    assert(!content.includes('需求版本'))
    await p.locator('.history-record img').first().waitFor()
    await p.waitForFunction(() => !document.querySelector('.dialog-fade-enter-active'))
    await p
      .locator('.el-message')
      .first()
      .waitFor({ state: 'hidden', timeout: 8000 })
      .catch(() => {})
    await p.screenshot({ path: path.join(out, '推荐记录.png'), fullPage: true })
    pass('推荐记录直接展示商品、当时价格与依据')
    await p.locator('.el-dialog:visible .el-dialog__headerbtn').click()
    await p.getByRole('button', { name: '新建需求', exact: true }).click()
    assert.equal(await p.locator('.candidate').count(), 0)
    assert.equal(await p.locator('.bubble').count(), 0)
    assert.equal(await p.locator('.condition-tags').count(), 0)
    pass('新建需求清空旧条件与推荐')
    // 本地故障响应只验证页面处理，不调用供应商。
    await c.route(/\/guide\/sessions\/[^/]+\/draft$/, (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: '502', msg: '需求整理暂时不可用，请稍后重试或手动编辑条件' }),
      })
    )
    await p.locator('.conversation textarea').fill('预算100元买教材')
    await p.getByRole('button', { name: '整理需求', exact: true }).click()
    await p.locator('.draft-error').waitFor()
    assert.equal(await p.locator('.conversation textarea').inputValue(), '预算100元买教材')
    assert.equal(await p.locator('.candidate').count(), 0)
    pass('整理失败显示行内提示并保留输入')
    await p.goto('http://localhost:8080/front/chat')
    await p.locator('.site-header .user-avatar').waitFor()
    if (await p.locator('.chat-group').count()) {
      await p.locator('.chat-group').first().click()
      await p.waitForLoadState('networkidle')
    }
    const avatars = p.locator('img.user-avatar')
    assert((await avatars.count()) >= 2)
    for (const img of await avatars.all()) {
      assert(await img.evaluate((el) => el.complete && el.naturalWidth > 0))
    }
    await p.screenshot({ path: path.join(out, '默认头像.png'), fullPage: true })
    pass('聊天列表、消息及导航头像有可加载的默认图')
    const invalid = await browser.newContext()
    await invalid.addInitScript(
      (u) =>
        localStorage.setItem(
          'xm-user',
          JSON.stringify({ ...u, avatar: 'http://localhost:8080/missing-avatar.png' })
        ),
      buyer
    )
    const ip = await invalid.newPage()
    await ip.goto('http://localhost:8080/front/home')
    await ip.locator('.site-header .user-avatar').waitFor()
    await ip.waitForFunction(
      () =>
        document.querySelector('.site-header .user-avatar').complete &&
        document.querySelector('.site-header .user-avatar').naturalWidth > 0 &&
        !document.querySelector('.site-header .user-avatar').src.includes('missing-avatar')
    )
    pass('头像加载失败回退默认图')
    await invalid.close()
    await p.goto('http://localhost:8080/front/home')
    await p.waitForLoadState('networkidle')
    for (const img of await p.locator('.product-photo').all()) {
      await img.scrollIntoViewIfNeeded()
      await img.locator('img').waitFor()
    }
    await p.evaluate(() => scrollTo(0, 0))
    await p.screenshot({ path: path.join(out, '首页商品.png'), fullPage: true })
    pass('首页商品图片实际加载')
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    const report = {
      checks,
      errors,
      created_session_ids: sessions,
      passed: errors.length === 0,
      scope: '本机预览、一个真实模型需求请求及一个本地故障响应；不发起交易',
    }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify({ passed: report.passed, checks: checks.length, errors }, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
