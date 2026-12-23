-- RightPick JUPAS 2.0 MySQL 8.0 Schema (Updated with Questionnaire & Relaxed Import Constraints)
CREATE DATABASE IF NOT EXISTS rightpick_jupas
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE rightpick_jupas;

-- 1. 计分方法字典表 (jupas_calculation_methods_2026)
CREATE TABLE IF NOT EXISTS jupas_calculation_methods (
  calculation_method_id INT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  rule_config_json JSON NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. JUPAS 正式课程表 (jupas_programmes_2026)
CREATE TABLE IF NOT EXISTS jupas_programmes (
  programme_id INT PRIMARY KEY,
  category_id INT NULL,
  institution VARCHAR(32) NOT NULL,
  jupas_code VARCHAR(16) NOT NULL UNIQUE,
  name_en VARCHAR(255) NULL,
  name_zh VARCHAR(255) NULL,
  calculation_method_id INT NOT NULL,
  upper_quartile DECIMAL(8,3) NULL,
  median DECIMAL(8,3) NULL,
  lower_quartile DECIMAL(8,3) NULL,
  average_score DECIMAL(8,3) NULL,
  status INT DEFAULT 0,
  remark_en TEXT NULL,
  remark_zh TEXT NULL,
  min_requirements_json JSON NULL,
  personality_w TINYINT NULL,
  personality_s TINYINT NULL,
  personality_c TINYINT NULL,
  personality_i TINYINT NULL,
  personality_r TINYINT NULL,
  personality_e TINYINT NULL,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_institution (institution),
  INDEX idx_category (category_id),
  INDEX idx_method (calculation_method_id)
) ENGINE=InnoDB;

-- 3. 学科权重表 (jupas_weight_2026) — 移除严格外键，避免权重表包含额外课程代码时报错 ERROR 1452
CREATE TABLE IF NOT EXISTS jupas_weights (
  id INT PRIMARY KEY AUTO_INCREMENT,
  jupas_code VARCHAR(16) NOT NULL UNIQUE,
  calculation_method_id INT NULL,
  chi DECIMAL(4,2) DEFAULT 1.00,
  eng DECIMAL(4,2) DEFAULT 1.00,
  math_cp DECIMAL(4,2) DEFAULT 1.00,
  ls_csd DECIMAL(4,2) DEFAULT 1.00,
  math_m1 DECIMAL(4,2) DEFAULT 1.00,
  math_m2 DECIMAL(4,2) DEFAULT 1.00,
  clit DECIMAL(4,2) DEFAULT 1.00,
  liteng DECIMAL(4,2) DEFAULT 1.00,
  chist DECIMAL(4,2) DEFAULT 1.00,
  econ DECIMAL(4,2) DEFAULT 1.00,
  ers DECIMAL(4,2) DEFAULT 1.00,
  geog DECIMAL(4,2) DEFAULT 1.00,
  hist DECIMAL(4,2) DEFAULT 1.00,
  ths DECIMAL(4,2) DEFAULT 1.00,
  bio DECIMAL(4,2) DEFAULT 1.00,
  chem DECIMAL(4,2) DEFAULT 1.00,
  phy DECIMAL(4,2) DEFAULT 1.00,
  extra_weights_json JSON NULL,
  INDEX idx_weight_code (jupas_code)
) ENGINE=InnoDB;

-- 4. 12 校 DSE 等级换算表
CREATE TABLE IF NOT EXISTS university_grade_scales (
  id INT PRIMARY KEY AUTO_INCREMENT,
  institution VARCHAR(32) NOT NULL,
  dse_grade VARCHAR(16) NOT NULL COMMENT '5**, 5*, 5, 4, 3, 2, 1, U, Attained',
  converted_score DECIMAL(5,2) NOT NULL,
  UNIQUE KEY uk_uni_grade (institution, dse_grade)
) ENGINE=InnoDB;

-- 5. 12 校通用最低入学门槛表
CREATE TABLE IF NOT EXISTS university_min_requirements (
  institution VARCHAR(32) PRIMARY KEY,
  min_requirements_json JSON NOT NULL
) ENGINE=InnoDB;

-- 6. 问卷与校友调研表 (对应 Master1 / Google Form 完整结构)
CREATE TABLE IF NOT EXISTS questionnaire_responses (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  email VARCHAR(255) NOT NULL,
  first_name VARCHAR(64) NOT NULL,
  last_name VARCHAR(64) NOT NULL,
  masked_name VARCHAR(64) NOT NULL COMMENT '姓名（如陳大X）',
  university_name VARCHAR(128) NULL,
  sid_prefix VARCHAR(16) NULL COMMENT 'sid前四个字符',
  programme_full_name VARCHAR(255) NULL,
  jupas_code VARCHAR(16) NULL,
  entry_year VARCHAR(16) NULL,
  year_of_study VARCHAR(32) NULL,
  siblings_count VARCHAR(16) NULL,
  dse_grades_json JSON NOT NULL,
  physics_topics_json JSON NULL,
  interest_fields_json JSON NOT NULL,
  interest_subjects_json JSON NOT NULL,
  uni_opinions_json JSON NULL,
  uni_life_goals_json JSON NULL,
  dept_opinions_json JSON NULL,
  work_priorities_json JSON NOT NULL COMMENT '14项工作重视度(0-10)，用于自动推导动态佔重排位',
  graduate_section_json JSON NULL COMMENT '毕业生选填区块',
  personality_w TINYINT NULL,
  personality_s TINYINT NULL,
  personality_c TINYINT NULL,
  personality_i TINYINT NULL,
  personality_r TINYINT NULL,
  personality_e TINYINT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_q_jupas (jupas_code),
  INDEX idx_q_email (email)
) ENGINE=InnoDB;

-- 7. Phase 3 AI 抓取独立草稿表（与正式库隔离）
CREATE TABLE IF NOT EXISTS jupas_programmes_draft (
  draft_id BIGINT PRIMARY KEY AUTO_INCREMENT,
  jupas_code VARCHAR(16) NOT NULL,
  source_url VARCHAR(512) NULL,
  review_status ENUM('DRAFT', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'DRAFT',
  reviewer VARCHAR(64) NULL,
  payload_json JSON NOT NULL,
  diff_summary_json JSON NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  reviewed_at DATETIME NULL,
  INDEX idx_draft_status (review_status),
  INDEX idx_draft_code (jupas_code)
) ENGINE=InnoDB;

-- 8. 商业对外 API Key 管理表
CREATE TABLE IF NOT EXISTS api_clients (
  id INT PRIMARY KEY AUTO_INCREMENT,
  client_name VARCHAR(128) NOT NULL,
  api_key VARCHAR(128) NOT NULL UNIQUE,
  rate_limit_per_min INT DEFAULT 60,
  is_active TINYINT(1) DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;


-- 7. 专业多维属性画像表（由 Master1 在读/毕业生问卷聚合生成，供 Top 20 属性向量接近度匹配）
CREATE TABLE IF NOT EXISTS jupas_programme_profiles (
  jupas_code VARCHAR(16) PRIMARY KEY,
  sample_size INT NOT NULL DEFAULT 0,
  graduate_sample_size INT NOT NULL DEFAULT 0,
  attributes_json JSON NOT NULL,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 兼容旧表：若 jupas_programmes 尚未包含学科分类 type 列，可手动执行：
-- ALTER TABLE jupas_programmes ADD COLUMN type VARCHAR(64) NULL AFTER personality_e;
