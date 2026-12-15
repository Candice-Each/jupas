USE rightpick_jupas;

TRUNCATE TABLE university_grade_scales;

INSERT INTO university_grade_scales (institution, jupas_code, dse_grade, converted_score)
SELECT u.institution, u.jupas_code, s.dse_grade, s.converted_score
FROM (
  SELECT 'HKU' AS institution, '' AS jupas_code, 'BONUS_8_5' AS scale_type
  UNION ALL SELECT 'CUHK',    '',       'BONUS_8_5'
  UNION ALL SELECT 'PolyU',   '',       'BONUS_8_5'
  UNION ALL SELECT 'CityU',   '',       'BONUS_8_5'
  UNION ALL SELECT 'HKUST',   '',       'HKUST_8_5'
  UNION ALL SELECT 'CUHK',    'JS4501', 'STD_7'
  UNION ALL SELECT 'CUHK',    'JS4502', 'STD_7'
  UNION ALL SELECT 'HKBU',    '',       'STD_7'
  UNION ALL SELECT 'LU',      '',       'STD_7'
  UNION ALL SELECT 'EdUHK',   '',       'STD_7'
  UNION ALL SELECT 'HKMU',    '',       'STD_7'
  UNION ALL SELECT 'HSUHK',   '',       'STD_7'
  UNION ALL SELECT 'HKSYU',   '',       'STD_7'
  UNION ALL SELECT 'TWC',     '',       'STD_7'
  UNION ALL SELECT 'SFU',     '',       'STD_7'
  UNION ALL SELECT 'THEi',    '',       'STD_7'
  UNION ALL SELECT 'UOWCHK',  '',       'STD_7'
  UNION ALL SELECT 'CHU_HAI', '',       'STD_7'
) u
JOIN (
  SELECT 'BONUS_8_5' AS scale_type, '5**' AS dse_grade, 8.5 AS converted_score
  UNION ALL SELECT 'BONUS_8_5', '5*',       7.0
  UNION ALL SELECT 'BONUS_8_5', '5',        5.5
  UNION ALL SELECT 'BONUS_8_5', '4',        4.0
  UNION ALL SELECT 'BONUS_8_5', '3',        3.0
  UNION ALL SELECT 'BONUS_8_5', '2',        2.0
  UNION ALL SELECT 'BONUS_8_5', '1',        1.0
  UNION ALL SELECT 'BONUS_8_5', 'U',        0.0
  UNION ALL SELECT 'BONUS_8_5', 'Attained', 0.0

  UNION ALL SELECT 'HKUST_8_5', '5**',      8.5
  UNION ALL SELECT 'HKUST_8_5', '5*',       7.0
  UNION ALL SELECT 'HKUST_8_5', '5',        5.5
  UNION ALL SELECT 'HKUST_8_5', '4',        4.0
  UNION ALL SELECT 'HKUST_8_5', '3',        3.0
  UNION ALL SELECT 'HKUST_8_5', '2',        2.0
  UNION ALL SELECT 'HKUST_8_5', '1',        0.0
  UNION ALL SELECT 'HKUST_8_5', 'U',        0.0
  UNION ALL SELECT 'HKUST_8_5', 'Attained', 0.0

  UNION ALL SELECT 'STD_7',     '5**',      7.0
  UNION ALL SELECT 'STD_7',     '5*',       6.0
  UNION ALL SELECT 'STD_7',     '5',        5.0
  UNION ALL SELECT 'STD_7',     '4',        4.0
  UNION ALL SELECT 'STD_7',     '3',        3.0
  UNION ALL SELECT 'STD_7',     '2',        2.0
  UNION ALL SELECT 'STD_7',     '1',        1.0
  UNION ALL SELECT 'STD_7',     'U',        0.0
  UNION ALL SELECT 'STD_7',     'Attained', 0.0
) s ON u.scale_type = s.scale_type;

-- 校验未匹配院校（无输出即全部命中）
SELECT DISTINCT institution AS unmatched_institution
FROM jupas_programmes
WHERE institution NOT IN (SELECT DISTINCT institution FROM university_grade_scales);