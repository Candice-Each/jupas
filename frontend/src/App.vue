<template>
  <div class="app-shell">
    <header class="topbar">
      <div class="brand-row">
        <div>
          <h1 class="brand-title">
            <span class="brand-right">Right</span><span class="brand-pick">Pick</span>
            <span class="brand-ver">JUPAS 2.0</span>
          </h1>
          <p class="sub">37 种规则引擎 · 11 维度动态佔重 · 录取门槛排序 · AI 追分建议</p>
        </div>
        <span class="status-pill" :class="{ busy: loading }">
          {{ loading ? '计算中...' : '引擎就绪' }}
        </span>
      </div>
    </header>

    <div v-if="errorMsg" class="error-banner">
      <span>{{ errorMsg }}</span>
      <button class="btn-close" @click="errorMsg = ''">×</button>
    </div>

    <!-- DSE 成绩输入 & ±1 模拟器面板 -->
    <section class="card">
      <div class="section-head">
        <h2>DSE 科目组合与成绩输入</h2>
        <div class="head-actions">
          <button class="btn" @click="clearSubjects" :disabled="loading || !subjectList.length">清空科目</button>
          <button class="btn orange" @click="runAll" :disabled="loading || !subjectList.length">
            {{ loading ? '计算中...' : '开始计算全库' }}
          </button>
        </div>
      </div>

      <!-- 常见 DSE 科目组合快捷切换（切换后可任意增删科目或改等级） -->
      <div class="preset-bar">
        <span class="priority-label">快捷科目组合：</span>
        <button
          v-for="p in subjectPresets"
          :key="p.id"
          :class="['preset-pill', { active: activePresetId === p.id }]"
          :disabled="loading"
          @click="applyPreset(p)"
        >{{ p.name }}</button>
      </div>

      <!-- 自由添加科目与直接选择等级栏 -->
      <div class="add-subject-bar">
        <select v-model="newSubject" class="text-input">
          <option value="" disabled>选择要添加的 DSE 科目...</option>
          <option
            v-for="opt in availableSubjects"
            :key="opt.code"
            :value="opt.code"
          >{{ opt.label }} ({{ opt.code }})</option>
        </select>
        <select v-model="newGrade" class="text-input grade-select">
          <option v-for="g in gradeOptions" :key="g" :value="g">{{ g }}</option>
        </select>
        <button class="btn blue" @click="addSubject" :disabled="!newSubject">添加科目</button>
      </div>

      <div v-if="subjectList.length" class="grades-grid">
        <div v-for="subj in subjectList" :key="subj" class="grade-chip">
          <div class="chip-top">
            <span class="subj-name">{{ subjectLabel(subj) }}</span>
            <button class="chip-del" title="移除该科目" @click="removeSubject(subj)">×</button>
          </div>
          <select
            class="grade-inline-select full"
            :value="grades[subj]"
            :disabled="loading"
            @change="onDirectGradeChange(subj, $event.target.value)"
          >
            <option v-for="g in gradeOptions" :key="g" :value="g">{{ g }}</option>
          </select>
        </div>
      </div>
      <p v-else class="empty-tip">尚未添加任何科目。请在上方选择你的 DSE 科目与等级（不预设科目），添加后点击「开始计算全库」。</p>

      <!-- 工作元素重要性排序（触发动态佔重） -->
      <div class="priority-bar">
        <span class="priority-label">工作元素排位前 3（动态调整 11 维佔重）：</span>
        <label
          v-for="item in priorityOptions"
          :key="item"
          class="check-pill"
          :class="{ checked: selectedTopPriorities.includes(item) }"
        >
          <input type="checkbox" :value="item" v-model="selectedTopPriorities" @change="runAll" />
          {{ item }}
        </label>
      </div>

      <div v-if="weightProfile && weightProfile.triggeredRules?.length" class="info-banner blue">
        <strong>动态佔重生效</strong>（总重 {{ weightProfile.totalWeight }}）：{{ weightProfile.triggeredRules.join('；') }}
      </div>

      <!-- JUPAS 六型人格（W/S/C/I/R/E）匹配调节 -->
      <div class="personality-box">
        <div class="personality-head">
          <label class="check-pill" :class="{ checked: usePersonality }">
            <input type="checkbox" v-model="usePersonality" @change="runAll" />
            启用 JUPAS 六型人格匹配（W / S / C / I / R / E）
          </label>
          <template v-if="usePersonality">
            <button
              v-for="pp in personalityPresets"
              :key="pp.name"
              class="quick-chip"
              :disabled="loading"
              @click="applyPersonalityPreset(pp.scores)"
            >{{ pp.name }}</button>
          </template>
        </div>
        <div v-if="usePersonality" class="personality-grid">
          <div v-for="t in personalityTraits" :key="t.code" class="trait-item">
            <div class="trait-top">
              <span><strong>{{ t.code }}</strong> · {{ t.label }}</span>
              <span class="score-num">{{ personalityScores[t.code] }}</span>
            </div>
            <input
              type="range"
              min="0"
              max="100"
              step="5"
              v-model.number="personalityScores[t.code]"
              @input="onPersonalityInput"
            />
          </div>
        </div>
      </div>

      <!-- 功能 B：改分连锁反应提示条 -->
      <div v-if="simSummary" class="info-banner ripple-banner">
        <div>
          <strong>改分连锁反应：</strong>{{ simSummary.headline }}
          <span v-if="simSummary.statusChanges?.length">；{{ simSummary.statusChanges.join('；') }}</span>
        </div>
        <button class="btn-close-dark" @click="simSummary = null">×</button>
      </div>

    </section>

    <nav class="tabs">
      <button :class="['tab', { active: activeTab === 'top20' }]" @click="activeTab = 'top20'">
        A. 方案
      </button>
      <button :class="['tab', { active: activeTab === 'gap' }]" @click="activeTab = 'gap'">
        B. 落差分析
      </button>
      <button :class="['tab', { active: activeTab === 'eligible' }]" @click="activeTab = 'eligible'">
        C. 全合资格清单 ({{ filteredEligibleItems.length }})
      </button>
    </nav>

    <!-- 功能 A -->
    <section v-if="activeTab === 'gap'" class="card">
      <div class="row-gap">
        <label class="field-label">意向 JUPAS 代码（逗号分隔，最多 20 个）：</label>
        <input v-model="targetCodesText" class="text-input grow" :placeholder="DEFAULT_TARGET_CODES" />
        <button class="btn blue" @click="runGapOnly" :disabled="loading">分析意向</button>
      </div>

      <table class="data-table" v-if="gapResults.length">
        <thead>
          <tr>
            <th>JUPAS</th>
            <th>大学 / 课程</th>
            <th>计分公式</th>
            <th>加权总分</th>
            <th>中位数 / 下四分位</th>
            <th>状态与 AI 追分建议</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in gapResults" :key="item.jupasCode">
            <td><strong class="code-tag">{{ item.jupasCode }}</strong></td>
            <td>
              <span class="uni-tag">{{ item.institution }}</span>
              {{ item.nameZh || item.jupasCode }}
            </td>
            <td>{{ item.calculationMethodName }}</td>
            <td><strong class="score-num">{{ item.weightedTotal ?? '待配置' }}</strong></td>
            <td>{{ item.median ?? '-' }} / {{ item.lowerQuartile ?? '-' }}</td>
            <td>
              <div class="status-row">
                <span :class="['badge', item.gapStatus]">{{ formatStatus(item.gapStatus) }}</span>
                <span v-if="item.gapToMedian != null" :class="['badge', gapDiffClass(item.gapToMedian)]">
                  {{ formatGapDiff(item.gapToMedian) }}
                </span>
                <span v-if="item.professionalBoostApplied" class="badge orange-soft">专业优先</span>
                <button
                  class="btn-ai"
                  @click="fetchAiAdvice(item)"
                  :disabled="aiLoading[item.jupasCode]"
                >
                  {{ aiLoading[item.jupasCode] ? 'AI 生成中...' : (item.aiAdvice ? '重新生成建议' : 'AI 追分建议') }}
                </button>
              </div>
              <div v-if="item.formulaBreakdown" class="formula-mini">
                <div class="formula-mini-head" @click="toggleExpand('gap_' + item.jupasCode)">
                  <strong>算式透視：</strong><code>{{ item.formulaBreakdown }}</code>
                  <span class="link-toggle">{{ expanded['gap_' + item.jupasCode] ? '收起詳解 ▲' : '展開繁體含義 ▼' }}</span>
                </div>
                <div v-if="expanded['gap_' + item.jupasCode]" class="explain-grid" style="margin-top:8px;">
                  <div class="explain-item"><strong>① 錄取落差算式：</strong>{{ buildGapFormulaZh(item) }}</div>
                  <div class="explain-item"><strong>② 跨校門檻率含義：</strong>{{ buildSelectivityFormulaZh(item) }}</div>
                  <div class="explain-item"><strong>③ 綜合匹配度算式：</strong>{{ buildMatchFormulaZh(item) }}</div>
                  <div class="explain-item" v-if="item.steps && item.steps.length">
                    <strong>④ 逐科明細：</strong>
                    <span v-for="(s, si) in item.steps" :key="si" class="step-chip">
                      {{ s.subject }}({{ s.rawGrade }}→{{ s.convertedScore }}×{{ s.weight }}={{ s.weightedScore }}｜{{ formatRoleZh(s.role) }})
                    </span>
                  </div>
                </div>
              </div>
              <div v-for="(n, idx) in item.notes" :key="idx" class="note-line">{{ n }}</div>
              <div v-if="chatOpen[item.jupasCode] || item.aiAdvice" class="chat-panel">
                <div class="chat-head">
                  <span>RightPick AI 升学顾问（可连续追问）</span>
                  <button class="chat-clear" @click="clearChat(item.jupasCode)">清空对话</button>
                </div>
                <div class="chat-messages">
                  <div
                    v-for="(m, midx) in getMessages(item)"
                    :key="midx"
                    :class="['chat-msg', m.role]"
                  >
                    <span class="msg-role">{{ m.role === 'user' ? '我' : 'AI' }}</span>
                    <div class="msg-bubble">{{ m.content }}</div>
                  </div>
                  <div v-if="aiLoading[item.jupasCode]" class="chat-msg assistant">
                    <span class="msg-role">AI</span>
                    <div class="msg-bubble typing">思考中，正在结合你的 DSE 分数与历年收生数据分析...</div>
                  </div>
                </div>
                <div class="quick-prompts">
                  <button
                    v-for="q in quickQuestions"
                    :key="q"
                    class="quick-chip"
                    :disabled="aiLoading[item.jupasCode]"
                    @click="sendFollowUp(item, q)"
                  >{{ q }}</button>
                </div>
                <div class="chat-input-row">
                  <input
                    v-model="chatInputs[item.jupasCode]"
                    class="chat-input"
                    placeholder="继续追问，例如：英文升到 5* 后稳阵吗？"
                    :disabled="aiLoading[item.jupasCode]"
                    @keyup.enter="sendFollowUp(item)"
                  />
                  <button
                    class="btn blue chat-send"
                    :disabled="aiLoading[item.jupasCode] || !(chatInputs[item.jupasCode] || '').trim()"
                    @click="sendFollowUp(item)"
                  >发送</button>
                </div>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-else class="empty-tip">请输入意向 JUPAS 代码（如 JS6004, JS4412）后点击「分析意向」。</p>
    </section>

    <!-- 功能 C -->
    <section v-if="activeTab === 'top20'" class="card">
      <div class="sort-mode-bar">
        <span class="field-label">排序方案：</span>
        <button
          v-for="m in sortModes"
          :key="m.value"
          :class="['mode-pill', { active: top20SortMode === m.value }]"
          :disabled="loading"
          @click="changeTop20Mode(m.value)"
        >{{ m.label }}</button>
      </div>
      <div class="discipline-bar">
        <span class="field-label">意向学科领域（可多选，不选则按选修科自动优先）：</span>
        <button
          v-for="d in disciplineOptions.filter(x => x.value !== 'all')"
          :key="d.value"
          :class="['preset-pill', { active: selectedPlanDisciplines.includes(d.value) }]"
          @click="togglePlanDiscipline(d.value)"
        >{{ d.label }}</button>
        <button
          v-if="selectedPlanDisciplines.length"
          class="quick-chip"
          @click="selectedPlanDisciplines = []"
        >清除领域筛选</button>
      </div>
      <div v-if="displayedTop20.length">
        <div v-for="(item, idx) in displayedTop20" :key="item.jupasCode" class="prog-item">
          <div class="prog-header" @click="toggleExpand(item.jupasCode)">
            <div class="prog-title">
              <span class="rank-num">#{{ idx + 1 }}</span>
              <strong class="code-tag">{{ item.jupasCode }}</strong>
              <span class="uni-tag">{{ item.institution }}</span>
              <span>{{ item.nameZh || item.jupasCode }}</span>
              <span class="muted">（{{ item.calculationMethodName }}）</span>
              <span v-if="item.professionalBoostApplied" class="badge orange-soft">专业优先</span>
            </div>
            <div class="prog-right">
              <span :class="['badge', item.gapStatus]">{{ formatStatus(item.gapStatus) }}</span>
              <span class="score-pill">
                {{ item.weightedTotal ?? '-' }} / 中位 {{ item.median ?? '-' }}
              </span>
              <span v-if="item.selectivityPct != null" class="sel-pill">
                门槛率 {{ Math.round(item.selectivityPct) }}%
              </span>
              <span v-if="item.compositeRankScore != null" class="fit-pill">
                匹配 {{ item.compositeRankScore }}
              </span>
              <span class="link-toggle">{{ expanded[item.jupasCode] ? '收起算式 ▲' : '算式透视 ▼' }}</span>
            </div>
          </div>
          <div v-if="expanded[item.jupasCode]" class="steps-box">
            <div class="formula-banner" v-if="item.formulaBreakdown">
              <div class="formula-title">【詳細計分算式】（計分規則：{{ item.calculationMethodName }}；先加權再挑選最佳科目）</div>
              <code class="formula-expr">{{ item.formulaBreakdown }}</code>
            </div>
            <table class="data-table" v-if="item.steps && item.steps.length">
              <thead>
                <tr>
                  <th>科目</th>
                  <th>原始等級</th>
                  <th>院校換算分</th>
                  <th>科目權重</th>
                  <th>加權得分</th>
                  <th>計分角色與含義</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="s in item.steps" :key="s.subject + '_' + s.role">
                  <td><strong>{{ s.subject }}</strong></td>
                  <td>{{ s.rawGrade }}</td>
                  <td>{{ s.convertedScore }}</td>
                  <td>×{{ s.weight }}</td>
                  <td><strong class="score-num">{{ s.weightedScore }}</strong></td>
                  <td><span class="badge">{{ formatRoleZh(s.role) }}</span></td>
                </tr>
              </tbody>
            </table>
            <div class="explain-grid">
              <div class="explain-item">
                <strong>① 錄取落差算式：</strong>{{ buildGapFormulaZh(item) }}
              </div>
              <div class="explain-item">
                <strong>② 跨校門檻率含義：</strong>{{ buildSelectivityFormulaZh(item) }}
              </div>
              <div class="explain-item">
                <strong>③ 綜合匹配度算式：</strong>{{ buildMatchFormulaZh(item) }}
              </div>
            </div>
            <div v-if="item.notes && item.notes.length" class="formula-notes">
              <strong>系統核對備註：</strong>{{ item.notes.join('；') }}
            </div>
          </div>
        </div>
      </div>
      <p v-else class="empty-tip">暂无推荐数据，请点击「重新计算全库」。</p>
    </section>

    <!-- 功能 D -->
    <section v-if="activeTab === 'eligible'" class="card">
      <div class="filter-bar">
        <input v-model="filterInstitution" class="text-input" placeholder="按大学筛选（如 HKU / CUHK / CityU）" />
        <select v-model="filterDiscipline" class="text-input">
          <option v-for="d in disciplineOptions" :key="d.value" :value="d.value">{{ d.label }}</option>
        </select>
        <select v-model="sortBy" class="text-input" @change="loadEligible">
          <option value="selectivity">按录取门槛率（高→低）</option>
          <option value="best_fit">按综合匹配度（高→低）</option>
          <option value="institution">按大学分组排序</option>
        </select>
        <button class="btn blue" @click="loadEligible" :disabled="loading">筛选</button>
      </div>
      <table class="data-table" v-if="filteredEligibleItems.length">
        <thead>
          <tr><th>JUPAS</th><th>大學</th><th>課程</th><th>計分法</th><th>總分 / 中位數</th><th>門檻率</th><th>狀態</th><th>算式</th></tr>
        </thead>
        <tbody>
          <template v-for="item in filteredEligibleItems" :key="item.jupasCode">
            <tr>
              <td><strong class="code-tag">{{ item.jupasCode }}</strong></td>
              <td><span class="uni-tag">{{ item.institution }}</span></td>
              <td>{{ item.nameZh || item.jupasCode }}</td>
              <td>{{ item.calculationMethodName }}</td>
              <td><strong class="score-num">{{ item.weightedTotal ?? '-' }}</strong> / {{ item.median ?? '-' }}</td>
              <td>{{ item.selectivityPct != null ? Math.round(item.selectivityPct) + '%' : '-' }}</td>
              <td><span :class="['badge', item.gapStatus]">{{ formatStatus(item.gapStatus) }}</span></td>
              <td>
                <button class="btn-link" @click="toggleExpand('elig_' + item.jupasCode)">
                  {{ expanded['elig_' + item.jupasCode] ? '收起 ▲' : '算式 ▼' }}
                </button>
              </td>
            </tr>
            <tr v-if="expanded['elig_' + item.jupasCode]">
              <td colspan="8" class="elig-expand-cell">
                <div class="formula-banner" v-if="item.formulaBreakdown">
                  <div class="formula-title">【詳細計分算式】（{{ item.calculationMethodName }}；先加權再挑科）</div>
                  <code class="formula-expr">{{ item.formulaBreakdown }}</code>
                </div>
                <div class="explain-grid">
                  <div class="explain-item"><strong>① 錄取落差算式：</strong>{{ buildGapFormulaZh(item) }}</div>
                  <div class="explain-item"><strong>② 跨校門檻率含義：</strong>{{ buildSelectivityFormulaZh(item) }}</div>
                  <div class="explain-item"><strong>③ 綜合匹配度算式：</strong>{{ buildMatchFormulaZh(item) }}</div>
                </div>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
      <p v-else class="empty-tip">当前筛选条件下暂无合资格课程。</p>
    </section>

    <footer class="disclaimer">
      {{ disclaimer || '数据基于历年收生统计，仅供参考，最终收生要求及计分方法以各大学及 JUPAS 官方最新公布为准。' }}
    </footer>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { jupasApi } from './api'

