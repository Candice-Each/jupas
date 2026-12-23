<template>
  <div class="app-shell">
    <!-- 极简顶部导航栏：左侧功能切换，右侧推拉框入口与右上角登录区 -->
    <nav class="top-navbar">
      <div class="nav-left">
        <button :class="['nav-tab', { active: activeTab === 'top20' }]" @click="activeTab = 'top20'">
          推荐方案
        </button>
        <button :class="['nav-tab', { active: activeTab === 'gap' }]" @click="activeTab = 'gap'">
          落差分析
        </button>
        <button :class="['nav-tab', { active: activeTab === 'eligible' }]" @click="activeTab = 'eligible'">
          合资格清单 ({{ filteredEligibleItems.length }})
        </button>
        <button
          v-if="currentUser && currentUser.role === 'ADMIN'"
          :class="['nav-tab admin-tab-btn', { active: activeTab === 'admin' }]"
          @click="openAdminTab"
        >
          管理员后台
        </button>
      </div>
      <div class="nav-right">
        <button class="btn sm" @click="showInputDrawer = true">
          成绩与偏好 ({{ subjectList.length }}科)
        </button>
        <button class="btn sm" @click="showProfilesDrawer = true">
          保存组合 ({{ savedProfiles.length }})
        </button>
        <span class="status-dot" :class="{ busy: loading }" :title="loading ? '计算中' : '就绪'"></span>
        <div v-if="currentUser" class="user-bar">
          <span class="user-badge">{{ currentUser.username }}</span>
          <button class="btn sm" @click="handleLogout">退出</button>
        </div>
        <button v-else class="btn sm primary-outline" @click="openAuthModal('login')">
          登录 / 注册
        </button>
      </div>
    </nav>

    <div v-if="errorMsg" class="error-banner">
      <span>{{ errorMsg }}</span>
      <button class="btn-close" @click="errorMsg = ''">×</button>
    </div>

    <!-- 紧凑条件摘要条（点击胶囊或按钮滑出右侧推拉框编辑） -->
    <section class="context-strip">
      <div class="context-pills" @click="showInputDrawer = true" title="点击打开成绩与偏好推拉框">
        <span v-if="activeSavedProfileName" class="ctx-profile-tag">{{ activeSavedProfileName }}</span>
        <span v-for="subj in subjectList" :key="subj" class="ctx-pill">
          {{ subj }} <strong>{{ grades[subj] }}</strong>
        </span>
        <span v-if="!subjectList.length" class="muted-text">尚未选择科目，点击此处添加...</span>
        <span v-if="usePersonality" class="ctx-meta-tag">六型人格已启用</span>
      </div>
      <div class="context-actions">
        <button class="btn sm" @click="showInputDrawer = true">调整条件</button>
        <button class="btn sm orange" @click="runAll" :disabled="loading || !subjectList.length">
          {{ loading ? '计算中...' : '重新计算' }}
        </button>
      </div>
    </section>

    <div v-if="simSummary" class="info-banner ripple-banner">
      <span>
        <strong>改分连锁反应：</strong>{{ simSummary.headline }}
        <span v-if="simSummary.statusChanges?.length">；{{ simSummary.statusChanges.join('；') }}</span>
      </span>
      <button class="btn-close-dark" @click="simSummary = null">×</button>
    </div>

    <!-- 右侧推拉框 1：DSE 成绩与偏好设置 -->
    <div v-if="showInputDrawer" class="drawer-mask" @click.self="showInputDrawer = false">
      <aside class="drawer-panel">
        <div class="drawer-head">
          <h3>DSE 成绩与偏好设置</h3>
          <button class="btn-close dark" @click="showInputDrawer = false">×</button>
        </div>
        <div class="drawer-body">
          <div class="drawer-section">
            <div class="drawer-section-title">快捷科目组合</div>
            <div class="preset-bar">
              <button
                v-for="p in subjectPresets"
                :key="p.id"
                :class="['preset-pill', { active: activePresetId === p.id }]"
                :disabled="loading"
                @click="applyPreset(p)"
              >{{ p.name }}</button>
            </div>
          </div>

          <div class="drawer-section">
            <div class="drawer-section-head">
              <span class="drawer-section-title">DSE 科目与等级</span>
              <button class="btn sm" @click="clearSubjects" :disabled="loading || !subjectList.length">清空</button>
            </div>
            <div class="add-subject-bar">
              <select v-model="newSubject" class="text-input">
                <option value="" disabled>选择要添加的 DSE 科目...</option>
                <option v-for="opt in availableSubjects" :key="opt.code" :value="opt.code">
                  {{ opt.label }} ({{ opt.code }})
                </option>
              </select>
              <select v-model="newGrade" class="text-input grade-select">
                <option v-for="g in gradeOptions" :key="g" :value="g">{{ g }}</option>
              </select>
              <button class="btn sm blue" @click="addSubject" :disabled="!newSubject">添加</button>
            </div>
            <div v-if="subjectList.length" class="grades-grid drawer-grades">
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
          </div>

          <div class="drawer-section">
            <div class="drawer-section-title">工作元素排位前 3</div>
            <div class="priority-bar">
              <label
                v-for="item in priorityOptions"
                :key="item"
                class="check-pill"
                :class="{ checked: selectedTopPriorities.includes(item) }"
              >
                <input
                  type="checkbox"
                  :value="item"
                  v-model="selectedTopPriorities"
                  :disabled="!selectedTopPriorities.includes(item) && selectedTopPriorities.length >= 3"
                  @change="onPriorityChange"
                />
                <span>{{ item }}</span>
              </label>
            </div>
          </div>

          <div class="drawer-section">
            <div class="personality-head">
              <label class="personality-toggle">
                <input type="checkbox" v-model="usePersonality" @change="runAll" />
                <span>启用六型人格匹配（W / S / C / I / R / E）</span>
              </label>
              <div class="personality-presets" v-if="usePersonality">
                <button
                  v-for="pp in personalityPresets"
                  :key="pp.name"
                  type="button"
                  class="preset-mini"
                  @click="applyPersonalityPreset(pp.scores)"
                >{{ pp.name }}</button>
              </div>
            </div>
            <div v-if="usePersonality" class="personality-grid">
              <div v-for="t in personalityTraits" :key="t.code" class="trait-item">
                <div class="trait-label">
                  <span>{{ t.code }} · {{ t.label }}</span>
                  <strong class="score-num">{{ personalityScores[t.code] }}</strong>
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
        </div>
        <div class="drawer-foot">
          <button class="btn" @click="showInputDrawer = false">关闭</button>
          <button class="btn orange" :disabled="loading || !subjectList.length" @click="runAll(); showInputDrawer = false">
            应用并重新计算
          </button>
        </div>
      </aside>
    </div>

    <!-- 右侧推拉框 2：保存组合管理 -->
    <div v-if="showProfilesDrawer" class="drawer-mask" @click.self="showProfilesDrawer = false">
      <aside class="drawer-panel">
        <div class="drawer-head">
          <div>
            <h3>我的保存组合</h3>
            <span class="modal-sub">{{ currentUser ? '已登录 · 云端同步' : '未登录 · 本地缓存' }}（下次打开自动载入默认组合）</span>
          </div>
          <button class="btn-close dark" @click="showProfilesDrawer = false">×</button>
        </div>
        <div class="drawer-body">
          <div class="drawer-section">
            <div class="drawer-section-title">保存当前输入</div>
            <input
              v-model="saveProfileName"
              class="text-input full-input"
              placeholder="输入组合名称，如：稳阵商科方案"
              maxlength="40"
              @keyup.enter="handleSaveProfile(false)"
            />
            <div class="row-gap" style="margin-top: 8px;">
              <button class="btn sm orange" :disabled="savingProfile || !subjectList.length" @click="handleSaveProfile(false)">
                保存为新组合
              </button>
              <button
                v-if="activeSavedProfileId"
                class="btn sm"
                :disabled="savingProfile || !subjectList.length"
                @click="handleSaveProfile(true)"
              >
                覆盖更新当前组合
              </button>
            </div>
          </div>

          <div class="drawer-section">
            <div class="drawer-section-title">已保存列表（{{ savedProfiles.length }}）</div>
            <div v-if="savedProfiles.length" class="drawer-profile-list">
              <div
                v-for="sp in savedProfiles"
                :key="sp.id"
                :class="['drawer-profile-card', { active: activeSavedProfileId === sp.id }]"
              >
                <div class="dp-top">
                  <div>
                    <span v-if="sp.isLastUsed" class="default-tag">默认</span>
                    <strong>{{ sp.profileName }}</strong>
                  </div>
                  <span class="saved-meta">{{ Object.keys(sp.payload?.grades || {}).length }} 科</span>
                </div>
                <div class="dp-preview">
                  <span v-for="(g, k) in (sp.payload?.grades || {})" :key="k" class="dp-subj">{{ k }}:{{ g }}</span>
                </div>
                <div class="dp-actions">
                  <button class="btn sm orange" @click="applySavedProfile(sp); showProfilesDrawer = false">套用</button>
                  <button class="btn sm" @click="openProfileDetail(sp)">查看详情</button>
                  <button class="btn sm danger-outline" @click="handleDeleteProfile(sp)">删除</button>
                </div>
              </div>
            </div>
            <p v-else class="saved-empty">暂无已保存组合。输入名称并点击「保存为新组合」即可缓存。</p>
          </div>
        </div>
        <div class="drawer-foot">
          <button class="btn" @click="showProfilesDrawer = false">关闭</button>
        </div>
      </aside>
    </div>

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

    <!-- 管理员后台（仅 ADMIN 账号登录可见：草稿审批回写、画像批量导入、脱敏问卷查看） -->
    <section v-if="activeTab === 'admin' && currentUser && currentUser.role === 'ADMIN'" class="card admin-panel">
      <div class="section-head">
        <h2>管理员后台（Admin Console）</h2>
        <div class="admin-subtabs">
          <button :class="['btn sm', { orange: adminSubTab === 'drafts' }]" @click="adminSubTab = 'drafts'; loadAdminDrafts()">
            草稿审核与回写
          </button>
          <button :class="['btn sm', { orange: adminSubTab === 'profiles' }]" @click="adminSubTab = 'profiles'">
            画像批量导入 / 查询
          </button>
          <button :class="['btn sm', { orange: adminSubTab === 'questionnaires' }]" @click="adminSubTab = 'questionnaires'; loadAdminQuestionnaires()">
            脱敏问卷样本
          </button>
        </div>
      </div>

      <div v-if="adminNotice" class="info-banner">
        <span>{{ adminNotice }}</span>
        <button class="btn-close-dark" @click="adminNotice = ''">×</button>
      </div>
      <div v-if="adminError" class="error-banner">
        <span>{{ adminError }}</span>
        <button class="btn-close" @click="adminError = ''">×</button>
      </div>

      <!-- 子模块 1：草稿审核与主表事务回写 -->
      <div v-if="adminSubTab === 'drafts'">
        <div class="admin-toolbar">
          <div class="row-gap">
            <label class="field-label">状态筛选：</label>
            <select v-model="draftStatusFilter" class="text-input sm-input" @change="loadAdminDrafts">
              <option value="DRAFT">待审核 (DRAFT)</option>
              <option value="APPROVED">已通过 (APPROVED)</option>
              <option value="REJECTED">已驳回 (REJECTED)</option>
            </select>
            <button class="btn sm" :disabled="adminLoading" @click="loadAdminDrafts">刷新列表</button>
          </div>
          <button class="btn sm blue" @click="showCreateDraft = !showCreateDraft">
            {{ showCreateDraft ? '收起表单' : '+ 提报新变更草稿' }}
          </button>
        </div>

        <div v-if="showCreateDraft" class="admin-form-box">
          <h4>提报课程变更草稿（通过审核后将事务性回写主表）</h4>
          <div class="admin-form-grid">
            <div>
              <label class="modal-label">JUPAS 代码 *</label>
              <input v-model="draftForm.jupasCode" class="text-input full-input" placeholder="如：JS6004" />
            </div>
            <div>
              <label class="modal-label">院校（新增课程必填）</label>
              <input v-model="draftForm.institution" class="text-input full-input" placeholder="如：HKU / CUHK" />
            </div>
            <div>
              <label class="modal-label">课程中文名</label>
              <input v-model="draftForm.nameZh" class="text-input full-input" placeholder="留空表示不修改" />
            </div>
            <div>
              <label class="modal-label">计分规则 ID（1~37）</label>
              <input v-model="draftForm.calculationMethodId" type="number" class="text-input full-input" placeholder="留空表示不修改" />
            </div>
            <div>
              <label class="modal-label">中位数 (Median)</label>
              <input v-model="draftForm.median" type="number" step="0.1" class="text-input full-input" placeholder="如：29.5" />
            </div>
            <div>
              <label class="modal-label">下四分位 (Lower Quartile)</label>
              <input v-model="draftForm.lowerQuartile" type="number" step="0.1" class="text-input full-input" placeholder="如：28.0" />
            </div>
            <div class="span-2">
              <label class="modal-label">官方来源链接（可选）</label>
              <input v-model="draftForm.sourceUrl" class="text-input full-input" placeholder="https://www.jupas.edu.hk/..." />
            </div>
            <div class="span-2">
              <label class="modal-label">科目加权 JSON（可选，如 {"eng": 2.0, "math_cp": 1.5}）</label>
              <input v-model="draftForm.subjectWeightsText" class="text-input full-input" placeholder='{"eng": 2.0, "math_cp": 1.5}' />
            </div>
          </div>
          <div class="admin-form-actions">
            <button class="btn orange sm" :disabled="adminLoading" @click="submitNewDraft">提交草稿</button>
          </div>
        </div>

        <div v-if="adminDrafts.length" class="draft-list">
          <div v-for="d in adminDrafts" :key="d.draftId" class="draft-card">
            <div class="draft-head">
              <div>
                <strong class="code-tag">{{ d.jupasCode }}</strong>
                <span :class="['badge', d.reviewStatus === 'APPROVED' ? 'safe' : (d.reviewStatus === 'REJECTED' ? 'reach' : 'borderline')]">
                  {{ d.reviewStatus }}
                </span>
                <span class="modal-sub">草稿 #{{ d.draftId }}</span>
                <span v-if="d.reviewer" class="modal-sub"> · 审核人：{{ d.reviewer }}</span>
              </div>
              <div v-if="d.reviewStatus === 'DRAFT'" class="row-gap">
                <button class="btn sm orange" :disabled="adminLoading" @click="handleReviewDraft(d.draftId, 'APPROVE')">
                  通过并回写主表
                </button>
                <button class="btn sm danger-outline" :disabled="adminLoading" @click="handleReviewDraft(d.draftId, 'REJECT')">
                  驳回
                </button>
              </div>
            </div>
            <p v-if="d.sourceUrl" class="detail-line">来源：<a :href="d.sourceUrl" target="_blank" rel="noopener">{{ d.sourceUrl }}</a></p>
            <div class="draft-json-grid">
              <div>
                <div class="modal-label">变更内容（payloadJson）</div>
                <pre class="json-pre">{{ prettyJson(d.payloadJson) }}</pre>
              </div>
              <div v-if="d.diffSummaryJson">
                <div class="modal-label">差异摘要（diffSummaryJson）</div>
                <pre class="json-pre">{{ prettyJson(d.diffSummaryJson) }}</pre>
              </div>
            </div>
          </div>
        </div>
        <p v-else class="empty-tip">当前状态下暂无草稿记录。</p>
      </div>

      <!-- 子模块 2：专业问卷画像批量导入与查询 -->
      <div v-if="adminSubTab === 'profiles'" class="admin-profiles-pane">
        <div class="admin-form-box">
          <h4>批量导入 / 更新专业多维属性画像（JSON 数组）</h4>
          <div class="row-gap" style="margin-bottom: 8px;">
            <input type="file" accept=".json,application/json" @change="onProfileJsonFileChange" />
            <span class="modal-sub">可选择本地 JSON 文件，或直接在下方粘贴数组</span>
          </div>
          <textarea
            v-model="profileUpsertJson"
            class="text-input full-input json-textarea"
            rows="6"
            placeholder='[{"jupasCode":"JS6004","sampleSize":12,"graduateSampleSize":3,"attributes":{"interest_field":{"工程與科技":8.5}}}]'
          ></textarea>
          <div class="admin-form-actions">
            <button class="btn orange sm" :disabled="adminLoading" @click="submitProfileUpsert">一键批量导入</button>
          </div>
        </div>

        <div class="admin-form-box">
          <h4>查询单门课程已入库画像</h4>
          <div class="row-gap">
            <input v-model="profileLookupCode" class="text-input sm-input" placeholder="输入 JUPAS 代码，如 JS4412" @keyup.enter="lookupAdminProfile" />
            <button class="btn sm blue" :disabled="adminLoading" @click="lookupAdminProfile">查询画像</button>
          </div>
          <pre v-if="profileLookupResult" class="json-pre" style="margin-top: 10px;">{{ JSON.stringify(profileLookupResult, null, 2) }}</pre>
        </div>
      </div>

      <!-- 子模块 3：脱敏问卷样本查看 -->
      <div v-if="adminSubTab === 'questionnaires'">
        <div class="admin-toolbar">
          <div class="row-gap">
            <input v-model="qFilterCode" class="text-input sm-input" placeholder="按 JUPAS 代码筛选" />
            <input v-model="qFilterYear" class="text-input sm-input" placeholder="按入学年份筛选" />
            <button class="btn sm blue" :disabled="adminLoading" @click="loadAdminQuestionnaires">查询脱敏样本</button>
          </div>
          <span class="modal-sub">共 {{ adminQuestionnaires.length }} 条（PII 隐私字段已由后端自动脱敏）</span>
        </div>
        <table v-if="adminQuestionnaires.length" class="data-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>匿名/脱敏姓名</th>
              <th>脱敏邮箱</th>
              <th>大学 / 课程</th>
              <th>JUPAS</th>
              <th>入学年份</th>
              <th>六型人格 (W/S/C/I/R/E)</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="q in adminQuestionnaires" :key="q.id">
              <td>{{ q.id }}</td>
              <td>{{ q.maskedName || '-' }}</td>
              <td><code>{{ q.maskedEmail }}</code></td>
              <td>{{ q.universityName || '-' }} · {{ q.programmeFullName || '-' }}</td>
              <td><strong class="code-tag">{{ q.jupasCode || '-' }}</strong></td>
              <td>{{ q.entryYear || '-' }}</td>
              <td>{{ [q.personalityW, q.personalityS, q.personalityC, q.personalityI, q.personalityR, q.personalityE].map(v => v ?? '-').join(' / ') }}</td>
            </tr>
          </tbody>
        </table>
        <p v-else class="empty-tip">暂无符合条件的问卷样本。</p>
      </div>
    </section>

    <!-- 登录 / 注册弹窗 -->
    <div v-if="showAuthModal" class="modal-mask" @click.self="showAuthModal = false">
      <div class="modal-card">
        <div class="modal-head">
          <h3>{{ authMode === 'login' ? '账号登录' : '注册新账号' }}</h3>
          <button class="btn-close dark" @click="showAuthModal = false">×</button>
        </div>
        <div class="auth-tabs">
          <button :class="['auth-tab', { active: authMode === 'login' }]" @click="authMode = 'login'; authError = ''">登录</button>
          <button :class="['auth-tab', { active: authMode === 'register' }]" @click="authMode = 'register'; authError = ''">注册</button>
        </div>
        <div v-if="authError" class="auth-err">{{ authError }}</div>
        <div class="modal-body">
          <template v-if="authMode === 'login'">
            <label class="modal-label">用户名或邮箱</label>
            <input v-model="authForm.account" class="text-input full-input" placeholder="请输入用户名或邮箱" @keyup.enter="submitAuth" />
            <label class="modal-label">密码</label>
            <input v-model="authForm.password" type="password" class="text-input full-input" placeholder="请输入密码" @keyup.enter="submitAuth" />
          </template>
          <template v-else>
            <label class="modal-label">用户名（3~32 位）</label>
            <input v-model="authForm.username" class="text-input full-input" placeholder="输入用户名" />
            <label class="modal-label">邮箱</label>
            <input v-model="authForm.email" type="email" class="text-input full-input" placeholder="name@example.com" />
            <label class="modal-label">密码（至少 6 位）</label>
            <input v-model="authForm.password" type="password" class="text-input full-input" placeholder="设置登录密码" @keyup.enter="submitAuth" />
          </template>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="showAuthModal = false">取消</button>
          <button class="btn orange" :disabled="authLoading" @click="submitAuth">
            {{ authLoading ? '提交中...' : (authMode === 'login' ? '立即登录' : '注册并登录') }}
          </button>
        </div>
      </div>
    </div>

    <!-- 保存组合详情弹窗 -->
    <div v-if="detailProfile" class="modal-mask" @click.self="detailProfile = null">
      <div class="modal-card wide-modal">
        <div class="modal-head">
          <div>
            <h3>{{ detailProfile.profileName }}</h3>
            <span class="modal-sub">
              {{ detailProfile.isLastUsed ? '当前默认（最近使用）' : '已保存组合' }} ·
              {{ currentUser ? '云端账号保存' : '浏览器本地缓存' }}
              <template v-if="detailProfile.updatedAt"> · 更新于 {{ formatDateTime(detailProfile.updatedAt) }}</template>
            </span>
          </div>
          <button class="btn-close dark" @click="detailProfile = null">×</button>
        </div>
        <div class="modal-body detail-grid">
          <div class="detail-section">
            <h4>DSE 科目与成绩（{{ Object.keys(detailProfile.payload?.grades || {}).length }} 科）</h4>
            <div class="detail-tags">
              <span v-for="(g, subj) in (detailProfile.payload?.grades || {})" :key="subj" class="detail-tag">
                {{ subjectLabel(subj) }}：<strong>{{ g }}</strong>
              </span>
            </div>
          </div>
          <div class="detail-section">
            <h4>工作元素排位前 3</h4>
            <div class="detail-tags">
              <span v-for="(p, idx) in (detailProfile.payload?.selectedTopPriorities || [])" :key="p" class="detail-tag alt">
                #{{ idx + 1 }} {{ p }}
              </span>
              <span v-if="!(detailProfile.payload?.selectedTopPriorities || []).length" class="muted-text">未设置</span>
            </div>
          </div>
          <div class="detail-section">
            <h4>六型人格配置（{{ detailProfile.payload?.usePersonality ? '已启用' : '未启用' }}）</h4>
            <div v-if="detailProfile.payload?.personalityScores" class="detail-tags">
              <span v-for="(val, k) in detailProfile.payload.personalityScores" :key="k" class="detail-tag">
                {{ k }}：<strong>{{ val }}</strong>
              </span>
            </div>
          </div>
          <div class="detail-section">
            <h4>意向 JUPAS 代码与排序方案</h4>
            <p class="detail-line">意向代码：<code>{{ detailProfile.payload?.targetCodesText || DEFAULT_TARGET_CODES }}</code></p>
            <p class="detail-line">Top 20 排序模式：<code>{{ detailProfile.payload?.top20SortMode || 'best_fit' }}</code></p>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn danger-outline" @click="handleDeleteProfile(detailProfile); detailProfile = null">删除组合</button>
          <div class="foot-right">
            <button class="btn" @click="detailProfile = null">关闭</button>
            <button class="btn orange" @click="applySavedProfile(detailProfile); detailProfile = null">立即套用并算分</button>
          </div>
        </div>
      </div>
    </div>

    <footer class="disclaimer">
      {{ disclaimer || '数据基于历年收生统计，仅供参考，最终收生要求及计分方法以各大学及 JUPAS 官方最新公布为准。' }}
    </footer>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { jupasApi, authApi, authStorage, adminApi } from './api'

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
    const res = await jupasApi.aiChat({
      jupasCode: code,
      grades: { ...grades },
      workPriorityRanks: buildWorkPriorityRanks(),
      history: [],
      question: ''
    })
    const ans = res?.answer || '未返回建议，请检查 LLM_API_KEY 配置。'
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
  if (!role) return '計入科目'
  const r = String(role).toLowerCase()
  const isWeightCapped = r.endsWith('_weight_capped') || r.endsWith('_capped')
  const base = r.replace(/_weight_capped$/, '').replace(/_capped$/, '')
  let label = ''
  if (base === 'compulsory' || base === 'required') {
    label = '核心必修（必須計入總分）'
  } else if (base === 'best_n') {
    label = '最佳 N 科（按加權後分數由高至低挑選）'
  } else if (base.startsWith('slot_') || base === 'pool_required') {
    label = '指定選修池（從指定科目組選取最高分）'
  } else if (base.startsWith('bonus_6th')) {
    const m = base.match(/x([0-9.]+)/)
    label = m ? `第 6 科額外加分（按 ×${m[1]} 折算累加）` : '第 6 科額外加分（按院校比例折算累加）'
  } else if (base.startsWith('bonus_7th')) {
    const m = base.match(/x([0-9.]+)/)
    label = m ? `第 7 科額外加分（按 ×${m[1]} 折算累加）` : '第 7 科額外加分（按院校比例折算累加）'
  } else {
    label = role
  }
  return isWeightCapped ? `${label}｜已觸發加權科數上限，降回原分` : label
}

