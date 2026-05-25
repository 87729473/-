import axios from 'axios'
import mockApi from '@/mock/assetMock'

const USE_MOCK = false

const assetApi = {
  // 上传文件
  async uploadFile(file, params = {}) {
    if (USE_MOCK) {
      return mockApi.uploadFile(file, params)
    }
    const formData = new FormData()
    formData.append('file', file)
    if (params.productId) formData.append('productId', params.productId)
    if (params.projectId) formData.append('projectId', params.projectId)
    if (params.storageType) formData.append('storageType', params.storageType)
    if (params.serverConfig) formData.append('serverConfig', JSON.stringify(params.serverConfig))
    const response = await axios.post('/api/asset/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    return response.data.data
  },

  // 获取素材详情
  async getAssetDetail(id) {
    if (USE_MOCK) return mockApi.getAssetDetail(id)
    const response = await axios.get(`/api/asset/${id}`)
    return response.data.data
  },

  // 获取素材列表
  async getAssetList(params = {}) {
    if (USE_MOCK) return mockApi.getAssetList(params)
    const response = await axios.get('/api/asset/list', { params })
    return response.data.data
  },

  // 更新素材
  async updateAsset(id, data) {
    if (USE_MOCK) return mockApi.updateAsset(id, data)
    const response = await axios.put(`/api/asset/${id}`, data)
    return response.data.data
  },

  // 删除素材
  async deleteAsset(id) {
    if (USE_MOCK) return mockApi.deleteAsset(id)
    await axios.delete(`/api/asset/${id}`)
    return true
  },

  // 批量删除素材
  async batchDeleteAssets(ids) {
    if (USE_MOCK) return mockApi.batchDeleteAssets(ids)
    await axios.delete('/api/asset/batch', { data: ids })
    return true
  },

  // 根据产品ID获取素材
  async getAssetsByProductId(productId) {
    if (USE_MOCK) return mockApi.getAssetsByProductId(productId)
    const response = await axios.get(`/api/asset/product/${productId}`)
    return response.data.data
  },

  // 根据项目ID获取素材
  async getAssetsByProjectId(projectId) {
    if (USE_MOCK) return mockApi.getAssetsByProjectId(projectId)
    const response = await axios.get(`/api/asset/project/${projectId}`)
    return response.data.data
  },

  // 获取类型选项
  async getTypeOptions() {
    if (USE_MOCK) return mockApi.getTypeOptions()
    const response = await axios.get('/api/asset/type-options')
    return response.data.data
  },

  // 获取统计信息
  async getAssetStats() {
    if (USE_MOCK) return mockApi.getAssetStats()
    const response = await axios.get('/api/asset/stats')
    return response.data.data
  },

  // 获取存储配置
  async getStorageConfig() {
    const response = await axios.get('/api/asset/storage-config')
    return response.data.data
  }
}

export default assetApi
