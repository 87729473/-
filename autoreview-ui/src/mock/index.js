/**
 * Mock 数据服务 - 在后端未就绪时提供模拟数据
 */

// 模拟用户数据库
let mockUsers = [
  { id: 1, username: 'admin', password: 'admin123', nickname: '管理员', email: 'admin@autoreview.com', role: 0, status: 1, createdAt: '2026-01-01 10:00:00' },
  { id: 2, username: 'editor01', password: '123456', nickname: '编辑小王', email: 'editor@autoreview.com', role: 1, status: 1, createdAt: '2026-01-05 14:30:00' },
  { id: 3, username: 'user01', password: '123456', nickname: '用户张三', email: 'user01@autoreview.com', role: 2, status: 1, createdAt: '2026-01-10 09:15:00' },
  { id: 4, username: 'user02', password: '123456', nickname: '用户李四', email: 'user02@autoreview.com', role: 2, status: 0, createdAt: '2026-01-12 16:45:00' },
  { id: 5, username: 'editor02', password: '123456', nickname: '编辑小赵', email: 'editor02@autoreview.com', role: 1, status: 1, createdAt: '2026-02-01 11:20:00' }
]

let nextId = 6

// 模拟网络延迟
const delay = (ms = 300) => new Promise(resolve => setTimeout(resolve, ms))

// 转换为响应格式
function toResponse(user) {
  if (!user) return null
  return {
    id: user.id,
    username: user.username,
    password: user.password,
    nickname: user.nickname,
    email: user.email,
    role: user.role,
    roleName: user.role === 0 ? '管理员' : user.role === 1 ? '编辑' : '普通用户',
    status: user.status,
    statusName: user.status === 1 ? '启用' : '禁用',
    createdAt: user.createdAt
  }
}

// Mock API 方法
const mockApi = {
  // 登录
  async login({ username, password }) {
    await delay()
    const user = mockUsers.find(u => u.username === username && u.password === password)
    if (!user) {
      throw new Error('用户名或密码错误')
    }
    if (user.status === 0) {
      throw new Error('账号已被禁用')
    }
    return {
      token: 'mock-jwt-token-' + user.id + '-' + Date.now(),
      user: toResponse(user)
    }
  },

  // 获取当前用户
  async getCurrentUser() {
    await delay()
    // 从token中解析用户ID
    const token = localStorage.getItem('token') || ''
    const idStr = token.replace('mock-jwt-token-', '').split('-')[0]
    const userId = parseInt(idStr)
    const user = mockUsers.find(u => u.id === userId)
    if (!user) throw new Error('用户不存在')
    return toResponse(user)
  },

  // 获取用户列表
  async getUserList() {
    await delay()
    return mockUsers.map(toResponse)
  },

  // 获取单个用户
  async getUserById(id) {
    await delay()
    const user = mockUsers.find(u => u.id === id)
    if (!user) throw new Error('用户不存在')
    return toResponse(user)
  },

  // 创建用户
  async createUser(data) {
    await delay()
    if (mockUsers.find(u => u.username === data.username)) {
      throw new Error('用户名已存在')
    }
    const newUser = {
      id: nextId++,
      username: data.username,
      password: data.password,
      nickname: data.nickname || '',
      email: data.email || '',
      role: data.role ?? 2,
      status: 1,
      createdAt: new Date().toLocaleString('zh-CN', { hour12: false }).replace(/\//g, '-')
    }
    mockUsers.push(newUser)
    return toResponse(newUser)
  },

  // 更新用户
  async updateUser(id, data) {
    await delay()
    const user = mockUsers.find(u => u.id === id)
    if (!user) throw new Error('用户不存在')
    if (data.nickname !== undefined) user.nickname = data.nickname
    if (data.email !== undefined) user.email = data.email
    if (data.role !== undefined) user.role = data.role
    if (data.status !== undefined) user.status = data.status
    return toResponse(user)
  },

  // 删除用户
  async deleteUser(id) {
    await delay()
    const index = mockUsers.findIndex(u => u.id === id)
    if (index === -1) throw new Error('用户不存在')
    mockUsers.splice(index, 1)
    return true
  },

  // 修改密码
  async updatePassword(id, data) {
    await delay()
    const user = mockUsers.find(u => u.id === id)
    if (!user) throw new Error('用户不存在')
    if (!data.newPassword || data.newPassword.length < 6) {
      throw new Error('密码至少6位')
    }
    user.password = data.newPassword
    return toResponse(user)
  }
}

export default mockApi
