USE rightpick_jupas;

-- 37 种计分方法（来自 jupas_calculation_methods_2026 截图）
INSERT INTO jupas_calculation_methods (calculation_method_id, name) VALUES
(1, 'Best 5'),
(2, 'Best 6'),
(3, 'Best 4'),
(4, 'Best 5 只計甲類'),
(5, 'Best 5 數學與M1/M2只計一科'),
(6, '3C+2X'),
(7, 'E+Best4'),
(8, 'E+Best5'),
(9, 'E+M+Best3'),
(10, 'E+M+Best3 + HKUST第6科%'),
(11, 'E+M+Best3 + 0.2×6th'),
(12, 'E+M+Best4 + 0.2×7th'),
(13, 'E+M+M1/M2+Best2'),
(14, 'E+M+M1/M2+Best3 + 0.2×7th'),
(15, 'E+M+X+2S + HKUST第6科%'),
(16, 'E+M+X+2S 最多2科加權 + HKUST第6科%'),
(17, 'E+M+2X(S)+1S'),
(18, 'E+M+2X(S)+1S + HKUST第6科%'),
(19, 'E+M+Sci+Best2'),
(20, 'E+M/M1/M2+Sci+Best3'),
(21, 'E+M+Best3 或 E+M+指定科+Best2 + HKUST第6科%'),
(22, 'C+E+Best3'),
(23, 'C+E+Best3 + PolyU第6科10%'),
(24, 'C+E+M+Best2'),
(25, 'C+Best4'),
(26, 'M+Best4'),
(27, 'M+M1/M2+Best3'),
(28, 'C+E+M+Bio/Chem+Best2 不計M1/M2'),
(29, 'C+E+M+Bio/Chem+Best1'),
(30, 'Bio/Chem+Best4'),
(31, 'Best 5 + PolyU第6科10%'),
(32, 'Best 5 + 0.5×6th'),
(33, 'E+C+Best3 + HKUST第6科%'),
(34, 'E+M+Best4'),
(35, 'E+M+4S'),
(36, 'E+M+X(S)+3S'),
(37, 'E+Best3')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 样例课程（严格取自截图可见行，缺失字段留 NULL）
INSERT INTO jupas_programmes (
  programme_id, category_id, institution, jupas_code, name_en, name_zh,
  calculation_method_id, median, lower_quartile,
  personality_w, personality_s, personality_c, personality_i, personality_r, personality_e
) VALUES
(224, 8, 'HKU', 'JS6004', 'Bachelor of Arts in Architectural Studies', '建築學文學士', 1, 29.000, 28.000, 0, 1, 0, 1, 1, NULL),
(228, 8, 'HKU', 'JS6054', 'Bachelor of Arts', '文學士', 7, 35.000, 34.000, 1, 0, 1, 1, 0, NULL),
(251, 8, 'HKU', 'JS6456', 'Bachelor of Medicine and Bachelor of Surgery', '內外全科醫學士', 2, 44.000, 42.000, 0, 1, 0, 0, 1, NULL),
(281, 3, 'LU',  'JS7101', 'Bachelor of Arts (Honours) in Chinese', '中文(榮譽)文學士', 1, 25.845, 25.270, 0, 0, 0, 0, 1, NULL),
(7263, NULL, 'CUHK', 'JS4412', 'Mechanical and Automation Engineering', '機械與自動化工程學', 2, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)
ON DUPLICATE KEY UPDATE name_zh = VALUES(name_zh);

-- 样例权重（来自 jupas_weight_2026 截图中的 JS4412）
INSERT INTO jupas_weights (
  jupas_code, calculation_method_id, chi, eng, math_cp, math_m1, math_m2,
  clit, liteng, chist, econ, ers, geog, hist, ths, bio, chem, phy
) VALUES
('JS4412', 2, 1.00, 1.00, 1.50, 1.75, 1.75, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.50, 1.50, 1.50)
ON DUPLICATE KEY UPDATE math_cp = VALUES(math_cp);

-- TODO: 待业务方确认后插入 university_grade_scales、university_min_requirements 及完整 450+ 课程数据
