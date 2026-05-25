<template>
  <el-container class="layout-container">
    <!-- 侧边栏 -->
    <el-aside width="220px" class="sidebar">
      <div class="logo">
        <span class="logo-text">AutoReview</span>
      </div>
      
      <el-menu
        :default-active="$route.path"
        class="sidebar-menu"
        background-color="#001529"
        text-color="#a6adb4"
        active-text-color="#fff"
        router
      >
        <el-menu-item index="/dashboard">
          <el-icon><HomeFilled /></el-icon>
          <span>工作台</span>
        </el-menu-item>

        <!-- 内容创作分组 -->
        <el-sub-menu index="content">
          <template #title>
            <el-icon><VideoCameraFilled /></el-icon>
            <span>内容创作</span>
          </template>
          <el-menu-item index="/projects">
            <el-icon><VideoCameraFilled /></el-icon>
            <span>测评项目</span>
          </el-menu-item>
          <el-menu-item index="/assets">
            <el-icon><FolderOpened /></el-icon>
            <span>素材管理</span>
          </el-menu-item>
          <el-menu-item index="/script-engine">
            <el-icon><MagicStick /></el-icon>
            <span>AI 文案引擎</span>
          </el-menu-item>
          <el-menu-item index="/voice-subtitle">
            <el-icon><Microphone /></el-icon>
            <span>配音字幕管理</span>
          </el-menu-item>
        </el-sub-menu>

        <!-- 大模型分组 -->
        <el-sub-menu index="llm">
          <template #title>
            <el-icon><Cpu /></el-icon>
            <span>大模型</span>
          </template>
          <el-menu-item index="/local-llm">
            <el-icon><Cpu /></el-icon>
            <span>本地大模型</span>
          </el-menu-item>
          <el-menu-item v-if="userStore.isAdmin" index="/settings">
            <el-icon><Setting /></el-icon>
            <span>云端大模型</span>
          </el-menu-item>
        </el-sub-menu>

        <el-sub-menu v-if="userStore.isAdmin" index="system">
          <template #title>
            <el-icon><Tools /></el-icon>
            <span>系统管理</span>
          </template>
          <el-menu-item index="/users">
            <el-icon><UserFilled /></el-icon>
            <span>用户管理</span>
          </el-menu-item>
          <el-menu-item index="/roles">
            <el-icon><Avatar /></el-icon>
            <span>角色管理</span>
          </el-menu-item>
          <el-menu-item index="/permissions">
            <el-icon><Lock /></el-icon>
            <span>权限管理</span>
          </el-menu-item>
          <el-menu-item index="/database">
            <el-icon><Coin /></el-icon>
            <span>数据库管理</span>
          </el-menu-item>
          <el-menu-item index="/config">
            <el-icon><Setting /></el-icon>
            <span>配置管理</span>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>
    
    <el-container>
      <!-- 顶部导航 -->
      <el-header class="header">
        <div class="header-left">
          <span class="page-title">{{ $route.meta.title || 'AutoReview Studio' }}</span>
        </div>
        <div class="header-right">
          <el-dropdown @command="handleCommand">
            <span class="user-info">
              <el-icon class="user-icon"><User /></el-icon>
              {{ userStore.username }}
              <el-icon class="arrow-icon"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      
      <!-- 主内容区 -->
      <el-main class="main-content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
import { HomeFilled, UserFilled, User, ArrowDown, VideoCameraFilled, FolderOpened, MagicStick, Setting, Cpu, Tools, Avatar, Lock, Coin, Microphone } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const handleCommand = (command) => {
  if (command === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }).then(() => {
      userStore.logout()
      ElMessage.success('已退出登录')
      router.push('/login')
    })
  }
}
</script>

<style scoped>
.layout-container {
  min-height: 100vh;
}

.sidebar {
  background: #001529;
  position: fixed;
  left: 0;
  top: 0;
  bottom: 0;
  z-index: 100;
}

.logo {
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-bottom: 1px solid rgba(255,255,255,0.1);
}

.logo-text {
  color: #fff;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 1px;
}

.sidebar-menu {
  border-right: none;
}

.sidebar-menu :deep(.el-menu-item) {
  height: 50px;
  line-height: 50px;
}

.sidebar-menu :deep(.el-menu-item:hover) {
  background: #1890ff !important;
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  background: #1890ff !important;
}

.sidebar-menu :deep(.el-sub-menu__title) {
  height: 50px;
  line-height: 50px;
}

.sidebar-menu :deep(.el-sub-menu__title:hover) {
  background: #1890ff !important;
}

.sidebar-menu :deep(.el-sub-menu .el-menu-item) {
  padding-left: 50px !important;
  min-width: auto;
}

.header {
  background: #fff;
  border-bottom: 1px solid #e8e8e8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  position: fixed;
  top: 0;
  right: 0;
  left: 220px;
  z-index: 99;
}

.page-title {
  font-size: 18px;
  font-weight: 500;
  color: #333;
}

.user-info {
  display: flex;
  align-items: center;
  cursor: pointer;
  color: #666;
  font-size: 14px;
}

.user-icon {
  margin-right: 8px;
  font-size: 16px;
}

.arrow-icon {
  margin-left: 4px;
  font-size: 12px;
}

.main-content {
  margin-left: 220px;
  margin-top: 64px;
  background: #f0f2f5;
  min-height: calc(100vh - 64px);
  padding: 24px;
}
</style>