const activeTab = ref('top20')
const loading = ref(false)
const errorMsg = ref('')
const disclaimer = ref('')
const DEFAULT_TARGET_CODES = 'JS6004,JS6054,JS4412'
const targetCodesText = ref('')
const filterInstitution = ref('')
const filterDiscipline = ref('all')
const selectedPlanDisciplines = ref([])
function togglePlanDiscipline(val) {
  const idx = selectedPlanDisciplines.value.indexOf(val)
  if (idx >= 0) selectedPlanDisciplines.value.splice(idx, 1)
  else selectedPlanDisciplines.value.push(val)
}
const disciplineOptions = [
  { value: 'all',      label: '全部学科范畴', keywords: [] },
  { value: 'business', label: '商科 / 金融 / 会计', keywords: ['工商', '商學', '金融', '會計', '經濟', '市場', '管理', '銀行', '保險', '精算', '環球商業', '商業', '酒店', '旅遊'] },
  { value: 'eng_it',   label: '工程 / 电脑 / 科技', keywords: ['工學', '工程', '計算機', '電腦', '資訊', '數據', '人工智能', '科技', '機械', '電子', '土木', '航空', '創新'] },
  { value: 'medical',  label: '医疗 / 护理 / 健康', keywords: ['醫學', '中醫', '中藥', '護理', '藥劑', '牙醫', '獸醫', '生物醫學', '復康', '物理治療', '職業治療', '放射', '視光', '健康', '營養', '公共衛生', '言語'] },
  { value: 'science',  label: '理学 / 数学 / 生命', keywords: ['理學', '科研', '數學', '物理', '化學', '生物', '地球', '環境', '天文', '統計'] },
  { value: 'arts',     label: '人文 / 语言 / 传理', keywords: ['文學', '中文', '中國語言', '英文', '英語', '翻譯', '歷史', '哲學', '宗教', '藝術', '音樂', '新聞', '傳理', '電影', '媒體', '創意', '文化', '人類學'] },
  { value: 'soc_law',  label: '社科 / 法律 / 教育', keywords: ['社會', '心理', '政治', '政政', '地理', '法律', '法學', '教育', '體育', '犯罪', '輔導'] },
  { value: 'arch',     label: '建筑 / 测量 / 设计', keywords: ['建築', '測量', '園境', '城市', '設計', '房地產', '地產'] }
]
const sortBy = ref('selectivity')
const usePersonality = ref(false)
const personalityTraits = [
  { code: 'W', label: '务实执行 (W)' },
  { code: 'S', label: '社交助人 (S)' },
  { code: 'C', label: '创意表达 (C)' },
  { code: 'I', label: '探究分析 (I)' },
  { code: 'R', label: '规范条理 (R)' },
  { code: 'E', label: '领导开拓 (E)' }
]
const personalityScores = reactive({ W: 70, S: 70, C: 70, I: 70, R: 70, E: 70 })
const personalityPresets = [
  { name: '探究理科型 (I/R高)', scores: { W: 40, S: 20, C: 30, I: 95, R: 90, E: 30 } },
  { name: '商业领袖型 (E/W高)', scores: { W: 90, S: 60, C: 40, I: 50, R: 60, E: 95 } },
  { name: '助人社科型 (S/C高)', scores: { W: 30, S: 95, C: 85, I: 40, R: 30, E: 40 } },
  { name: '重置均衡',           scores: { W: 70, S: 70, C: 70, I: 70, R: 70, E: 70 } }
]
let personalityTimer = null
function onPersonalityInput() {
  if (personalityTimer) clearTimeout(personalityTimer)
  personalityTimer = setTimeout(() => {
    runAll()
  }, 180)
}
function applyPersonalityPreset(scores) {
  Object.assign(personalityScores, scores)
  runAll()
}
const top20SortMode = ref('best_fit')
const sortModes = [
  { value: 'best_fit',    label: '精准匹配（冲稳保）' },
  { value: 'selectivity', label: '高门槛优先（最好到最坏）' },
  { value: 'safe_first',  label: '稳阵保底优先（稳阵最好到最坏）' },
  { value: 'stretch',     label: '冲刺博一博（边缘冲刺最好到最坏）' }
]

