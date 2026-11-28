// 本机页面截图；账号只从私有配置读取，不在图片、索引或日志中写入密码。
const fs = require('fs'),
  path = require('path'),
  assert = require('assert')
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const root = path.resolve(__dirname, '../..')
const cfg = JSON.parse(fs.readFileSync(path.join(root, '开发环境/本地配置/数据库账号.json'), 'utf8'))
const out = process.env.SCREENSHOT_OUT || path.join(root, '汇报材料/界面截图/新版界面-20261128')
const pages = [
  ['front', 'home', '闲置市场'],
  ['front', 'search?name=笔记本', '搜索商品'],
  ['front', 'goodsDetail?id=173', '商品详情'],
  ['front', 'guide', '智能导购'],
  ['front', 'supplements', '信息询问与答复'],
  ['front', 'chat', '买卖沟通'],
  ['front', 'goods', '我的商品', 'seller'],
  ['front', 'addGoods', '发布商品', 'seller'],
  ['front', 'orders', '我的订单'],
  ['front', 'payment?id=3', '支付与退款记录'],
  ['front', 'collect', '我的收藏'],
  ['front', 'address', '收货地址'],
  ['front', 'person', '个人中心'],
  ['front', 'help', '求购广场'],
  ['front', 'userHelp', '我的求购', 'member'],
  ['front', 'posts', '社区'],
  ['front', 'postsDetail?id=19', '帖子详情'],
  ['front', 'userPosts', '我的帖子', 'member'],
  ['front', 'feedback', '意见反馈'],
  ['front', 'userFeedback', '我的反馈'],
  ['front', 'notice', '平台公告'],
  ['admin', 'home', '管理工作台'],
  ['admin', 'goods', '商品审核'],
  ['admin', 'orders', '交易订单'],
  ['admin', 'category', '商品分类'],
  ['admin', 'posts', '帖子审核'],
  ['admin', 'help', '求购审核'],
  ['admin', 'comment', '评论管理'],
  ['admin', 'circles', '社区圈子'],
  ['admin', 'notice', '公告管理'],
  ['admin', 'feedback', '反馈处理'],
  ['admin', 'user', '用户资料'],
  ['admin', 'address', '地址管理'],
  ['admin', 'admin', '管理员列表'],
  ['admin', 'inquiryMonitor', '信息补全管理'],
  ['admin', 'modelMonitor', '模型调用记录'],
  ['admin', 'operationLogs', '管理操作日志'],
  ['admin', 'adminPerson', '管理员资料'],
  ['admin', 'password', '修改密码'],
  ['public', 'login', '登录'],
  ['public', 'register', '注册'],
]
const contentFile = process.env.SCREENSHOT_CONTENT_FILE
if (contentFile) {
  const data = JSON.parse(fs.readFileSync(contentFile, 'utf8'))
  for (const page of pages) {
    if (page[0] === 'front' && page[1] === 'guide')
      page[1] = 'guide?session=' + encodeURIComponent(data.buyer_guide_session)
    if (page[0] === 'front' && page[1] === 'goodsDetail?id=173' && data.products && data.products.length)
      page[1] = 'goodsDetail?id=' + data.products[0].id
    if (page[0] === 'front' && page[1] === 'payment?id=3') {
      const order = (data.orders || []).find((o) => o.key === 'order:buyer:已退款')
      if (order) page[1] = 'payment?id=' + order.id
    }
    if (page[0] === 'front' && ['userPosts', 'userHelp'].includes(page[1])) page[3] = 'buyer'
  }
}
fs.mkdirSync(out, { recursive: true })
;(async () => {
  const browser = await chromium.launch({
    executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    headless: true,
    args: ['--no-proxy-server'],
  })
  const contexts = {},
    manifest = [],
    errors = []
  try {
    const members = JSON.parse(
      fs.readFileSync(path.join(root, '开发环境/本地配置/多卖家演示账号.json'), 'utf8')
    )
    for (const actor of ['buyer', 'seller', 'admin', 'member', 'public']) {
      const ctx = await browser.newContext({
        viewport: { width: 1440, height: 960 },
        reducedMotion: 'reduce',
      })
      contexts[actor] = ctx
      if (actor !== 'public') {
        const member = actor === 'member' ? members[0] : null
        const auth = await (
          await ctx.request.post('http://127.0.0.1:9090/login', {
            data: {
              username: member ? member.username : actor,
              password: member ? member.password : cfg[actor + '_password'],
              role: actor === 'admin' ? 'ADMIN' : 'USER',
            },
          })
        ).json()
        assert.equal(auth.code, '200', actor + '登录')
        await ctx.addInitScript((u) => localStorage.setItem('xm-user', JSON.stringify(u)), auth.data)
      }
    }
    for (const [mode, width] of [
      ['桌面', 1440],
      ['手机', 390],
    ]) {
      for (let i = 0; i < pages.length; i++) {
        const [group, route, title, specific] = pages[i]
        const actor = specific || (group === 'admin' ? 'admin' : group === 'public' ? 'public' : 'buyer')
        const p = await contexts[actor].newPage()
        await p.setViewportSize({ width, height: 960 })
        p.on('pageerror', (e) => errors.push(title + ': ' + e.message))
        const url = 'http://localhost:8080/' + (group === 'front' ? 'front/' : '') + route
        await p.goto(url)
        await p.waitForLoadState('networkidle')
        await p
          .locator('.el-loading-mask')
          .first()
          .waitFor({ state: 'hidden', timeout: 10000 })
          .catch(() => {})
        const height = await p.evaluate(() => document.documentElement.scrollHeight)
        for (let y = 0; y < height; y += 800) {
          await p.evaluate((y) => scrollTo(0, y), y)
          await p.waitForTimeout(70)
        }
        await p.evaluate(() => scrollTo(0, 0))
        await p.waitForTimeout(150)
        await p.evaluate(async () => {
          await document.fonts.ready
          await Promise.all(
            [...document.images]
              .filter((i) => i.src)
              .map((i) =>
                i.complete
                  ? Promise.resolve()
                  : new Promise((resolve) => {
                      i.onload = resolve
                      i.onerror = resolve
                      setTimeout(resolve, 1500)
                    })
              )
          )
        })
        assert(
          await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
          title + '横向溢出'
        )
        const dir = mode + '/' + (group === 'front' ? '前台' : group === 'admin' ? '后台' : '登录注册')
        fs.mkdirSync(path.join(out, dir), { recursive: true })
        const filename = String(i + 1).padStart(2, '0') + '-' + title + '.png'
        const file = dir + '/' + filename
        await p.screenshot({ path: path.join(out, file), fullPage: true })
        manifest.push({
          title,
          group,
          mode,
          width,
          file,
          url,
          actor: actor === 'member' ? '内容发布者' : actor,
        })
        await p.close()
      }
      console.log(mode + '：' + pages.length + '个页面已截图')
    }
  } finally {
    await browser.close()
    fs.writeFileSync(
      path.join(out, '截图清单.json'),
      JSON.stringify(
        {
          created: new Date().toISOString(),
          pages: manifest,
          errors,
          note: '当前本机页面；仅浏览。打开内容会增加浏览数，查看会话会更新已读；不下单、不提交表单、不调用模型。',
        },
        null,
        2
      )
    )
    console.log(JSON.stringify({ screenshots: manifest.length, errors, output: out }))
    if (errors.length) process.exitCode = 1
  }
})()
