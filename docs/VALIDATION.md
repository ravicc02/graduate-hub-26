# 当前版本验证记录

## 认证修复

- 单 token 退出持久化撤销，重复退出成功，同账号其他设备 token 保持有效。
- 改密、停用/启用递增认证版本，账号全部旧 JWT 与 Cookie Session 后续请求失效。
- 浏览器退出及改密清理本地 accessToken，关闭弹窗并回到登录页，可立即重新登录。
- MySQL 8.0.46 支持幂等 schema 升级和全新空库。
- 登录密码核对和版本读取在同一账户锁事务内完成。

## 自动检查

| 检查 | 结果与范围 |
| --- | --- |
| 后端构建与测试 | 44 项通过，包含 11 项架构约束、JWT/Session/账户版本测试及 AOP 登录日志与行为埋点测试 |
| 前端类型与生产构建 | 通过，ExcelJS 懒加载分块仍有大小提示 |
| 前端架构检查 | 25 个源码文件通过 |
| API 和浏览器回归 | 17 项通过，含 3 项新增认证回归与 14 项业务/页面测试 |
| 五类角色页面遍历 | 管理员 196、教师 134、学生 128、考生 42、专员 8，共 508 个角色/页面/视口组合 |

测试使用 compose.test.yaml 独立 MySQL 卷，global-setup.ts 自动准备必要账号与基础记录。test-local.ps1 执行前端检查、构建、后端 clean package、独立容器启动和 Playwright，结束自动移除测试容器。回归目标端口 8260 会被拒绝。

AOP 回归验证登录成功、登录失败、相同请求 ID、埋点白名单、数据库写入失败隔离、管理员查询权限和独立事务属性。新增表为 `login_logs` 与 `behavior_events`。

## 本地运行版本

使用 deploy.ps1 获取最新 origin/main，要求源码已提交推送。前端重新构建后再打包后端，镜像以完整 Git 提交标记。启动前后核对远端 HEAD，并比对镜像 org.opencontainers.image.revision 与容器内 JAR SHA256。发现版本不一致时停止应用并报错。

产品 MySQL 使用 yanzhou_product-db。评审及测试容器在产品部署时移除，数据卷保留。业务记录与账号在认证升级前后进行只读计数核对。

## 验证边界

/api/oauth2/token 提供自定义 JSON 账号密码换取 JWT。OAuth2 授权码、PKCE、客户端注册与标准 token endpoint 协议仍待实现。学校接口、短信、邮件及中台联调范围见 PRD-TRACEABILITY.md。
