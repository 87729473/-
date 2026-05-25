import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login, getCurrentUser } from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  // State
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref(null)

  // Getters
  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => userInfo.value?.role === 0)
  const username = computed(() => userInfo.value?.username || '')

  // Actions
  const setToken = (newToken) => {
    token.value = newToken
    localStorage.setItem('token', newToken)
  }

  const clearToken = () => {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
  }

  const loginAction = async (loginData) => {
    const res = await login(loginData)
    setToken(res.token)
    userInfo.value = res.user
    return res
  }

  const fetchUserInfo = async () => {
    try {
      const res = await getCurrentUser()
      userInfo.value = res
      return res
    } catch (error) {
      clearToken()
      throw error
    }
  }

  const logout = () => {
    clearToken()
  }

  return {
    token,
    userInfo,
    isLoggedIn,
    isAdmin,
    username,
    setToken,
    clearToken,
    loginAction,
    fetchUserInfo,
    logout
  }
})
