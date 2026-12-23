# RightPick JUPAS 450+ 課程自動補全流水線

本工具用於自動抓取全港 12 間 JUPAS 院校（8 大 + HKMU + SSSDP）缺失的 ~270+ 門課程，結合官方收分 PDF 與 Agnes LLM 批量結構化，自動校驗後匯出可直接匯入 MySQL／Excel 的標準資料（**絕不覆蓋現有 182 門課**）。

## 快速開始（Windows）

```powershell
# 1. 解壓到 D:\GitHub\jupas\scripts\jupas_450_pipeline 並進入目錄
cd D:\GitHub\jupas\scripts\jupas_450_pipeline

# 2. 安裝依賴
pip install -r requirements.txt

# 3. 複製環境變數並填入你的 AGNES_API_KEY
copy .env.example .env
# 編輯 .env 填入 AGNES_API_KEY=sk-...

# 4. （可選）將各大學官方 Admission Scores PDF 放入 data\pdfs\ 目錄

# 5. 一鍵執行全流程（自動跳過 j.xlsx 既有的 182 門課）
python run_all.py --xlsx "D:\GitHub\jupas\j.xlsx"
```

## 輸出成果（位於 `output/` 目錄）
1. `jupas_missing_ready.xlsx`：與 `j.xlsx` 同結構的兩表（`jupas_programmes_2026` + `jupas_weight_2026`）。
2. `insert_missing_programmes.sql`：使用 `INSERT IGNORE`，安全匯入 MySQL，不改動既有 182 門課。
3. `review_anomalies.xlsx`：自動校驗篩出的異常課程（通常僅佔 5%–10%），人工只需抽檢此表。

## 斷點續傳與單步執行
- `step1_crawl_jupas.py` 與 `step3_llm_extract.py` 均支援斷點續傳，中斷後重跑會自動跳過已完成課程。
- 若想把結果直接送進本機後端草稿審核隊列，執行 `python step4_validate_and_export.py --push-drafts`。
