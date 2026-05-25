import axios from 'axios'

const BASE_URL = 'http://localhost:8081'

const settingsApi = {
  // 获取所有配置
  async getConfig() {
    const response = await axios.get(`${BASE_URL}/api/config`)
    // 兼容 { code: 200, data: {...} } 格式
    if (response.data.code !== undefined && response.data.code === 200) {
      return response.data.data
    }
    return response.data
  },

  // 更新 LLM 配置
  async updateLLMConfig(data) {
    const response = await axios.put(`${BASE_URL}/api/config/llm`, data)
    return response.data
  },

  // 更新 RabbitMQ 配置
  async updateRabbitMQConfig(data) {
    const response = await axios.put(`${BASE_URL}/api/config/rabbitmq`, data)
    return response.data
  },

  // 更新回调配置
  async updateCallbackConfig(data) {
    const response = await axios.put(`${BASE_URL}/api/config/callback`, data)
    return response.data
  },

  // 测试 LLM 连接
  async testLLMConnection(config = null) {
    const response = await axios.post(`${BASE_URL}/api/config/test-llm`, config || {}, { timeout: 30000 })
    // 兼容 { code: 200, data: {...} } 格式
    if (response.data.code !== undefined && response.data.code === 200) {
      return response.data.data
    }
    return response.data
  },

  // ==================== LLM配置历史记录API ====================

  // 获取历史记录列表
  async getLlmHistory() {
    const response = await axios.get(`${BASE_URL}/api/config/llm/history`)
    if (response.data.code !== undefined && response.data.code === 200) {
      return response.data.data
    }
    return response.data
  },

  // 保存配置到历史记录
  async saveLlmHistory(data) {
    const response = await axios.post(`${BASE_URL}/api/config/llm/history`, data)
    return response.data
  },

  // 删除单条历史记录
  async deleteLlmHistory(id) {
    const response = await axios.delete(`${BASE_URL}/api/config/llm/history/${id}`)
    return response.data
  },

  // 清空所有历史记录
  async clearLlmHistory() {
    const response = await axios.delete(`${BASE_URL}/api/config/llm/history`)
    return response.data
  },

  // 设置默认配置
  async setDefaultLlmHistory(id) {
    const response = await axios.put(`${BASE_URL}/api/config/llm/history/${id}/default`)
    return response.data
  }
}

export default settingsApi