function formatStatusZh(status) {
  const map = {
    safe: '穩陣',
    borderline: '邊緣衝刺',
    reach: '難度較高',
    ineligible: '未達門檻',
    unknown: '待補數據',
  }
  return map[status] || status || '未知'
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
  return `你的加權總分 ${item.weightedTotal} − 參考中位數 ${item.median} = ${sign} 分；穩陣門檻 ≥ 中位數（${item.median}），${lqTxt} → 判定為「${formatStatusZh(item.gapStatus)}」。`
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


// =========================================================================
// 登录认证 & 多套输入组合保存 / 本地缓存（默认恢复最后一次保存）
// =========================================================================
const LOCAL_PROFILES_KEY = 'rp_saved_profiles_v1'
const currentUser = ref(null)
const showAuthModal = ref(false)
const authMode = ref('login')
const authLoading = ref(false)
const authError = ref('')
const authForm = reactive({ account: '', username: '', email: '', password: '' })

const savedProfiles = ref([])
const activeSavedProfileId = ref(null)
const saveProfileName = ref('')
const savingProfile = ref(false)
const detailProfile = ref(null)
const showInputDrawer = ref(false)
const showProfilesDrawer = ref(false)
const activeSavedProfileName = computed(() => {
  const found = savedProfiles.value.find((p) => p.id === activeSavedProfileId.value)
  return found ? found.profileName : ''
})

function openAuthModal(mode = 'login') {
  authMode.value = mode
  authError.value = ''
  authForm.password = ''
  showAuthModal.value = true
}

function captureCurrentPayload() {
  return {
    grades: { ...grades },
    selectedTopPriorities: [...selectedTopPriorities.value],
    usePersonality: usePersonality.value,
    personalityScores: { ...personalityScores },
    targetCodesText: targetCodesText.value,
    top20SortMode: top20SortMode.value
  }
}

function applyPayloadSnapshot(payload) {
  if (!payload || typeof payload !== 'object') return
  if (payload.grades && typeof payload.grades === 'object' && Object.keys(payload.grades).length) {
    Object.keys(grades).forEach((k) => delete grades[k])
    Object.entries(payload.grades).forEach(([k, v]) => { grades[k] = v })
    activePresetId.value = ''
  }
  if (Array.isArray(payload.selectedTopPriorities)) {
    selectedTopPriorities.value = [...payload.selectedTopPriorities]
  }
  if (typeof payload.usePersonality === 'boolean') {
    usePersonality.value = payload.usePersonality
  }
  if (payload.personalityScores && typeof payload.personalityScores === 'object') {
    Object.assign(personalityScores, payload.personalityScores)
  }
  if (typeof payload.targetCodesText === 'string') {
    targetCodesText.value = payload.targetCodesText
  }
  if (typeof payload.top20SortMode === 'string') {
    top20SortMode.value = payload.top20SortMode
  }
}

function loadLocalProfiles() {
  try {
    const raw = localStorage.getItem(LOCAL_PROFILES_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function persistLocalProfiles(list) {
  try {
    localStorage.setItem(LOCAL_PROFILES_KEY, JSON.stringify(list))
  } catch { /* ignore quota error */ }
}

async function refreshSavedProfiles(applyLastUsed = false) {
  if (currentUser.value) {
    try {
      const res = await authApi.listProfiles()
      savedProfiles.value = res.items || []
      const last = res.lastUsedProfile || savedProfiles.value.find((p) => p.isLastUsed) || savedProfiles.value[0]
      if (applyLastUsed && last) {
        activeSavedProfileId.value = last.id
        saveProfileName.value = last.profileName
        applyPayloadSnapshot(last.payload)
      }
      return
    } catch {
      // 回退本地
    }
  }
  const local = loadLocalProfiles()
  savedProfiles.value = local
  const last = local.find((p) => p.isLastUsed) || local[0]
  if (applyLastUsed && last) {
    activeSavedProfileId.value = last.id
    saveProfileName.value = last.profileName
    applyPayloadSnapshot(last.payload)
  }
}

async function handleSaveProfile(overwriteCurrent = false) {
  const name = (saveProfileName.value || '').trim() || `组合 ${savedProfiles.value.length + 1}`
  const payload = captureCurrentPayload()
  savingProfile.value = true
  errorMsg.value = ''
  try {
    if (currentUser.value) {
      const saved = await authApi.saveProfile({
        id: overwriteCurrent ? activeSavedProfileId.value : null,
        profileName: name,
        payload
      })
      activeSavedProfileId.value = saved.id
      saveProfileName.value = saved.profileName
      await refreshSavedProfiles(false)
    } else {
      const now = new Date().toISOString()
      const list = loadLocalProfiles().map((p) => ({ ...p, isLastUsed: false }))
      if (overwriteCurrent && activeSavedProfileId.value != null) {
        const idx = list.findIndex((p) => p.id === activeSavedProfileId.value)
        if (idx >= 0) {
          list[idx] = { ...list[idx], profileName: name, payload, isLastUsed: true, updatedAt: now }
        } else {
          const id = 'local_' + Date.now()
          list.unshift({ id, profileName: name, payload, isLastUsed: true, createdAt: now, updatedAt: now })
          activeSavedProfileId.value = id
        }
      } else {
        const id = 'local_' + Date.now()
        list.unshift({ id, profileName: name, payload, isLastUsed: true, createdAt: now, updatedAt: now })
        activeSavedProfileId.value = id
      }
      persistLocalProfiles(list)
      saveProfileName.value = name
      savedProfiles.value = list
    }
  } catch (err) {
    errorMsg.value = '保存组合失败：' + (err?.response?.data?.message || err.message)
  } finally {
    savingProfile.value = false
  }
}

async function applySavedProfile(sp) {
  if (!sp) return
  activeSavedProfileId.value = sp.id
  saveProfileName.value = sp.profileName
  applyPayloadSnapshot(sp.payload)
  if (currentUser.value && typeof sp.id === 'number') {
    try {
      await authApi.activateProfile(sp.id)
      await refreshSavedProfiles(false)
    } catch { /* ignore */ }
  } else {
    const list = loadLocalProfiles().map((p) => ({ ...p, isLastUsed: p.id === sp.id }))
    persistLocalProfiles(list)
    savedProfiles.value = list
  }
  await runAll()
}

async function handleDeleteProfile(sp) {
  if (!sp) return
  try {
    if (currentUser.value && typeof sp.id === 'number') {
      await authApi.deleteProfile(sp.id)
      if (activeSavedProfileId.value === sp.id) activeSavedProfileId.value = null
      await refreshSavedProfiles(false)
    } else {
      const list = loadLocalProfiles().filter((p) => p.id !== sp.id)
      if (list.length && !list.some((p) => p.isLastUsed)) list[0].isLastUsed = true
      persistLocalProfiles(list)
      if (activeSavedProfileId.value === sp.id) activeSavedProfileId.value = null
      savedProfiles.value = list
    }
  } catch (err) {
    errorMsg.value = '删除组合失败：' + (err?.response?.data?.message || err.message)
  }
}

function openProfileDetail(sp) {
  detailProfile.value = sp
}

function formatDateTime(val) {
  if (!val) return ''
  return String(val).replace('T', ' ').slice(0, 19)
}

async function submitAuth() {
  authLoading.value = true
  authError.value = ''
  try {
    const res = authMode.value === 'login'
      ? await authApi.login({ account: authForm.account, password: authForm.password })
      : await authApi.register({ username: authForm.username, email: authForm.email, password: authForm.password })
    authStorage.setToken(res.token)
    currentUser.value = res.user
    showAuthModal.value = false
    await refreshSavedProfiles(true)
    await runAll()
  } catch (err) {
    authError.value = err?.response?.data?.message || err.message || '认证失败'
  } finally {
    authLoading.value = false
  }
}

async function handleLogout() {
  try {
    await authApi.logout()
  } catch { /* ignore */ }
  authStorage.clearToken()
  currentUser.value = null
  activeSavedProfileId.value = null
  if (activeTab.value === 'admin') activeTab.value = 'top20'
  await refreshSavedProfiles(true)
  await runAll()
}

async function bootstrapApp() {
  if (authStorage.getToken()) {
    try {
      currentUser.value = await authApi.me()
    } catch {
      authStorage.clearToken()
      currentUser.value = null
    }
  }
  await refreshSavedProfiles(true)
  await runAll()
}


// =========================================================================
// 管理员后台（草稿审批回写、画像批量导入、脱敏问卷查看）
// =========================================================================
const adminSubTab = ref('drafts')
const adminLoading = ref(false)
const adminNotice = ref('')
const adminError = ref('')
const draftStatusFilter = ref('DRAFT')
const adminDrafts = ref([])
const showCreateDraft = ref(false)
const draftForm = reactive({
  jupasCode: '',
  institution: '',
  nameZh: '',
  calculationMethodId: '',
  median: '',
  lowerQuartile: '',
  sourceUrl: '',
  subjectWeightsText: ''
})
const profileUpsertJson = ref('')
const profileLookupCode = ref('')
const profileLookupResult = ref(null)
const qFilterCode = ref('')
const qFilterYear = ref('')
const adminQuestionnaires = ref([])

function openAdminTab() {
  activeTab.value = 'admin'
  adminNotice.value = ''
  adminError.value = ''
  if (adminSubTab.value === 'drafts') loadAdminDrafts()
  else if (adminSubTab.value === 'questionnaires') loadAdminQuestionnaires()
}

function prettyJson(raw) {
  if (!raw) return ''
  try {
    return JSON.stringify(typeof raw === 'string' ? JSON.parse(raw) : raw, null, 2)
  } catch {
    return String(raw)
  }
}

async function loadAdminDrafts() {
  adminLoading.value = true
  adminError.value = ''
  try {
    adminDrafts.value = await adminApi.listDrafts(draftStatusFilter.value)
  } catch (err) {
    adminError.value = '加载草稿失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

async function submitNewDraft() {
  const code = (draftForm.jupasCode || '').trim().toUpperCase()
  if (!code) {
    adminError.value = '请填写 JUPAS 代码'
    return
  }
  const payload = {}
  if (draftForm.institution.trim()) payload.institution = draftForm.institution.trim()
  if (draftForm.nameZh.trim()) payload.nameZh = draftForm.nameZh.trim()
  if (draftForm.calculationMethodId !== '' && draftForm.calculationMethodId != null) {
    payload.calculationMethodId = Number(draftForm.calculationMethodId)
  }
  if (draftForm.median !== '' && draftForm.median != null) payload.median = Number(draftForm.median)
  if (draftForm.lowerQuartile !== '' && draftForm.lowerQuartile != null) payload.lowerQuartile = Number(draftForm.lowerQuartile)
  if (draftForm.subjectWeightsText.trim()) {
    try {
      payload.subjectWeights = JSON.parse(draftForm.subjectWeightsText)
    } catch {
      adminError.value = '科目加权 JSON 格式错误，请检查引号与逗号'
      return
    }
  }
  if (!Object.keys(payload).length) {
    adminError.value = '请至少填写一项需要变更的字段'
    return
  }
  adminLoading.value = true
  adminError.value = ''
  adminNotice.value = ''
  try {
    await adminApi.createDraft({
      jupasCode: code,
      sourceUrl: draftForm.sourceUrl.trim() || null,
      payloadJson: JSON.stringify(payload),
      diffSummaryJson: JSON.stringify({ fields: Object.keys(payload), submittedBy: currentUser.value?.username || 'admin' })
    })
    adminNotice.value = `已提交 ${code} 变更草稿，请在待审核列表中审核并回写主表。`
    showCreateDraft.value = false
    Object.assign(draftForm, { jupasCode: '', institution: '', nameZh: '', calculationMethodId: '', median: '', lowerQuartile: '', sourceUrl: '', subjectWeightsText: '' })
    draftStatusFilter.value = 'DRAFT'
    await loadAdminDrafts()
  } catch (err) {
    adminError.value = '提交草稿失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

async function handleReviewDraft(draftId, action) {
  adminLoading.value = true
  adminError.value = ''
  adminNotice.value = ''
  try {
    const res = await adminApi.reviewDraft(draftId, {
      action,
      reviewer: currentUser.value?.username || 'admin'
    })
    if (action === 'APPROVE') {
      const fields = (res.updatedFields || []).join(', ') || '无变更字段'
      adminNotice.value = `草稿 #${draftId}（${res.jupasCode}）已审核通过并事务性回写主表！更新字段：${fields}`
    } else {
      adminNotice.value = `草稿 #${draftId}（${res.jupasCode}）已驳回。`
    }
    await loadAdminDrafts()
  } catch (err) {
    adminError.value = '审核操作失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

function onProfileJsonFileChange(evt) {
  const file = evt.target.files?.[0]
  if (!file) return
  const reader = new FileReader()
  reader.onload = () => {
    profileUpsertJson.value = String(reader.result || '')
  }
  reader.readAsText(file, 'utf-8')
}

async function submitProfileUpsert() {
  adminError.value = ''
  adminNotice.value = ''
  let parsed
  try {
    parsed = JSON.parse(profileUpsertJson.value)
    if (!Array.isArray(parsed)) throw new Error('必须为 JSON 数组')
  } catch (e) {
    adminError.value = 'JSON 解析失败：' + e.message
    return
  }
  adminLoading.value = true
  try {
    const res = await adminApi.upsertProfiles(parsed)
    adminNotice.value = `批量导入成功，共写入/更新 ${res.upsertedCount} 条专业画像。`
  } catch (err) {
    adminError.value = '批量导入失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

async function lookupAdminProfile() {
  const code = (profileLookupCode.value || '').trim().toUpperCase()
  if (!code) return
  adminLoading.value = true
  adminError.value = ''
  profileLookupResult.value = null
  try {
    profileLookupResult.value = await adminApi.getProfile(code)
  } catch (err) {
    adminError.value = '查询画像失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

async function loadAdminQuestionnaires() {
  adminLoading.value = true
  adminError.value = ''
  try {
    const res = await adminApi.listQuestionnaires({
      jupasCode: qFilterCode.value.trim() || undefined,
      entryYear: qFilterYear.value.trim() || undefined
    })
    adminQuestionnaires.value = res.items || []
  } catch (err) {
    adminError.value = '查询问卷样本失败：' + (err?.response?.data?.message || err.message)
  } finally {
    adminLoading.value = false
  }
}

onMounted(bootstrapApp)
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

.topbar-right { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.user-bar { display: flex; align-items: center; gap: 8px; }
.user-badge { background: #eff6ff; color: #1d4ed8; border: 1px solid #bfdbfe; padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 600; }
.btn.sm { padding: 5px 10px; font-size: 12px; }
.btn.primary-outline { background: #fff; color: #1d4ed8; border: 1px solid #93c5fd; }
.btn.danger-outline { background: #fff; color: #b91c1c; border: 1px solid #fecaca; }

.saved-profiles-box { margin: 12px 0; padding: 12px 14px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; }
.saved-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.save-form { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.sm-input { padding: 5px 10px; font-size: 12.5px; min-width: 190px; }
.saved-list { display: flex; flex-wrap: wrap; gap: 8px; }
.saved-chip { display: inline-flex; align-items: center; gap: 4px; background: #fff; border: 1px solid #cbd5e1; border-radius: 8px; padding: 4px 8px; font-size: 12.5px; }
.saved-chip.active { border-color: #3da5d9; background: #f0f9ff; }
.saved-name-btn { background: none; border: none; cursor: pointer; display: inline-flex; align-items: center; gap: 5px; color: #1e293b; padding: 0 4px 0 0; font-size: 12.5px; }
.default-tag { background: #dcfce7; color: #166534; font-size: 11px; padding: 1px 6px; border-radius: 999px; font-weight: 600; }
.saved-meta { color: #64748b; font-size: 11.5px; }
.chip-action { background: #f1f5f9; border: none; border-radius: 5px; padding: 2px 7px; font-size: 11.5px; cursor: pointer; color: #334155; }
.chip-action:hover { background: #e2e8f0; }
.chip-action.danger { color: #b91c1c; background: #fef2f2; }
.saved-empty { font-size: 12px; color: #64748b; }

.modal-mask { position: fixed; inset: 0; background: rgba(15, 23, 42, 0.48); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 16px; }
.modal-card { background: #fff; border-radius: 14px; width: 100%; max-width: 440px; box-shadow: 0 20px 45px rgba(15, 23, 42, 0.22); overflow: hidden; }
.modal-card.wide-modal { max-width: 600px; }
.modal-head { display: flex; justify-content: space-between; align-items: flex-start; padding: 16px 20px; border-bottom: 1px solid #e2e8f0; }
.modal-head h3 { margin: 0; font-size: 16px; color: #0f172a; }
.modal-sub { font-size: 12px; color: #64748b; }
.btn-close.dark { color: #475569; background: none; border: none; font-size: 20px; cursor: pointer; line-height: 1; }
.auth-tabs { display: flex; border-bottom: 1px solid #e2e8f0; }
.auth-tab { flex: 1; padding: 10px; border: none; background: #f8fafc; cursor: pointer; font-weight: 600; color: #64748b; }
.auth-tab.active { background: #fff; color: #0f172a; border-bottom: 2px solid #3da5d9; }
.auth-err { margin: 12px 20px 0; padding: 8px 12px; background: #fef2f2; color: #b91c1c; border-radius: 8px; font-size: 12.5px; }
.modal-body { padding: 16px 20px; display: flex; flex-direction: column; gap: 10px; max-height: 65vh; overflow-y: auto; }
.modal-label { font-size: 12.5px; font-weight: 600; color: #334155; }
.full-input { width: 100%; box-sizing: border-box; }
.auth-hint { margin: 4px 0 0; font-size: 12px; color: #64748b; line-height: 1.5; }
.modal-foot { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 12px 20px; border-top: 1px solid #e2e8f0; background: #f8fafc; }
.foot-right { display: flex; gap: 8px; }
.detail-section h4 { margin: 0 0 8px; font-size: 13px; color: #0f172a; }
.detail-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.detail-tag { background: #f1f5f9; color: #1e293b; padding: 4px 9px; border-radius: 6px; font-size: 12.5px; }
.detail-tag.alt { background: #eff6ff; color: #1d4ed8; }
.detail-line { margin: 4px 0; font-size: 12.5px; color: #334155; }
.muted-text { font-size: 12px; color: #94a3b8; }

.admin-tab-btn { border-color: #93c5fd; color: #1d4ed8; }
.admin-subtabs { display: flex; gap: 6px; flex-wrap: wrap; }
.admin-toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin: 12px 0; }
.admin-form-box { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 14px; margin-bottom: 14px; }
.admin-form-box h4 { margin: 0 0 10px; font-size: 14px; color: #0f172a; }
.admin-form-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 10px; }
.admin-form-grid .span-2 { grid-column: span 2; }
.admin-form-actions { margin-top: 12px; display: flex; justify-content: flex-end; }
.draft-list { display: flex; flex-direction: column; gap: 12px; }
.draft-card { border: 1px solid #e2e8f0; border-radius: 10px; padding: 12px 14px; background: #fff; }
.draft-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 8px; }
.draft-json-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 10px; }
.json-pre { background: #0f172a; color: #e2e8f0; padding: 10px; border-radius: 8px; font-size: 12px; overflow-x: auto; max-height: 220px; margin: 4px 0 0; }
.json-textarea { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12px; }

.top-navbar { position: sticky; top: 0; z-index: 200; display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; background: rgba(255, 255, 255, 0.96); backdrop-filter: blur(8px); border: 1px solid #e2e8f0; border-radius: 12px; padding: 8px 14px; margin-bottom: 12px; box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04); }
.nav-left { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.nav-right { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.nav-tab { background: transparent; border: none; border-radius: 8px; padding: 7px 13px; font-size: 13.5px; font-weight: 600; color: #475569; cursor: pointer; transition: all 0.15s; }
.nav-tab:hover { background: #f1f5f9; color: #0f172a; }
.nav-tab.active { background: #0f172a; color: #fff; }
.status-dot { width: 9px; height: 9px; border-radius: 50%; background: #22c55e; display: inline-block; }
.status-dot.busy { background: #f59e0b; animation: pulse 1s infinite; }
@keyframes pulse { 0%, 100% { opacity: 1; } 50% { opacity: 0.35; } }

.context-strip { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 10px 14px; margin-bottom: 14px; }
.context-pills { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; cursor: pointer; flex: 1; }
.ctx-pill { background: #f1f5f9; color: #1e293b; padding: 4px 9px; border-radius: 7px; font-size: 12.5px; }
.ctx-profile-tag { background: #dbeafe; color: #1d4ed8; padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 600; }
.ctx-meta-tag { background: #fef3c7; color: #92400e; padding: 4px 9px; border-radius: 999px; font-size: 12px; font-weight: 600; }
.context-actions { display: flex; align-items: center; gap: 6px; }

.drawer-mask { position: fixed; inset: 0; background: rgba(15, 23, 42, 0.42); z-index: 900; display: flex; justify-content: flex-end; }
.drawer-panel { width: 100%; max-width: 460px; height: 100%; background: #fff; box-shadow: -8px 0 30px rgba(15, 23, 42, 0.18); display: flex; flex-direction: column; }
.drawer-head { display: flex; justify-content: space-between; align-items: flex-start; padding: 16px 20px; border-bottom: 1px solid #e2e8f0; }
.drawer-head h3 { margin: 0; font-size: 16px; color: #0f172a; }
.drawer-body { flex: 1; overflow-y: auto; padding: 16px 20px; display: flex; flex-direction: column; gap: 18px; }
.drawer-foot { padding: 12px 20px; border-top: 1px solid #e2e8f0; background: #f8fafc; display: flex; justify-content: flex-end; gap: 8px; }
.drawer-section { display: flex; flex-direction: column; gap: 8px; }
.drawer-section-head { display: flex; justify-content: space-between; align-items: center; }
.drawer-section-title { font-size: 13px; font-weight: 700; color: #334155; }
.drawer-grades { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.drawer-profile-list { display: flex; flex-direction: column; gap: 10px; }
.drawer-profile-card { border: 1px solid #e2e8f0; border-radius: 10px; padding: 10px 12px; background: #fff; display: flex; flex-direction: column; gap: 8px; }
.drawer-profile-card.active { border-color: #3da5d9; background: #f0f9ff; }
.dp-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.dp-preview { display: flex; flex-wrap: wrap; gap: 4px; }
.dp-subj { background: #f1f5f9; color: #475569; font-size: 11.5px; padding: 2px 6px; border-radius: 5px; }
.dp-actions { display: flex; gap: 6px; }
</style>

