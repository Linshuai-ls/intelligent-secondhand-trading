// 独立测试库页面回归。依赖 Playwright 和本机 Chrome，不连接业务后端。
const fs = require('fs'),
  path = require('path'),
  http = require('http'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const ptr = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/v2测试环境.json'), 'utf8'))
const cfg = JSON.parse(fs.readFileSync(ptr.credentials_file, 'utf8'))
assert(cfg.database.startsWith('secondhand_v2_'))
const out = process.env.UI_REPORT_DIR || path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/页面截图')
fs.mkdirSync(out, { recursive: true })
const root = path.resolve(__dirname, '../vue/dist'),
  errors = [],
  checks = []
const server = http.createServer((req, res) => {
  let p = path.resolve(root, '.' + new URL(req.url, 'http://localhost').pathname)
  if (!p.startsWith(root + path.sep)) {
    res.writeHead(403).end()
    return
  }
  if (!fs.existsSync(p) || !fs.statSync(p).isFile()) p = path.join(root, 'index.html')
  res.setHeader(
    'Content-Type',
    {
      '.js': 'application/javascript',
      '.css': 'text/css',
      '.html': 'text/html',
      '.png': 'image/png',
      '.jpg': 'image/jpeg',
      '.svg': 'image/svg+xml',
    }[path.extname(p)] || 'application/octet-stream'
  )
  fs.createReadStream(p).pipe(res)
})
async function api(user, method, url, data) {
  const r = await fetch('http://127.0.0.1:9093' + url, {
    method,
    headers: { 'Content-Type': 'application/json', ...(user ? { token: user.token } : {}) },
    ...(data === undefined ? {} : { body: JSON.stringify(data) }),
  })
  const v = await r.json()
  assert.equal(v.code, '200', url + ': ' + v.msg)
  return v.data
}
async function capture(page, name) {
  console.log('CHECK', name)
  await page
    .locator('.el-message')
    .first()
    .waitFor({ state: 'hidden', timeout: 8000 })
    .catch(() => {})
  await page.waitForLoadState('networkidle')
  for (const el of await page.locator('.product-photo.el-image:visible').all()) {
    await el.scrollIntoViewIfNeeded()
    await el
      .locator('img')
      .waitFor({ state: 'visible', timeout: 3000 })
      .catch(() => {})
  }
  await page.waitForLoadState('networkidle')
  await page.evaluate(() => scrollTo(0, 0))
  await page.screenshot({ path: path.join(out, name + '.png'), fullPage: true })
  if (name === 'conditions-mobile') {
    const rect = await page.getByRole('button', { name: '确认条件并查询商品' }).boundingBox()
    assert(rect && rect.y >= 0 && rect.y + rect.height <= 844, '条件确认按钮应始终在手机视口内')
  }
  const d = await page.evaluate(() => ({ width: innerWidth, scroll: document.documentElement.scrollWidth }))
  checks.push({ name, passed: d.scroll <= d.width + 1, ...d })
}
;(async () => {
  await new Promise((r) => server.listen(8082, '127.0.0.1', r))
  const browser = await chromium.launch({
    executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  try {
    const buyer = await api(null, 'POST', '/login', {
        username: 'v2_ui_buyer',
        password: cfg.login_password,
        role: 'USER',
      }),
      seller = await api(null, 'POST', '/login', {
        username: 'v2_ui_seller',
        password: cfg.login_password,
        role: 'USER',
      })
    const admin = await api(null, 'POST', '/login', {
      username: 'v2_admin',
      password: cfg.login_password,
      role: 'ADMIN',
    })
    const template = await api(seller, 'GET', '/goods/selectById/30000')
    const title = '界面验收图书 ' + Date.now()
    await api(seller, 'POST', '/goods/add', {
      name: title,
      content: '独立页面测试图书，缺页情况待确认',
      price: 20,
      category: '图书与学习用品',
      saleStatus: '上架',
      img: template.img,
    })
    const own = await api(seller, 'GET', '/goods/selectAll')
    const gid = own.find((x) => x.name === title).id
    await api(admin, 'PUT', '/goods/update', { id: gid, status: '通过' })
    const session = await api(buyer, 'POST', '/guide/sessions', {
      text: '页面回归 ' + new Date().toISOString(),
    })
    // 测试前置通过受权业务接口恢复缺失字段，仅操作专用商品。
    const facts = await api(seller, 'GET', '/guide/goods/' + gid + '/facts')
    await api(seller, 'PUT', '/guide/goods/' + gid + '/facts', {
      version: facts.version,
      facts: { missingPages: '' },
    })
    async function context(user) {
      const c = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
      await c.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), user)
      await c.route(/http:\/\/localhost:909[01]\//, (route) =>
        route.continue({
          url: route
            .request()
            .url()
            .replace(/localhost:909[01]/, 'localhost:9093'),
        })
      )
      return c
    }
    const bc = await context(buyer),
      sc = await context(seller),
      p = await bc.newPage(),
      sp = await sc.newPage()
    for (const page of [p, sp]) page.on('pageerror', (e) => errors.push(e.message))
    await p.goto('http://127.0.0.1:8082/front/guide?session=' + session.id)
    await p.getByRole('button', { name: '编辑选购条件', exact: true }).click()
    await p.getByRole('button', { name: '确认条件并查询商品' }).waitFor()
    await p.locator('.conditions input').nth(0).fill(title)
    await p.locator('.conditions .el-form-item').filter({ hasText: '分类' }).locator('.el-select').click()
    await p.locator('.el-select-dropdown:visible').getByText('图书与学习用品', { exact: true }).click()
    await p.locator('.conditions .el-input-number input').fill('30')
    await p.getByRole('button', { name: '添加条件', exact: true }).click()
    await p.locator('.criterion .el-select').nth(0).click()
    await p.locator('.el-select-dropdown:visible').getByText('缺页情况', { exact: true }).click()
    await p.locator('.criterion .el-select').nth(2).click()
    await p.locator('.el-select-dropdown:visible').getByText('无缺页', { exact: true }).click()
    await p.locator('.criterion .el-checkbox').click()
    await p.getByRole('button', { name: '确认条件并查询商品' }).click()
    await p.locator('.candidate').waitFor()
    assert.equal(await p.locator('.candidate').count(), 1)
    checks.push({ name: '分类字段及手动条件查询', passed: true })
    await capture(p, 'guide-desktop')
    await p.getByRole('button', { name: '缺页情况 · 询问', exact: true }).click()
    await p.getByRole('button', { name: '确认发送', exact: true }).click()
    await p.getByText('询问已发送').waitFor()
    await sp.goto('http://127.0.0.1:8082/front/supplements')
    await sp.getByText('买家向我询问', { exact: true }).click()
    await sp.getByRole('button', { name: '填写答复' }).first().click()
    await sp.locator('.el-dialog:visible .el-select').click()
    await sp.locator('.el-select-dropdown:visible').getByText('无缺页', { exact: true }).click()
    await sp.getByRole('button', { name: '确认提交', exact: true }).click()
    await sp.getByText('答复已保存').waitFor()
    await capture(sp, 'seller-desktop')
    await p.getByRole('button', { name: '刷新结果', exact: true }).click()
    await p.locator('.result-tools').waitFor()
    await p.waitForFunction(() => !document.querySelector('.candidate .missing'))
    checks.push({ name: '买家询问、卖家补充、推荐更新', passed: true })
    await p.getByRole('button', { name: '推荐记录', exact: true }).click()
    await p.locator('.history-record .product-card').first().waitFor()
    checks.push({ name: '推荐依据历史记录', passed: true })
    await p.locator('.el-dialog:visible .el-dialog__headerbtn').click()
    await p.locator('.el-dialog__wrapper:visible').waitFor({ state: 'hidden' })
    assert(!(await p.locator('.results').innerText()).includes('null'))
    checks.push({ name: '类别补充字段名称正确展示', passed: true })
    await p.setViewportSize({ width: 390, height: 844 })
    await capture(p, 'guide-mobile')
    await sp.setViewportSize({ width: 390, height: 844 })
    await capture(sp, 'seller-mobile')
    // 付款页面使用独立测试订单，只核验站内流程。
    await api(buyer, 'POST', '/address/add', {
      name: '页面测试买家',
      phone: '13800000000',
      address: '独立测试地址',
    })
    const addresses = await api(buyer, 'GET', '/address/selectAll')
    await api(buyer, 'POST', '/orders/add', { goodsId: gid, addressId: addresses[addresses.length - 1].id })
    const orders = await api(buyer, 'GET', '/orders/selectPage?pageNum=1&pageSize=10')
    const order = orders.list.find((x) => x.goodsName === title && x.status === '待支付')
    assert(order)
    await p.goto('http://127.0.0.1:8082/front/orders')
    await p
      .locator('.order-card')
      .filter({ hasText: title })
      .getByRole('button', { name: '去支付', exact: true })
      .click()
    await p.getByRole('button', { name: '确认支付', exact: true }).waitFor()
    await capture(p, 'payment-mobile')
    await p.getByText('微信支付', { exact: true }).click()
    await p.getByRole('button', { name: '确认支付', exact: true }).click()
    await p.locator('.el-message-box').getByRole('button', { name: '确认支付', exact: true }).click()
    await p.getByText('订单已支付，等待卖家发货。', { exact: true }).waitFor()
    checks.push({ name: '微信支付选择、确认及结果记录', passed: true })
    await p.setViewportSize({ width: 1440, height: 1000 })
    await capture(p, 'payment-desktop')
    for (const route of ['orders', 'address', 'goods', 'goodsDetail?id=' + gid, 'home']) {
      await p.goto('http://127.0.0.1:8082/front/' + route)
      await p.waitForLoadState('networkidle')
      await capture(p, 'desktop-' + route.split('?')[0])
    }

    // 发布流程：通过表单上传主图、填写类别属性，一次保存。
    await sp.setViewportSize({ width: 1440, height: 1000 })
    await sp.goto('http://127.0.0.1:8082/front/addGoods')
    await sp
      .locator('.publish-form .el-form-item')
      .filter({ hasText: '商品名称' })
      .locator('input')
      .fill('发布验收教材 ' + Date.now())
    const publishedTitle = await sp
      .locator('.publish-form .el-form-item')
      .filter({ hasText: '商品名称' })
      .locator('input')
      .inputValue()
    await sp
      .locator('.publish-form .el-form-item')
      .filter({ hasText: '商品分类' })
      .locator('.el-select')
      .click()
    await sp.locator('.el-select-dropdown:visible').getByText('图书与学习用品', { exact: true }).click()
    await sp
      .locator('.publish-form .el-form-item')
      .filter({ hasText: '售价（元）' })
      .locator('input')
      .fill('35')
    await sp
      .locator('.publish-form .el-form-item')
      .filter({ hasText: '发货地' })
      .locator('input')
      .fill('测试校区')
    assert.equal(await sp.locator('.attribute-grid').getByText('内存（GB）', { exact: true }).count(), 0)
    await sp
      .locator('.attribute-grid .el-form-item')
      .filter({ hasText: '缺页情况' })
      .locator('.el-select')
      .click()
    await sp.locator('.el-select-dropdown:visible').getByText('无缺页', { exact: true }).click()
    const filesDir = path.join(cfg.folder, 'files')
    const photo = fs.readdirSync(filesDir).find((n) => /\.jpg$/i.test(n))
    assert(photo)
    await sp.locator('input[type=file]').first().setInputFiles(path.join(filesDir, photo))
    await sp.locator('.upload-preview').waitFor()
    await sp.locator('.w-e-text[contenteditable=true]').fill('课程教材，无缺页，按实际情况发布。')
    await capture(sp, 'publish-desktop')
    await sp.setViewportSize({ width: 390, height: 844 })
    await capture(sp, 'publish-mobile')
    await sp.getByRole('button', { name: '保存商品', exact: true }).click()
    await sp.waitForURL('**/front/goods')
    const published = (await api(seller, 'GET', '/goods/selectAll')).find((g) => g.name === publishedTitle)
    assert(published)
    const publishedFacts = await api(seller, 'GET', '/guide/goods/' + published.id + '/facts')
    assert.equal(publishedFacts.facts.missingPages.value, '无缺页')
    assert.equal(published.status, '待审核')
    checks.push({ name: '发布主图、类别属性、说明一次保存且等待审核', passed: true })
    await api(admin, 'PUT', '/goods/update', { id: published.id, status: '通过' })
    // 商品详情中实际操作收藏、联系卖家和下单。
    await p.goto('http://127.0.0.1:8082/front/goodsDetail?id=' + published.id)
    await p.getByRole('button', { name: '收藏', exact: true }).click()
    await p.getByRole('button', { name: '已收藏', exact: true }).waitFor()
    await p.goto('http://127.0.0.1:8082/front/collect')
    await p.locator('.product-card').filter({ hasText: publishedTitle }).waitFor()
    assert.equal(await p.locator('.product-card').filter({ hasText: publishedTitle }).count(), 1)
    checks.push({ name: '详情收藏与收藏卡片联动', passed: true })
    await capture(p, 'collect-desktop')
    await p.goto('http://127.0.0.1:8082/front/goodsDetail?id=' + published.id)
    await p.getByRole('button', { name: '联系卖家', exact: true }).click()
    await p.waitForURL('**/front/chat')
    checks.push({ name: '商品详情联系卖家', passed: true })
    await p.goto('http://127.0.0.1:8082/front/goodsDetail?id=' + published.id)
    await p.getByRole('button', { name: '立即下单', exact: true }).click()
    await p.locator('.address-options .el-radio').last().click()
    await p.getByRole('button', { name: '确认下单', exact: true }).click()
    await p.waitForURL('**/front/orders')
    checks.push({ name: '商品详情选择地址并下单', passed: true })
    // 新价格接口经页面筛选后返回正确商品。
    const prefix = '价格验收 ' + Date.now()
    for (const price of [20, 80, 120]) {
      const item = await api(seller, 'POST', '/goods/add', {
        name: prefix + ' ' + price,
        content: '价格筛选测试',
        price,
        category: '图书与学习用品',
        saleStatus: '上架',
        img: template.img,
      })
      await api(admin, 'PUT', '/goods/update', { id: item.id, status: '通过' })
    }
    await p.goto('http://127.0.0.1:8082/front/search')
    await p.locator('.product-filters input[aria-label="商品关键词"]').fill(prefix)
    await p.locator('.product-filters .el-input-number input').nth(0).fill('30')
    await p.locator('.product-filters .el-input-number input').nth(1).fill('100')
    await p.locator('.product-filters').getByRole('button', { name: '搜索', exact: true }).click()
    await p.waitForURL(/minPrice=30/)
    await p.waitForLoadState('networkidle')
    await p
      .locator('.product-card h3')
      .filter({ hasText: prefix + ' 80' })
      .waitFor()
    assert.equal(await p.locator('.product-card').count(), 1)
    checks.push({ name: '搜索关键词及价格范围实际筛选', passed: true })
    await capture(p, 'search-desktop')
    await p.locator('.product-filters input[aria-label="商品关键词"]').fill('无匹配商品 ' + Date.now())
    await p.locator('.product-filters').getByRole('button', { name: '搜索', exact: true }).click()
    await p.getByText('暂无符合条件的商品', { exact: true }).waitFor()
    checks.push({ name: '搜索空结果与清除筛选入口', passed: true })
    await capture(p, 'search-empty')
    // 关联询问返回原会话，而非默认打开最新会话。
    await p.goto('http://127.0.0.1:8082/front/supplements')
    await p
      .locator('.inquiry-group')
      .filter({ hasText: title })
      .getByRole('button', { name: '查看推荐', exact: true })
      .click()
    await p.waitForURL(/session=/)
    await p.waitForFunction(
      (id) => document.querySelector('.guide-page').__vue__.sessionId === id,
      session.id
    )
    checks.push({ name: '信息补充返回对应选购会话', passed: true })
    for (const width of [390, 768]) {
      await p.setViewportSize({ width, height: 900 })
      for (const route of [
        'home',
        'search?name=' + encodeURIComponent(prefix),
        'goodsDetail?id=' + published.id,
        'orders',
        'collect',
        'supplements',
        'addGoods',
      ]) {
        await p.goto('http://127.0.0.1:8082/front/' + route)
        await p.waitForLoadState('networkidle')
        await capture(p, width + '-' + route.split('?')[0])
      }
    }
    await p.setViewportSize({ width: 390, height: 844 })
    await p.goto('http://127.0.0.1:8082/front/guide?session=' + session.id)
    await p.getByRole('button', { name: '编辑选购条件', exact: true }).click()
    await capture(p, 'conditions-mobile')
    await p.locator('.el-dialog:visible .el-dialog__headerbtn').click()

    fs.writeFileSync(
      path.join(out, 'quota-session.json'),
      JSON.stringify({ session_id: session.id, buyer_id: buyer.id })
    )
    process.env.UI_QUOTA_FIXTURE = path.join(out, 'quota-session.json')
    const fixture = require('child_process').spawnSync(
      process.env.PYTHON_EXECUTABLE || 'python',
      [path.join(__dirname, 'v2_ui_quota_fixture.py')],
      { encoding: 'utf8' }
    )
    assert.equal(fixture.status, 0, fixture.stderr)
    await p.goto('http://127.0.0.1:8082/front/guide?session=' + session.id)
    await p.getByText('剩余 0 次', { exact: true }).waitFor()
    await p.locator('.conversation textarea').fill('预算改为20元')
    assert(await p.getByRole('button', { name: '整理需求', exact: true }).isDisabled())
    const denied = await (
      await fetch('http://127.0.0.1:9093/guide/sessions/' + session.id + '/draft', {
        method: 'POST',
        headers: { token: buyer.token, 'Content-Type': 'application/json' },
        body: JSON.stringify({ text: '预算改为20元' }),
      })
    ).json()
    assert.equal(denied.code, '429')
    await p.getByRole('button', { name: '编辑选购条件', exact: true }).click()
    await p.locator('.conditions .el-input-number input').fill('20')
    await p.getByRole('button', { name: '确认条件并查询商品' }).click()
    await p.waitForFunction(() => document.querySelector('.guide-page').__vue__.version === 2)
    assert.equal((await api(buyer, 'GET', '/guide/sessions/' + session.id)).demand.maxPrice, 20)
    checks.push({ name: '额度用尽按钮禁用、接口429、仍可手动确认', passed: true })
    await p.setViewportSize({ width: 390, height: 844 })
    await capture(p, 'quota-mobile')
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    await new Promise((r) => server.close(r))
    const report = {
      checks,
      errors,
      passed: errors.length === 0 && checks.every((x) => x.passed),
      scope: 'Chrome自动页面操作；1440桌面、390手机及768平板，独立测试库，不代替真人试用',
    }
    fs.writeFileSync(path.join(out, '../页面验收.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
