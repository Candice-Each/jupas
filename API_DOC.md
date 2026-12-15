# RightPick JUPAS 2.0 API 交付文档（v1）

- **基础地址（Base URL）**：`http://<host>:8080/v1`
- **交互式 Swagger 文档**：`http://<host>:8080/swagger-ui.html`（OpenAPI JSON：`/v3/api-docs`）
- **数据格式**：`Content-Type: application/json; charset=UTF-8`
- **鉴权方式**：开启 `jupas.business.api-key-auth-enabled: true` 后，除 `/v1/health` 外均需在请求头携带 `X-API-Key: <your-key>`；`/v1/jupas/ai-chat` 内置每分钟 20 次防刷上限。

---

## 一、统一返回格式与错误码

所有接口均返回统一 JSON 外壳，便于前端直接处理：

```json
{
  "code": "OK",
  "message": "success",
  "data": { },
  "disclaimer": "数据基于历年收生统计，仅供参考，最终收生要求及计分方法以各大学及 JUPAS 官方最新公布为准。"
}
```

| HTTP 状态码 | `code` | 含义 |
| :--- | :--- | :--- |
| 200 | `OK` | 请求成功 |
| 400 | `INVALID_PARAMETER` / `BAD_REQUEST` | 入参缺失或格式错误 |
| 401 | `MISSING_API_KEY` / `INVALID_API_KEY` | 缺少或无效的 `X-API-Key` |
| 404 | `PROGRAMME_NOT_FOUND` / `DRAFT_NOT_FOUND` | 课程或草稿不存在 |
| 429 | `RATE_LIMIT_EXCEEDED` | 触发每分钟限流保护 |
| 500 | `INTERNAL_ERROR` | 服务内部异常 |

---

## 二、全部 15 个接口清单

### 1. 基础数据与课程查询（3 个只读 `GET` 接口）

| # | 方法与路径 | 说明 | 关键参数 |
| :--- | :--- | :--- | :--- |
| 1 | `GET /v1/jupas/meta` | 获取 DSE 24 科字典、等级列表、院校列表与计分方法 | 无 |
| 2 | `GET /v1/jupas/programmes` | 检索 JUPAS 课程列表（支持分页与多条件筛选） | Query: `institution`, `categoryId`, `keyword`, `page`(默认0), `size`(默认50) |
| 3 | `GET /v1/jupas/programmes/{jupasCode}` | 查询单门课完整详情、官方备注与各科权重 | Path: `jupasCode`（如 `JS4501`） |

### 2. 核心确定性算分引擎（5 个毫秒级 `POST` 接口，不含 AI）

| # | 方法与路径 | 说明 | 关键入参 |
| :--- | :--- | :--- | :--- |
| 4 | `POST /v1/jupas/gap-analysis` | **Feature A**：最多 20 门目标课程落差分析与算式透视 | `grades`, `workPriorityRanks`, `targetJupasCodes`(≤20) |
| 5 | `POST /v1/jupas/simulate` | **Feature B**：成绩微调模拟（对比调分前后分数与状态） | `baseInput`, `adjustments`（如 `{"ENG": 1, "PHY": -1}`） |
| 6 | `POST /v1/jupas/weights-preview` | 11 维度动态佔重实时计算与触发规则预览 | Body: `{"高薪": 1, "快樂": 2, "成為專業人士": 3}` |
| 7 | `POST /v1/jupas/top20` | **Feature C**：全库 Top 20 智能推荐 | Query: `sortMode`（`selectivity` / `best_fit` / `safe_first` / `stretch`）；Body: `StudentScoresRequest` |
| 8 | `POST /v1/jupas/eligible` | **Feature D**：全库合资格课程目录与排序 | `studentInput`, `institution`, `categoryId`, `sortBy`（`selectivity` / `best_fit` / `institution`） |

**核心算分请求示例（`POST /v1/jupas/top20?sortMode=selectivity`）**：

```json
{
  "grades": {
    "CHI": "5",
    "ENG": "5",
    "MATH_CP": "5**",
    "PHY": "5",
    "CHEM": "5",
    "BIO": "5"
  },
  "workPriorityRanks": {
    "高薪": 1,
    "成為專業人士": 2,
    "快樂": 3
  }
}
```

### 3. AI 升学顾问（1 个独立慢接口）

| # | 方法与路径 | 说明 | 关键入参 |
| :--- | :--- | :--- | :--- |
| 9 | `POST /v1/jupas/ai-chat` | 基于单门课确定性算分结果调用 HiRAG/LLM，统一承接首轮追分建议与多轮追问 | `jupasCode`, `grades`, `workPriorityRanks`, `history`, `question` |

**请求示例**：

```json
{
  "jupasCode": "JS6004",
  "grades": { "CHI": "5", "ENG": "5", "MATH_CP": "5", "PHY": "5", "CHEM": "5", "BIO": "5" },
  "history": [
    { "role": "user", "content": "我离中位数还差多少？" },
    { "role": "assistant", "content": "你当前总分..." }
  ],
  "question": "如果把英文提到 5* 会稳阵吗？"
}
```

### 4. 问卷采集与甲方运维后台（6 个接口）

| # | 方法与路径 | 说明 | 关键参数 |
| :--- | :--- | :--- | :--- |
| 10 | `POST /v1/jupas/questionnaire` | 提交 Master1 问卷入库并返回推导画像（兼容旧路径 `/questionnaire/submit`） | `email`, `firstName`, `lastName`, `maskedName`, `dseGrades`, `interestFields`, `interestSubjects`, `workPriorities` 等 |
| 11 | `GET /v1/jupas/questionnaire` | 查询已提交的问卷样本 | Query: `jupasCode`, `entryYear`, `email` |
| 12 | `POST /v1/admin/drafts` | 提报课程数据变更草稿（AI 抓取或人工录入） | `jupasCode`, `sourceUrl`, `payloadJson`, `diffSummaryJson` |
| 13 | `GET /v1/admin/drafts` | 查询草稿列表 | Query: `status`（`DRAFT` / `APPROVED` / `REJECTED`） |
| 14 | `POST /v1/admin/drafts/{draftId}/review` | 审批草稿（通过或驳回） | Body: `{"action": "APPROVE", "reviewer": "admin"}` |
| 15 | `GET /v1/health` | 系统健康检查（DB 连通、课程/权重数、AI 配置状态，免鉴权） | 无 |

---

## 三、架构设计要点（交接说明）

1. **快慢彻底隔离**：5 个规则算分接口全部为本地毫秒级计算，强制关闭同步 AI 调用；AI 能力统一收口到 `/v1/jupas/ai-chat`，避免拖垮全库计算。
2. **问卷与推荐解耦**：`POST /v1/jupas/questionnaire` 仅负责入库与输出动态权重画像，前端拿到结果后按需再调 `/v1/jupas/top20`。
3. **前端零硬编码**：通过 `/v1/jupas/meta` 与 `/v1/jupas/programmes` 下发所有字典和课程清单，后续年度更新只需更新数据库即可生效。
4. **轻量防刷保护**：`ApiKeyFilter` 内置按分钟限流与 AI 接口 20 次/分钟保护，可直接部署公网交付甲方。
