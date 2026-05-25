import axios from 'axios'
import { ElMessage } from 'element-plus'

// 创建axios实例
const request = axios.create({
  baseURL: '/api',
  timeout: 10000 // 全局超时10秒，生成脚本接口请在调用时单独设置更长的timeout
})

// 请求拦截器
request.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => {
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  response => {
    const res = response.data
    // 兼容两种格式：
    // 1. { code: 200, data: ... } — 新格式
    // 2. 直接返回数据（无 code 字段） — 旧格式/asset等
    if (res.code !== undefined) {
      if (res.code !== 200) {
        ElMessage.error(res.message || '请求失败')
        return Promise.reject(new Error(res.message))
      }
      return res.data
    }
    // 无 code 字段，直接返回整个 data
    return res
  },
  error => {
    const message = error.response?.data?.message || '网络错误'
    ElMessage.error(message)
    
    // 401未授权，跳转到登录页
    if (error.response?.status === 401) {
      localStorage.removeItem('token')
      window.location.href = '/login'
    }
    
    return Promise.reject(error)
  }
)

export default request
