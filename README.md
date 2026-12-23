# RightPick JUPAS 升学匹配系统

基于 37 种 JUPAS 院校计分规则、11 维度动态佔重、六型人格（W/S/C/I/R/E）与课程多维属性画像的升学分析与志愿推荐系统。

## 目录结构

```text
rightpick-jupas/
├── README.md
├── API_DOC.md
├── backend/                     # Spring Boot 3.2.5 (Java 17)
│   ├── application.yml
│   ├── pom.xml
│   └── src/
│       ├── RightPickApplication.java
│       ├── api/                 # REST 控制器、DTO、鉴权与全局异常处理
│       ├── core/                # 规则引擎、11维动态佔重、画像匹配、AI 顾问服务
│       └── data/                # JPA 实体与数据访问层
├── frontend/                    # Vue 3 + Vite 前端（含繁體詳細算式透視）
│   ├── index.html
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── App.vue
│       ├── api.js
│       └── main.js
├── sql/                         # MySQL 8.0 完整初始化脚本（按序号执行）
│   ├── 01_schema.sql
│   ├── 02_reference_data.sql
│   ├── 03_programmes.sql
│   ├── 04_subject_weights.sql
│   └── 05_programme_profiles.sql
└── scripts/                     # 数据导入与采集脚本
    ├── build_programme_profiles.py
    ├── import_excel_data.py
    └── crawler/
```

## 快速启动

### 1. 初始化数据库（MySQL 8.0）

在项目根目录依次执行：

```bat
mysql -u root -p --default-character-set=utf8mb4 < sql/01_schema.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/02_reference_data.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/03_programmes.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/04_subject_weights.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/05_programme_profiles.sql
```

### 2. 启动后端（端口 8080）

检查 `backend/application.yml` 中的数据库连接密码与 LLM API Key 后运行：

```bat
cd backend
mvn spring-boot:run
```

### 3. 启动前端（端口 5173）

```bat
cd frontend
npm install
npm run dev
```

浏览器访问 `http://localhost:5173`，Swagger 接口文档见 `http://localhost:8080/swagger-ui.html`。
