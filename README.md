# 融合信息协同补全的智能二手交易系统

基于 Spring Boot 2.5.9、Vue 2、Element UI 和 MySQL 的二手交易平台。买家可以用自然语言描述需求，确认条件后查询平台在售商品；商品信息不足时，买家向卖家发起询问，卖家补充后更新推荐，并保留当时的依据和变化记录。

## 主要功能

- 交易：商品发布与审核、分类搜索、商品详情、收藏、在线沟通、收货地址和订单管理。
- 支付及售后：支付方式选择、支付确认与结果记录、取消与重试、超时关单、发货收货、退款申请与处理。支持微信支付和支付宝支付方式；外部商户渠道接入与验收单独进行。
- 智能导购：DeepSeek 需求整理、多轮调整、用户确认、必需条件筛选、偏好排序及推荐说明。模型不直接执行 SQL，由后端校验条件并查询数据库。
- 信息协同补全：识别影响选购的缺失字段，买家确认发送询问，卖家答复后更新商品信息、重新匹配，并展示推荐变化和历史依据。
- 平台管理：用户、商品、分类、社区帖子、求购、公告、反馈和相关订单管理。

## 目录

| 目录或文件 | 用途 |
| --- | --- |
| `springboot/` | Java 后端、SQL 补表脚本与后端测试 |
| `vue/` | Vue 前端、依赖清单与锁文件 |
| `scripts/` | 本地启动、数据导入及独立测试脚本 |
| `docs/` | 实现说明及验收记录 |
| `secondhand.sql` | 首次初始化数据库的基础脚本 |
| `imgs/` | 项目说明配图 |

## 本地启动

准备 JDK 8、Maven 3.8+、Node.js 16+ 和 MySQL 5.7/8.x。前端依赖以 `package-lock.json` 为准。

1. 新建空数据库 `secondhand`，导入根目录的 `secondhand.sql`，再执行 `springboot/src/main/resources/db/category-groups.sql` 统一商品大类。已有数据库不要重复导入该脚本，避免覆盖数据。
2. 在仓库根目录复制配置：

```powershell
Copy-Item springboot/src/main/resources/application.example.yml springboot/src/main/resources/application.yml
Copy-Item vue/.env.development.example vue/.env.development
Copy-Item vue/.env.production.example vue/.env.production
```

3. 修改后端 `application.yml` 的数据库连接。启动时会补建订单、聊天、导购和支付等相关表，详见 [数据库初始化说明](springboot/README.md)。
4. 在 `springboot/` 执行 `mvn spring-boot:run`；在 `vue/` 执行 `npm ci`，然后执行 `npm run serve`。默认前端地址为 `http://localhost:8080`，后端端口为 `9090`。

初始 SQL 包含演示账号，使用前应修改默认密码。商品上传图片存放在本地运行目录，不随源码上传；新环境需要自行导入图片。

## DeepSeek 配置

在后端本地 `application.yml` 的 `guide.model` 中配置 `url`、`key` 和 `name`，也可以设置 `GUIDE_MODEL_URL`、`GUIDE_MODEL_KEY`、`GUIDE_MODEL_NAME` 环境变量。`name` 使用账号实际支持的模型名称。密钥只放在后端，修改后重启后端。

未配置模型时仍可手动编辑条件并查询商品。每个会话最多整理需求 10 次、生成询问 6 次、整理推荐说明 10 次；同一用户每分钟最多调用 20 次、每天最多 100 次。次数在数据库中保存，需求整理失败不扣会话额度，但仍计入用户级限流；不自动重试。额度用尽后仍可手动确认条件、查询商品和查看已有结果。

## 构建与验证

```powershell
# 在 springboot/ 中
mvn test
mvn package

# 在 vue/ 中
npm ci
npm run build
```

本版完成 35 项后端测试、前端构建及 45 项浏览器检查，覆盖桌面、手机和平板的核心页面与操作，见 [前端界面改版说明](docs/前端界面改版说明.txt)。此前完成的 60 组三轮真实模型评估及首次失败修复记录见 [模型验收说明](docs/模型调用限制与页面验收.txt)；数据、接口和性能验收见 [v2 验收说明](docs/v2验收说明.txt)。结果仅覆盖记录中的场景。

`scripts/v2_*` 与 `scripts/real_model_multiturn.py` 使用工作目录外置的独立测试配置，需先准备对应测试库和数据；它们不是首次克隆后的通用一键测试。页面脚本另需 Playwright、Chrome、Python 和 PyMySQL，可通过 `PLAYWRIGHT_MODULE`、`CHROME_PATH`、`PYTHON_EXECUTABLE` 指定本机工具位置。

## Git 与文件管理

本仓库只上传源码、依赖清单与锁文件、SQL、脱敏配置示例和必要文档。`.gitignore` 排除了依赖目录、构建结果、本地环境、数据库文件、上传图片、日志和密钥。请勿强制添加这些被忽略的文件。

```powershell
git status
git add <本次变更文件>
git diff --cached
git commit -m "说明本次完成的功能"
git push personal main
```

项目基于 [原项目](https://gitee.com/ziyudemon/second-hand-project) 进行改造，新增功能及改动范围见 [智能导购改造说明](docs/智能导购改造说明.md)。

## 前端界面改版

前台统一页面宽度、导航、绿色主色与响应式布局。首页和搜索共用商品卡片及筛选栏；商品详情突出图片和下单；导购条件通过弹窗确认；信息询问按商品分组；发布时可一并填写类别属性；订单、收藏和个人商品采用卡片列表。重复介绍和占位页脚已精简，推荐依据、来源和时间仍保留。详情见 [前端界面改版说明](docs/前端界面改版说明.txt)。浏览器验收脚本要求 Node.js 18+。

## 用户反馈修复

导购默认以空白需求进入，主动选择历史才恢复旧条件；推荐记录直接展示当时商品、图片、价格和依据。头像为空或加载失败时使用统一默认图。当前本机演示保留50件不同商品、10个大类，旧5件商品已移出列表，订单与历史保留。详情见 [用户反馈修复记录](docs/用户反馈修复记录.txt)。

本地数据导入使用 `scripts/prepare_demo_catalog.py --apply`，需要 PyMySQL、工作目录中的v2数据与本地配置；执行前自动备份，只连接指定本机演示库。上传图片和备份不提交Git，新克隆不能自动获得这些运行数据。

## 登录与注册

登录、注册页使用统一的绿色表单卡片与二手商品插画，手机端缩小插画并纵向排列。登录默认选择“用户”，买家、卖家都使用该身份；管理员需切换到“管理员”。支持密码显示切换、回车提交、请求加载和错误提示，提交中防止重复请求。注册只创建普通用户账号，需确认两次密码一致。

本轮前端构建和21项浏览器检查通过，见 [登录注册改版说明](docs/登录注册改版说明.txt)。页面不展示演示账号、密码或API密钥。
