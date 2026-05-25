import axios from 'axios'

const BASE_URL = 'http://localhost:8081'

const scriptEngineApi = {
  // 健康检查
  async healthCheck() {
    const response = await axios.get(`${BASE_URL}/api`, { timeout: 5000 })
    return response.data
  },

  // 获取评测类型列表
  async getReviewTypes() {
    const response = await axios.get(`${BASE_URL}/api/review-types`)
    return response.data
  },

  // 获取文案风格列表
  async getStyles() {
    const response = await axios.get(`${BASE_URL}/api/styles`)
    return response.data
  },

  // 获取模板列表
  async getTemplates() {
    const response = await axios.get(`${BASE_URL}/api/templates`)
    return response.data
  },

  // 同步生成文案
  async generateScript(data) {
    const response = await axios.post(`${BASE_URL}/api/generate`, data, {
      timeout: 180000 // 3分钟超时
    })
    return response.data
  },

  // 异步生成文案（提交任务）
  async generateScriptAsync(data) {
    const response = await axios.post(`${BASE_URL}/api/generate/async`, data)
    return response.data
  },

  // 查询异步任务状态
  async getTaskStatus(taskId) {
    const response = await axios.get(`${BASE_URL}/api/tasks/${taskId}`)
    return response.data
  },

  // 获取生成历史
  async getHistory(params = {}) {
    const query = new URLSearchParams(params).toString()
    const url = query ? `${BASE_URL}/api/history?${query}` : `${BASE_URL}/api/history`
    const response = await axios.get(url)
    return response.data
  }
}

export default scriptEngineApi
