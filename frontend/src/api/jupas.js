import axios from 'axios'

// 常规算分/模拟接口（毫秒级，15s 超时）
const api = axios.create({
  baseURL: '/v1',
  timeout: 15000
})

// AI 建议与多轮追问接口（LLM 生成较慢，给足 90s 超时）
const aiApi = axios.create({
  baseURL: '/v1',
  timeout: 90000
})

export const jupasApi = {
  previewWeights: (ranks) => api.post('/jupas/weights-preview', ranks).then(r => r.data),
  gapAnalysis: (payload) => (payload?.includeAiAdvice ? aiApi : api).post('/jupas/gap-analysis', payload).then(r => r.data),
  simulate: (payload) => api.post('/jupas/simulate', payload).then(r => r.data),
  top20: (payload, sortMode = 'selectivity') => api.post(`/jupas/top20?sortMode=${encodeURIComponent(sortMode)}`, payload).then(r => r.data),
  eligible: (payload) => api.post('/jupas/eligible', payload).then(r => r.data),
  submitQuestionnaire: (payload) => api.post('/jupas/questionnaire/submit', payload).then(r => r.data),
  aiChat: (payload) => aiApi.post('/jupas/ai-chat', payload).then(r => r.data)
}
