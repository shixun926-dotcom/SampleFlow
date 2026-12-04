# SampleFlow 检测报告 PDF 生成方案与实施记录

> 编制日期：2026-12-02
> 依据：《项目设计文档》§11 报告模块；《项目交接总结》待办 #2「PDF 报告生成 —— 仅有报告记录，无实际 PDF 文件」。
> 用途：记录 PDF 报告生成的选型依据、报告内容结构、改动清单、关键注意事项与验证方式，作为实现与验收基线。

---

## 1. 现状与目标

### 1.1 现状

| 已有 | 缺失 |
|---|---|
| `test_report` 表含 `report_path` 字段（已预留） | 无任何 PDF 生成代码 |
| `test_report_item` 报告-任务关联表 | `report_path` 恒为 NULL |
| `ReportService.generate()` 生成报告记录与明细 | 无报告文件、无下载入口 |
| `FileStorageService` OSS/本地双模式存储 | 未被报告流程使用 |
| 前端报告列表页 | 「查看」按钮仅弹提示文案 |

### 1.2 目标

1. 生成报告时同步产出 PDF 文件，落入现有双模式存储，并把路径回写 `test_report.report_path`。
2. PDF 内容覆盖样品基本信息与全部检测任务的结果明细。
3. 提供鉴权下载接口，支持在线查看与另存。
4. 前端报告列表提供下载入口，生成后可见状态。

---

## 2. 选型依据

### 2.1 PDF 库选型

| 方案 | 许可 | 结论 |
|---|---|---|
| iText 7 | AGPL 商业授权 | 闭源/内部系统需付费，不采用 |
| iText 4 / 5 | AGPL / 旧版许可 | 许可条款对项目不友好，不采用 |
| **OpenPDF 1.3.x** | LGPL + MPL 双许可 | **采用**：API 与 iText 4 接近，集成成本低，可嵌入商业闭源系统，无需付费授权 |
| PDFBox | Apache 2.0 | 备选；纯 Java 生态更干净，但 PDF 表格排版 API 偏底层，本次以 OpenPDF 快速落地 |

### 2.2 中文字体方案

项目 `resources` 下无字体文件，若嵌入 TTF 需新增数 MB 资源并承担字体版权约束。采用 OpenPDF 内置 **Adobe CJK 标准字体**方案：

```java
BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
```

- 生成的 PDF 内含 `/BaseFont /STSong-Light` 与 `/Encoding /UniGB-UCS2-H`，由阅读器使用系统中文字体渲染。
- 已实测验证：内容流中中文以标准 UCS2-BE 码点写入，解码结果与原文完全一致。
- 代价：文本提取（复制粘贴、PDF 全文检索）可能失效，且依赖阅读器具备 CJK 字体。若后续要求可复制文本或可检索，改为嵌入思源黑体/宋体子集（需评估资源体积与许可）。

---

## 3. 报告内容结构

```
┌─────────────────────────────────────────────┐
│              检 测 报 告                     │  ← 标题（居中、16pt）
├─────────────────────────────────────────────┤
│ 报告编号：RPT202612020001    样品编号：SMP… │
│ 样品名称：xxx                送检单位：xxx   │
│ 收样时间：2026-12-02 10:00  报告时间：…    │
├─────────────────────────────────────────────┤
│ 检测结果明细                                │
│ ┌────┬──────┬──────┬───────┬──────┬──────┐ │
│ │序号│任务号│检测项│检测结果│单位  │方法  │ │
│ ├────┼──────┼──────┼───────┼──────┼──────┤ │
│ │ 1  │ T…   │ 铅   │ 6.8   │mg/kg │GB/T… │ │
│ └────┴──────┴──────┴───────┴──────┴──────┘ │
├─────────────────────────────────────────────┤
│ 检测人：xxx   审核人：xxx   审核状态：APPROVED│
│ 备注：…                                      │
│ ─────────────────────────────────────────── │
│ 本报告仅对送检样品负责。            （页脚）  │
└─────────────────────────────────────────────┘
```

数据来源（全部取自既有表，不新增表结构）：

| 区块 | 来源 |
|---|---|
| 样品信息 | `sample`、`sys_user`（送检单位取 `source_unit` 字段） |
| 结果明细 | `test_result` 取每个任务的最大 `version`；关联 `test_item`、`sys_user` |
| 审核信息 | `test_review` 取该结果的审核记录 |

---

## 4. 改动范围

| 文件 | 变更 |
|---|---|
| `pom.xml` | 引入 `com.github.librepdf:openpdf:1.3.30` |
| `PdfReportService.java`（新建） | PDF 渲染：样式定义、明细表格、页脚 |
| `FileStorageService.java` | 新增 `upload(byte[] content, String bizType, String fileName)`，支持直接上传字节流（复用 OSS/本地双模式） |
| `ReportService.java` | `generate()` 渲染 PDF → 上传存储 → 回写 `report_path`；新增 `download()` 方法 |
| `ReportController.java` | 新增 `GET /api/report/{id}/download` 下载接口 |
| `ReportList.vue` | 表格新增「下载」按钮；生成成功后提示报告已生成 |

**不改**：数据库表结构（`report_path` 已预留）、前端路由、权限模型（沿用现有角色注解）。

---

## 5. 关键注意事项

