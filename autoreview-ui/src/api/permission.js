import request from '@/utils/request'

export const getPermissionList = () => request.get('/permissions')

export const getPermissionTree = () => request.get('/permissions/tree')

export const getPermissionById = (id) => request.get(`/permissions/${id}`)

export const createPermission = (data) => request.post('/permissions', data)

export const updatePermission = (id, data) => request.put(`/permissions/${id}`, data)

export const deletePermission = (id) => request.delete(`/permissions/${id}`)
