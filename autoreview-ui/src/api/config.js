import axios from 'axios'

const BASE_URL = 'http://localhost:8081'

const configApi = {
  // 获取配置列表
  async getConfigList(params = {}) {
    const response = await axios.get(`${BASE_URL}/api/config/list`, { params })
    return response.data.data
  },

  // 新增配置
  async addConfig(data) {
    const response = await axios.post(`${BASE_URL}/api/config/add`, data)
    return response.data
  },

  // 编辑配置
  async updateConfig(data) {
    const response = await axios.put(`${BASE_URL}/api/config/update`, data)
    return response.data
  },

  // 删除配置
  async deleteConfig(id) {
    const response = await axios.delete(`${BASE_URL}/api/config/delete/${id}`)
    return response.data
  }
}

export default configApi
