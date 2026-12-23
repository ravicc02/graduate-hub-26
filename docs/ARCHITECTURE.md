# 架构说明

## 组织方式

后端采用模块化单体与分层依赖，使用领域端口隔离数据库、密码算法和外部 HTTP 服务。Spring Boot 启动类仅负责应用启动，领域对象由配置层显式装配。

```mermaid
flowchart LR
  HTTP["API 入站适配器"] --> IN["application.port.in 用例"]
  IN --> APP["application.service 用例实现"]
  APP --> DOMAIN["领域模型与策略"]
  APP --> OUT["domain.port 出站端口"]
  ADAPTER["infrastructure 出站适配器"] -. "实现端口" .-> OUT
  ADAPTER --> MYSQL["MySQL 8.0.46"]
  ADAPTER --> GATEWAY["外部 HTTP 网关"]
  CONFIG["Spring 配置与装配"] --> APP
  CONFIG --> ADAPTER
  BOOT["bootstrap 初始化"] --> OUT
```

## 后端职责

| 位置 | 责任 | 主要入口 |
| --- | --- | --- |
| `api/controller` | HTTP 参数与响应转换，只依赖应用用例端口和应用 DTO | AuthenticationController、RecordController、AttachmentController |
| `api/security` | 从 HTTP 会话解析当前账号 | SessionAccountResolver |
| `api/error` | 将业务异常转为一致的错误响应 | ApiExceptionHandler |
| `application/port/in` | API 调用的稳定用例契约 | WorkspaceUseCase、RecordCommandUseCase、AccountUseCase 等 |
| `application/command` | 明确输入契约 | RecordCommand、BatchCommand、UserCommand |
| `application/dto` | API 查询输出模型，不暴露领域实体 | WorkspaceResponse、RecordView、UserView、AuditView、AttachmentDownload |
| `application/service` | 权限上下文、事务和用例编排 | RecordCommandService、WorkspaceService、AccountService |
| `domain/model` | 账号、业务记录、模块、字段、审计与附件模型 | Account、BusinessRecord、ModuleDefinition |
| `domain/policy` | 可见范围、操作权限、公共业务约束 | RecordAccess、RecordValues、Checks |
| `domain/service` | 表单校验、审批流、资格策略、业务联动、教务计算 | FormValidationPolicy、ApprovalRoutingPolicy、ApprovalEffects、WorkflowService、AcademicService |
| `domain/service/rules` | 按业务分组维护的规则策略 | AdmissionsRules、EnrollmentRules、EducationRules、DegreeRules、FacultyRules、StudentAffairsRules、ConfigurationRules |
| `domain/port` | 数据库及外部能力契约 | RecordRepository、AccountRepository、AttachmentRepository、ExchangeGateway |
| `infrastructure/persistence` | 参数化 SQL、行映射与持久化实现 | JdbcRecordRepository 等六类仓储 |
| `infrastructure/catalog` | 读取并校验业务目录 | ResourceCatalogRepository |
| `infrastructure/serialization` | JSON 编解码 | JacksonDocumentCodec |
| `infrastructure/security` | BCrypt 密码算法 | BCryptPasswordHasher |
| `infrastructure/gateway` | 带超时与幂等键的外部 HTTP 请求 | HttpExchangeGateway |
| `config` | 装配依赖、请求响应安全头 | DomainConfiguration、RequestSecurityFilter |
| `bootstrap` | 空库首个管理员账号初始化 | InitialAdministratorInitializer |

## 记录提交路径

1. `RecordController` 解析 `RecordCommand`，通过 `SessionAccountResolver` 获取账号。
2. `RecordCommandUseCase` 由 `RecordCommandService` 实现并开启事务、获得写锁、检查版本号，并按命令顺序加载权限上下文。
3. `WorkflowService` 调用 `FormValidationPolicy` 检查字段、附件归属和枚举。
4. `RecordBusinessPolicy` 将请求分派到对应的业务规则策略。
5. `ApprovalRoutingPolicy` 根据账号、天数区间和开放时间确定审批步骤。
6. 通过 `RecordOperations` 与仓储接口写入记录、操作历史和站内提醒。
7. 审核结束时由 `ApprovalEffects` 执行学籍、宿舍、课程和其他业务联动。

