/**
 * 项目模块 Mock 数据
 */

// 模拟项目数据库
let mockProjects = [
  {
    id: 1,
    name: '小米14 Pro 开箱测评',
    productName: '小米14 Pro',
    productType: 1,
    reviewType: 0,
    description: '小米14 Pro 旗舰手机开箱体验，重点测试影像系统和性能表现',
    status: 5,
    creatorId: 1,
    materialFiles: ['2999f152484c_1779287662.mp4', 'img1.jpg', 'img2.jpg'],
    scriptContent: {
      title: '小米14 Pro 开箱测评',
      sections: [
        { time: '00:00-00:15', content: '开场介绍' },
        { time: '00:15-01:00', content: '外观设计展示' },
        { time: '01:00-02:30', content: '性能测试' },
        { time: '02:30-04:00', content: '影像系统体验' },
        { time: '04:00-04:30', content: '总结' }
      ]
    },
    storyboardData: null,
    outputVideoPath: '/output/video_001.mp4',
    configParams: {
      duration: 300,
      resolution: 1,
      style: 0,
      bgmType: 0,
      autoVoice: true,
      voiceType: 1,
      subtitleStyle: 0
    },
    createdAt: '2026-05-10 10:00:00',
    updatedAt: '2026-05-12 15:30:00'
  },
  {
    id: 2,
    name: '腾讯会议 vs 钉钉对比',
    productName: '腾讯会议 / 钉钉',
    productType: 0,
    reviewType: 2,
    description: '两款主流视频会议软件的功能对比测评',
    status: 2,
    creatorId: 1,
    materialFiles: ['4197109392a0_1779283346.mp4', '8dc9d7410208_1779290079.mp4'],
    scriptContent: {
      title: '腾讯会议 vs 钉钉：视频会议软件对比',
      sections: [
        { time: '00:00-00:20', content: '引言' },
        { time: '00:20-01:30', content: '界面UI对比' },
        { time: '01:30-03:00', content: '功能对比' },
        { time: '03:00-04:00', content: '性能测试' }
      ]
    },
    storyboardData: null,
    outputVideoPath: null,
    configParams: {
      duration: 240,
      resolution: 1,
      style: 1,
      bgmType: 1,
      autoVoice: true,
      voiceType: 0,
      subtitleStyle: 1
    },
    createdAt: '2026-05-15 09:00:00',
    updatedAt: '2026-05-15 14:20:00'
  },
  {
    id: 3,
    name: 'MacBook Pro M3 深度体验',
    productName: 'MacBook Pro M3',
    productType: 1,
    reviewType: 3,
    description: 'M3芯片MacBook Pro一周深度使用体验报告',
    status: 0,
    creatorId: 1,
    materialFiles: [],
    scriptContent: null,
    storyboardData: null,
    outputVideoPath: null,
    configParams: {
      duration: 600,
      resolution: 2,
      style: 3,
      bgmType: 1,
      autoVoice: true,
      voiceType: 1,
      subtitleStyle: 0
    },
    createdAt: '2026-05-18 08:00:00',
    updatedAt: '2026-05-18 08:00:00'
  }
]

let nextProjectId = 4

// 模拟网络延迟
const delay = (ms = 300) => new Promise(resolve => setTimeout(resolve, ms))

// 状态映射
const statusMap = {
  0: { name: '草稿', color: '#909399' },
  1: { name: '生成脚本中', color: '#409EFF' },
  2: { name: '脚本待审核', color: '#E6A23C' },
  3: { name: '剪辑中', color: '#409EFF' },
  4: { name: '渲染中', color: '#409EFF' },
  5: { name: '已完成', color: '#67C23A' },
  6: { name: '失败', color: '#F56C6C' }
}

const productTypeMap = { 0: '软件', 1: '硬件', 2: '服务' }
const reviewTypeMap = { 0: '开箱', 1: '性能测试', 2: '对比评测', 3: '深度体验' }

// 转换为响应格式
function toResponse(project) {
  if (!project) return null
  return {
    id: project.id,
    name: project.name,
    productName: project.productName,
    productType: project.productType,
    productTypeName: productTypeMap[project.productType],
    reviewType: project.reviewType,
    reviewTypeName: reviewTypeMap[project.reviewType],
    description: project.description,
    status: project.status,
    statusName: statusMap[project.status]?.name,
    creatorId: project.creatorId,
    creatorName: '管理员', // 简化处理
    materialFiles: project.materialFiles,
    scriptContent: project.scriptContent,
    storyboardData: project.storyboardData,
    outputVideoPath: project.outputVideoPath,
    configParams: project.configParams,
    createdAt: project.createdAt,
    updatedAt: project.updatedAt
  }
}