const priorityOptions = ['高薪', '成為專業人士', '快樂', '工作與生活平衡', '準時下班', '壓力低', '應用過往知識']
const selectedTopPriorities = ref(['成為專業人士'])

const allSubjectCatalog = [
  { code: 'CHI',     label: '中国语文' },
  { code: 'ENG',     label: '英国语文' },
  { code: 'MATH_CP', label: '数学' },
  { code: 'LS_CSD',  label: '公民与社会发展' },
  { code: 'MATH_M1', label: '数学 M1' },
  { code: 'MATH_M2', label: '数学 M2' },
  { code: 'PHY',     label: '物理' },
  { code: 'CHEM',    label: '化学' },
  { code: 'BIO',     label: '生物' },
  { code: 'ECON',    label: '经济' },
  { code: 'BAFS',    label: '企会财 BAFS' },
  { code: 'ICT',     label: '资讯及通讯科技 ICT' },
  { code: 'GEOG',    label: '地理' },
  { code: 'HIST',    label: '历史' },
  { code: 'CHIST',   label: '中国历史' },
  { code: 'CLIT',    label: '中国文学' },
  { code: 'LITENG',  label: '英语文学' },
  { code: 'ERS',     label: '伦理与宗教' },
  { code: 'THS',     label: '旅游与款待' },
  { code: 'VA',      label: '视觉艺术' },
  { code: 'MUSIC',   label: '音乐' },
  { code: 'PE',      label: '体育' },
  { code: 'DAT',     label: '设计与应用科技' }
]
const gradeOptions = ['5**', '5*', '5', '4', '3', '2', '1', 'U', 'Attained']

