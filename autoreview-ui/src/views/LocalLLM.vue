<template>
  <div class="local-llm-page">
    <!-- 顶部状态栏 -->
    <div class="page-header">
      <div class="header-left">
        <h2 class="page-title">本地大模型</h2>
        <el-tag :type="serverOnline ? 'success' : 'danger'" effect="dark" size="small">
          {{ serverOnline ? '服务在线' : '服务离线' }}
        </el-tag>
        <el-tag type="info" effect="plain" size="small">
          {{ runningCount }} 个模型运行中
        </el-tag>
      </div>
      <div class="header-right">
        <el-button :icon="Refresh" circle @click="refreshModels" :loading="refreshing" />
        <el-button type="primary" @click="showChat = true" :disabled="runningCount === 0">
          <el-icon><ChatDotRound /></el-icon>
          打开对话
        </el-button>
      </div>
    </div>

    <!-- 模型管理服务地址配置 -->
    <el-card shadow="never" class="config-bar">
      <div class="config-row">
        <span class="config-label">NovaMax 服务地址：</span>
        <el-input
          v-model="manageUrl"
          placeholder="http://127.0.0.1:3001"
          style="width: 360px"
          clearable
          @change="onManageUrlChange"
        >
          <template #append>
            <el-button :icon="Connection" @click="testManageConnection" :loading="testingManage">
              连接
            </el-button>
          </template>
        </el-input>
        <span v-if="serverOnline" class="config-status success">
          <el-icon><CircleCheck /></el-icon> 已连接
        </span>
        <span v-else class="config-status error">
          <el-icon><CircleClose /></el-icon> 未连接
        </span>
      </div>
    </el-card>

    <!-- 主内容区 -->
    <div class="main-content">
      <!-- 上方：对话面板 -->
      <div class="chat-panel" v-show="showChat">
        <div class="chat-header">
          <div class="chat-header-left">
            <el-icon :size="20"><ChatDotRound /></el-icon>
            <span class="chat-title">{{ chatModelName || '选择模型开始对话' }}</span>
            <el-tag v-if="chatModelId" type="success" size="small" effect="plain">
              {{ chatModelId }}
            </el-tag>
          </div>
          <div class="chat-header-right">
            <el-select v-model="chatModelId" placeholder="切换模型" size="small" style="width: 200px" @change="onChatModelChange">
              <el-option
                v-for="m in runningModels"
                :key="m.id"
                :label="m.name"
                :value="m.id"
              >
                <span>{{ m.name }}</span>
                <span style="color: #909399; font-size: 12px; margin-left: 8px">{{ m.id }}</span>
              </el-option>
            </el-select>
            <el-button :icon="Delete" circle size="small" @click="clearChat" title="清空对话" />
            <el-button :icon="Close" circle size="small" @click="showChat = false" />
          </div>
        </div>

        <!-- 参数配置 -->
        <div class="chat-params" v-if="showParams">
          <el-form :inline="true" size="small">
            <el-form-item label="温度">
              <el-slider v-model="chatParams.temperature" :min="0" :max="2" :step="0.1" style="width: 120px" />
              <span class="param-value">{{ chatParams.temperature }}</span>
            </el-form-item>
            <el-form-item label="最大Token">
              <el-input-number v-model="chatParams.maxTokens" :min="256" :max="32768" :step="256" size="small" />
            </el-form-item>
            <el-form-item label="系统提示词">
              <el-input v-model="chatParams.systemPrompt" placeholder="可选" style="width: 200px" />
            </el-form-item>
          </el-form>
        </div>

        <div class="chat-messages" ref="chatBoxRef">
          <div v-if="chatMessages.length === 0" class="empty-chat">
            <el-icon :size="48" color="#c0c4cc"><ChatDotRound /></el-icon>
            <p>{{ chatModelName ? '输入消息开始对话' : '请先启动一个模型' }}</p>
          </div>
          <template v-else>
            <div v-for="(msg, idx) in chatMessages" :key="idx" :class="['chat-msg', msg.role]">
              <div class="msg-avatar">
                <el-avatar :size="32" :style="{ background: msg.role === 'user' ? '#409eff' : '#67c23a' }">
                  <el-icon><UserFilled v-if="msg.role === 'user'" /><Cpu v-else /></el-icon>
                </el-avatar>
              </div>
              <div class="msg-body">
                <div class="msg-content" v-html="renderMarkdown(msg.content)"></div>
                <div class="msg-footer">
                  <span class="msg-time">{{ formatTime(msg.time) }}</span>
                  <span v-if="msg.tokens" class="msg-tokens">{{ msg.tokens }} tokens</span>
                </div>
              </div>
            </div>
          </template>
          <div v-if="chatLoading" class="chat-msg assistant">
            <div class="msg-avatar">
              <el-avatar :size="32" :style="{ background: '#67c23a' }">
                <el-icon><Cpu /></el-icon>
              </el-avatar>
            </div>
            <div class="msg-body">
              <div class="msg-content streaming-text">
                <span v-if="streamContent">{{ streamContent }}</span>
                <span v-else class="thinking-dots">
                  <span></span><span></span><span></span>
                </span>
              </div>
            </div>
          </div>
        </div>

        <div class="chat-input-bar">
          <el-button :icon="Setting" circle size="small" @click="showParams = !showParams" :type="showParams ? 'primary' : ''" />
          <el-input
            v-model="chatInput"
            type="textarea"
            :autosize="{ minRows: 1, maxRows: 4 }"
            placeholder="输入消息... (Enter 发送, Shift+Enter 换行)"
            :disabled="!chatModelId || chatLoading"
            @keydown="onChatKeydown"
          />
          <el-button
            type="primary"
            :icon="Promotion"
            :disabled="!chatModelId || !chatInput.trim() || chatLoading"
            :loading="chatLoading"
            @click="sendChat"
          />
        </div>
      </div>

      <!-- 拖拽分隔条 -->
      <div class="resize-bar" @mousedown="startResize">
        <div class="resize-bar-line"></div>
      </div>

      <!-- 下方：模型列表 -->
      <div class="model-panel">
        <div class="panel-header">
          <el-input
            v-model="searchText"
            placeholder="搜索模型..."
            :prefix-icon="Search"
            clearable
            size="default"
          />
          <el-radio-group v-model="filterType" size="small" class="filter-group">
            <el-radio-button value="all">全部</el-radio-button>
            <el-radio-button value="running">运行中</el-radio-button>
            <el-radio-button value="stopped">已停止</el-radio-button>
          </el-radio-group>
        </div>

        <div class="model-list" v-loading="loadingModels">
          <div v-if="filteredModels.length === 0" class="empty-state">
            <el-empty :description="serverOnline ? '没有找到模型' : '请先连接 NovaMax 服务'" />
          </div>
          <div
            v-for="model in filteredModels"
            :key="model.id"
            :class="['model-card', { 'is-running': model.status === 'running', 'is-selected': selectedModel?.id === model.id }]"
            @click="selectModel(model)"
          >
            <div class="model-card-header">
              <div class="model-name-row">
                <span class="model-name">{{ model.name }}</span>
                <el-tag
                  v-if="model.status === 'running'"
                  type="success"
                  size="small"
                  effect="dark"
                  class="status-tag"
                >
                  运行中
                </el-tag>
                <el-tag
                  v-else-if="model.status === 'stopped'"
                  type="info"
                  size="small"
                  class="status-tag"
                >
                  已停止
                </el-tag>
                <el-tag
                  v-else
                  type="warning"
                  size="small"
                  class="status-tag"
                >
                  {{ model.status }}
                </el-tag>
              </div>
              <div class="model-meta">
                <span class="meta-item">{{ model.type }}</span>
                <span v-if="model.port" class="meta-item port-info">:{{ model.port }}</span>
              </div>
            </div>
            <p class="model-desc">{{ model.description || '暂无描述' }}</p>
            <div class="model-actions">
              <template v-if="model.status === 'running'">
                <el-button type="danger" size="small" @click.stop="stopModel(model)" :loading="model._stopping">
                  <el-icon><VideoPause /></el-icon> 停止
                </el-button>
                <el-button type="primary" size="small" @click.stop="chatWithModel(model)">
                  <el-icon><ChatDotRound /></el-icon> 对话
                </el-button>
              </template>
              <template v-else>
                <el-button type="success" size="small" @click.stop="startModel(model)" :loading="model._starting">
                  <el-icon><VideoPlay /></el-icon> 启动
                </el-button>
              </template>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Connection, Search, ChatDotRound, VideoPlay, VideoPause,
  Delete, Close, Setting, UserFilled, Cpu, Promotion,
  CircleCheck, CircleClose
} from '@element-plus/icons-vue'
import axios from 'axios'