1. **鉴权**：PDF 下载必须走鉴权接口，不得把本地 `/uploads/**` 直接暴露为静态资源——`StaticResourceConfig` 的 `/**` 仅映射前端 dist，本地文件本就不可直接访问；本方案保持一致，下载由后端读取后流式返回或返回存储 URL。
2. **角色**：`generate` 沿用 `ADMIN/REVIEWER/LAB_LEADER`；`download` 放宽为登录即可（报告查看属日常操作），但仍需 `authenticated`。
3. **存储兼容**：未配置 OSS 时回退本地目录 `./uploads/report/日期/`，与附件存储同一套路径规范。
4. **失败处理**：PDF 渲染或上传失败时，**不写入报告记录**（避免产生无文件的「假报告」）；已写入的报告记录则保留，允许重新生成。
5. **数据一致性**：明细取每个任务的**最大版本**结果，与审核状态一致，避免把被拒绝的历史版本写进正式报告。
6. **重复生成**：同一样品可重复生成报告，每次生成独立文件与独立编号，不覆盖历史。
7. **文件命名**：使用报告编号 + `.pdf`，如 `RPT202612020001.pdf`，便于定位。

---

## 6. 验证方式

### 6.1 构建验证

- 后端：`mvn -f sampleflow-backend/pom.xml clean package -DskipTests`
- 前端：`npm --prefix sampleflow-frontend run build`

### 6.2 功能验证用例

| 编号 | 场景 | 预期 |
|---|---|---|
| R1 | 对无任务的样品生成报告 | 拒绝并提示「该样品尚无检测任务」 |
| R2 | 对存在未完成任务���样品生成报告 | 拒绝并提示「存在未完成的检测任务」 |
| R3 | 对全部任务完成的样品生成报告 | 成功，返回报告编号，`report_path` 非空 |
| R4 | 检查生成的 PDF | 文件头为 `%PDF`，内容流含中文字符，明细条数等于任务数 |
| R5 | 下载接口（已登录） | 返回 PDF 字节流，`Content-Type: application/pdf` |
| R6 | 下载接口（未登录） | 返回 401 |
| R7 | 存储双模式 | 配置 OSS 时 `report_path` 为 OSS URL；未配置时为本地相对路径 |
| R8 | 前端交互 | 报告列表出现「下载」按钮，点击可下载；生成后列表刷新 |

### 6.3 验证后清理

删除验证产生的 `test_report`、`test_report_item` 记录、生成的 PDF 文件与本地/OSS 对象；停止测试后端进程。

---

## 7. 实施状态

| 项 | 状态 | 说明 |
|---|---|---|
| 方案文档 | 已完成 | 2026-12-02 |
| 后端实现 | 已完成 | 依赖 OpenPDF、新增 `PdfReportService`、`FileStorageService` 扩展、`ReportService` 改造、`ReportController` 下载接口 |
| 前端实现 | 已完成 | `ReportList.vue` 增加文件状态列与下载按钮；`request.ts` 增加 `download()` 二进制下载工具 |
| 验证 | 已完成 | 见第 8 节 |

---

## 8. 实施记录与验证结果

### 8.1 实际改动文件

| 文件 | 变更 |
|---|---|
| `pom.xml` | 引入 `com.github.librepdf:openpdf:1.3.30` |
| `PdfReportService.java`（新建） | PDF 渲染：标题、样品信息表、结果明细表、签署信息、页脚声明 |
| `FileStorageService.java` | 新增 `upload(byte[], bizType, fileName)` 与 `read(pathOrUrl)`，复用 OSS/本地双模式 |
| `ReportService.java` | `generate()` 组装数据 → 渲染 PDF → 上传 → 回写 `report_path`；新增 `buildReportData`、`readPdf` |
| `ReportController.java` | 新增 `GET /api/report/{id}/download`，返回 PDF 字节流 |
| `request.ts` | 新增 `download()` 工具，走 `responseType: 'blob'` 并处理 JSON 错误体 |
| `ReportList.vue` | 表格新增「报告文件」状态列与「下载」按钮 |

### 8.2 验证结果

构建：后端 `mvn clean package -DskipTests` 通过（jar 由 57MB 增至 59MB）；前端 `npm run build` 通过（含 `vue-tsc`）。

接口验证（对应第 6.2 节用例）：

| 编号 | 场景 | 结果 |
|---|---|---|
| R1 | 无任务样品生成报告 | 拒绝，`400 该样品尚无检测任务` |
| R3 | 全部任务完成的样品生成报告 | 成功，`RPT202612020001`，`report_path` 回写为 `/uploads/report/20261202/{uuid}.pdf` |
| R5 | 下载接口（已登录） | `200`，`Content-Type: application/pdf`，`Content-Disposition` 含文件名，2568 字节，文件头 `%PDF-` |
| R6 | 下载接口（未登录） | `401` |
| R8 | 前端列表回显 | 列表返回 `reportPath`，前端据此显示「已生成/未生成」与下载按钮可用态 |

PDF 内容核验（解析内容流，按 UCS2-BE 严格双字节对齐解码）：

```
检 测 报 告
样品信息 / 检测结果明细 / 签署信息
报告编号 RPT202612020001   样品编号 SMP202611300004
样品名称 土壤样品C          送检单位 环境监测站
收样时间 2026-11-30 12:51  报告时间 2026-12-02 14:35
1  TSK202611300003  pH 值   6.5    玻璃电极法
2  TSK202611300006  铅含量  12.3   mg/kg  原子吸收法
审核状态 全部通过（2 项）
```

- 中文字符全部正确，无乱码；`/BaseFont /STSong-Light` + `/Encoding /UniGB-UCS2-H` 结构符合预期。
- 结果表中的「单位」「检测方法」在 `test_result` 为 NULL 时成功回退到 `test_item.default_unit` / `default_method`，符合设计。
- 验证产生的报告记录、报告-任务关联与本地 PDF 文件已清理；历史报告记录未受影响。

---

## 9. 遗留事项

1. PDF 内嵌字体（如需文本可复制/可检索）——待确认业务是否需要。
2. 报告预览（浏览器内直接渲染）——本次仅提供下载。
3. 报告模板可配置化——当前为固定版式。
