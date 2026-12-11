import axios from 'axios'

const api = axios.create({
  baseURL: '/v1',
  timeout: 15000
})

export const jupasApi = {
  previewWeights: (ranks) => api.post('/jupas/weights-preview', ranks).then(r => r.data),
  gapAnalysis: (payload) => api.post('/jupas/gap-analysis', payload).then(r => r.data),
  simulate: (payload) => api.post('/jupas/simulate', payload).then(r => r.data),
  top20: (payload) => api.post('/jupas/top20', payload).then(r => r.data),
  eligible: (payload) => api.post('/jupas/eligible', payload).then(r => r.data)
}
