import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    name: 'Layout',
    component: () => import('@/views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: '/dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '工作台', icon: 'HomeFilled' }
      },
      {
        path: '/projects',
        name: 'ProjectList',
        component: () => import('@/views/ProjectList.vue'),
        meta: { title: '测评项目', icon: 'VideoCameraFilled' }
      },
      {
        path: '/drafts',
        name: 'DraftProjects',
        component: () => import('@/views/DraftProjects.vue'),
        meta: { title: '草稿项目', icon: 'Document' }
      },
      {
        path: '/assets',
        name: 'AssetManage',
        component: () => import('@/views/AssetManage.vue'),
        meta: { title: '素材管理', icon: 'FolderOpened' }
      },
      {
        path: '/script-engine',
        name: 'ScriptEngine',
        component: () => import('@/views/ScriptEngine.vue'),
        meta: { title: 'AI 文案引擎', icon: 'MagicStick' }
      },
      {
        path: '/voice-subtitle',
        name: 'VoiceSubtitleManage',
        component: () => import('@/views/VoiceSubtitleManage.vue'),
        meta: { title: '配音字幕管理', icon: 'Microphone' }
      },
      {
        path: '/local-llm',
        name: 'LocalLLM',
        component: () => import('@/views/LocalLLM.vue'),
        meta: { title: '本地大模型', icon: 'Cpu' }
      },
      {
        path: '/settings',
        name: 'Settings',
        component: () => import('@/views/Settings.vue'),
        meta: { title: '云端大模型', icon: 'Setting', admin: true }
      },
      {
        path: '/users',
        name: 'UserManage',
        component: () => import('@/views/UserManage.vue'),
        meta: { title: '用户管理', icon: 'UserFilled', admin: true }
      },
      {
        path: '/roles',
        name: 'RoleManage',
        component: () => import('@/views/RoleManage.vue'),
        meta: { title: '角色管理', icon: 'Avatar', admin: true }
      },
      {
        path: '/permissions',
        name: 'PermissionManage',
        component: () => import('@/views/PermissionManage.vue'),
        meta: { title: '权限管理', icon: 'Lock', admin: true }
      },
      {
        path: '/database',
        name: 'DatabaseManage',
        component: () => import('@/views/DatabaseManage.vue'),
        meta: { title: '数据库管理', icon: 'DataLine', admin: true }
      },
      {
        path: '/config',
        name: 'ConfigManage',
        component: () => import('@/views/ConfigManage.vue'),
        meta: { title: '配置管理', icon: 'Setting', admin: true }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach(async (to, from, next) => {
  const userStore = useUserStore()
  
  // 公开页面直接放行
  if (to.meta.public) {
    next()
    return
  }
  
  // 检查是否登录
  if (!userStore.isLoggedIn) {
    next('/login')
    return
  }
  
  // 获取用户信息（如果还没有）
  if (!userStore.userInfo) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      next('/login')
      return
    }
  }
  
  // 管理员权限检查
  if (to.meta.admin && !userStore.isAdmin) {
    next('/dashboard')
    return
  }
  
  next()
})

export default router
