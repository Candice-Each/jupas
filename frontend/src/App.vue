<template>
  <div class="app-shell">
    <header class="topbar">
      <h1>RightPick JUPAS 2.0</h1>
      <p class="sub">37 种规则引擎 + 11 维度动态佔重 + ±1 分模拟器 + HiRAG 追分建议</p>
    </header>

    <!-- DSE 成绩输入 & ±1 模拟器面板 -->
    <section class="card">
      <div class="section-head">
        <h2>DSE 成绩与 ±1 分微调面板（功能 B）</h2>
        <button class="btn primary" @click="runAll" :disabled="loading">
          {{ loading ? '计算中...' : '重新计算全库' }}
        </button>
      </div>
      <div class="grades-grid">
        <div v-for="(grade, subj) in grades" :key="subj" class="grade-chip">
          <span class="subj-name">{{ subj }}</span>
          <div class="stepper">
            <button class="btn-mini" @click="adjustSubject(subj, -1)">-1</button>
            <strong class="grade-val">{{ grade }}</strong>
            <button class="btn-mini" @click="adjustSubject(subj, 1)">+1</button>
          </div>
        </div>
      </div>

      <!-- 工作元素重要性排序（触发动态佔重） -->
      <div class="priority-bar">
        <span class="subj-name">工作元素排位前 3（动态调整 11 维度佔重）：</span>
        <label v-for="item in priorityOptions" :key="item" class="check-pill">
          <input type="checkbox" :value="item" v-model="selectedTopPriorities" @change="runAll" />
          {{ item }}
        </label>
      </div>
      <div v-if="weightProfile && weightProfile.triggeredRules?.length" class="sim-banner">
        动态佔重生效（总重 {{ weightProfile.totalWeight }}）：{{ weightProfile.triggeredRules.join('；') }}
      </div>
      <div v-if="simSummary" class="sim-banner">
        动态模拟结果：调整后新增 <strong>{{ simSummary.newlyEligibleCount }}</strong> 个合资格课程。
      </div>
    </section>

    <nav class="tabs">
      <button :class="['tab', { active: activeTab === 'gap' }]" @click="activeTab = 'gap'">
        A. 20 科落差分析
      </button>
      <button :class="['tab', { active: activeTab === 'top20' }]" @click="activeTab = 'top20'">
        C. Top 20 与算式透视
      </button>
      <button :class="['tab', { active: activeTab === 'eligible' }]" @click="activeTab = 'eligible'">
        D. 全合资格清单
      </button>
    </nav>

    <!-- 功能 A -->
    <section v-if="activeTab === 'gap'" class="card">
      <div class="row-gap">
        <label>意向 JUPAS 代码（逗号分隔，最多 20 个）：</label>
        <input v-model="targetCodesText" class="text-input" placeholder="JS6004,JS6054,JS4412" />
      </div>
      <table class="data-table" v-if="gapResults.length">
        <thead>
          <tr>
            <th>JUPAS</th>
            <th>大学 / 课程</th>
            <th>计分公式</th>
            <th>加权总分</th>
            <th>中位数 / 下四分位</th>
            <th>状态与提示 / HiRAG 建议</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in gapResults" :key="item.jupasCode">
            <td><strong>{{ item.jupasCode }}</strong></td>
            <td>{{ item.institution }} · {{ item.nameZh }}</td>
            <td>{{ item.calculationMethodName }}</td>
            <td>{{ item.weightedTotal ?? '待配置' }}</td>
            <td>{{ item.median ?? '-' }} / {{ item.lowerQuartile ?? '-' }}</td>
            <td>
              <span :class="['badge', item.gapStatus]">{{ item.gapStatus }}</span>
              <span v-if="item.professionalBoostApplied" class="badge safe">专业导向优先</span>
              <div v-for="(n, idx) in item.notes" :key="idx" class="note-line">{{ n }}</div>
              <div v-if="item.aiAdvice" class="advice-box">HiRAG：{{ item.aiAdvice }}</div>
            </td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 功能 C -->
    <section v-if="activeTab === 'top20'" class="card">
      <div v-for="item in top20Results" :key="item.jupasCode" class="prog-item">
        <div class="prog-header" @click="toggleExpand(item.jupasCode)">
          <div>
            <strong>{{ item.jupasCode }}</strong> {{ item.institution }} · {{ item.nameZh }}
            <span class="muted">（{{ item.calculationMethodName }}）</span>
            <span v-if="item.professionalBoostApplied" class="badge safe">专业优先</span>
          </div>
          <div>
            总分：<strong>{{ item.weightedTotal ?? '待配置' }}</strong>
            <span class="link-toggle">{{ expanded[item.jupasCode] ? '收起算式' : '展开算式透视' }}</span>
          </div>
        </div>
        <div v-if="expanded[item.jupasCode]" class="steps-box">
          <table class="data-table" v-if="item.steps && item.steps.length">
            <thead>
              <tr><th>科目</th><th>原始等级</th><th>换算分</th><th>权重</th><th>加权分</th><th>角色</th></tr>
            </thead>
            <tbody>
              <tr v-for="s in item.steps" :key="s.subject">
                <td>{{ s.subject }}</td>
                <td>{{ s.rawGrade }}</td>
                <td>{{ s.convertedScore }}</td>
                <td>×{{ s.weight }}</td>
                <td>{{ s.weightedScore }}</td>
                <td>{{ s.role }}</td>
              </tr>
            </tbody>
          </table>
          <p v-else class="muted">{{ item.notes?.join('；') || '暂无算式明细' }}</p>
        </div>
      </div>
    </section>

    <!-- 功能 D -->
    <section v-if="activeTab === 'eligible'" class="card">
      <div class="filter-bar">
        <input v-model="filterInstitution" class="text-input" placeholder="按大学筛选（如 HKU / CUHK / LU）" />
        <select v-model="sortBy" class="text-input">
          <option value="weighted_total">按加权总分排序</option>
          <option value="jupas_code">按 JUPAS 代码排序</option>
        </select>
        <button class="btn" @click="loadEligible">筛选</button>
      </div>
      <table class="data-table" v-if="eligibleItems.length">
        <thead>
          <tr><th>JUPAS</th><th>大学</th><th>课程</th><th>计分法</th><th>加权总分</th><th>状态</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in eligibleItems" :key="item.jupasCode">
            <td>{{ item.jupasCode }}</td>
            <td>{{ item.institution }}</td>
            <td>{{ item.nameZh }}</td>
            <td>{{ item.calculationMethodName }}</td>
            <td>{{ item.weightedTotal ?? '待配置' }}</td>
            <td>{{ item.gapStatus }}</td>
          </tr>
        </tbody>
      </table>
    </section>

    <footer class="disclaimer">
      {{ disclaimer || '数据基于历年收生统计，仅供参考，最终收生要求及计分方法以各大学及 JUPAS 官方最新公布为准。' }}
    </footer>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { jupasApi } from './api/jupas'

