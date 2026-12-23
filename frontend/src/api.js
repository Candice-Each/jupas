import axios from 'axios'

const api = axios.create({
  baseURL: '/v1',
  timeout: 30000
})

// 自动解包后端统一外壳 { code, message, data, disclaimer }
const unwrap = (r) => {
  const body = r.data
  if (body && typeof body === 'object' && 'code' in body && 'data' in body) {
    return body.data
  }
  return body
}

export const jupasApi = {
  previewWeights: (ranks) => api.post('/jupas/weights-preview', ranks).then(unwrap),
  gapAnalysis: (payload) => api.post('/jupas/gap-analysis', payload).then(unwrap),
  simulate: (payload) => api.post('/jupas/simulate', payload).then(unwrap),
  top20: (payload, sortMode = 'best_fit') =>
    api.post('/jupas/top20', payload, { params: { sortMode } }).then(unwrap),
  eligible: (payload) => api.post('/jupas/eligible', payload).then(unwrap),
  aiChat: (payload) => api.post('/jupas/ai-chat', payload, { timeout: 60000 }).then(unwrap),
  submitQuestionnaire: (payload) => api.post('/jupas/questionnaire', payload).then(unwrap)
}
