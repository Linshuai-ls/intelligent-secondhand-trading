// 独立库验证历史命名、失败后的下拉框及一次真实模型页面请求。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const chat = path.resolve(__dirname, '../..')
const ptr = JSON.parse(fs.readFileSync(path.join(chat, '开发环境/本地配置/v2测试环境.json'), 'utf8'))
const cfg = JSON.parse(fs.readFileSync(ptr.credentials_file, 'utf8'))
const out = path.join(chat, '测试数据/智能二手交易测试集-v2/测试运行/需求命名与模型连接修复')
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const b = await chromium.launch({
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
    let token
    async function api(method, url, body) {
      const r = await (
        await fetch('http://127.0.0.1:9093' + url, {
          method,
          headers: { 'Content-Type': 'application/json', ...(token ? { token } : {}) },
          ...(body === undefined ? {} : { body: JSON.stringify(body) }),
        })
      ).json()
      assert.equal(r.code, '200', url + ': ' + r.msg)
      return r.data
    }
    token = (
      await api('POST', '/login', { username: 'v2_buyer', password: cfg.login_password, role: 'USER' })
    ).token
    const user = await api('POST', '/login', {
      username: 'v2_buyer',
      password: cfg.login_password,
      role: 'USER',
    })
    const session = await api('POST', '/guide/sessions', { text: '验收临时名称' })
    assert(!(await api('GET', '/guide/sessions')).some((x) => x.id === session.id))
    pass('未确认的会话不进入历史列表')
    await api('POST', '/guide/sessions/' + session.id + '/confirm', {
      version: 0,
      text: '想买HP笔记本',
      demand: { keyword: 'HP Pavilion x360', category: '电脑与配件', maxPrice: 2500, criteria: [] },
    })
    assert.equal(
      (await api('GET', '/guide/sessions')).find((x) => x.id === session.id).title,
      'HP Pavilion x360 · 预算2500元'
    )
    pass('确认后按商品与预算命名')
    await api('POST', '/guide/sessions/' + session.id + '/confirm', {
      version: 1,
      text: '预算改为2000元，其他不变',
      demand: { keyword: 'HP Pavilion x360', category: '电脑与配件', maxPrice: 2000, criteria: [] },
    })
    const c = await b.newContext({ viewport: { width: 1100, height: 900 } })
    await c.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), user)
    let emptyHistory = false
    await c.route(/http:\/\/localhost:9090\//, async (r) => {
      const target = r.request().url().replace(':9090/', ':9093/')
      if (r.request().method() === 'GET' && new URL(target).pathname === '/guide/sessions') {
        const sessions = emptyHistory
          ? []
          : (await api('GET', '/guide/sessions')).filter((x) => x.id === session.id)
        return r.fulfill({ json: { code: '200', data: sessions } })
      }
      return r.continue({ url: target })
    })
    const p = await c.newPage()
    p.on('pageerror', (e) => errors.push(e.message))
    await p.goto('http://localhost:8080/front/guide')
    await p.getByRole('button', { name: '个人中心', exact: true }).waitFor()
    assert.equal((await p.locator('.account-action').innerText()).trim(), '个人中心')
    pass('右上角入口正式命名为个人中心')
    const history = p.locator('.session-bar .el-select input')
    await history.waitFor()
    assert.equal(await history.inputValue(), '')
    await history.click()
    await p.getByText('HP Pavilion x360 · 预算2000元', { exact: true }).click()
    await p.waitForLoadState('networkidle')
    assert.equal(await history.inputValue(), 'HP Pavilion x360 · 预算2000元')
    pass('历史下拉框显示完整需求名称，预算修改后名称同步')
    await p.getByRole('button', { name: '新建需求', exact: true }).click()
    await c.route(/\/guide\/sessions\/[^/]+\/draft$/, (r) =>
      r.fulfill({ json: { code: '502', msg: '与AI服务的连接暂时中断，请稍后重试或手动编辑条件' } })
    )
    const text = '我想买HP Pavilion x360笔记本，预算不超过2500元，内存必须至少16GB。'
    await p.locator('.conversation textarea').fill(text)
    await p.getByRole('button', { name: '整理需求', exact: true }).click()
    await p.locator('.draft-error').waitFor()
    assert.equal(await history.inputValue(), '')
    assert.equal(await p.locator('.conversation textarea').inputValue(), text)
    assert.equal(await p.locator('.condition-tags').count(), 0)
    pass('连接失败保留输入，未确认ID不会出现在下拉框')
    await p.screenshot({ path: path.join(out, '失败时不显示编号.png'), fullPage: true })
    await c.unroute(/\/guide\/sessions\/[^/]+\/draft$/)
    emptyHistory = true
    await p.reload()
    await p.waitForLoadState('networkidle')
    assert.equal(await p.locator('.session-bar .el-select').count(), 0)
    pass('没有历史需求时隐藏下拉框')
    await p.locator('.conversation textarea').fill(text)
    await p.getByRole('button', { name: '整理需求', exact: true }).click()
    await p.getByRole('button', { name: '确认条件并查询商品', exact: true }).waitFor({ timeout: 45000 })
    const draft = await p.evaluate(() => document.querySelector('.guide-page').__vue__.demand)
    assert.equal(draft.maxPrice, 2500)
    assert(draft.keyword.includes('HP'))
    assert(
      draft.criteria.some(
        (x) => x.field === 'memoryGb' && x.op === 'GTE' && Number(x.value) === 16 && x.required
      )
    )
    pass('真实DeepSeek处理用户HP原句，正确返回预算与必需内存条件')
    await p.screenshot({ path: path.join(out, '真实模型条件草稿.png'), fullPage: true })
    await c.close()
  } catch (e) {
    errors.push(e.stack)
  } finally {
    await b.close()
    const report = {
      passed: errors.length === 0,
      checks,
      errors,
      scope: '独立测试库；模拟一次连接错误；真实DeepSeek一次需求请求；不确认用户当前会话',
    }
    fs.writeFileSync(path.join(out, '结果.json'), JSON.stringify(report, null, 2))
    console.log(JSON.stringify(report, null, 2))
    process.exitCode = report.passed ? 0 : 1
  }
})()
