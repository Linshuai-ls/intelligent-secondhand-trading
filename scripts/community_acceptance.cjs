// 使用本机已导入的示例内容；不提交新评论、不调用模型。打开帖子会正常增加浏览数。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const out = path.join(chat, '测试数据/求购与社区示例/页面验收')
const cfg = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const manifest = JSON.parse(
  fs.readFileSync(path.join(chat, '测试数据/求购与社区示例/导入结果.json'), 'utf8')
).items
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
    const context = await browser.newContext({ viewport: { width: 1012, height: 893 } })
    const login = await (
      await context.request.post('http://127.0.0.1:9090/login', {
        data: { username: 'buyer', password: cfg.buyer_password, role: 'USER' },
      })
    ).json()
    assert.equal(login.code, '200')
    const headers = { token: login.data.token }
    for (const module of ['help', 'posts']) {
      const data = await (
        await context.request.get('http://127.0.0.1:9090/' + module + '/selectFrontPage?pageSize=100', {
          headers,
        })
      ).json()
      assert.equal(data.code, '200')
      assert(data.data.total >= 12)
      for (const seed of manifest.filter((x) => x.module === module)) {
        assert(data.data.list.some((x) => x.id === seed.id))
        const tree = await (
          await context.request.get(`http://127.0.0.1:9090/comment/selectTree/${seed.id}/${module}`, {
            headers,
          })
        ).json()
        assert.equal(tree.code, '200')
        assert.equal(tree.data.total, 2)
        assert.equal(
          tree.data.list.reduce((n, x) => n + (x.children || []).length, 0),
          1
        )
      }
      pass(module + '：12条示例正常展示，每条2条主留言和1条回复')
    }
    await context.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), login.data)
    const page = await context.newPage()
    page.on('pageerror', (e) => errors.push(e.message))
    const capture = async (name) => {
      await page.waitForLoadState('networkidle')
      assert(
        await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
        name + '横向溢出'
      )
      assert(
        await page
          .locator('.main-body img')
          .evaluateAll((imgs) => imgs.every((i) => i.complete && i.naturalWidth > 0)),
        name + '图片加载'
      )
      await page.screenshot({ path: path.join(out, name + '.png'), fullPage: true })
    }
    await page.goto('http://localhost:8080/front/help')
    await page.locator('.wanted-card').nth(4).waitFor()
    await capture('求购-桌面')
    await page.locator('.wanted-search input').fill('笔记本')
    await page.getByRole('button', { name: '查询', exact: true }).click()
    await page.waitForFunction(() => document.querySelectorAll('.wanted-card').length === 1)
    assert((await page.locator('.wanted-card').innerText()).includes('2500'))
    await page.getByRole('button', { name: '查看留言', exact: true }).click()
    await page.getByText('谢谢提醒，我会把这些项目逐项确认后再决定。', { exact: true }).waitFor()
    pass('求购按标题搜索，预算条件、留言及回复可读')
    for (const width of [390, 320]) {
      await page.setViewportSize({ width, height: 893 })
      await capture('求购留言-' + width)
    }
    await page.locator('.wanted-search input').fill('不存在的求购示例关键词')
    await page.getByRole('button', { name: '查询', exact: true }).click()
    await page.getByText('暂无相关求购').waitFor()
    pass('求购无匹配时显示空状态')
    await page.setViewportSize({ width: 1012, height: 893 })
    await page.goto('http://localhost:8080/front/posts')
    await page.locator('.post-card').nth(3).waitFor()
    await capture('社区-桌面')
    for (const circle of ['数码交流', '读书与学习', '居家生活', '运动与兴趣']) {
      await page.getByRole('button', { name: circle, exact: true }).click()
      await page.waitForFunction((c) => {
        const cards = [...document.querySelectorAll('.post-card')]
        return cards.length === 3 && cards.every((x) => x.querySelector('.post-circle').textContent === c)
      }, circle)
    }
    pass('四个圈子均有3篇帖子，切换后正确筛选')
    for (const width of [390, 320]) {
      await page.setViewportSize({ width, height: 893 })
      await capture('社区-' + width)
    }
    await page.locator('.post-card').first().click()
    await page.getByText('示例帖子，供功能体验。配图为品类参考。').waitFor()
    await page.getByText('我也会先列清单，再根据卖家补充的信息比较。', { exact: true }).waitFor()
    await capture('帖子详情-320')
    pass('帖子详情与留言正常打开，320和390手机无溢出、图片正常')
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await browser.close()
    const report = { passed: !errors.length, checks, errors }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