// ===== NovaMax 服务配置 =====
const manageUrl = ref('http://127.0.0.1:3001')
const serverOnline = ref(false)
const testingManage = ref(false)
const refreshing = ref(false)
const loadingModels = ref(false)

// ===== 模型数据 =====
const allModels = ref([])
const searchText = ref('')
const filterType = ref('all')
const selectedModel = ref(null)

// ===== 运行中模型 =====
const runningModels = computed(() => allModels.value.filter(m => m.status === 'running'))

// ===== 对话 =====
const showChat = ref(false)
const showParams = ref(false)
const chatModelId = ref('')
const chatModelName = ref('')
const chatMessages = ref([])
const chatInput = ref('')
const chatLoading = ref(false)
const streamContent = ref('')
const chatBoxRef = ref(null)

const chatParams = reactive({
  temperature: 0.7,
  maxTokens: 4096,
  systemPrompt: ''
})

// ===== 计算属性 =====
const runningCount = computed(() => runningModels.value.length)

const filteredModels = computed(() => {
  // 确保 allModels 是数组
  let list = Array.isArray(allModels.value) ? allModels.value : []
  if (searchText.value) {
    const kw = searchText.value.toLowerCase()
    list = list.filter(m =>
      m.name?.toLowerCase().includes(kw) ||
      m.description?.toLowerCase().includes(kw) ||
      m.id?.toLowerCase().includes(kw)
    )
  }
  if (filterType.value === 'running') {
    list = list.filter(m => m.status === 'running')
  } else if (filterType.value === 'stopped') {
    list = list.filter(m => m.status === 'stopped')
  }
  // 排序：运行中的模型排在最前面
  return [...list].sort((a, b) => {
    const aRunning = a.status === 'running' ? 1 : 0
    const bRunning = b.status === 'running' ? 1 : 0
    return bRunning - aRunning
  })
})

