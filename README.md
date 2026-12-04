# SampleFlow · 检测样品全生命周期追踪平台

基于 Vue 3 + Spring Boot 3 的前后端分离企业级业务管理系统，实现样品从接收、登记、二维码身份标识、入库流转、检测任务、结果审核到报告生成的全生命周期追踪。

## 功能特性

- **样品全生命周期**：登记 → 二维码 → 入库 → 流转交接 → 检测任务 → 结果审核 → 报告，四套独立状态机（样品/任务/审核/交接）
- **二维码/条形码凭证**：独立凭证实体，支持生成、扫描验证、撤销、补发，含有效期、扫描次数、防重放（nonce）、扫描审计
- **权限控制**：5 角色 RBAC + 方法级 `@PreAuthorize` + 乐观锁防并发
- **文件上传**：阿里云 OSS / 本地存储双模式
- **一键启动**：后端托管前端产物，访问 8080 即可

## 技术栈

| 端 | 技术 |
|---|---|
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router · ECharts · html5-qrcode |
| 后端 | Java 17 · Spring Boot 3 · Spring Security · JWT · MyBatis-Plus · MySQL 8 · Redis · ZXing · 阿里云 OSS · Knife4j |

## 目录结构

```
SampleFlow/
├── sampleflow-backend/          # 后端 Spring Boot 3
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/sampleflow/
│       │   ├── common/          # 统一响应、异常处理
│       │   ├── config/          # 配置、数据初始化器
│       │   ├── controller/      # REST 接口
│       │   ├── entity/          # 17 张表实体
│       │   ├── enums/           # 状态机枚举
│       │   ├── mapper/          # MyBatis-Plus Mapper
│       │   ├── security/        # JWT、认证授权
│       │   └── service/         # 业务服务
│       └── resources/
│           ├── application.yml
│           └── db/schema.sql    # 数据库初始化脚本
└── sampleflow-frontend/         # 前端 Vue 3
    └── src/
        ├── styles/tokens.css    # 设计令牌（Slate 单色系）
        ├── components/          # 通用组件
        ├── layout/              # 主布局
        ├── router/              # 路由
        ├── stores/              # Pinia 状态
        ├── views/               # 页面
        └── utils/               # 请求封装
```

## 快速启动

### 环境要求

| 依赖 | 版本 | 必需 |
|---|---|---|
| JDK | 17+ | ✅ |
| Maven | 3.6+ | ✅ |
| MySQL | 8.0+（utf8mb4） | ✅ |
| Node.js | 18+ | 仅前端开发/首次构建需要 |
| Redis | 6.0+ | 可选（后端依赖已引入，本地开发可不启动） |

### 1. 初始化数据库（需要创建的数据库）

系统共使用 **1 个 MySQL 数据库**（`sampleflow`），内含 **20 张表**。无需手动逐条建表——仓库已提供一份完整脚本，执行即可完成建库 + 建表 + 初始化数据（5 个角色、5 个演示账号、4 个检测项目、4 个样品分类、4 个存放位置）。

| 数据库 | 用途 | 说明 |
|---|---|---|
| `sampleflow` | 业务数据库 | 20 张表：系统管理域 5 张 + 样品业务域 5 张 + 检测业务域 6 张 + 通用域 4 张（含凭证、扫码日志） |

#### 方式 A：命令行执行（推荐）

```bash
# 进入后端目录，执行建库建表脚本
mysql -uroot -p --default-character-set=utf8mb4 < sampleflow-backend/src/main/resources/db/schema.sql
```

> 输入你的 MySQL root 密码后回车，脚本会自动 `CREATE DATABASE sampleflow` 并建立全部 20 张表。

#### 方式 B：在 DataGrip 中执行

1. 用 DataGrip 连接到你的 MySQL 实例；
2. 打开仓库中的 `sampleflow-backend/src/main/resources/db/schema.sql`（或 `docs/database/SampleFlow数据库初始化脚本.sql`，两者内容一致）；
3. 选中文件全部内容，点击运行（`Ctrl+Enter` / 绿色三角按钮）。

#### 需要执行的 SQL 一览（核心）

脚本会自动执行以下等价语句（无需手动输入，仅供参考了解执行内容）：