const subjectPresets = [
  {
    id: 'default_sci',
    name: '默认 · 经典理科 (物化生)',
    grades: { CHI: '5', ENG: '5', MATH_CP: '5', PHY: '5', CHEM: '5', BIO: '5' }
  },
  {
    id: 'eng_it',
    name: '理工 / 工程 IT (M2+物+ICT)',
    grades: { CHI: '5', ENG: '5', MATH_CP: '5', MATH_M2: '5', PHY: '5', ICT: '5' }
  },
  {
    id: 'business',
    name: '商科 / 金融 (M1+经济+BAFS)',
    grades: { CHI: '5', ENG: '5', MATH_CP: '5', MATH_M1: '5', ECON: '5', BAFS: '5' }
  },
  {
    id: 'arts_law',
    name: '文社 / 法政 (中史+世史+地理)',
    grades: { CHI: '5', ENG: '5', MATH_CP: '5', CHIST: '5', HIST: '5', GEOG: '5' }
  },
  {
    id: 'med_top',
    name: '医科组合 (物化生+M2)',
    grades: { CHI: '5', ENG: '5', MATH_CP: '5', MATH_M2: '5', BIO: '5', CHEM: '5', PHY: '5' }
  }
]

const activePresetId = ref('default_sci')
const grades = reactive({ ...subjectPresets[0].grades })

function applyPreset(preset) {
  activePresetId.value = preset.id
  const prevGrades = { ...grades }
  Object.keys(grades).forEach(k => delete grades[k])
  Object.entries(preset.grades).forEach(([k, defaultGrade]) => {
    grades[k] = prevGrades[k] !== undefined ? prevGrades[k] : defaultGrade
  })
  simSummary.value = null
  runAll()
}
const newSubject = ref('')
const newGrade = ref('5')

const subjectList = computed(() => Object.keys(grades))
const availableSubjects = computed(() => allSubjectCatalog.filter(s => !(s.code in grades)))

function subjectLabel(code) {
  const found = allSubjectCatalog.find(s => s.code === code)
  return found ? `${found.label} (${code})` : code
}

function addSubject() {
  if (!newSubject.value) return
  grades[newSubject.value] = newGrade.value
  newSubject.value = ''
  activePresetId.value = 'custom'
}

function removeSubject(code) {
  delete grades[code]
  activePresetId.value = 'custom'
  if (!subjectList.value.length) {
    gapResults.value = []
    top20Results.value = []
    eligibleItems.value = []
    simSummary.value = null
  }
}

function clearSubjects() {
  Object.keys(grades).forEach(k => delete grades[k])
  activePresetId.value = 'custom'
  gapResults.value = []
  top20Results.value = []
  eligibleItems.value = []
  simSummary.value = null
}

async function onDirectGradeChange(subj, val) {
  const prevGrade = grades[subj]
  const prevEligibleCount = eligibleItems.value.length
  const prevGapMap = {}
  gapResults.value.forEach(item => { prevGapMap[item.jupasCode] = item.gapStatus })

  grades[subj] = val
  activePresetId.value = 'custom'
  await runAll()

  const newEligibleCount = eligibleItems.value.length
  const delta = newEligibleCount - prevEligibleCount
  const deltaText = delta > 0
    ? `合资格学科 +${delta} 个（现 ${newEligibleCount} 个）`
    : (delta < 0 ? `合资格学科 ${delta} 个（现 ${newEligibleCount} 个）` : `合资格学科维持 ${newEligibleCount} 个`)

  const statusChanges = []
  gapResults.value.forEach(item => {
    const oldSt = prevGapMap[item.jupasCode]
    if (oldSt && oldSt !== item.gapStatus) {
      statusChanges.push(`${item.jupasCode} 由「${formatStatus(oldSt)}」变为「${formatStatus(item.gapStatus)}」`)
    }
  })
  simSummary.value = {
    headline: `${subjectLabel(subj)} 由 ${prevGrade} 调整为 ${val} 后，${deltaText}`,
    statusChanges
  }
}