新增记录 ID 使用 JDBC 生成键返回。更新使用 `id + version` 校验并发修改。批量命令在同一事务内执行，失败会回滚本批记录与关联审计、消息。写操作目前使用管理员账号行进行全局串行化，以确保容量、流水和跨记录规则的一致性。数据库负载扩展时，需要根据业务资源进一步细分锁粒度。

## 查询和数据权限

`WorkspaceService` 实现 `WorkspaceUseCase` 并生成明确的响应 DTO。API 控制器与用例端口只传应用 DTO，领域实体和仓储不穿过 HTTP 边界。`RecordAccess` 在服务端检查记录可见范围、导师关系、审核分工和字段权限。前端的导航显示依据返回权限生成，接口执行时会重新检查权限。

原始教学评价通过服务端访问策略限制，教师获取课程汇总。成绩在发布前由授课教师和审核人员访问。证书发放状态通过服务端策略控制学生可见性。这些边界有独立领域测试。

## 认证与令牌

登录接口 `/api/oauth2/token` 接收项目自定义的账号密码 JSON 并签发 JWT Bearer Token。该路径当前提供 JWT 登录功能，完整 OAuth2 授权码、客户端注册、PKCE 和标准 Token Endpoint 协议仍待实现。Token 包含账号主体、角色、部门、签发时间、过期时间和唯一 ID。受保护接口优先解析 `Authorization: Bearer <token>`，验证签名、有效期和账号状态后进入现有业务权限策略。原有 HttpSession 继续兼容，便于已有浏览器会话平滑迁移。前端将 access token 保存在浏览器 localStorage，并在 API 请求和附件下载请求中自动添加 Authorization 请求头，收到 401 时清除令牌并回到登录状态。部署必须通过 `JWT_SECRET` 提供至少 32 字节随机密钥。

退出将当前 JWT 的 jti 写入 MySQL revoked_tokens，重复退出成功，同账号其他设备 token 继续有效。改密和账号停用/启用递增 accounts.token_version，所有旧 JWT 和 Cookie Session 后续请求返回 401。撤销状态持久化，重启后继续生效，过期撤销行在下一次退出事务中清理。

密码核对和认证版本读取通过账户行锁在同一事务内完成，防止并发改密期间旧凭据获得新版本。Session 登录记录相同认证版本。升级前不带版本的 token 和 Session 需重新登录。

schema.sql 在 MySQL 8.0.46 上通过 information_schema 检查后执行幂等 DDL，支持已有 accounts 表与全新空库。认证回归覆盖注销范围、重复注销、改密和停用失效、旧 Session 失效、浏览器 token 清理与重新登录。

## AOP 登录日志与行为埋点

项目使用 Spring AOP 自动记录登录和关键用例行为。`spring-boot-starter-aop` 提供代理基础。登录方法使用 `@TrackLogin` 标记 Session/JWT 渠道和登录或登出动作，登录切面通过 `@Around("@annotation(tracking)")` 只匹配带该注解的方法。行为切面使用 `@TrackBehavior` 标记需要观察的应用用例。两个切面统一捕获结果、异常、请求上下文、耗时和请求 ID，应用服务通过端口写入数据库。

