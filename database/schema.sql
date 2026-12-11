-- RightPick JUPAS 2.0 MySQL 8.0 Schema
CREATE DATABASE IF NOT EXISTS rightpick_jupas
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE rightpick_jupas;

-- 1. 计分方法字典表 (jupas_calculation_methods_2026)
CREATE TABLE IF NOT EXISTS jupas_calculation_methods (
  calculation_method_id INT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  -- TODO: 确认细则后可补充规则 JSON（如先加权/先挑科、第6科比例等）
  rule_config_json JSON NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. JUPAS 正式课程表 (jupas_programmes_2026)
CREATE TABLE IF NOT EXISTS jupas_programmes (
  programme_id INT PRIMARY KEY,
  category_id INT NULL COMMENT 'TODO: 需确认与学科范畴名称映射表关系',
  institution VARCHAR(32) NOT NULL,
  jupas_code VARCHAR(16) NOT NULL UNIQUE,
  name_en VARCHAR(255) NOT NULL,
  name_zh VARCHAR(255) NOT NULL,
  calculation_method_id INT NOT NULL,
  upper_quartile DECIMAL(8,3) NULL COMMENT '现有表为0，待确认是否启用',
  median DECIMAL(8,3) NULL,
  lower_quartile DECIMAL(8,3) NULL,
  average_score DECIMAL(8,3) NULL COMMENT '现有表为0，待确认是否启用',
  status INT DEFAULT 0,
  remark_en TEXT NULL,
  remark_zh TEXT NULL,
  -- 结构化最低入学门槛 JSON（待从 remark 清洗补齐）
  min_requirements_json JSON NULL,
  personality_w TINYINT NULL,
  personality_s TINYINT NULL,
  personality_c TINYINT NULL,
  personality_i TINYINT NULL,
  personality_r TINYINT NULL,
  personality_e TINYINT NULL COMMENT 'TODO: 截图截断，待完整表补齐',
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_institution (institution),
  INDEX idx_category (category_id),
  CONSTRAINT fk_prog_method FOREIGN KEY (calculation_method_id)
    REFERENCES jupas_calculation_methods(calculation_method_id)
) ENGINE=InnoDB;

-- 3. 学科权重表 (jupas_weight_2026)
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
  -- 其余选修科（BAFS/ICT/VA/DAT 等）扩展字段
  extra_weights_json JSON NULL,
  CONSTRAINT fk_weight_prog FOREIGN KEY (jupas_code)
    REFERENCES jupas_programmes(jupas_code) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 4. 12 校 DSE 等级换算表 (TODO: 待业务方确认后填入数据)
CREATE TABLE IF NOT EXISTS university_grade_scales (
  id INT PRIMARY KEY AUTO_INCREMENT,
  institution VARCHAR(32) NOT NULL,
  dse_grade VARCHAR(16) NOT NULL COMMENT '5**, 5*, 5, 4, 3, 2, 1, U, Attained',
  converted_score DECIMAL(5,2) NOT NULL,
  UNIQUE KEY uk_uni_grade (institution, dse_grade)
) ENGINE=InnoDB;

-- 5. 12 校通用最低入学门槛表 (TODO: 待业务方确认后填入数据)
CREATE TABLE IF NOT EXISTS university_min_requirements (
  institution VARCHAR(32) PRIMARY KEY,
  min_requirements_json JSON NOT NULL
) ENGINE=InnoDB;

-- 6. Phase 3 AI 抓取独立草稿表（与正式库隔离，人工核对后再发布）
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

-- 7. 商业对外 API Key 管理表
CREATE TABLE IF NOT EXISTS api_clients (
  id INT PRIMARY KEY AUTO_INCREMENT,
  client_name VARCHAR(128) NOT NULL,
  api_key VARCHAR(128) NOT NULL UNIQUE,
  rate_limit_per_min INT DEFAULT 60,
  is_active TINYINT(1) DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