const activeTab = ref('gap')
const loading = ref(false)
const disclaimer = ref('')
const targetCodesText = ref('JS6004,JS6054,JS4412')
const filterInstitution = ref('')
const sortBy = ref('weighted_total')

const priorityOptions = ['高薪', '成為專業人士', '快樂', '工作與生活平衡', '準時下班', '壓力低', '應用過往知識']
const selectedTopPriorities = ref(['成為專業人士'])

const grades = reactive({
  CHI: '4',
  ENG: '5',
  MATH_CP: '4',
  BIO: '5',
  CHEM: '4',
  PHY: '4'
})

const gapResults = ref([])
const top20Results = ref([])
const eligibleItems = ref([])
const weightProfile = ref(null)
const simSummary = ref(null)
const expanded = reactive({})

function buildInput() {
  const codes = targetCodesText.value.split(',').map(s => s.trim()).filter(Boolean).slice(0, 20)
  const workPriorityRanks = {}
  selectedTopPriorities.value.forEach((p, idx) => { workPriorityRanks[p] = idx + 1 })
  return {
    grades: { ...grades },
    personalityScores: null,
    dimensionScores: null,
    workPriorityRanks,
    targetJupasCodes: codes,
    includeAiAdvice: true
  }
}

async function runAll() {
  loading.value = true
  try {
    const input = buildInput()
    const [gapRes, topRes] = await Promise.all([
      jupasApi.gapAnalysis(input),
      jupasApi.top20(input)
    ])
    gapResults.value = gapRes.results || []
    top20Results.value = topRes.top20 || []
    weightProfile.value = topRes.weightProfile || null
    disclaimer.value = gapRes.disclaimer || ''
    await loadEligible()
  } catch (err) {
    console.error('API 调用失败，请确认 Java 后端已在 8080 端口启动', err)
  } finally {
    loading.value = false
  }
}

