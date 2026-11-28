// 商品和配置只读自本机；会话、匹配与更新响应使用浏览器测试夹具，不写业务库或调用模型。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const cfg = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out =
  process.env.GUIDE_QA_OUT || path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/导购分页验收')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const browser = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const checks = [],
    errors = []
  const pass = (name) => {
    checks.push({ name, passed: true })
    console.log('PASS', name)
  }
  try {
    const c = await browser.newContext({ viewport: { width: 1012, height: 893 }, reducedMotion: 'reduce' })
    const user = await (
      await c.request.post('http://127.0.0.1:9090/login', {
        data: { username: 'buyer', password: cfg.buyer_password, role: 'USER' },
      })
    ).json()
    assert.equal(user.code, '200')
    const listing = await (
      await c.request.get(
        'http://127.0.0.1:9090/goods/selectFrontPage?name=' +
          encodeURIComponent('笔记本') +
          '&maxPrice=2500&pageSize=100',
        { headers: { token: user.data.token } }
      )
    ).json()
    assert.equal(listing.code, '200')
    assert(listing.data.list.length >= 6)
    const goods = listing.data.list.slice(0, 6)
    await c.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), user.data)
    const state = {
      id: 'pagination-fixture',
      version: 1,
      demand: { keyword: '笔记本', category: '电脑与配件', maxPrice: 2500, criteria: [] },
      messages: [
        { role: 'user', content: '我想买笔记本，预算不超过2500元。' },
        { role: 'assistant', content: '选购条件已确认。' },
      ],
      modelBudget: { DRAFT: { used: 1, remaining: 9, limit: 10 } },
    }
    let count = 6,
      total = 6,
      guideCalls = 0
    const candidates = () =>
      Array.from({ length: count }, (_, i) => ({
        product: { ...goods[i % 6], id: goods[i % 6].id + Math.floor(i / 6) * 10000, version: 1 },
        reasons: ['售价在预算内'],
        missingFields: [],
        score: 1,
      }))
    await c.route(/\/guide\/sessions(?:\/.*)?$/, async (r) => {
      const endpoint = new URL(r.request().url()).pathname
      guideCalls++
      let data
      if (endpoint === '/guide/sessions')
        data = [{ id: state.id, title: '笔记本 · 预算2500元', version: state.version }]
      else if (endpoint.endsWith('/recommend') || endpoint.endsWith('/confirm')) {
        if (endpoint.endsWith('/confirm')) {
          state.demand = r.request().postDataJSON().demand
          state.version++
        }
        data = {
          candidates: candidates(),
          total,
          version: state.version,
          checkedAt: '2026-11-28 16:00:00',
          changed: true,
          changes: [],
        }
      } else if (endpoint.endsWith('/update-status')) data = { pending: false, version: state.version }
      else data = state
      return r.fulfill({ json: { code: '200', data } })
    })
    const p = await c.newPage()
    p.on('pageerror', (e) => errors.push(e.message))
    const cards = p.locator('.candidate-grid > .candidate')
    async function capture(name) {
      await p.waitForLoadState('networkidle')
      await p
        .locator('.el-message')
        .first()
        .waitFor({ state: 'hidden', timeout: 5000 })
        .catch(() => {})
      for (const image of await p.locator('.candidate-grid .product-photo img').all())
        await image.waitFor({ state: 'visible' })
      assert(
        await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
        name + '不应横向溢出'
      )
      await p.screenshot({ path: path.join(out, name + '.png'), fullPage: true })
    }
    await p.goto('http://localhost:8080/front/guide?session=' + state.id)
    await cards.nth(3).waitFor()
    assert.equal(await cards.count(), 4)
    const a = await cards.nth(0).boundingBox(),
      b = await cards.nth(1).boundingBox()
    assert(Math.abs(a.y - b.y) < 2 && b.x > a.x)
    pass('1012宽窗口每页4件，双列两行')
    const left = await p.locator('.conversation').boundingBox()
    const right = await p.locator('.results').boundingBox()
    assert(Math.abs(left.y + left.height - right.y - right.height) < 2)
    assert(left.y + left.height <= 893)
    const list = p.locator('.candidate-scroll')
    await p.locator('.results .el-loading-mask').waitFor({ state: 'hidden' })
    assert(await list.evaluate((el) => el.scrollHeight > el.clientHeight))
    const pageScroll = await p.evaluate(() => scrollY)
    const listBox = await list.boundingBox()
    await p.mouse.move(listBox.x + listBox.width / 2, listBox.y + Math.min(listBox.height / 2, 80))
    await p.mouse.wheel(0, 500)
    await p.waitForFunction(() => document.querySelector('.candidate-scroll').scrollTop > 0)
    assert.equal(await p.evaluate(() => scrollY), pageScroll)
    const pager = await p.locator('.candidate-pagination').boundingBox()
    assert(pager.y + pager.height <= 893)
    await list.evaluate((el) => {
      el.scrollTop = 0
    })
    pass('左右等高且在视口内，商品独立滚动，分页保持可见')
    await p.locator('.conversation textarea').fill('保留这段尚未发送的需求')
    const before = guideCalls,
      tags = await p.locator('.condition-tags').innerText(),
      messages = await p.locator('.messages').innerText()
    await capture('桌面第一页')
    await p.locator('.candidate-pagination .btn-next').click()
    await p.waitForFunction(() => document.querySelectorAll('.candidate-grid > .candidate').length === 2)
    assert((await cards.first().innerText()).includes(goods[4].name))
    assert.equal(await p.locator('.conversation textarea').inputValue(), '保留这段尚未发送的需求')
    assert.equal(await p.locator('.condition-tags').innerText(), tags)
    assert.equal(await p.locator('.messages').innerText(), messages)
    assert.equal(guideCalls, before)
    assert.equal(await list.evaluate((el) => el.scrollTop), 0)
    assert(
      await p
        .locator('.candidate-heading')
        .evaluate((el) => el.getBoundingClientRect().top >= 0 && el.getBoundingClientRect().top < innerHeight)
    )
    pass('第二页2件，翻页保留输入、对话、条件且不请求接口')
    await capture('桌面第二页')
    await p.getByRole('button', { name: '编辑选购条件', exact: true }).click()
    await p.locator('.conditions .el-input-number input').fill('2000')
    await p.getByRole('button', { name: '确认条件并查询商品', exact: true }).click()
    await cards.nth(3).waitFor()
    assert.equal(await p.locator('.candidate-pagination .el-pager .active').innerText(), '1')
    pass('条件确认重新匹配后回到第一页')
    await p.locator('.candidate-pagination .btn-next').click()
    await p.getByRole('button', { name: '刷新结果', exact: true }).click()
    await cards.nth(3).waitFor()
    assert.equal(await p.locator('.candidate-pagination .el-pager .active').innerText(), '1')
    pass('商品信息重新匹配后重置页码')
    for (const width of [1440, 768, 390, 320]) {
      await p.setViewportSize({ width, height: 893 })
      await p.evaluate(() => scrollTo(0, 0))
      await capture('第一页-' + width)
    }
    pass('1440桌面、768平板、390与320手机没有横向溢出')
    await p.setViewportSize({ width: 1012, height: 600 })
    await p.evaluate(() => {
      const vm = document.querySelector('.guide-page').__vue__
      vm.messages = Array.from({ length: 20 }, (_, i) => ({
        role: i % 2 ? 'assistant' : 'user',
        content: '多轮对话内容测试',
      }))
      scrollTo(0, 400)
    })
    const input = await p.locator('.conversation textarea').boundingBox()
    assert(input.y >= 0 && input.y + input.height <= 600)
    const heights = await p
      .locator('.conversation .messages')
      .evaluate((el) => ({ scroll: el.scrollHeight, client: el.clientHeight }))
    assert(heights.scroll > heights.client)
    pass('短屏滚动时输入框可见，多轮消息在区域内滚动')
    await capture('短屏滚动')
    await p.setViewportSize({ width: 1012, height: 893 })
    count = total = 4
    await p.getByRole('button', { name: '刷新结果', exact: true }).click()
    await p.waitForFunction(() => {
      const vm = document.querySelector('.guide-page').__vue__
      return vm.candidates.length === 4 && !vm.refreshing
    })
    assert.equal(await cards.count(), 4)
    assert.equal(await p.locator('.candidate-pagination').count(), 0)
    pass('不超过4件时隐藏分页')
    count = total = 0
    await p.getByRole('button', { name: '刷新结果', exact: true }).click()
    await p.waitForFunction(() => {
      const vm = document.querySelector('.guide-page').__vue__
      return vm.candidates.length === 0 && !vm.refreshing
    })
    assert.equal(await cards.count(), 0)
    assert.equal(await p.locator('.candidate-pagination').count(), 0)
    pass('空结果显示空状态，不残留分页')
    count = 50
    total = 150
    await p.getByRole('button', { name: '刷新结果', exact: true }).click()
    await p.waitForFunction(() => {
      const vm = document.querySelector('.guide-page').__vue__
      return vm.candidates.length === 50 && !vm.refreshing
    })
    await cards.nth(3).waitFor()
    assert((await p.locator('.result-tools').innerText()).includes('展示前50件'))
    await p.locator('.candidate-pagination .el-pager .number').filter({ hasText: /^13$/ }).click()
    await p.waitForFunction(() => document.querySelectorAll('.candidate-grid > .candidate').length === 2)
    assert((await p.locator('.candidate-pagination').innerText()).includes('第49–50件，共50件'))
    pass('50件候选末页正确，匹配总数与展示范围分别说明')
    await p.getByRole('button', { name: '新建需求', exact: true }).click()
    assert.equal(await cards.count(), 0)
    assert.equal(await p.locator('.candidate-pagination').count(), 0)
    pass('新建需求清空商品和分页')
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    const report = {
      passed: errors.length === 0,
      checks,
      errors,
      scope: '真实商品只读；会话响应由浏览器夹具提供；不写业务库，不调用模型',
    }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