const gapResults = ref([])
const top20Results = ref([])
const eligibleItems = ref([])
const weightProfile = ref(null)
const simSummary = ref(null)
const expanded = reactive({})
const aiLoading = reactive({})
const chatOpen = reactive({})
const chatHistories = reactive({})
const chatInputs = reactive({})
const quickQuestions = [
  '哪一科升一级性价比最高？',
  '放 Band A 还是 Band B 更稳？',
  '面试和备选课程怎么搭配？'
]

function getMessages(item) {
  const code = item.jupasCode
  if (!chatHistories[code]) {
    chatHistories[code] = item.aiAdvice ? [{ role: 'assistant', content: item.aiAdvice }] : []
  }
  return chatHistories[code]
}

function clearChat(code) {
  chatHistories[code] = []
  chatOpen[code] = false
}

function matchesDisciplineValues(item, values) {
  if (!values || !values.length) return true
  const text = (item.nameZh || '')
  return values.some(v => {
    const opt = disciplineOptions.find(d => d.value === v)
    return opt && opt.keywords.some(kw => text.includes(kw))
  })
}

const displayedTop20 = computed(() => {
  if (!selectedPlanDisciplines.value.length) return top20Results.value
  const pool = eligibleItems.value.filter(
    e => e.weightedTotal != null && e.median != null && e.median > 0 && e.selectivityPct != null
      && matchesDisciplineValues(e, selectedPlanDisciplines.value)
  )
  const byBest = (a, b) => (b.selectivityPct ?? 0) - (a.selectivityPct ?? 0)
  const byFit = (a, b) => (b.compositeRankScore ?? -1) - (a.compositeRankScore ?? -1) || byBest(a, b)
  const mode = top20SortMode.value
  if (mode === 'selectivity') {
    const realistic = pool.filter(e => e.gapStatus === 'safe' || e.gapStatus === 'borderline' || (e.weightedTotal / e.median) >= 0.85)
    return (realistic.length >= 6 ? realistic : pool).slice().sort(byBest).slice(0, 20)
  }
  if (mode === 'safe_first') {
    return pool.filter(e => e.gapStatus === 'safe').sort(byBest).slice(0, 20)
  }
  if (mode === 'stretch') {
    const bdr = pool.filter(e => e.gapStatus === 'borderline').sort(byBest)
    if (bdr.length >= 20) return bdr.slice(0, 20)
    const picked = new Set(bdr.map(x => x.jupasCode))
    const extra = pool.filter(e => e.gapStatus === 'below_target' && !picked.has(e.jupasCode) && (e.weightedTotal / e.median) >= 0.88).sort(byBest)
    return [...bdr, ...extra].slice(0, 20)
  }
  // best_fit: 冲稳保（6冲 + 8稳 + 6保）
  const chong = pool.filter(e => e.gapStatus === 'borderline').sort(byFit).slice(0, 6)
  const safeAll = pool.filter(e => e.gapStatus === 'safe')
  const wen = safeAll.filter(e => (e.weightedTotal / e.median) <= 1.12).sort(byFit).slice(0, 8)
  const picked = new Set()
  const merged = []
  for (const x of [...chong, ...wen]) {
    if (!picked.has(x.jupasCode)) { picked.add(x.jupasCode); merged.push(x) }
  }
  for (const x of safeAll.filter(e => !picked.has(e.jupasCode)).sort(byFit)) {
    if (merged.length >= 20) break
    picked.add(x.jupasCode); merged.push(x)
  }
  if (merged.length < 20) {
    for (const x of pool.filter(e => !picked.has(e.jupasCode)).sort(byFit)) {
      if (merged.length >= 20) break
      picked.add(x.jupasCode); merged.push(x)
    }
  }
  return merged
})

const filteredEligibleItems = computed(() => {
  if (filterDiscipline.value === 'all') return eligibleItems.value
  const opt = disciplineOptions.find(d => d.value === filterDiscipline.value)
  if (!opt || !opt.keywords.length) return eligibleItems.value
  return eligibleItems.value.filter(item => {
    const text = (item.nameZh || '')
    return opt.keywords.some(kw => text.includes(kw))
  })
})

function gapDiffClass(diff) {
  if (diff > 0) return 'safe'
  if (diff < 0) return 'below_target'
  return 'borderline'
}

function formatGapDiff(diff) {
  const rounded = Math.round(diff * 100) / 100
  if (rounded > 0) return `高出 +${rounded} 分`
  if (rounded < 0) return `欠 ${Math.abs(rounded)} 分`
  return '刚好达中位'
}

function formatStatus(status) {
  const map = {
    safe: '稳阵',
    borderline: '边缘冲刺',
    below_target: '暂未达标',
    ineligible: '不合资格',
    pending_config: '待补数据',
    threshold_not_configured: '待配阈值'
  }
  return map[status] || status || '-'
}

function buildInput(includeAi = false, overrideCodes = null) {
  const rawCodes = (targetCodesText.value || '').trim() || DEFAULT_TARGET_CODES
  const codes = overrideCodes ?? rawCodes.split(/[,，\s]+/).map(s => s.trim().toUpperCase()).filter(Boolean).slice(0, 20)
  const workPriorityRanks = {}
  selectedTopPriorities.value.forEach((p, idx) => { workPriorityRanks[p] = idx + 1 })
  return {
    grades: { ...grades },
    personalityScores: usePersonality.value ? { ...personalityScores } : null,
    dimensionScores: null,
    workPriorityRanks,
    targetJupasCodes: codes,
    includeAiAdvice: includeAi
  }
}

async function runGapOnly() {
  if (!subjectList.value.length) { errorMsg.value = '请先添加至少一门 DSE 科目成绩。'; return }
  loading.value = true
  errorMsg.value = ''
  try {
    const gapRes = await jupasApi.gapAnalysis(buildInput(false))
    gapResults.value = gapRes.results || []
    disclaimer.value = gapRes.disclaimer || disclaimer.value
  } catch (err) {
    errorMsg.value = '意向分析失败：' + (err?.response?.data?.message || err.message || '请确认后端 8080 端口运行中')
  } finally {
    loading.value = false
  }
}

async function runAll() {
  if (!subjectList.value.length) { errorMsg.value = '请先添加至少一门 DSE 科目成绩。'; return }
  loading.value = true
  errorMsg.value = ''
  try {
    const input = buildInput(false)
    const [gapRes, topRes] = await Promise.all([
      jupasApi.gapAnalysis(input),
      jupasApi.top20(input, top20SortMode.value)
    ])
    gapResults.value = gapRes.results || []
    top20Results.value = topRes.top20 || []
    weightProfile.value = topRes.weightProfile || null
    disclaimer.value = topRes.disclaimer || gapRes.disclaimer || disclaimer.value
    await loadEligible()
  } catch (err) {
    errorMsg.value = 'API 调用失败：' + (err?.response?.data?.message || err.message || '请确认 Java 后端已在 8080 端口启动')
  } finally {
    loading.value = false
  }
}

