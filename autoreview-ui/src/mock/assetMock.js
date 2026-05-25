/**
 * 素材模块 Mock 数据
 */

let mockAssets = [
  {
    id: 1,
    productId: null,
    projectId: 1,
    type: 'video',
    fileName: '小米14Pro_开箱录制.mp4',
    filePath: 'https://www.w3schools.com/html/mov_bbb.mp4',
    fileSize: 524288000,
    mimeType: 'video/mp4',
    thumbnail: null,
    duration: 180.5,
    resolution: '1920x1080',
    width: 1920,
    height: 1080,
    tags: ['开箱', '小米', '手机'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-10 10:30:00'
  },
  {
    id: 2,
    productId: null,
    projectId: 1,
    type: 'image',
    fileName: '小米14Pro_正面.jpg',
    filePath: '/uploads/img_001.jpg',
    fileSize: 3145728,
    mimeType: 'image/jpeg',
    thumbnail: null,
    duration: null,
    resolution: '4000x3000',
    width: 4000,
    height: 3000,
    tags: ['外观', '正面'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-10 10:35:00'
  },
  {
    id: 3,
    productId: null,
    projectId: 1,
    type: 'image',
    fileName: '小米14Pro_背面.jpg',
    filePath: '/uploads/img_002.jpg',
    fileSize: 2867200,
    mimeType: 'image/jpeg',
    thumbnail: null,
    duration: null,
    resolution: '4000x3000',
    width: 4000,
    height: 3000,
    tags: ['外观', '背面'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-10 10:36:00'
  },
  {
    id: 4,
    productId: null,
    projectId: 2,
    type: 'video',
    fileName: '腾讯会议_录屏.mp4',
    filePath: 'https://www.w3schools.com/html/movie.mp4',
    fileSize: 209715200,
    mimeType: 'video/mp4',
    thumbnail: null,
    duration: 300.0,
    resolution: '1920x1080',
    width: 1920,
    height: 1080,
    tags: ['录屏', '腾讯会议'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-15 09:30:00'
  },
  {
    id: 5,
    productId: null,
    projectId: 2,
    type: 'video',
    fileName: '钉钉_录屏.mp4',
    filePath: 'https://www.w3schools.com/html/mov_bbb.mp4',
    fileSize: 188743680,
    mimeType: 'video/mp4',
    thumbnail: null,
    duration: 280.0,
    resolution: '1920x1080',
    width: 1920,
    height: 1080,
    tags: ['录屏', '钉钉'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-15 09:45:00'
  },
  {
    id: 6,
    productId: null,
    projectId: null,
    type: 'image',
    fileName: '产品对比图.png',
    filePath: '/uploads/img_003.png',
    fileSize: 1572864,
    mimeType: 'image/png',
    thumbnail: null,
    duration: null,
    resolution: '2560x1440',
    width: 2560,
    height: 1440,
    tags: ['对比', '图表'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-16 14:00:00'
  },
  {
    id: 7,
    productId: null,
    projectId: null,
    type: 'audio',
    fileName: '背景音乐_科技感.mp3',
    filePath: '/uploads/audio_001.mp3',
    fileSize: 5242880,
    mimeType: 'audio/mpeg',
    thumbnail: null,
    duration: 210.0,
    resolution: null,
    width: null,
    height: null,
    tags: ['BGM', '科技'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-16 15:00:00'
  },
  {
    id: 8,
    productId: null,
    projectId: null,
    type: 'document',
    fileName: '小米14Pro_参数表.pdf',
    filePath: '/uploads/doc_001.pdf',
    fileSize: 1048576,
    mimeType: 'application/pdf',
    thumbnail: null,
    duration: null,
    resolution: null,
    width: null,
    height: null,
    tags: ['参数', '规格'],
    metadata: null,
    userId: 1,
    createdAt: '2026-05-17 09:00:00'
  }
]

let nextAssetId = 9

const delay = (ms = 300) => new Promise(resolve => setTimeout(resolve, ms))

const typeMap = {
  video: '视频',
  image: '图片',
  audio: '音频',
  document: '文档'
}

function formatFileSize(size) {
  if (size == null) return '-'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  if (size < 1024 * 1024 * 1024) return (size / (1024 * 1024)).toFixed(1) + ' MB'
  return (size / (1024 * 1024 * 1024)).toFixed(2) + ' GB'
}

function formatDuration(duration) {
  if (duration == null) return null
  const totalSeconds = Math.round(duration)
  const minutes = Math.floor(totalSeconds / 60)
  const seconds = totalSeconds % 60
  return String(minutes).padStart(2, '0') + ':' + String(seconds).padStart(2, '0')
}

function toResponse(asset) {
  if (!asset) return null
  return {
    id: asset.id,
    productId: asset.productId,
    projectId: asset.projectId,
    type: asset.type,
    typeName: typeMap[asset.type] || '其他',
    fileName: asset.fileName,
    filePath: asset.filePath,
    fileSize: asset.fileSize,
    fileSizeDisplay: formatFileSize(asset.fileSize),
    mimeType: asset.mimeType,
    thumbnail: asset.thumbnail,
    duration: asset.duration,
    durationDisplay: formatDuration(asset.duration),
    resolution: asset.resolution,
    width: asset.width,
    height: asset.height,
    tags: asset.tags || [],
    metadata: asset.metadata,
    userId: asset.userId,
    uploaderName: '管理员',
    createdAt: asset.createdAt
  }
}

const mockApi = {
  // 上传文件（模拟）
  async uploadFile(file, params = {}) {
    await delay(500)
    const ext = file && file.name ? file.name.substring(file.name.lastIndexOf('.')) : '.mp4'
    const newAsset = {
      id: nextAssetId++,
      productId: params.productId || null,
      projectId: params.projectId || null,
      type: params.type || 'video',
      fileName: file ? file.name : '上传文件' + ext,
      filePath: '/uploads/upload_' + Date.now() + ext,
      fileSize: file ? file.size : 0,
      mimeType: file ? file.type : '',
      thumbnail: null,
      duration: null,
      resolution: null,
      width: null,
      height: null,
      tags: [],
      metadata: null,
      userId: 1,
      createdAt: new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
    }
    mockAssets.push(newAsset)
    return {
      id: newAsset.id,
      fileName: newAsset.fileName,
      filePath: newAsset.filePath,
      type: newAsset.type,
      fileSize: newAsset.fileSize,
      thumbnail: newAsset.thumbnail
    }
  },

  // 获取素材详情
  async getAssetDetail(id) {
    await delay()
    const asset = mockAssets.find(a => a.id === id)
    if (!asset) throw new Error('素材不存在')
    return toResponse(asset)
  },

  // 获取素材列表
  async getAssetList(params = {}) {
    await delay()
    let list = [...mockAssets]

    if (params.productId) {
      list = list.filter(a => a.productId === params.productId)
    }
    if (params.projectId) {
      list = list.filter(a => a.projectId === params.projectId)
    }
    if (params.type) {
      list = list.filter(a => a.type === params.type)
    }
    if (params.keyword) {
      const kw = params.keyword.toLowerCase()
      list = list.filter(a => a.fileName.toLowerCase().includes(kw))
    }
    if (params.tag) {
      list = list.filter(a => a.tags && a.tags.some(t => t.includes(params.tag)))
    }

    const pageNum = params.pageNum || 1
    const pageSize = params.pageSize || 20
    const total = list.length
    const start = (pageNum - 1) * pageSize
    const pageList = list.slice(start, start + pageSize)

    return {
      list: pageList.map(toResponse),
      total,
      pageNum,
      pageSize
    }
  },

  // 更新素材
  async updateAsset(id, data) {
    await delay()
    const asset = mockAssets.find(a => a.id === id)
    if (!asset) throw new Error('素材不存在')
    if (data.tags) asset.tags = data.tags
    if (data.metadata) asset.metadata = data.metadata
    return toResponse(asset)
  },

  // 删除素材
  async deleteAsset(id) {
    await delay()
    const index = mockAssets.findIndex(a => a.id === id)
    if (index === -1) throw new Error('素材不存在')
    mockAssets.splice(index, 1)
    return true
  },

  // 批量删除
  async batchDeleteAssets(ids) {
    await delay()
    mockAssets = mockAssets.filter(a => !ids.includes(a.id))
    return true
  },

  // 根据产品ID获取
  async getAssetsByProductId(productId) {
    await delay()
    return mockAssets.filter(a => a.productId === productId).map(toResponse)
  },

  // 根据项目ID获取
  async getAssetsByProjectId(projectId) {
    await delay()
    return mockAssets.filter(a => a.projectId === projectId).map(toResponse)
  },

  // 获取类型选项
  async getTypeOptions() {
    await delay()
    return [
      { value: 'video', label: '视频', icon: 'VideoCamera' },
      { value: 'image', label: '图片', icon: 'Picture' },
      { value: 'audio', label: '音频', icon: 'Headset' },
      { value: 'document', label: '文档', icon: 'Document' }
    ]
  },

  // 获取统计信息
  async getAssetStats() {
    await delay()
    return {
      total: mockAssets.length,
      videoCount: mockAssets.filter(a => a.type === 'video').length,
      imageCount: mockAssets.filter(a => a.type === 'image').length,
      audioCount: mockAssets.filter(a => a.type === 'audio').length,
      documentCount: mockAssets.filter(a => a.type === 'document').length,
      totalSize: mockAssets.reduce((sum, a) => sum + (a.fileSize || 0), 0)
    }
  }
}

export default mockApi
