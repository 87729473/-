import request from '@/utils/request'
import mockApi from '@/mock/projectMock'

// 使用 Mock API 标志
const USE_MOCK = false

const projectApi = {
  // 获取项目列表
  async getProjectList(params = {}) {
    if (USE_MOCK) {
      return mockApi.getProjectList(params)
    }
    return request.get('/project/list', { params })
  },

  // 获取项目详情
  async getProjectDetail(id) {
    if (USE_MOCK) {
      return mockApi.getProjectDetail(id)
    }
    return request.get(`/project/${id}`)
  },

  // 创建项目
  async createProject(data) {
    if (USE_MOCK) {
      return mockApi.createProject(data)
    }
    return request.post('/project/create', data)
  },

  // 更新项目
  async updateProject(id, data) {
    if (USE_MOCK) {
      return mockApi.updateProject(id, data)
    }
    return request.put(`/project/${id}`, data)
  },

  // 删除项目
  async deleteProject(id) {
    if (USE_MOCK) {
      return mockApi.deleteProject(id)
    }
    return request.delete(`/project/${id}`)
  },

  // 生成脚本（同步，5分钟超时）
  async generateScript(projectId, customPrompt, config = {}) {
    if (USE_MOCK) {
      return mockApi.generateScript(projectId, customPrompt)
    }
    return request.post(
      `/project/${projectId}/generate-script`,
      {
        customPrompt,
        modelType: config.modelType || 'cloud',
        enableSearch: config.enableSearch || false
      },
      { timeout: 300000 }
    )
  },

  // 获取脚本生成状态
  async getGenerateStatus(projectId) {
    return request.get(`/project/${projectId}/generate-status`)
  },

  // 开始剪辑
  async startEditing(projectId, autoEdit = true) {
    if (USE_MOCK) {
      return mockApi.startEditing(projectId, autoEdit)
    }
    return request.post(`/project/${projectId}/start-edit`, { autoEdit })
  },

  // 获取状态选项
  async getStatusOptions() {
    if (USE_MOCK) {
      return mockApi.getStatusOptions()
    }
    return request.get('/project/status-options')
  },

  // 获取产品类型选项
  async getProductTypeOptions() {
    if (USE_MOCK) {
      return mockApi.getProductTypeOptions()
    }
    return request.get('/project/product-type-options')
  },

  // 获取测评类型选项
  async getReviewTypeOptions() {
    if (USE_MOCK) {
      return mockApi.getReviewTypeOptions()
    }
    return request.get('/project/review-type-options')
  },

  // 获取本地大模型状态
  async getLocalLLMStatus() {
    return request.get('/project/local-llm/status')
  },

  // 获取脚本生成实时进度
  async getGenerateProgress(projectId) {
    return request.get(`/project/${projectId}/generate-progress`)
  }
}

export default projectApi