// Mock API 方法
const mockApi = {
  // 创建项目
  async createProject(data) {
    await delay()
    const now = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
    const newProject = {
      id: nextProjectId++,
      name: data.name,
      productName: data.productName,
      productType: data.productType,
      reviewType: data.reviewType,
      description: data.description || '',
      status: 0,
      creatorId: 1, // 当前用户ID
      materialFiles: data.materialFiles || [],
      scriptContent: null,
      storyboardData: null,
      outputVideoPath: null,
      configParams: data.configParams || {},
      createdAt: now,
      updatedAt: now
    }
    mockProjects.push(newProject)
    return toResponse(newProject)
  },

  // 更新项目
  async updateProject(id, data) {
    await delay()
    const project = mockProjects.find(p => p.id === id)
    if (!project) throw new Error('项目不存在')

    if (data.name !== undefined) project.name = data.name
    if (data.productName !== undefined) project.productName = data.productName
    if (data.productType !== undefined) project.productType = data.productType
    if (data.reviewType !== undefined) project.reviewType = data.reviewType
    if (data.description !== undefined) project.description = data.description
    if (data.materialFiles !== undefined) project.materialFiles = data.materialFiles
    if (data.configParams !== undefined) project.configParams = data.configParams

    project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
    return toResponse(project)
  },

  // 获取项目详情
  async getProjectDetail(id) {
    await delay()
    const project = mockProjects.find(p => p.id === id)
    if (!project) throw new Error('项目不存在')
    return toResponse(project)
  },

  // 获取项目列表
  async getProjectList(params = {}) {
    await delay()
    let list = [...mockProjects]

    // 关键词搜索
    if (params.keyword) {
      const keyword = params.keyword.toLowerCase()
      list = list.filter(p =>
        p.name.toLowerCase().includes(keyword) ||
        p.productName.toLowerCase().includes(keyword)
      )
    }

    // 状态筛选
    if (params.status !== undefined && params.status !== null && params.status !== '') {
      list = list.filter(p => p.status === parseInt(params.status))
    }

    // 产品类型筛选
    if (params.productType !== undefined && params.productType !== null && params.productType !== '') {
      list = list.filter(p => p.productType === parseInt(params.productType))
    }

    // 测评类型筛选
    if (params.reviewType !== undefined && params.reviewType !== null && params.reviewType !== '') {
      list = list.filter(p => p.reviewType === parseInt(params.reviewType))
    }

    // 分页
    const pageNum = params.pageNum || 1
    const pageSize = params.pageSize || 10
    const total = list.length
    const start = (pageNum - 1) * pageSize
    const end = start + pageSize
    const pageList = list.slice(start, end)

    return {
      list: pageList.map(toResponse),
      total,
      pageNum,
      pageSize
    }
  },

  // 删除项目
  async deleteProject(id) {
    await delay()
    const index = mockProjects.findIndex(p => p.id === id)
    if (index === -1) throw new Error('项目不存在')
    mockProjects.splice(index, 1)
    return true
  },

  // 生成脚本
  async generateScript(projectId, customPrompt) {
    await delay(1000)
    const project = mockProjects.find(p => p.id === projectId)
    if (!project) throw new Error('项目不存在')

    // 更新状态
    project.status = 1
    project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')

    // 模拟生成脚本内容
    setTimeout(() => {
      project.status = 2
      project.scriptContent = {
        title: project.name,
        customPrompt: customPrompt,
        sections: [
          { time: '00:00-00:15', content: '开场白：介绍测评主题' },
          { time: '00:15-01:00', content: '产品外观展示' },
          { time: '01:00-02:30', content: '核心功能演示' },
          { time: '02:30-03:30', content: '性能数据测试' },
          { time: '03:30-04:00', content: '总结与推荐' }
        ]
      }
      project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
    }, 3000)

    return true
  },

  // 开始剪辑
  async startEditing(projectId, autoEdit) {
    await delay()
    const project = mockProjects.find(p => p.id === projectId)
    if (!project) throw new Error('项目不存在')

    if (project.status < 2) {
      throw new Error('请先生成并审核脚本')
    }

    project.status = 3
    project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')

    // 模拟剪辑过程
    setTimeout(() => {
      project.status = 4
      project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')

      setTimeout(() => {
        project.status = 5
        project.outputVideoPath = `/output/video_${String(projectId).padStart(3, '0')}.mp4`
        project.updatedAt = new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
      }, 3000)
    }, 3000)

    return true
  },

  // 获取状态选项
  async getStatusOptions() {
    await delay()
    return [
      { value: 0, label: '草稿', color: '#909399' },
      { value: 1, label: '生成脚本中', color: '#409EFF' },
      { value: 2, label: '脚本待审核', color: '#E6A23C' },
      { value: 3, label: '剪辑中', color: '#409EFF' },
      { value: 4, label: '渲染中', color: '#409EFF' },
      { value: 5, label: '已完成', color: '#67C23A' },
      { value: 6, label: '失败', color: '#F56C6C' }
    ]
  },

  // 获取产品类型选项
  async getProductTypeOptions() {
    await delay()
    return [
      { value: 0, label: '软件' },
      { value: 1, label: '硬件' },
      { value: 2, label: '服务' }
    ]
  },

  // 获取测评类型选项
  async getReviewTypeOptions() {
    await delay()
    return [
      { value: 0, label: '开箱' },
      { value: 1, label: '性能测试' },
      { value: 2, label: '对比评测' },
      { value: 3, label: '深度体验' }
    ]
  }
}

export default mockApi