| 3W1H | 项目实现 |
| --- | --- |
| What | `LoginObservationAspect` 根据 `TrackLogin` 注解记录 JWT/Session 登录、登出成功或失败，包括账号、操作、登录方式、IP、User-Agent、设备类型、操作系统、浏览器、会话标识、结果和时间。`BehaviorObservationAspect` 记录工作区读取、业务记录提交和教务批处理，并保存数量、模块、操作类型、结果和耗时。 |
| Where | 登录切面位于 `config/observation`，行为注解位于 `application/observation`，行为切面同样位于 `config/observation`，用例与事务位于 `application`，`JdbcObservationRepository` 位于 `infrastructure/persistence`，数据表是 `login_logs` 和 `behavior_events`。 |
| Why | 登录日志用于追踪认证结果。行为埋点用于后续统计访问量、操作频率、成功率和耗时，为行为分析保留结构化数据。 |
| How | 切面包裹目标方法并生成请求 ID。成功和失败都进入独立的 `REQUIRES_NEW` 事务，业务事务回滚时埋点仍可保留。数据库写入异常只记录受控告警，不改变原业务结果。 |

登录会话标识保存 Session ID 或 JWT `jti`，不保存 JWT 原文。失败原因保存受限业务提示，系统异常统一使用通用提示。IP 归属地、客户端设备 ID 和应用版本在可信来源接入前保持为空。登录日志结构通过 `schema.sql` 幂等扩展已有表并回填既有记录时间。行为埋点采用白名单策略，不保存密码、Bearer Token、表单正文、审批备注或业务记录 ID。管理员可以通过 `GET /api/observability/logins?limit=50` 和 `GET /api/observability/behaviors?limit=50` 查询最近记录，查询条数限制为 1–200。登录日志与行为埋点只允许启用状态的管理员读取。

## 可配置业务与存储

`catalog.txt` 定义业务模块的字段和默认流程。`BusinessRecord` 承载可配置字段，MySQL `records.content` 保存 JSON。账号、附件、审计、通知和流水使用独立表与仓储。各业务的专用约束位于规则策略中。

当前保留统一记录数据库模型，支持已有数据与自定义字段。院校特有数据标准、业务查询规模、专业领域实体及其索引需要在实际数据和联调要求下继续完善。架构层的分离为后续替换仓储、细化业务实体和扩展查询提供明确边界。

## 前端职责

```text
views / features / components
       ↓
services / router / utils
       ↓
stores / api / config
       ↓
types
```

- `api/http.ts` 统一 JSON 请求、二进制附件下载、超时和会话过期反馈。
- `stores/workspace.ts` 保存工作区业务数据，提供按模块查询的派生状态。
- `stores/ui.ts` 保存弹窗、选中项、提示和表单上下文。
- `router/navigation.ts` 负责地址栏导航、权限入口和滚动位置。
- `services/workspaceActions.ts` 编排写入、刷新、批量操作和撤销。
- `services/documentExports.ts` 处理 CSV、Word、打印及材料归档。
- `features/records` 维护可配置业务的列表、表单、审核详情和导入打印工具。
- `views` 为首页、账号、消息、统计和课表提供独立页面入口。
- `components` 放置跨页面复用的基础交互组件。

页面和功能组件不得直接调用 `api/http.ts`，后端请求集中在 `services`；基础组件不得依赖页面或功能模块。状态仓库只维护状态和派生数据，业务动作由服务编排。

## 扩展规则

增加业务专有校验时，扩展 `domain/service/rules` 中对应策略，并在 `kinds()` 声明负责的业务。新增策略通过 `DomainConfiguration` 装配，重复业务注册会在启动时失败。

增加基础设施能力时，在 `domain/port` 定义契约，在 `infrastructure` 编写实现。应用层使用端口接口。增加页面时，将契约放在 `types`，请求放在 `api`，页面及专用组件放在 `views` 或 `features`。

## 自动约束

`LayerDependencyTest` 使用 ArchUnit 检查领域层框架独立、控制器只依赖应用入站端口、应用端口和 DTO 不暴露领域实体、应用层依赖方向、基础设施依赖方向及 JDBC 使用范围。

`frontend/scripts/check-architecture.mjs` 使用 TypeScript 解析器检查前端相对导入、层间引用、页面通过服务调用后端、统一请求入口和依赖循环。

现有外部接口路径保持兼容，Playwright 使用独立数据库回归跨角色审批、选课、成绩、附件、批量回滚、快照和证书，以及桌面和手机页面。
