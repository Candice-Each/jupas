# RightPick JUPAS 2.0 (Vue 3 + Java Spring Boot 3 + MySQL + HiRAG) 完整修正版

已整合最新确认的业务规则与架构要求：
- **全部 37 种 JUPAS 计分规则**（`jupas_calculation_methods_2026` ID 1–37）
- **11 维度动态佔重引擎**（`DynamicWeightingService`：基础总重 104，根据「工作元素重要性排序」1–3 / 4–6 位动态调整 DSE 成绩 14→34/24、工作范畴 5→40/25、兴趣领域/科目 12→30，以及专业人士导向学科加权）
- **HiRAG 追分建议接口**（`HiRagAdviceService`：对接 HiRAG HTTP 服务，未配置地址时自动降级提示）
- **RP-Formula Excel 一键转 SQL 导入脚本**（`scripts/import_rp_formula.py`，直接读取 `jupas_calculation_methods_2026`、`jupas_programmes_2026`、`jupas_weight_2026` 三个工作表）
- **AI 抓取独立草稿表**（`jupas_programmes_draft`，人工核对后再发布至正式库）
- **已修复此前全部编译问题**（`ApiKeyFilter` 引号转义 + `JupasRuleEngineService` 静态导入 `DISCLAIMER`）

## 快速启动
1. **初始化 MySQL（Windows CMD 务必加 `--default-character-set=utf8mb4`）**
   ```bash
   mysql -u root -p --default-character-set=utf8mb4 < database/schema.sql
   mysql -u root -p --default-character-set=utf8mb4 rightpick_jupas < database/seed_sample.sql
   ```
   拿到完整 `RP-Formula.xlsx` 后，可一键生成全量导入 SQL：
   ```bash
   python scripts/import_rp_formula.py RP-Formula.xlsx database/seed_full.sql
   mysql -u root -p --default-character-set=utf8mb4 rightpick_jupas < database/seed_full.sql
   ```
2. **启动 Java 后端（端口 8080）**
   修改 `backend/src/main/resources/application.yml` 中的 MySQL 密码与 HiRAG 地址后运行：
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   Swagger 接口文档：`http://localhost:8080/swagger-ui.html`
3. **启动 Vue 3 前端（端口 5173）**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
