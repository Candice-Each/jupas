import axios from 'axios'

// 常规算分与查询接口（毫秒级，15s 超时）
const api = axios.create({
  baseURL: '/v1',
  timeout: 15000
})

// AI 建议与多轮追问接口（LLM 生成较慢，给足 90s 超时）
const aiApi = axios.create({
  baseURL: '/v1',
  timeout: 90000
})

// 兼容统一返回壳 { code: "OK", message, data, disclaimer } 与旧版直接返回
const unwrap = (r) => {
  const body = r.data
  if (body && body.code === 'OK' && body.data !== undefined) {
    return body.data
  }
  return body
}

export const jupasApi = {
  getMeta: () => api.get('/jupas/meta').then(unwrap),
  listProgrammes: (params) => api.get('/jupas/programmes', { params }).then(unwrap),
  getProgrammeDetail: (jupasCode) => api.get(`/jupas/programmes/${jupasCode}`).then(unwrap),
  previewWeights: (ranks) => api.post('/jupas/weights-preview', ranks).then(unwrap),
  gapAnalysis: (payload) => api.post('/jupas/gap-analysis', payload).then(unwrap),
  simulate: (payload) => api.post('/jupas/simulate', payload).then(unwrap),
  top20: (payload, sortMode = 'selectivity') =>
    api.post(`/jupas/top20?sortMode=${encodeURIComponent(sortMode)}`, payload).then(unwrap),
  eligible: (payload) => api.post('/jupas/eligible', payload).then(unwrap),
  submitQuestionnaire: (payload) => api.post('/jupas/questionnaire', payload).then(unwrap),
  aiChat: (payload) => aiApi.post('/jupas/ai-chat', payload).then(unwrap),
  health: () => api.get('/health').then(unwrap)
}