async function fetchAiAdvice(item) {
  const code = item.jupasCode
  chatOpen[code] = true
  aiLoading[code] = true
  errorMsg.value = ''
  try {
    const res = await jupasApi.gapAnalysis(buildInput(true, [code]))
    const updated = res.results?.[0]
    const ans = updated?.aiAdvice || '未返回建议，请检查 LLM 配置。'
    item.aiAdvice = ans
    chatHistories[code] = [{ role: 'assistant', content: ans }]
  } catch (err) {
    errorMsg.value = `生成 ${code} AI 建议失败：` + (err?.response?.data?.message || err.message)
  } finally {
    aiLoading[code] = false
  }
}

async function sendFollowUp(item, presetQuestion = null) {
  const code = item.jupasCode
  const q = (presetQuestion ?? chatInputs[code] ?? '').trim()
  if (!q || aiLoading[code]) return

  chatOpen[code] = true
  const history = [...getMessages(item)]
  chatHistories[code].push({ role: 'user', content: q })
  if (!presetQuestion) chatInputs[code] = ''

  aiLoading[code] = true
  errorMsg.value = ''
  try {
    const workPriorityRanks = {}
    selectedTopPriorities.value.forEach((p, idx) => { workPriorityRanks[p] = idx + 1 })
    const res = await jupasApi.aiChat({
      jupasCode: code,
      grades: { ...grades },
      workPriorityRanks,
      history,
      question: q
    })
    chatHistories[code].push({ role: 'assistant', content: res.answer || '暂未收到回复。' })
  } catch (err) {
    const msg = err?.response?.data?.message || err.message
    chatHistories[code].push({ role: 'assistant', content: '追问失败：' + msg })
  } finally {
    aiLoading[code] = false
  }
}

async function adjustSubject(subj, delta) {
  if (loading.value) return
  loading.value = true
  errorMsg.value = ''
  try {
    const res = await jupasApi.simulate({
      baseInput: buildInput(false),
      adjustments: { [subj]: delta }
    })
    Object.assign(grades, res.adjustedGrades)
    simSummary.value = { newlyEligibleCount: res.newlyEligibleCount }
    const input = buildInput(false)
    const [gapRes, topRes] = await Promise.all([
      jupasApi.gapAnalysis(input),
      jupasApi.top20(input, top20SortMode.value)
    ])
    gapResults.value = gapRes.results || []
    top20Results.value = topRes.top20 || []
    weightProfile.value = topRes.weightProfile || null
    await loadEligible()
  } catch (err) {
    errorMsg.value = '模拟调用失败：' + (err?.response?.data?.message || err.message)
  } finally {
    loading.value = false
  }
}

async function loadEligible() {
  try {
    const res = await jupasApi.eligible({
      studentInput: buildInput(false),
      institution: filterInstitution.value || null,
      categoryId: null,
      sortBy: sortBy.value
    })
    eligibleItems.value = res.items || []
  } catch (err) {
    errorMsg.value = '筛选合资格清单失败：' + (err?.response?.data?.message || err.message)
  }
}


async function changeTop20Mode(mode) {
  top20SortMode.value = mode
  if (!subjectList.value.length) return
  loading.value = true
  errorMsg.value = ''
  try {
    const topRes = await jupasApi.top20(buildInput(false), mode)
    top20Results.value = topRes.top20 || []
    weightProfile.value = topRes.weightProfile || weightProfile.value
  } catch (err) {
    errorMsg.value = '切换排序方案失败：' + (err?.response?.data?.message || err.message)
  } finally {
    loading.value = false
  }
}

function toggleExpand(code) {
  expanded[code] = !expanded[code]
}

function formatRoleZh(role) {
  const map = {
    REQUIRED: '核心必修（必須計入總分）',
    POOL_REQUIRED: '指定選修池（必須從指定科目組選取最高分）',
    BEST_N: '最佳 N 科（按加權後分數由高至低挑選）',
    BONUS_6TH: '第 6 科額外加分（按院校比例折算累加）',
    BONUS_7TH: '第 7 科額外加分（0.2× 第 7 最佳科）',
  }
  return map[role] || role || '計入科目'
}

function buildGapFormulaZh(item) {
  if (item.weightedTotal == null || item.median == null) {
    return '該課程暫缺歷史中位數或計分條件，無法計算落差。'
  }
  const diff = (item.weightedTotal - item.median).toFixed(2)
  const sign = Number(diff) >= 0 ? `+${diff}` : diff
  const lqTxt = item.lowerQuartile != null
    ? `下四分位 ${item.lowerQuartile}（邊緣線 = ${item.lowerQuartile} − 1.0 = ${(item.lowerQuartile - 1.0).toFixed(2)}）`
    : `無下四分位，邊緣線按中位數×94% = ${(item.median * 0.94).toFixed(2)}`
  return `你的加權總分 ${item.weightedTotal} − 參考中位數 ${item.median} = ${sign} 分；穩陣門檻 ≥ 中位數（${item.median}），${lqTxt} → 判定為「${formatStatus(item.gapStatus)}」。`
}

function buildSelectivityFormulaZh(item) {
  if (item.selectivityPct == null) {
    return '暫無跨校門檻率（缺少中位數或滿分基準）。'
  }
  return `門檻率 ${Math.round(item.selectivityPct)}%（由中位數 ${item.median ?? '-'} ÷ 該課程全 5** 滿分 ${item.maxPossibleScore ?? '-'} 反推平均所需等效 DSE 等級，再 ÷ 7 × 100%，用以消除 7 分制與 8.5 分制差異）。`
}

function buildMatchFormulaZh(item) {
  const parts = []
  if (item.compositeRankScore != null) parts.push(`綜合匹配分 ${item.compositeRankScore}`)
  if (item.personalityFitPct != null) parts.push(`六型人格契合度 ${Math.round(item.personalityFitPct)}%`)
  if (item.attributeMatchPct != null) parts.push(`問卷畫像接近度 ${Math.round(item.attributeMatchPct)}%`)
  if (item.professionalBoostApplied) parts.push('已觸發「高薪／專業人士」11 維動態佔重加權')
  return parts.length
    ? parts.join(' ｜ ') + '（按 11 維動態佔重加權平均，並結合選修科親和度微調）。'
    : '按 DSE 成績配合度與 11 維基礎佔重計算。'
}

onMounted(runAll)
</script>

<style scoped>
:global(body) {
  margin: 0;
  background: #f7fafc;
  color: #1e293b;
}

.app-shell {
  max-width: 1120px;
  margin: 0 auto;
  padding: 20px 16px 36px;
  font-family: system-ui, -apple-system, "Segoe UI", sans-serif;
}