```sql
-- ① 建库
CREATE DATABASE IF NOT EXISTS sampleflow DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE sampleflow;

-- ② 建表（共 20 张，此处仅示例 3 张，完整内容见 schema.sql）
--    sys_department 部门表
--    sys_role       角色表
--    sys_user       用户表（密码为 BCrypt 加密）
--    sys_user_role  用户角色关联表
--    sys_wx_binding 微信小程序绑定表
--    sample_category / sample_location / sample / sample_transfer / sample_storage
--    test_item / test_task / test_result / test_review / test_report / test_report_item
--    qr_credential / qr_scan_log / file_record / operation_log
CREATE TABLE sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码',
    role_name   VARCHAR(32)  NOT NULL COMMENT '角色名称',
    description VARCHAR(255) NULL COMMENT '角色描述',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB COMMENT='角色信息';

-- ③ 初始化角色（5 个）
INSERT INTO sys_role (role_code, role_name, description) VALUES
('ADMIN',        '系统管理员',   '平台整体管理'),
('SAMPLE_ADMIN', '样品管理员',   '样品接收、登记、二维码、入库、出库、交接'),
('TESTER',       '检测人员',     '执行检测任务、录入结果、提交'),
('REVIEWER',     '审核人员',     '审核检测结果、退回、填写意见'),
('LAB_LEADER',   '实验室负责人', '创建并分配检测任务');

-- ④ 初始化演示账号（密码均为 sampleflow123，已加密）
INSERT INTO sys_user (username, password, real_name, department_id, status) VALUES
('admin',    '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '系统管理员', 1, 1),
('sample',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '样品管理员', 1, 1),
('tester',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '检测人员',   1, 1),
('reviewer', '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '审核人员',   1, 1),
('leader',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '实验室负责人', 1, 1);
```

> **提示**：脚本中的 `sys_user` 表密码已用 BCrypt 加密；即使不执行初始化数据，后端启动时 `DataInitializer` 也会自动创建上述 5 个角色与账号。

#### 校验

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='sampleflow';  -- 应返回 20
SELECT username, real_name FROM sampleflow.sys_user;   -- 应看到 5 个账号
```

### 2. 配置数据库连接

数据库连接配置在 `sampleflow-backend/src/main/resources/application.yml`，默认读取环境变量 `DB_PASSWORD`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/sampleflow?...&characterEncoding=UTF-8&...
    username: root
    password: ${DB_PASSWORD:root}   # 优先读环境变量，未设置则回退 root
```

启动前请设置数据库密码环境变量（任选其一）：

- **Windows（CMD）**：`set DB_PASSWORD=你的密码`
- **Windows（PowerShell）**：`$env:DB_PASSWORD="你的密码"`
- **Linux/macOS**：`export DB_PASSWORD=你的密码`
- **IDEA**：在 Run Configuration 的 Environment variables 中添加 `DB_PASSWORD=你的密码`

> 也可复制 `application-local.yml.example` 为 `application-local.yml` 填入密码，再以 `-Dspring.profiles.active=local` 启动。**切勿把真实密码提交到 Git。**

#### OSS 文件上传（可选）

文件上传默认走本地 `./uploads`；配置 AccessKey 后自动切换到阿里云 OSS。凭据仅通过环境变量注入，勿写入仓库：

```bash
export OSS_ACCESS_KEY_ID=<你的AccessKeyId>
export OSS_ACCESS_KEY_SECRET=<你的AccessKeySecret>
# 如需强制本地存储：export OSS_ENABLED=false
```

Windows CMD 用 `set OSS_ACCESS_KEY_ID=...` / `set OSS_ACCESS_KEY_SECRET=...`；PowerShell 用 `$env:OSS_ACCESS_KEY_ID="..."`。当前配置为地域节点 `oss-cn-beijing.aliyuncs.com`、存储空间 `sample-flow`，可在 `application.yml` 的 `sampleflow.oss` 下调整。未配置密钥时始终回退本地存储。

### 3. 一键启动（推荐）

后端在 **8080 端口同时托管前端构建产物**，因此只需启动后端即可使用完整应用，无需单独启动前端服务。

**方式 A：IDE 一键运行**

在 IntelliJ IDEA 中打开 `sampleflow-backend`，直接运行 `SampleFlowApplication` 主类即可。

**方式 B：Maven 命令**

```bash
cd sampleflow-backend
mvn spring-boot:run
```

**方式 C：打包后运行（java -jar）**

```bash
cd sampleflow-backend
mvn clean package -DskipTests        # 自动把前端产物打进 jar
java -jar target/sampleflow-backend-1.0.0.jar
```

启动后浏览器直接打开：

- 应用入口：<http://localhost:8080>
- 接口文档：<http://localhost:8080/doc.html>

> 前端静态资源按以下优先级加载（见 `StaticResourceConfig`）：
> 1. `sampleflow-frontend/dist` 目录（相对后端模块，开发时改动即时生效）；
> 2. jar 内 `classpath:/static/`（`mvn package` 打包时由 `maven-resources-plugin` 自动复制进 jar，`java -jar` 可独立运行）。
>
> 若尚未构建前端产物且不想现在构建，可用 `-Dfrontend.dist.skip=true` 跳过复制，仅做纯后端开发。

