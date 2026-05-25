import mockApi from '@/mock'

export const login = (data) => mockApi.login(data)

export const register = (data) => mockApi.createUser({ ...data, role: 2 })

export const getCurrentUser = () => mockApi.getCurrentUser()
