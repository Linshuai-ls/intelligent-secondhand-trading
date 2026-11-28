// 本机展示库只读检查；不调用模型、不创建商品或选购会话。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const cfg = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/交易界面风格验收/展示库截图')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const browser = await chromium.launch({
    executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const checks = [],
    errors = []
  const pass = (name) => checks.push({ name, passed: true })
  try {
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
    const p = await context.newPage()
    p.on('pageerror', (e) => errors.push(e.message))
    const response = await context.request.post('http://localhost:9090/login', {
      data: { username: 'buyer', password: cfg.buyer_password, role: 'USER' },
    })
    const user = await response.json()
    assert.equal(user.code, '200')
    await context.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), user.data)
    async function capture(name) {
      await p.waitForLoadState('networkidle')
      for (const image of await p.locator('.product-photo.el-image:visible').all()) {
        await image.scrollIntoViewIfNeeded()
        await image.locator('img').waitFor({ state: 'visible' })
      }
      await p.waitForLoadState('networkidle')
      await p.evaluate(() => scrollTo(0, 0))
      assert(
        await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
        name + '横向溢出'
      )
      await p.screenshot({ path: path.join(out, name + '.png'), fullPage: true })
      pass(name)
    }
    await p.goto('http://localhost:8080/front/home')
    await p.locator('.product-card').first().waitFor()
    await capture('首页-桌面')
    assert(
      await p
        .locator('.product-card')
        .first()
        .evaluate((el) => el.getBoundingClientRect().y < 600),
      '首屏应看见商品'
    )
    pass('桌面首屏显示商品')
    assert(
      await p
        .locator('.product-photo img')
        .evaluateAll((imgs) => imgs.length > 0 && imgs.every((img) => img.complete && img.naturalWidth > 0))
    )
    pass('商品图片正常加载')
    const name = (await p.locator('.product-card h3').first().innerText()).trim()
    await p.getByRole('searchbox', { name: '搜索闲置商品', exact: true }).fill(name)
    await p.getByRole('searchbox', { name: '搜索闲置商品', exact: true }).press('Enter')
    await p.waitForURL('**/front/search?**')
    await p.locator('.product-card').first().waitFor()
    await p.waitForLoadState('networkidle')
    assert.equal(new URL(p.url()).searchParams.get('name'), name)
    assert.equal(await p.locator('.product-filters input').first().inputValue(), name)
    assert((await p.locator('.product-card h3').count()) > 0)
    assert((await p.locator('.product-card h3').allInnerTexts()).every((title) => title.includes(name)))
    pass('顶部搜索回车提交并与筛选结果同步')
    await capture('搜索-桌面')
    await p.getByRole('button', { name: '重置', exact: true }).click()
    await p.locator('.category-shortcuts button').nth(1).click()
    await p.waitForLoadState('networkidle')
    const selected = await p.locator('.category-shortcuts button.active').innerText()
    assert.equal(new URL(p.url()).searchParams.get('category'), selected.trim())
    pass('分类入口与筛选参数联动')
    await p.goto('http://localhost:8080/front/guide')
    await p.waitForLoadState('networkidle')
    assert.equal(await p.locator('.condition-tags').count(), 0)
    assert.equal(await p.locator('.bubble').count(), 0)
    pass('导购初始没有预设条件和对话')
    await capture('导购-桌面')
    for (const width of [390, 320, 768]) {
      await p.setViewportSize({ width, height: 900 })
      await p.goto('http://localhost:8080/front/home')
      await p.locator('.product-card').first().waitFor()
      if (width < 560) {
        await p.getByRole('button', { name: '筛选', exact: true }).click()
        assert(await p.getByRole('spinbutton', { name: '最低价格' }).isVisible())
        await p.getByRole('button', { name: '收起', exact: true }).click()
        assert(!(await p.getByRole('spinbutton', { name: '最低价格' }).isVisible()))
        pass('手机筛选展开与收起-' + width)
      }
      await capture('首页-' + width)
      await p.goto('http://localhost:8080/front/guide')
      await capture('导购-' + width)
    }
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    const result = { passed: errors.length === 0, checks, errors }
    fs.writeFileSync(path.join(out, '../展示库页面验收.json'), JSON.stringify(result, null, 2))
    console.log(JSON.stringify(result, null, 2))
    process.exitCode = result.passed ? 0 : 1
  }
})()