### 4. （可选）前端热更新开发模式（:5173）

需要修改前端代码并热更新调试时，才单独启动 Vite：

```bash
cd sampleflow-frontend
npm install
npm run build                       # 或 npm run dev 热更新
```

`npm run build` 生成 `dist` 产物供后端托管；`npm run dev` 启动 5173 开发服务器，已配置 `/api` 代理到 8080。**日常使用无需此步骤**，直接访问 8080 即可。

## 微信小程序（移动端扫码）

小程序工程位于 `sampleflow-miniprogram/`，承载移动端扫码核验场景（Web 端已移除摄像头扫码）。

### 1. 后端需注入 AppSecret

AppSecret 属于密钥，**只能通过环境变量注入**，不写入仓库：

```bash
# Windows CMD
set WX_APP_SECRET=你的AppSecret
# PowerShell
$env:WX_APP_SECRET="你的AppSecret"
# Linux/macOS
export WX_APP_SECRET=你的AppSecret
```

AppID 已在 `application.yml` 中配置（AppID 不是密钥）。启动后访问 `http://localhost:8080/api/mini/ping`，三项均为 `true` 即配置正确。

### 2. 导入小程序

1. 微信开发者工具 → 导入项目 → 目录选 `sampleflow-miniprogram`（AppID 已写入 `project.config.json`）；
2. 「详情 → 本地设置」勾选**不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书**；
3. 确认后端已启动，编译后在模拟器中操作：微信一键登录 → 输入系统账号（如 `sample` / `sampleflow123`）完成绑定 → 扫码或手动输入 token 核验。

### 3. 真机调试

手机访问不到 `localhost`。把 `sampleflow-miniprogram/utils/config.js` 的 `BASE_URL` 改为电脑局域网地址（如 `http://192.168.1.10:8080`），并确保手机与电脑同一网段、防火墙放行 8080。生产环境必须改为已备案的 HTTPS 域名。

### 4. 数据库

小程序相关表为 `sys_wx_binding`（绑定关系）。新建库直接用 `schema.sql`；已有库执行增量脚本：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < docs/database/migration_01_wx_binding.sql
mysql -uroot -p --default-character-set=utf8mb4 < docs/database/migration_02_scan_log_nullable.sql
```

`migration_02` 把 `qr_scan_log.credential_id` 改为可空，使「凭证无效」的扫码也能留痕（否则无效扫码不产生任何审计记录）。

### 5. 两套码的区别（「凭证无效」多半是这个原因）

系统里有两种外观相同、用途不同的码：

| 码 | 生成入口 | 内容 | 能否用于扫码核验 |
|---|---|---|---|
| 样品身份码 | 样品列表 → 行尾「二维码」 | `sample.qr_token` | ❌ 仅标识样品身份 |
| 凭证码 | 凭证管理 →「生成凭证」→ 码图 | `qr_credential.credential_token` | ✅ 唯一有效 |

小程序扫码接口只认凭证码。误扫样品码时后端返回 `SAMPLE_CODE` 并提示对应样品编号，不会再笼统报「凭证无效」。

### 6. 演示数据

`docs/database/demo_data_20_samples.sql` 可插入 20 条样品（覆盖食品与水质，含各状态分布）；`docs/database/demo_data_20_credentials.md` 是对应的样品与凭证对照表，含可直接粘贴到「手动输入 token」的凭证 token。

### 7. 二维码链接前缀

后端生成二维码时使用的访问前缀由 `sampleflow.qr.base-url` 控制，默认 `http://localhost:5173/#/sample/scan/`。**前端端口或部署域名变化时必须同步修改**，否则 Web 端点开二维码会跳到错误地址（小程序只取链接末段作为 token，不受影响）。

## 演示账号（密码均为 `sampleflow123`）

| 账号 | 角色 | 说明 |
|---|---|---|
| admin | 系统管理员 | 用户/角色/部门/日志管理 |
| sample | 样品管理员 | 样品登记/二维码/入库/交接 |
| tester | 检测人员 | 领取任务/录入结果/提交 |
| reviewer | 审核人员 | 审核通过/退回 |
| leader | 实验室负责人 | 创建并分配检测任务（新增角色） |

## 设计规范

视觉遵循《前端视觉格调设计规范（Slate 单色系）》，核心主张：

> **装饰只用中性色，彩色只承载语义。视觉秩序靠明度、字重、面积建立，而不是色相。**

- 设计令牌见 `sampleflow-frontend/src/styles/tokens.css`
- 状态标签统一「灰底 + 语义圆点」
- 侧边栏深色渐变 + 实心白选中态
- 主按钮深中性色，危险操作白底红字

## 项目设计文档

详见 `docs/项目设计文档.md`（页面结构、信息架构、状态机、数据组织、接口规范）。
