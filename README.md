# 融合信息协同补全的智能二手交易系统

基于 Spring Boot、Vue 和 MySQL 的二手交易平台，支持商品发布、审核、检索、沟通、下单、支付及退款流程。AI助手理解选购条件；商品信息不足时，由买家确认询问、卖家补充，再更新推荐并保留判断依据。

[初始版本](#初始版本) · [快速启动](#快速启动) · [可用账号](#可用账号) · [功能](#功能) · [数据与图片](#数据与图片) · [服务器部署](#服务器部署) · [验证](#验证) · [常见问题](#常见问题)

## 初始版本

课程项目初始版本为 **V1.0**，对应标签 [`v1.0`](https://github.com/Linshuai-ls/intelligent-secondhand-trading/tree/v1.0) 和提交 [`03d5627`](https://github.com/Linshuai-ls/intelligent-secondhand-trading/commit/03d562740c3d330d3ea65545ad50004fb8434ad2)。该标签固定初版源码及随附数据。后续测试报告请记录实际被测的标签或 Git 提交号，以便核对用例结果和缺陷复测记录。

## 页面预览

| 商品选购 | 智能导购 |
| --- | --- |
| ![商品市场](imgs/screenshots/market.jpg) | ![智能导购](imgs/screenshots/guide.jpg) |
| 管理工作台 | 角色与权限 |
| ![管理工作台](imgs/screenshots/admin.jpg) | ![角色与权限](imgs/screenshots/roles.jpg) |

## 功能

| 模块 | 支持的操作 |
| --- | --- |
| 账号与权限 | 注册登录、个人资料、修改密码、账号启停、管理员角色分配、后端权限及记录归属校验 |
| 商品 | 分类、发布编辑、图片上传替换、审核及驳回原因、上下架、关键词和价格筛选、收藏 |
| 沟通与内容 | 站内聊天、商品咨询、求购、社区帖子与回复、公告、反馈及处理结果 |
| 订单 | 收货地址及默认地址、买入/卖出订单、商品占用、取消、超时关闭、发货、收货 |
| 支付与退款 | 微信/支付宝方式选择、支付请求与结果、失败重试、退款申请、同意/拒绝及流水查询 |
| 智能导购 | 自然语言整理、需求澄清、用户确认、多轮修改、必需条件筛选、偏好排序和推荐说明 |
| 信息协同补全 | 识别缺失事项、最多3条询问建议、买家编辑发送、卖家答复或无法确认、来源记录 |
| 推荐更新 | 商品/需求变化检查、重新匹配、商品进入和移出说明、历史快照与推荐依据查询 |
| 管理后台 | 分组导航、待办工作台、商品/帖子/求购审核、基础资料、交易查询、反馈与运行日志 |

买家和卖家都是普通用户，同一账号可以购买别人的商品，也可以发布自己的商品。管理员的权限按模块配置，前端入口与后端接口均检查权限。

当前支付页面及本地业务流程可直接使用。支付宝外部渠道代码已保留；微信外部渠道、真实资金收退及商户验收仍按项目约定单独接入。仅选择支付方式不会向第三方划款。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 用户与管理界面 | Vue 2、Vue Router、Element UI、Axios |
| 业务接口 | Spring Boot 2.5.9、Java 8、MyBatis、JWT、WebSocket |
| 数据存储 | MySQL、JSON商品属性、需求和推荐快照 |
| AI服务 | DeepSeek / Chat Completions接口，后端校验结构化结果 |
| 验证 | JUnit、H2、HTTP接口与Playwright页面检查 |

模型负责理解需求和组织文字，不直接执行SQL；后端使用参数化查询及确定规则处理筛选、排序、权限和交易。

## 快速启动

### 1. 准备环境与代码

需要 Git、JDK 8、Maven 3.8+、Node.js 22/24 LTS、MySQL 5.7/8.x、Python 3.9+。前端依赖按锁文件安装。

```powershell
git clone https://github.com/Linshuai-ls/intelligent-secondhand-trading.git
cd intelligent-secondhand-trading
python -m pip install -r scripts/requirements.txt
```

### 2. 创建空数据库并导入随附数据

在MySQL中执行：

```sql
CREATE DATABASE secondhand_demo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

在仓库根目录执行以下PowerShell命令；替换MySQL密码。如果MySQL使用其他端口，追加 `--port 端口`。

```powershell
$env:DB_PASSWORD = '你的MySQL密码'
python scripts/import_dataset.py --user root --database secondhand_demo --api-url http://localhost:9090
```

脚本导入表结构、商品、订单、社区、导购等资料，并将163张图片复制到 `springboot/files/`。只接受空数据库，重复导入会停止；不会清空已有数据库。导入默认将业务时间平移至当前日期，保留场景顺序，并为待支付订单重新提供支付窗口。

新部署使用这一套导入即可，不要再导入旧的 `secondhand.sql` 或再次执行分类初始化。原始SQL仅作为参考项目的历史初始化文件保留。

### 3. 配置并启动后端

在仓库根目录复制示例配置：

```powershell
Copy-Item springboot/src/main/resources/application.example.yml springboot/src/main/resources/application.yml
Copy-Item vue/.env.development.example vue/.env.development
Copy-Item vue/.env.production.example vue/.env.production
$env:DB_USERNAME = 'root'
$env:DB_URL = 'jdbc:mysql://localhost:3306/secondhand_demo?useUnicode=true&characterEncoding=utf-8&useSSL=false&serverTimezone=GMT%2b8&allowPublicKeyRetrieval=true'
cd springboot
mvn spring-boot:run
```

`DB_PASSWORD` 沿用上一步设置。也可直接编辑本地 `application.yml` 的数据源。启动时自动执行增量迁移，保留已有资料；运行账号需有建表和修改表结构的权限。后端地址为 `http://localhost:9090`。

### 4. 启动前端

另开一个终端，在仓库根目录执行：

```powershell
cd vue
npm ci
npm run serve
```

访问 [登录页](http://localhost:8080/login)。前后端应同时运行；更改前端后端地址时修改相应 `.env` 并重启或重新构建。

## 可用账号

以下账号与密码属于仓库公开数据包。完成上述导入后可直接登录；它们不等于开发者本机已有账号的密码。

| 账号 | 密码 | 登录身份 | 显示名称及用途 |
| --- | --- | --- | --- |
| `admin` | `DemoAdmin@2026` | 管理员 | 平台管理员；审核、角色权限、反馈及运行管理 |
| `buyer` | `DemoBuyer@2026` | 用户 | 林晓；选购、发起询问、下单和收货 |
| `seller` | `DemoSeller@2026` | 用户 | 陈宇；发布商品、补充答复、发货及退款 |
| `demo_member_01` | `DemoMember@2026` | 用户 | 青禾闲置 |
| `demo_member_02` | `DemoMember@2026` | 用户 | 北辰数码 |
| `demo_member_03` | `DemoMember@2026` | 用户 | 林间书屋 |
| `demo_member_04` | `DemoMember@2026` | 用户 | 拾光生活 |
| `demo_member_05` | `DemoMember@2026` | 用户 | 星河好物 |
| `demo_member_06` | `DemoMember@2026` | 用户 | 云杉小铺 |
| `demo_member_07` | `DemoMember@2026` | 用户 | 知行装备 |
| `demo_member_08` | `DemoMember@2026` | 用户 | 木棉集物 |
| `demo_member_09` | `DemoMember@2026` | 用户 | 晴川闲置 |
| `demo_member_10` | `DemoMember@2026` | 用户 | 南风物集 |

买卖双方可用两个浏览器或普通/无痕窗口分别登录。公开账号用于部署体验；向外开放服务前修改这些密码，并设置自己的管理员。新管理员默认没有管理权限，由系统管理员在“角色与权限”中分配；系统禁止修改当前账号自身的权限及停用状态。

现用本机环境保持原密码，仍从仓库同级 `开发环境/本地配置/数据库账号.json`、`多卖家演示账号.json` 读取；这些私有文件不上传。

## AI配置与体验

在后端本地配置的 `guide.model` 中填写 `url`、`key`、`name`，或设置环境变量：

```powershell
$env:GUIDE_MODEL_URL = 'https://api.deepseek.com/chat/completions'
$env:GUIDE_MODEL_KEY = '你的密钥'
$env:GUIDE_MODEL_NAME = '账号当前支持的模型名称'
```

修改后重启后端。密钥只放在后端；模型名称和额度以服务商账号为准。未配置时仍可手动确认选购条件、检索、补充信息和交易。

建议先用buyer登录，进入“智能导购”，输入“我想买笔记本，预算不超过2500元，内存至少16GB”，确认条件后查看推荐、理由及缺失事项。编辑问题并发送，再用相应商品的发布者账号进入“信息补充”答复，最后回到buyer查看推荐变化。推荐列表不包含自己的商品。

每个需求最多整理10次、生成询问6次、整理说明10次；同一用户每分钟20次、每天100次。不自动重试模型请求；额度用尽后仍可手动编辑。导购默认空白进入，主动选择历史后才恢复已有条件。

## 数据与图片

随源码提交的数据位于 `data/`，约6MB图片及少量JSON/SQL，无需另行下载大型数据集。

| 文件 | 内容 |
| --- | --- |
| `data/schema.sql` | 当前完整表结构，供空库初始化 |
| `data/seed.json` | 169条商品记录（含归档及不同交易状态）、12名普通用户、1名管理员、13笔订单及关联内容 |
| `data/assets/` | 163张商品目录参考图 |
| `data/sources.json` | 图片来源编号、原链接及SHA-256 |
| `data/manifest.json` | 各表记录数、图片数量及数据摘要 |

另含16条求购、16篇帖子、81条留言/回复、3条公告、6条反馈，以及导购需求、询问和推荐历史。导入后，待支付订单仍遵循15分钟支付窗口，超时关闭是正常业务行为。

底稿来自 [Amazon ESCI](https://github.com/amazon-science/esci-data) 和 [SQID](https://huggingface.co/datasets/crossingminds/shopping-queries-image-dataset)。人民币价格、二手成色、使用经历和交流记录为项目构造资料；目录图片用于参考，不证明实际二手成色。保留图片原来源及相应权利，不把第三方图片声明为项目原创。个人上传图片不打包，相关位置使用类别参考图；公开版联系方式、地址和密码已替换。

## 服务器部署

1. 在服务器创建新的MySQL数据库，按快速启动导入数据。将 `--api-url` 改为实际公开API地址，例如 `https://your-domain/api`；用 `--upload-dir /opt/intelligent-secondhand/uploads` 指定持久化图片目录。
2. 后端设置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、强随机 `JWT_SECRET`、`PUBLIC_API_URL=https://your-domain/api`、`UPLOAD_DIR=/opt/intelligent-secondhand/uploads`。只将必要端口对外开放，数据库由应用内网访问。
3. 在 `springboot/` 运行 `mvn clean package`，以后台服务运行生成的JAR；显式指定外置配置：

```bash
java -jar target/springboot-0.0.1-SNAPSHOT.jar --spring.config.location=file:/opt/intelligent-secondhand/application.yml
```

4. 将 `vue/.env.production` 设置为 `VUE_APP_BASEURL=/api`，在 `vue/` 执行 `npm ci`、`npm run build`，将 `dist/` 交给Nginx。
5. 参考 [Nginx配置](deploy/nginx.conf)，修改域名、静态文件路径并配置HTTPS证书。配置包含API代理、前端history回退和WebSocket升级；正式启用HTTPS时将80端口重定向到443，并将代理块放入TLS服务。
6. 备份数据库及图片目录。新版本先备份再启动，增量迁移不重新导入公开数据；回退时使用匹配版本的代码、数据库备份与图片。

API地址用于接口请求及图片URL，改域名后需同步迁移数据库中的已有图片链接。`JWT_SECRET` 在多实例间应一致，修改密码或更换密钥后需重新登录。无需部署Redis或额外微服务。

## 验证

```powershell
# 仓库根目录
mvn -f springboot/pom.xml test
npm --prefix vue ci
npm --prefix vue run build
```

后端58项测试覆盖规则匹配、缺口与来源、模型异常、并发下单、支付幂等、退款、越权、审核、账号停用、角色权限和默认地址。测试使用独立H2，不连接部署数据库。前端构建后通过浏览器检查桌面及手机页面。

`scripts/import_dataset.py` 校验数据和图片摘要，并拒绝覆盖非空数据库。`scripts/verify_public_dataset.py` 可对新部署核验公开账号、商品图片和核心接口：

```powershell
python scripts/verify_public_dataset.py --api-url http://localhost:9090
```

其余历史验收脚本可能依赖开发者的独立测试环境及外置配置，不作为首次克隆的启动步骤。

## 常见问题

- 商品图片不显示：确认执行过数据导入、后端可访问，且导入时的 `--api-url` 与实际地址一致；`UPLOAD_DIR` 必须指向导入图片所在目录。
- 新管理员登录后无可用菜单：使用admin进入“角色与权限”分配角色，新增管理员不会自动取得全权限。
- 无法整理需求：核对模型名称、密钥、余额、网络及后端调用日志；可先手动编辑条件继续选购。
- 刷新页面404：检查Nginx的 `try_files ... /index.html`；聊天掉线则检查 `/chatServer/` 的WebSocket代理。
- 登录失效：令牌有效期2小时，重启且未固定JWT密钥也会使旧令牌失效，重新登录即可。
- 导入提示数据库非空：新建另一个数据库，不要对现有库执行清表；已有环境只启动增量迁移。

## 目录与贡献

```text
data/          公开数据库资料、图片及来源
springboot/    后端、SQL增量迁移和单元/集成测试
vue/           前端源码、组件、锁文件
scripts/       导入、校验及历史验收工具
deploy/        服务器配置示例
docs/          已有实现与验收说明
imgs/          README配图
```

提交前运行测试并检查 `git diff --cached`。`.gitignore` 排除依赖、构建结果、运行图片、私有配置、密钥及日志；只有经整理的公开数据与图片放入 `data/`。公开库不包含开发者MySQL密码或DeepSeek密钥。

README的信息组织参考 [RuoYi-Vue](https://github.com/yangzongzhuan/RuoYi-Vue) 和 [mall](https://github.com/macrozheng/mall) 的项目介绍、功能、环境及部署结构。本项目在 [原二手交易项目](https://gitee.com/ziyudemon/second-hand-project) 基础上改造，保留来源说明；新增功能及历史验证记录见现有 `docs/`。


## 功能问题复测与修复（2026-12-02）

针对独立测试报告复测后，修复了登录失效缓存清理、导购失败时的手动继续提示，以及富文本危险事件属性。用户与管理员密码改用PBKDF2-HMAC-SHA256、600000次迭代和随机盐；启动时将旧明文记录一次性转换为摘要，原登录密码不变。改密后旧令牌失效。公开数据包也已保存为摘要，README中的体验账号仍可使用。

升级前请备份数据库；迁移会使已有登录令牌失效，用户需要重新登录。新增依赖jsoup用于富文本白名单清洗，保留常用段落、加粗及安全图片，清除脚本、事件属性和危险链接协议；历史富文本在输出时同样清洗。

独立实例中复测中文目录及中文文件名上传成功，未复现报告中的路径故障；上传类型/大小限制和首页懒加载原已存在。不能将未复现项直接认定为已修复。模型失败的页面复测使用故障注入，不代表重新验收外部供应商。代码增加密码摘要、改密归属、旧令牌失效及富文本输入/输出的回归测试。
