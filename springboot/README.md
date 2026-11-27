# 后端数据库初始化

首次克隆请先将 `src/main/resources/application.example.yml` 复制为 `src/main/resources/application.yml`，填写本地数据库连接和支付配置。真实配置文件已加入根目录 `.gitignore`，仅脱敏示例参与版本管理。

项目根目录的 `secondhand.sql` 与当前业务代码存在结构差异：缺少 `orders` 订单表、`posts.status` 帖子审核状态字段，以及 `chat_group`、`chat_info` 聊天表。

后端使用 `src/main/resources/application.yml` 中已有的数据库连接，在启动时按顺序执行以下脚本。保留现有连接配置，重启后端即可生效，数据库账号需要具有相应的建表、修改表结构权限。

- `src/main/resources/db/orders.sql`：通过 `CREATE TABLE IF NOT EXISTS` 补建订单表，字段和金额精度与现有实体、Mapper 及商品表一致。
- `src/main/resources/db/posts.sql`：检查 `information_schema.columns`，仅在缺少 `status` 字段时补建，兼容 MySQL 5.7 / 8.0。默认值为“待审核”，前台仅展示审核“通过”的帖子；已有审核状态不会在重启时被覆盖。
- `src/main/resources/db/chat.sql`：补建双方会话和聊天消息表，会话按用户与聊天对象去重，新消息默认为未读。
- `src/main/resources/db/guide.sql`：由 `GuideSchema` 在启动时独立执行，补建智能导购、商品补充记录及交易占用等表，兼容原有本地配置。配置与接口见[改造说明](../docs/智能导购改造说明.md)。

这些脚本都可以重复执行，不删除、重建已有表，也不插入业务数据。如需手动修复，可在当前连接的数据库中执行对应脚本。无需重新导入含有 `DROP TABLE` 的原始数据库脚本。