/* RightPick 品牌顶栏：干净白底 + 珊瑚粉橙(#F28482)到天蓝(#3DA5D9)渐变顶边 */
.topbar {
  background: #ffffff;
  border: 1px solid #e2edf5;
  border-top: 4px solid transparent;
  border-image: linear-gradient(90deg, #f28482 0%, #8e8bb2 50%, #3da5d9 100%) 1;
  border-radius: 14px;
  padding: 20px 24px;
  margin-bottom: 18px;
  box-shadow: 0 6px 20px rgba(61, 165, 217, 0.08);
}
.brand-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.brand-title {
  white-space: nowrap;
  margin: 0 0 4px;
  font-size: 28px;
  font-weight: 500;
  letter-spacing: 0.4px;
  display: flex;
  align-items: baseline;
  gap: 0;
}
.brand-right { color: #f28482; }
.brand-pick { color: #3da5d9; }
.brand-ver {
  margin-left: 10px;
  font-size: 13px;
  font-weight: 600;
  color: #3da5d9;
  background: #eef8fd;
  border: 1px solid #bae2f6;
  padding: 2px 9px;
  border-radius: 999px;
}
.sub { margin: 0; color: #64748b; font-size: 13.5px; }

.status-pill {
  background: #eef8fd;
  border: 1px solid #bae2f6;
  color: #2185b8;
  padding: 5px 13px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.status-pill.busy {
  background: #fff2f2;
  border-color: #fbc5c4;
  color: #e06765;
}

.error-banner {
  background: #fff2f2;
  border: 1px solid #f7b8b6;
  color: #c94a48;
  padding: 10px 14px;
  border-radius: 10px;
  margin-bottom: 14px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
}
.btn-close {
  border: none;
  background: transparent;
  color: #c94a48;
  font-size: 18px;
  cursor: pointer;
}

.card {
  background: #ffffff;
  border: 1px solid #e2edf5;
  border-radius: 14px;
  padding: 18px 20px;
  margin-bottom: 16px;
  box-shadow: 0 2px 10px rgba(61, 165, 217, 0.05);
}
.section-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.section-head h2 {
  margin: 0;
  font-size: 16px;
  color: #1e293b;
  border-left: 4px solid #f28482;
  padding-left: 10px;
}

.preset-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 12px;
  padding-bottom: 10px;
  border-bottom: 1px dashed #d5ebf7;
}
.preset-pill {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid #bae2f6;
  background: #ffffff;
  color: #2185b8;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}
.preset-pill:hover:not(:disabled) {
  background: #eef8fd;
  border-color: #3da5d9;
}
.preset-pill.active {
  background: #f28482;
  border-color: #e86f6d;
  color: #ffffff;
}
.head-actions { display: flex; gap: 8px; align-items: center; }
.add-subject-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 12px;
}
.grade-select { min-width: 110px; }
.chip-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}
.chip-del {
  border: none;
  background: transparent;
  color: #94a3b8;
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
  padding: 0 2px;
}
.chip-del:hover { color: #e06765; }
.grade-inline-select.full { width: 100%; }
.grade-inline-select {
  border: 1px solid #f7b8b6;
  background: #ffffff;
  color: #e06765;
  font-weight: 700;
  font-size: 14px;
  border-radius: 6px;
  padding: 3px 6px;
  text-align: center;
  cursor: pointer;
}
.grades-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(152px, 1fr));
  gap: 10px;
}
.grade-chip {
  background: #fafdff;
  border: 1px solid #d5ebf7;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.subj-name { font-size: 12px; font-weight: 600; color: #2b8cbf; }
.stepper { display: flex; align-items: center; justify-content: space-between; }
.grade-val { font-size: 18px; color: #e86f6d; }

.priority-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed #d5ebf7;
}
.priority-label { font-size: 12.5px; font-weight: 600; color: #334155; }
.check-pill {
  font-size: 12.5px;
  background: #eef8fd;
  color: #2185b8;
  border: 1px solid #bae2f6;
  padding: 5px 11px;
  border-radius: 999px;
  cursor: pointer;
  display: inline-flex;
  gap: 5px;
  align-items: center;
  transition: all 0.15s ease;
}
.check-pill.checked {
  background: #fff2f2;
  color: #d96260;
  border-color: #f28482;
  font-weight: 600;
}

/* 按钮：RightPick 珊瑚粉橙 + 天空蓝 */
.btn, .btn-mini, .btn-ai {
  border-radius: 8px;
  cursor: pointer;
  font-weight: 600;
  transition: all 0.15s ease;
}
.btn {
  padding: 8px 16px;
  font-size: 13px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #2185b8;
}
.btn.orange {
  background: #f28482;
  color: #ffffff;
  border-color: #e86f6d;
}
.btn.orange:hover:not(:disabled) { background: #e06765; }
.btn.blue {
  background: #3da5d9;
  color: #ffffff;
  border-color: #2b8cbf;
}
.btn.blue:hover:not(:disabled) { background: #2b8cbf; }
.btn:disabled, .btn-mini:disabled, .btn-ai:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.btn-mini {
  padding: 3px 9px;
  font-size: 12px;
  border: 1px solid #bae2f6;
  background: #ffffff;
  color: #2b8cbf;
}
.btn-mini:hover:not(:disabled) {
  background: #f28482;
  border-color: #e86f6d;
  color: #ffffff;
}

.btn-ai {
  padding: 3px 10px;
  font-size: 12px;
  border: 1px solid #f7b8b6;
  background: #fff2f2;
  color: #d96260;
}
.btn-ai:hover:not(:disabled) {
  background: #f28482;
  color: #ffffff;
  border-color: #e86f6d;
}

.info-banner {
  margin-top: 10px;
  padding: 9px 13px;
  border-radius: 8px;
  font-size: 13px;
}
.info-banner.blue {
  background: #eef8fd;
  border-left: 4px solid #3da5d9;
  color: #1b6d96;
}
.info-banner.orange {
  background: #fff2f2;
  border-left: 4px solid #f28482;
  color: #b54846;
}

/* 标签页 */
.tabs { display: flex; gap: 8px; margin-bottom: 14px; flex-wrap: wrap; }
.tab {
  padding: 9px 18px;
  border-radius: 10px;
  border: 1px solid #d5ebf7;
  background: #ffffff;
  color: #2b8cbf;
  font-weight: 600;
  font-size: 13.5px;
  cursor: pointer;
}
.tab.active {
  background: linear-gradient(135deg, #f28482 0%, #3da5d9 100%);
  color: #ffffff;
  border-color: transparent;
  box-shadow: 0 3px 10px rgba(61, 165, 217, 0.25);
}

.row-gap, .filter-bar {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.field-label { font-size: 13px; font-weight: 600; color: #334155; }
.text-input {
  padding: 7px 11px;
  border: 1px solid #bae2f6;
  border-radius: 8px;
  min-width: 220px;
  font-size: 13px;
  outline: none;
}
.text-input:focus {
  border-color: #f28482;
  box-shadow: 0 0 0 2px rgba(242, 132, 130, 0.18);
}
.grow { flex: 1; }

.data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.data-table th {
  background: #eef8fd;
  color: #1b6d96;
  font-weight: 700;
  padding: 10px 8px;
  text-align: left;
  border-bottom: 2px solid #bae2f6;
}
.data-table td {
  border-bottom: 1px solid #e2edf5;
  padding: 10px 8px;
  vertical-align: top;
}

.code-tag { color: #1b6d96; }
.uni-tag {
  display: inline-block;
  background: #eef8fd;
  color: #2185b8;
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 6px;
  margin-right: 6px;
}
.score-num { color: #e86f6d; font-size: 14px; }

.status-row { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.badge {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  background: #e2e8f0;
  color: #334155;
}
.badge.safe { background: #e6f7ef; color: #15803d; }
.badge.borderline { background: #fff2f2; color: #d96260; }
.badge.below_target, .badge.ineligible { background: #fee2e2; color: #b91c1c; }
.badge.orange-soft { background: #fff2f2; color: #e06765; border: 1px solid #f7b8b6; }

.note-line { font-size: 12px; color: #64748b; margin-top: 4px; }
.advice-box {
  font-size: 12.5px;
  color: #1e293b;
  margin-top: 6px;
  background: #eef8fd;
  border-left: 3px solid #f28482;
  padding: 7px 10px;
  border-radius: 6px;
  line-height: 1.5;
}

.prog-item { border-bottom: 1px solid #e2edf5; padding: 12px 0; }
.prog-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  cursor: pointer;
}
.prog-title { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.rank-num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 22px;
  border-radius: 6px;
  background: linear-gradient(135deg, #f28482 0%, #3da5d9 100%);
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
}
.prog-right { display: flex; align-items: center; gap: 12px; white-space: nowrap; }
.score-pill {
  background: #fff2f2;
  color: #d96260;
  border: 1px solid #f7b8b6;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 700;
}
.sort-mode-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px dashed #d5ebf7;
}
.mode-pill {
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid #bae2f6;
  background: #ffffff;
  color: #2185b8;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}
.mode-pill.active {
  background: #f28482;
  border-color: #e86f6d;
  color: #ffffff;
}
.sel-pill {
  background: #fff2f2;
  color: #c94a48;
  border: 1px solid #f7b8b6;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}
.fit-pill {
  background: #eef8fd;
  color: #1b6d96;
  border: 1px solid #bae2f6;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}
.link-toggle { color: #2b8cbf; font-size: 12.5px; font-weight: 600; }
.steps-box {
  margin-top: 10px;
  padding: 12px;
  background: #fafdff;
  border: 1px solid #d5ebf7;
  border-radius: 10px;
}

.muted, .empty-tip { color: #64748b; font-size: 13px; }
.disclaimer { text-align: center; font-size: 12px; color: #64748b; margin-top: 22px; }

/* RightPick AI 多轮追问对话窗 */
.chat-panel {
  margin-top: 8px;
  border: 1px solid #bae2f6;
  border-radius: 10px;
  background: #fafdff;
  padding: 10px 12px;
}
.chat-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  font-weight: 700;
  color: #1b6d96;
  padding-bottom: 6px;
  border-bottom: 1px solid #e2edf5;
  margin-bottom: 8px;
}
.chat-clear {
  border: none;
  background: transparent;
  color: #e06765;
  font-size: 11.5px;
  cursor: pointer;
}
.chat-messages {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 260px;
  overflow-y: auto;
  margin-bottom: 8px;
}
.chat-msg {
  display: flex;
  gap: 6px;
  align-items: flex-start;
  font-size: 12.5px;
  line-height: 1.5;
}
.chat-msg.user { flex-direction: row-reverse; }
.msg-role {
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 6px;
  background: #eef8fd;
  color: #2185b8;
}
.chat-msg.user .msg-role {
  background: #fff2f2;
  color: #d96260;
}
.msg-bubble {
  background: #ffffff;
  border: 1px solid #d5ebf7;
  border-radius: 8px;
  padding: 6px 10px;
  color: #1e293b;
  white-space: pre-wrap;
  max-width: 88%;
}
.chat-msg.user .msg-bubble {
  background: #fff2f2;
  border-color: #f7b8b6;
  color: #7f2d2b;
}
.msg-bubble.typing {
  color: #64748b;
  font-style: italic;
}
.quick-prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}
.quick-chip {
  font-size: 11.5px;
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid #bae2f6;
  background: #ffffff;
  color: #2185b8;
  cursor: pointer;
}
.quick-chip:hover:not(:disabled) {
  background: #eef8fd;
  border-color: #3da5d9;
}
.chat-input-row {
  display: flex;
  gap: 6px;
}
.chat-input {
  flex: 1;
  padding: 6px 10px;
  font-size: 12.5px;
  border: 1px solid #bae2f6;
  border-radius: 8px;
  outline: none;
}
.chat-input:focus {
  border-color: #f28482;
}
.chat-send {
  padding: 6px 14px;
  font-size: 12.5px;
}

.personality-box {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}
.personality-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}
.personality-grid {
  margin-top: 10px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(165px, 1fr));
  gap: 10px;
}
.trait-item {
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 13px;
}
.trait-top {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
}
.trait-item input[type="range"] {
  width: 100%;
  accent-color: #3DA5D9;
}
.ripple-banner {
  margin-top: 10px;
  background: #fff7ed;
  border: 1px solid #fed7aa;
  color: #9a3412;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.btn-close-dark {
  background: transparent;
  border: none;
  color: #9a3412;
  font-size: 18px;
  cursor: pointer;
  line-height: 1;
}
.discipline-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  padding-top: 8px;
  border-top: 1px dashed #e2e8f0;
}

.formula-banner {
  background: #f0f7ff;
  border: 1px solid #cce3f8;
  border-radius: 8px;
  padding: 10px 12px;
  margin-bottom: 10px;
}
.formula-title {
  font-size: 12.5px;
  font-weight: 700;
  color: #1b365d;
  margin-bottom: 4px;
}
.formula-expr {
  display: block;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: #0f4c81;
  white-space: pre-wrap;
  word-break: break-word;
}
.explain-grid {
  display: grid;
  gap: 6px;
  margin-top: 10px;
  padding: 10px 12px;
  background: #f8fafc;
  border-left: 3px solid #2b8cbf;
  border-radius: 4px;
  font-size: 12.5px;
  line-height: 1.55;
  color: #334155;
}
.formula-notes {
  margin-top: 8px;
  font-size: 12px;
  color: #64748b;
}
.formula-mini {
  background: #f4f9ff;
  border: 1px solid #d7e8f8;
  border-radius: 6px;
  padding: 8px 10px;
  margin-bottom: 6px;
  font-size: 12px;
}
.formula-mini-head {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  cursor: pointer;
}
.step-chip {
  display: inline-block;
  margin: 2px 6px 2px 0;
  padding: 2px 6px;
  background: #eef4fa;
  border-radius: 4px;
  font-size: 11.5px;
}
.btn-link {
  background: none;
  border: none;
  color: #2b8cbf;
  font-weight: 600;
  cursor: pointer;
  font-size: 12px;
  padding: 2px 4px;
}
.elig-expand-cell {
  background: #fafdff;
  padding: 12px !important;
}
</style>