// ===== API 请求封装 =====
const api = {
  async get(path) {
    return axios.get(`${manageUrl.value}${path}`, { timeout: 10000 })
  },
  async post(path, data) {
    return axios.post(`${manageUrl.value}${path}`, data, {
      timeout: 120000,
      headers: { 'Content-Type': 'application/json' }
    })
  }
}

// ===== 连接 NovaMax 服务 =====
async function testManageConnection() {
  testingManage.value = true
  try {
    const res = await api.get('/api/models')
    // API 返回的是 {models: [...]} 格式
    const data = res.data
    if (data && Array.isArray(data.models)) {
      allModels.value = data.models
    } else if (Array.isArray(data)) {
      allModels.value = data
    } else if (data && typeof data === 'object') {
      // 将对象转换为数组
      allModels.value = Object.entries(data).map(([id, model]) => ({
        id,
        ...model
      }))
    } else {
      allModels.value = []
    }
    serverOnline.value = true
    ElMessage.success('已连接到 NovaMax 服务')
  } catch (e) {
    serverOnline.value = false
    allModels.value = []
    ElMessage.error('无法连接到 NovaMax 服务: ' + (e.code === 'ECONNREFUSED' ? '服务未启动' : e.message))
  } finally {
    testingManage.value = false
  }
}

function onManageUrlChange() {
  localStorage.setItem('novamax_manage_url', manageUrl.value)
  testManageConnection()
}

// ===== 刷新模型列表 =====
async function refreshModels() {
  refreshing.value = true
  loadingModels.value = true
  try {
    const res = await api.get('/api/models')
    // API 返回的是 {models: [...]} 格式
    const data = res.data
    if (data && Array.isArray(data.models)) {
      allModels.value = data.models
    } else if (Array.isArray(data)) {
      allModels.value = data
    } else if (data && typeof data === 'object') {
      allModels.value = Object.entries(data).map(([id, model]) => ({
        id,
        ...model
      }))
    } else {
      allModels.value = []
    }
    serverOnline.value = true
  } catch (e) {
    serverOnline.value = false
    allModels.value = []
    console.error('刷新模型列表失败:', e)
  } finally {
    refreshing.value = false
    loadingModels.value = false
  }
}