async function adjustSubject(subj, delta) {
  try {
    const res = await jupasApi.simulate({
      baseInput: buildInput(),
      adjustments: { [subj]: delta }
    })
    Object.assign(grades, res.adjustedGrades)
    simSummary.value = { newlyEligibleCount: res.newlyEligibleCount }
    await runAll()
  } catch (err) {
    console.error('模拟调用失败', err)
  }
}

async function loadEligible() {
  const res = await jupasApi.eligible({
    studentInput: buildInput(),
    institution: filterInstitution.value || null,
    categoryId: null,
    sortBy: sortBy.value
  })
  eligibleItems.value = res.items || []
}

function toggleExpand(code) {
  expanded[code] = !expanded[code]
}

onMounted(runAll)
</script>

<style scoped>
.app-shell { max-width: 1080px; margin: 0 auto; padding: 24px 16px; font-family: system-ui, -apple-system, sans-serif; color: #1f2937; }
.topbar { margin-bottom: 20px; }
.topbar h1 { margin: 0 0 4px; font-size: 24px; }
.sub { margin: 0; color: #6b7280; font-size: 14px; }
.card { background: #fff; border: 1px solid #e5e7eb; border-radius: 12px; padding: 16px 20px; margin-bottom: 16px; }
.section-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.section-head h2 { margin: 0; font-size: 16px; }
.grades-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 10px; }
.grade-chip { background: #f9fafb; border: 1px solid #e5e7eb; border-radius: 8px; padding: 10px; display: flex; flex-direction: column; gap: 6px; }
.subj-name { font-size: 12px; color: #6b7280; }
.stepper { display: flex; align-items: center; justify-content: space-between; }
.grade-val { font-size: 16px; }
.priority-bar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 12px; }
.check-pill { font-size: 12px; background: #f3f4f6; padding: 4px 10px; border-radius: 999px; cursor: pointer; display: inline-flex; gap: 4px; align-items: center; }
.btn, .btn-mini { border: 1px solid #d1d5db; background: #fff; border-radius: 6px; padding: 6px 12px; cursor: pointer; }
.btn.primary { background: #2563eb; color: #fff; border-color: #2563eb; }
.btn-mini { padding: 2px 8px; font-size: 12px; }
.sim-banner { margin-top: 10px; padding: 8px 12px; background: #eff6ff; border-radius: 6px; font-size: 13px; color: #1e40af; }
.tabs { display: flex; gap: 8px; margin-bottom: 12px; }
.tab { padding: 8px 16px; border-radius: 8px; border: 1px solid #d1d5db; background: #f9fafb; cursor: pointer; }
.tab.active { background: #2563eb; color: #fff; border-color: #2563eb; }
.row-gap, .filter-bar { display: flex; gap: 10px; align-items: center; margin-bottom: 12px; flex-wrap: wrap; }
.text-input { padding: 6px 10px; border: 1px solid #d1d5db; border-radius: 6px; min-width: 220px; }
.data-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.data-table th, .data-table td { border-bottom: 1px solid #e5e7eb; padding: 8px; text-align: left; }
.badge { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 12px; background: #f3f4f6; margin-right: 4px; }
.badge.safe { background: #dcfce7; color: #166534; }
.badge.borderline { background: #fef9c3; color: #854d0e; }
.badge.ineligible { background: #fee2e2; color: #991b1b; }
.note-line { font-size: 12px; color: #6b7280; margin-top: 3px; }
.advice-box { font-size: 12px; color: #1e40af; margin-top: 4px; background: #eff6ff; padding: 4px 8px; border-radius: 4px; }
.prog-item { border-bottom: 1px solid #e5e7eb; padding: 10px 0; }
.prog-header { display: flex; justify-content: space-between; cursor: pointer; }
.link-toggle { color: #2563eb; margin-left: 12px; font-size: 13px; }
.steps-box { margin-top: 10px; padding: 10px; background: #f9fafb; border-radius: 8px; }
.muted { color: #6b7280; font-size: 13px; }
.disclaimer { text-align: center; font-size: 12px; color: #6b7280; margin-top: 20px; }
</style>
