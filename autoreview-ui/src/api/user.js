import request from '@/utils/request'

export const getUserList = () => request.get('/users')

export const getUserById = (id) => request.get(`/users/${id}`)

export const createUser = (data) => request.post('/users', data)

export const updateUser = (id, data) => request.put(`/users/${id}`, data)

export const deleteUser = (id) => request.delete(`/users/${id}`)

export const updatePassword = (id, data) => request.put(`/users/${id}/password`, data)