// ===== 模型操作 =====
async function startModel(model) {
  model._starting = true
  try {
    await api.post(`/api/models/${model.id}/start`)
    ElMessage.success(`正在启动 ${model.name}...`)
    // 轮询状态
    pollModelStatus(model.id, 'running')
  } catch (e) {
    ElMessage.error('启动失败: ' + (e.response?.data?.error || e.message))
  } finally {
    model._starting = false
  }
}

async function stopModel(model) {
  try {
    await ElMessageBox.confirm(`确定要停止 ${model.name} 吗？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch { return }

  model._stopping = true
  try {
    await api.post(`/api/models/${model.id}/stop`)
    ElMessage.success(`${model.name} 已停止`)
    await refreshModels()
  } catch (e) {
    ElMessage.error('停止失败: ' + (e.response?.data?.error || e.message))
  } finally {
    model._stopping = false
  }
}

function pollModelStatus(modelId, targetStatus, maxAttempts = 60) {
  let attempts = 0
  const timer = setInterval(async () => {
    attempts++
    if (attempts >= maxAttempts) {
      clearInterval(timer)
      refreshModels()
      return
    }
    try {
      const res = await api.get('/api/models')
      const models = res.data || []
      const model = models.find(m => m.id === modelId)
      if (model && model.status === targetStatus) {
        clearInterval(timer)
        refreshModels()
        ElMessage.success('操作完成')
      }
    } catch { /* ignore */ }
  }, 3000)
}

// ===== 选择模型 =====
function selectModel(model) {
  selectedModel.value = model
}

// ===== 对话功能 =====
function chatWithModel(model) {
  chatModelId.value = model.id
  chatModelName.value = model.name
  showChat.value = true
  if (chatMessages.value.length === 0) {
    chatMessages.value.push({
      role: 'assistant',
      content: `你好！我是 ${model.name}，有什么可以帮你的？`,
      time: Date.now()
    })
  }
  nextTick(() => scrollChatToBottom())
}

function onChatModelChange(modelId) {
  const model = allModels.value.find(m => m.id === modelId)
  if (model) {
    chatModelName.value = model.name
    chatMessages.value = []
    chatWithModel(model)
  }
}

function onChatKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    sendChat()
  }
}

async function sendChat() {
  if (!chatInput.value.trim() || !chatModelId.value) return

  // 获取当前选中的模型
  const model = allModels.value.find(m => m.id === chatModelId.value)
  if (!model || !model.port) {
    chatMessages.value.push({
      role: 'assistant',
      content: '模型未运行，请先启动模型',
      time: Date.now()
    })
    return
  }

  const userMsg = {
    role: 'user',
    content: chatInput.value.trim(),
    time: Date.now()
  }
  chatMessages.value.push(userMsg)
  const inputText = chatInput.value.trim()
  chatInput.value = ''
  chatLoading.value = true
  streamContent.value = ''

  await nextTick(() => scrollChatToBottom())

  try {
    // 使用模型自己的端口进行对话
    const apiUrl = `http://127.0.0.1:${model.port}/v1/chat/completions`
    const messagesPayload = [
      ...(chatParams.systemPrompt ? [{ role: 'system', content: chatParams.systemPrompt }] : []),
      ...chatMessages.value.map(m => ({ role: m.role, content: m.content }))
    ]

    // 使用流式请求
    const response = await fetch(apiUrl, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: model.id,
        messages: messagesPayload,
        temperature: chatParams.temperature,
        max_tokens: chatParams.maxTokens,
        stream: true
      })
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}: ${response.statusText}`)
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let fullContent = ''
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        const trimmed = line.trim()
        if (!trimmed || !trimmed.startsWith('data: ')) continue
        const data = trimmed.slice(6)
        if (data === '[DONE]') continue

        try {
          const parsed = JSON.parse(data)
          const delta = parsed.choices?.[0]?.delta?.content
          if (delta) {
            fullContent += delta
            streamContent.value = fullContent
            await nextTick(() => scrollChatToBottom())
          }
        } catch { /* skip malformed JSON */ }
      }
    }

    chatMessages.value.push({
      role: 'assistant',
      content: fullContent || '（无响应内容）',
      time: Date.now()
    })
  } catch (e) {
    chatMessages.value.push({
      role: 'assistant',
      content: `请求失败: ${e.message}`,
      time: Date.now()
    })
  } finally {
    chatLoading.value = false
    streamContent.value = ''
    await nextTick(() => scrollChatToBottom())
  }
}

function clearChat() {
  chatMessages.value = []
}

function scrollChatToBottom() {
  if (chatBoxRef.value) {
    chatBoxRef.value.scrollTop = chatBoxRef.value.scrollHeight
  }
}

// ===== 拖拽调整高度 =====
function startResize(e) {
  e.preventDefault()
  const startY = e.clientY
  const chatPanel = document.querySelector('.chat-panel')
  const startHeight = chatPanel.offsetHeight

  function onMouseMove(e) {
    const deltaY = e.clientY - startY
    const newHeight = Math.max(200, Math.min(startHeight + deltaY, window.innerHeight * 0.7))
    chatPanel.style.height = `${newHeight}px`
  }

  function onMouseUp() {
    document.removeEventListener('mousemove', onMouseMove)
    document.removeEventListener('mouseup', onMouseUp)
  }

  document.addEventListener('mousemove', onMouseMove)
  document.addEventListener('mouseup', onMouseUp)
}

// ===== 工具函数 =====
function formatTime(ts) {
  return new Date(ts).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
}

function renderMarkdown(text) {
  if (!text) return ''
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/```(\w*)\n([\s\S]*?)```/g, '<pre class="code-block"><code>$2</code></pre>')
    .replace(/`([^`]+)`/g, '<code class="inline-code">$1</code>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\n/g, '<br>')
}

// ===== 自动刷新定时器 =====
let refreshTimer = null

function startAutoRefresh() {
  refreshTimer = setInterval(() => {
    if (serverOnline.value) {
      refreshModels().catch(() => {})
    }
  }, 10000)
}

// ===== 生命周期 =====
onMounted(async () => {
  const savedUrl = localStorage.getItem('novamax_manage_url')
  if (savedUrl) manageUrl.value = savedUrl
  await testManageConnection()
  startAutoRefresh()
})

onUnmounted(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.local-llm-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 顶部状态栏 */
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 4px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #1d2129;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 配置栏 */
.config-bar {
  padding: 12px 20px;
}

.config-row {
  display: flex;
  align-items: center;
  gap: 16px;
}

.config-label {
  font-size: 14px;
  color: #4e5969;
  white-space: nowrap;
}

.config-status {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
}

.config-status.success { color: #00b42a; }
.config-status.error { color: #f53f3f; }

/* 主内容区 */
.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}

/* 对话面板 */
.chat-panel {
  display: flex;
  flex-direction: column;
  background: #fff;
  border-radius: 8px;
  border: 1px solid #e5e6eb;
  overflow: hidden;
  height: 320px;
  flex-shrink: 0;
}

/* 模型列表面板 */
.model-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: #fff;
  border-radius: 8px;
  border: 1px solid #e5e6eb;
  overflow: hidden;
  min-height: 200px;
}

.panel-header {
  padding: 12px;
  border-bottom: 1px solid #e5e6eb;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.filter-group {
  align-self: flex-end;
}

.model-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.empty-state {
  padding: 40px 0;
}

/* 模型卡片 */
.model-card {
  padding: 14px;
  border-radius: 8px;
  border: 1px solid #e5e6eb;
  margin-bottom: 8px;
  cursor: pointer;
  transition: all 0.2s;
}

.model-card:hover {
  border-color: #165dff;
  box-shadow: 0 2px 12px rgba(22, 93, 255, 0.1);
}

.model-card.is-running {
  border-left: 3px solid #00b42a;
  background: #f6ffed;
}

.model-card.is-selected {
  border-color: #165dff;
  background: #f2f7ff;
}

.model-card-header {
  margin-bottom: 6px;
}

.model-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.model-name {
  font-size: 15px;
  font-weight: 600;
  color: #1d2129;
}

.status-tag {
  flex-shrink: 0;
}

.model-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  color: #86909c;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 2px;
}

.port-info {
  font-family: monospace;
  color: #00b42a;
  font-weight: 500;
}

.model-desc {
  font-size: 12px;
  color: #86909c;
  margin: 0 0 10px 0;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.model-actions {
  display: flex;
  gap: 8px;
}

/* 对话面板 */
.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #e5e6eb;
  background: #fafbfc;
}

.chat-header-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.chat-title {
  font-size: 15px;
  font-weight: 600;
  color: #1d2129;
}

.chat-header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 对话参数 */
.chat-params {
  padding: 10px 16px;
  border-bottom: 1px solid #e5e6eb;
  background: #fafbfc;
}

.chat-params .el-form-item {
  margin-bottom: 0;
  margin-right: 16px;
}

.param-value {
  font-size: 12px;
  color: #86909c;
  margin-left: 8px;
  min-width: 24px;
}

/* 对话消息区 */
.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  background: #f7f8fa;
}

.empty-chat {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: #c0c4cc;
}

.chat-msg {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.chat-msg.user {
  flex-direction: row-reverse;
}

.msg-body {
  max-width: 75%;
}

.msg-content {
  padding: 10px 14px;
  border-radius: 12px;
  background: #fff;
  color: #1d2129;
  font-size: 14px;
  line-height: 1.7;
  box-shadow: 0 1px 4px rgba(0,0,0,0.06);
  word-break: break-word;
}

.chat-msg.user .msg-content {
  background: #165dff;
  color: #fff;
}

.msg-content :deep(.code-block) {
  background: #282c34;
  color: #abb2bf;
  padding: 12px;
  border-radius: 6px;
  overflow-x: auto;
  margin: 8px 0;
  font-size: 13px;
}

.msg-content :deep(.inline-code) {
  background: rgba(0,0,0,0.06);
  padding: 2px 6px;
  border-radius: 3px;
  font-family: 'Consolas', monospace;
  font-size: 13px;
}

.chat-msg.user .msg-content :deep(.inline-code) {
  background: rgba(255,255,255,0.2);
}

.streaming-text {
  white-space: pre-wrap;
}

.thinking-dots {
  display: inline-flex;
  gap: 4px;
  padding: 4px 0;
}

.thinking-dots span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #86909c;
  animation: bounce 1.4s infinite ease-in-out both;
}

.thinking-dots span:nth-child(1) { animation-delay: -0.32s; }
.thinking-dots span:nth-child(2) { animation-delay: -0.16s; }

@keyframes bounce {
  0%, 80%, 100% { transform: scale(0); }
  40% { transform: scale(1); }
}

.msg-footer {
  margin-top: 4px;
  font-size: 11px;
  color: #c0c4cc;
  display: flex;
  gap: 12px;
}

.chat-msg.user .msg-footer {
  justify-content: flex-end;
  color: rgba(255,255,255,0.6);
}

/* 输入栏 */
.chat-input-bar {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid #e5e6eb;
  background: #fff;
}

.chat-input-bar .el-textarea {
  flex: 1;
}

/* 拖拽分隔条 */
.resize-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 12px;
  cursor: row-resize;
  flex-shrink: 0;
  position: relative;
  z-index: 10;
}

.resize-bar:hover .resize-bar-line,
.resize-bar:active .resize-bar-line {
  background: #165dff;
}

.resize-bar-line {
  width: 40px;
  height: 4px;
  border-radius: 2px;
  background: #d9d9d9;
  transition: background 0.2s;
}

/* 滚动条美化 */
.model-list::-webkit-scrollbar,
.chat-messages::-webkit-scrollbar {
  width: 6px;
}

.model-list::-webkit-scrollbar-thumb,
.chat-messages::-webkit-scrollbar-thumb {
  background: #c9cdd4;
  border-radius: 3px;
}

.model-list::-webkit-scrollbar-thumb:hover,
.chat-messages::-webkit-scrollbar-thumb:hover {
  background: #86909c;
}
</style>