# 研舟研究生管理系统

现代 SaaS 风格的研究生招生与培养管理系统。技术栈：Vue 3、Spring Boot 3.5、Java 21、MySQL 8.0.46、Docker Compose。PRD 和后续维护指南见 [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)。

## 快速启动

需要 Docker Desktop。复制 `.env.example` 为 `.env`，设置以下随机配置值：`DB_PASSWORD`、`DB_ROOT_PASSWORD`、`INITIAL_PASSWORD` 和至少 32 字节的 `JWT_SECRET`。随后执行：

```powershell
./deploy.ps1
```

默认通过 http://127.0.0.1:8260 访问。空数据库只创建管理员账号 `admin`，初始密码是 `.env` 中的 `INITIAL_PASSWORD`。其他账号由管理员按实际组织与人员信息创建。已有数据卷不会覆盖已存在账号。

本机开发需要 Node.js 24、Java 21、Maven 3.9+ 和 Chrome：

```powershell
npm --prefix frontend ci
./deploy.ps1

```

本地产品入口统一运行在 8260。

## 架构与业务

系统采用模块化单体与六边形分层：HTTP 入站适配器依赖应用用例端口；应用服务编排事务并调用领域策略和仓储端口；MySQL、密码算法与外部 HTTP 网关在基础设施适配器实现端口。响应 DTO 不暴露领域实体。`domain/service/rules/` 按配置、招生、学籍、教务、学位、师资和研工维护业务规则。数据表保留开放字段模型，以便管理员配置学校专属字段。账号、记录、审计、消息、附件和流水分别持久化。

## 验证

```powershell
mvn -B -ntp -f backend/pom.xml clean test
npm --prefix frontend run check:architecture
npm --prefix frontend run build
```

Playwright 回归使用 compose.test.yaml 的独立 MySQL 卷，自动准备角色账号和必要业务记录。运行完整检查与回归。

```powershell
./test-local.ps1
```

测试结束自动停止容器，测试卷保留。回归程序拒绝向产品端口 8260 写入数据。测试配置保存在 Git 忽略的 .local/e2e.env。

本地产品启动统一执行 deploy.ps1。脚本要求 main 分支和已提交推送的源码，获取 origin/main 后重新构建前后端。启动前后核对远端提交，核验镜像 revision 标签与容器内 JAR SHA256。发现版本不一致时停止应用并报错。部署完成只保留 yanzhou-app-1 和 yanzhou-db-1，评审与测试容器移除，数据卷保留。

登录日志和关键行为埋点使用 Spring AOP 自动写入 MySQL 的 `login_logs` 与 `behavior_events`。Session/JWT 登录和登出方法标注 `@TrackLogin`，切面通过注解切点选择这些方法，并保存账号、动作、IP、客户端信息、会话标识、状态和时间字段。行为切面覆盖工作区读取、业务记录提交和教务批处理。JWT 原文、密码、表单正文和业务记录 ID 不会写入观察数据。

业务覆盖见 [PRD 追踪表](docs/PRD-TRACEABILITY.md)，认证与依赖方向见 [架构说明](docs/ARCHITECTURE.md)，验证范围见 [验证记录](docs/VALIDATION.md)。

## 外部对接

为网关配置 `GATEWAY_URL` 和 `GATEWAY_TOKEN`。短信、邮件、校方数据中台、教务处、总务处、人事处、财务处、保卫处、图书馆及就业系统需在学校提供接口与联调环境后进行逐项对接。当前文件明确记录此验收边界。
