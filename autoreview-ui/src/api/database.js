import request from '@/utils/request'

// 获取所有表名
export function getTables() {
  return request.get('/database/tables')
}

// 获取表结构
export function getTableColumns(tableName) {
  return request.get(`/database/table/${tableName}/columns`)
}

// 获取表数据（分页）
export function getTableData(tableName, { page = 1, size = 20, search, searchColumn } = {}) {
  const params = { page, size }
  if (search) params.search = search
  if (searchColumn) params.searchColumn = searchColumn
  return request.get(`/database/table/${tableName}/data`, { params })
}

// 新增记录
export function insertRow(tableName, data) {
  return request.post(`/database/table/${tableName}/data`, data)
}

// 更新记录
export function updateRow(tableName, data) {
  return request.put(`/database/table/${tableName}/data`, data)
}

// 删除记录
export function deleteRow(tableName, data) {
  return request.delete(`/database/table/${tableName}/data`, { data })
}

// 执行自定义SQL查询
export function executeQuery(sql) {
  return request.post('/database/query', { sql })
}
