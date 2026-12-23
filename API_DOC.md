# RightPick JUPAS 2.0 REST API 规范（v2）

- **Base URL**: `http://<host>:8080/v1`
- **Swagger UI**: `http://<host>:8080/swagger-ui.html`
- **鉴权**: 请求头携带 `X-API-Key: <your-key>`（`/v1/health` 免鉴权）
- **统一返回**: `{ "code": "OK", "message": "success", "data": ..., "disclaimer": "..." }`

## 核心四大业务功能接口

| 功能模块 | 接口 | 核心能力 |
| :--- | :--- | :--- |
| **功能 A：20 大意向落差分析** | `POST /v1/jupas/gap-analysis` | 上限 20 门意向课程；返回 `gapStatus`、`gapLabel`（已达标/边缘/欠X分/未符合要求）、`formulaBreakdown` 与可选 AI 追分建议 |
| **功能 B：±1 分动态模拟器** | `POST /v1/jupas/simulate` | 核心科及选修科 ±1 分毫秒级全库重算；返回 `newlyEligibleCount`、`newlyEligibleCodes`、`upgradedToSafeCount`、`rippleSummary` 连锁反应摘要及 `diffs` |
| **功能 C：Top 20 推荐与计分透视** | `POST /v1/jupas/top20?sortMode=best_fit` | 结合 6 型人格（`personalityScores`）+ 问卷多维属性接近度（`expectedAttributes`）+ 11 维动态佔重（`workPriorityRanks`）+ DSE 成绩；输出 `steps` 权重明细与 `formulaBreakdown` 逐步算式 |
| **功能 D：全合资格学科目录** | `POST /v1/jupas/eligible` | 全库横向扫描（兼容 450+ 课程），过滤不合资格及严重低于收分线课程（`hideFarBelow`/`minScoreRatio`），支持按 `institution`、`disciplineType`、`categoryId` 筛选及按 `personality`/`attribute`/`best_fit`/`selectivity` 排序 |
| **AI 追分建议与多轮追问** | `POST /v1/jupas/ai-chat` | 独立慢接口，基于确定性算分结果生成单科追分建议与多轮问答 |

## 易维护后台与数据接口（Admin-Friendly）

| 接口 | 说明 |
| :--- | :--- |
| `GET /v1/jupas/meta` | 获取科目、院校、计分法字典（前端零硬编码） |
| `GET /v1/jupas/programmes` / `/{jupasCode}` | 分页检索与单课权重详情 |
| `POST /v1/jupas/weights-preview` | 11 维动态佔重规则实时预览 |
| `POST /v1/jupas/questionnaire` / `GET` | 问卷提交入库与查询 |
| `POST /v1/admin/profiles/upsert` / `GET /{jupasCode}` | **一键批量导入/更新**由 Master1 问卷聚合的专业属性画像 JSON |
| `POST/GET /v1/admin/drafts` & `POST /{draftId}/review` | LLM 抓取的年度 JUPAS 变更草稿审核流（`APPROVE`/`REJECT`） |
| `GET /v1/health` | 数据库连通性、课程/权重数与 AI 配置健康检查 |
