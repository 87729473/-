<template>
  <div class="settings-page">
    <el-tabs v-model="activeTab" type="border-card">
      <!-- LLM 配置 -->
      <el-tab-pane label="AI 模型配置" name="llm">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>大语言模型 (LLM) 配置</span>
              <el-button type="primary" size="small" :loading="testingLLM" @click="testLLM">
                测试连接
              </el-button>
            </div>
          </template>
          <el-form
            ref="llmFormRef"
            :model="llmForm"
            label-width="120px"
            style="max-width: 600px"
          >
            <el-form-item label="API Key">
              <el-input
                v-model="llmForm.LLM_API_KEY"
                placeholder="输入你的 API Key"
                clearable
              />
              <div class="form-tip">支持 OpenAI、DeepSeek、硅基流动等兼容 API</div>
            </el-form-item>

            <el-form-item label="模型名称">
              <div class="model-input-wrapper">
                <el-input
                  v-model="llmForm.LLM_MODEL"
                  placeholder="输入模型名称，如 gpt-4、deepseek-chat 等"
                  clearable
                />
                <el-button type="primary" link @click="showModelHistory = true">
                  <el-icon><Clock /></el-icon>
                  历史记录
                </el-button>
              </div>
              <div class="form-tip">
                常用模型：gpt-4、gpt-4-turbo、gpt-3.5-turbo、deepseek-chat、deepseek-coder、qwen-plus
              </div>
            </el-form-item>

            <el-form-item label="API 地址">
              <el-select v-model="llmForm.LLM_BASE_URL" filterable allow-create placeholder="选择或输入 API 地址">
                <el-option label="OpenAI (官方)" value="https://api.openai.com/v1" />
                <el-option label="DeepSeek" value="https://api.deepseek.com/v1" />
                <el-option label="硅基流动" value="https://api.siliconflow.cn/v1" />
                <el-option label="阿里云百炼" value="https://dashscope.aliyuncs.com/compatible-mode/v1" />
              </el-select>
              <div class="form-tip">不同服务商的 API 地址不同，请根据实际情况选择</div>
            </el-form-item>

            <el-form-item label="最大 Token">
              <el-input-number v-model="llmForm.LLM_MAX_TOKENS" :min="256" :max="32768" :step="256" />
            </el-form-item>

            <el-form-item label="温度参数">
              <el-slider v-model="llmForm.LLM_TEMPERATURE" :min="0" :max="2" :step="0.1" />
              <div class="form-tip">当前：{{ llmForm.LLM_TEMPERATURE }} | 值越低输出越确定，值越高输出越随机</div>
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :loading="savingLLM" @click="saveLLMConfig">
                保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- RabbitMQ 配置 -->
      <el-tab-pane label="消息队列配置" name="rabbitmq">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>RabbitMQ 消息队列配置</span>
            </div>
          </template>
          <el-form
            :model="rabbitmqForm"
            label-width="120px"
            style="max-width: 600px"
          >
            <el-form-item label="主机地址">
              <el-input v-model="rabbitmqForm.RABBITMQ_HOST" placeholder="localhost" />
            </el-form-item>

            <el-form-item label="端口">
              <el-input-number v-model="rabbitmqForm.RABBITMQ_PORT" :min="1" :max="65535" />
            </el-form-item>

            <el-form-item label="用户名">
              <el-input v-model="rabbitmqForm.RABBITMQ_USER" />
            </el-form-item>

            <el-form-item label="密码">
              <el-input v-model="rabbitmqForm.RABBITMQ_PASS" type="password" show-password />
            </el-form-item>

            <el-form-item label="队列名称">
              <el-input v-model="rabbitmqForm.RABBITMQ_QUEUE" />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :loading="savingRabbitMQ" @click="saveRabbitMQConfig">
                保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- 回调配置 -->
      <el-tab-pane label="回调配置" name="callback">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>后端回调配置</span>
            </div>
          </template>
          <el-form
            :model="callbackForm"
            label-width="120px"
            style="max-width: 600px"
          >
            <el-form-item label="Java 后端地址">
              <el-input v-model="callbackForm.JAVA_BACKEND_URL" placeholder="http://localhost:8080" />
            </el-form-item>

            <el-form-item label="超时时间(秒)">
              <el-input-number v-model="callbackForm.CALLBACK_TIMEOUT" :min="5" :max="120" />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :loading="savingCallback" @click="saveCallbackConfig">
                保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- 服务信息 -->
      <el-tab-pane label="服务信息" name="server">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>服务运行信息</span>
              <el-button size="small" @click="loadConfig">刷新</el-button>
            </div>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="API 主机">{{ serverInfo.API_HOST }}</el-descriptions-item>
            <el-descriptions-item label="API 端口">{{ serverInfo.API_PORT }}</el-descriptions-item>
            <el-descriptions-item label="日志级别">{{ serverInfo.LOG_LEVEL }}</el-descriptions-item>
            <el-descriptions-item label="服务状态">
              <el-tag :type="serviceOnline ? 'success' : 'danger'">
                {{ serviceOnline ? '运行中' : '离线' }}
              </el-tag>
            </el-descriptions-item>
          </el-descriptions>

          <el-divider />

          <div class="restart-tip">
            <el-alert
              title="注意：修改配置后需要重启服务才能生效"
              type="warning"
              :closable="false"
              show-icon
            />
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 模型历史记录弹窗 -->
    <el-dialog
      v-model="showModelHistory"
      title="模型名称历史记录"
      width="500px"
    >
      <div class="model-history-content">
        <div v-if="modelHistory.length === 0" class="empty-history">
          <el-empty description="暂无历史记录" />
        </div>
        <div v-else class="history-list">
          <div
            v-for="(item, index) in modelHistory"
            :key="index"
            class="history-item"
            @click="selectModel(item)"
          >
            <div class="history-model">{{ item.model }}</div>
            <div class="history-url">{{ item.baseUrl }}</div>
            <div v-if="item.apiKey" class="history-apikey">API Key: {{ item.apiKey }}</div>
            <div class="history-time">{{ formatTime(item.time) }}</div>
            <el-button
              type="danger"
              link
              size="small"
              class="history-delete"
              @click.stop="deleteHistoryItem(index)"
            >
              <el-icon><Delete /></el-icon>
            </el-button>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="showModelHistory = false">关闭</el-button>
        <el-button type="danger" link @click="clearAllHistory">
          <el-icon><Delete /></el-icon>
          清空历史
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, Delete } from '@element-plus/icons-vue'
import settingsApi from '@/api/settings'

const route = useRoute()
const activeTab = ref('llm')
const serviceOnline = ref(false)

// LLM 表单
const llmFormRef = ref(null)
const llmForm = reactive({
  LLM_API_KEY: '',
  LLM_MODEL: 'gpt-4',
  LLM_BASE_URL: 'https://api.openai.com/v1',
  LLM_MAX_TOKENS: 4096,
  LLM_TEMPERATURE: 0.7
})
const savingLLM = ref(false)
const testingLLM = ref(false)

// 模型历史记录
const showModelHistory = ref(false)
const modelHistory = ref([])

// RabbitMQ 表单
const rabbitmqForm = reactive({
  RABBITMQ_HOST: 'localhost',
  RABBITMQ_PORT: 5672,
  RABBITMQ_USER: 'autoreview',
  RABBITMQ_PASS: '',
  RABBITMQ_QUEUE: 'script_generate_queue'
})
const savingRabbitMQ = ref(false)

// 回调表单
const callbackForm = reactive({
  JAVA_BACKEND_URL: 'http://localhost:8080',
  CALLBACK_TIMEOUT: 30
})
const savingCallback = ref(false)

// 服务信息
const serverInfo = reactive({
  API_HOST: '0.0.0.0',
  API_PORT: 8081,
  LOG_LEVEL: 'INFO'
})

// 加载历史记录（从数据库）
async function loadModelHistory() {
  try {
    const data = await settingsApi.getLlmHistory()
    modelHistory.value = data || []
  } catch (e) {
    console.error('加载历史记录失败:', e)
    modelHistory.value = []
  }
}

// 保存到历史记录（到数据库）
async function saveToHistory() {
  const newItem = {
    model: llmForm.LLM_MODEL,
    baseUrl: llmForm.LLM_BASE_URL,
    apiKey: llmForm.LLM_API_KEY,
    maxTokens: llmForm.LLM_MAX_TOKENS,
    temperature: llmForm.LLM_TEMPERATURE
  }
  
  try {
    await settingsApi.saveLlmHistory(newItem)
    // 重新加载历史记录
    await loadModelHistory()
  } catch (e) {
    console.error('保存历史记录失败:', e)
    ElMessage.error('保存历史记录失败')
  }
}

// 选择历史记录
function selectModel(item) {
  llmForm.LLM_MODEL = item.model
  llmForm.LLM_BASE_URL = item.baseUrl
  if (item.apiKey) {
    llmForm.LLM_API_KEY = item.apiKey
  }
  showModelHistory.value = false
  ElMessage.success(`已选择模型: ${item.model}`)
}

// 删除单条历史
async function deleteHistoryItem(index) {
  const item = modelHistory.value[index]
  if (!item || !item.id) return
  
  try {
    await settingsApi.deleteLlmHistory(item.id)
    modelHistory.value.splice(index, 1)
    ElMessage.success('已删除')
  } catch (e) {
    console.error('删除历史记录失败:', e)
    ElMessage.error('删除失败')
  }
}

// 清空所有历史
async function clearAllHistory() {
  try {
    await ElMessageBox.confirm('确定要清空所有历史记录吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await settingsApi.clearLlmHistory()
    modelHistory.value = []
    ElMessage.success('历史记录已清空')
  } catch (e) {
    if (e !== 'cancel') {
      console.error('清空历史记录失败:', e)
      ElMessage.error('清空失败')
    }
  }
}

// 格式化时间（支持时间戳或ISO字符串）
function formatTime(timestamp) {
  if (!timestamp) return ''
  const date = new Date(timestamp)
  if (isNaN(date.getTime())) return timestamp
  return date.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

// 加载配置
async function loadConfig() {
  try {
    const data = await settingsApi.getConfig()
    serviceOnline.value = true

    // LLM
    llmForm.LLM_API_KEY = data.llm.LLM_API_KEY || ''
    llmForm.LLM_MODEL = data.llm.LLM_MODEL || 'gpt-4'
    llmForm.LLM_BASE_URL = data.llm.LLM_BASE_URL || 'https://api.openai.com/v1'
    llmForm.LLM_MAX_TOKENS = data.llm.LLM_MAX_TOKENS || 4096
    llmForm.LLM_TEMPERATURE = data.llm.LLM_TEMPERATURE || 0.7

    // RabbitMQ
    rabbitmqForm.RABBITMQ_HOST = data.rabbitmq.RABBITMQ_HOST || 'localhost'
    rabbitmqForm.RABBITMQ_PORT = data.rabbitmq.RABBITMQ_PORT || 5672
    rabbitmqForm.RABBITMQ_USER = data.rabbitmq.RABBITMQ_USER || 'autoreview'
    rabbitmqForm.RABBITMQ_PASS = ''
    rabbitmqForm.RABBITMQ_QUEUE = data.rabbitmq.RABBITMQ_QUEUE || 'script_generate_queue'

    // Callback
    callbackForm.JAVA_BACKEND_URL = data.callback.JAVA_BACKEND_URL || 'http://localhost:8080'
    callbackForm.CALLBACK_TIMEOUT = data.callback.CALLBACK_TIMEOUT || 30

    // Server
    serverInfo.API_HOST = data.server.API_HOST || '0.0.0.0'
    serverInfo.API_PORT = data.server.API_PORT || 8081
    serverInfo.LOG_LEVEL = data.server.LOG_LEVEL || 'INFO'
  } catch {
    serviceOnline.value = false
    ElMessage.error('无法连接到配置服务')
  }
}

// 保存 LLM 配置
async function saveLLMConfig() {
  savingLLM.value = true
  try {
    await settingsApi.updateLLMConfig(llmForm)
    // 保存到历史记录
    saveToHistory()
    ElMessage.success('LLM 配置已保存，重启服务后生效')
  } catch (error) {
    ElMessage.error('保存失败：' + (error.response?.data?.detail || error.message))
  } finally {
    savingLLM.value = false
  }
}

// 测试 LLM 连接
async function testLLM() {
  if (!llmForm.LLM_API_KEY || llmForm.LLM_API_KEY.includes('****')) {
    ElMessage.warning('请先输入有效的 API Key')
    return
  }

  testingLLM.value = true
  try {
    // 传递当前配置给后端测试
    const result = await settingsApi.testLLMConnection({
      apiKey: llmForm.LLM_API_KEY,
      baseUrl: llmForm.LLM_BASE_URL,
      model: llmForm.LLM_MODEL
    })
    if (result.success) {
      ElMessage.success('LLM 连接测试成功！')
    } else {
      ElMessage.error('连接失败：' + result.message)
    }
  } catch (error) {
    ElMessage.error('测试失败：' + (error.response?.data?.detail || error.message))
  } finally {
    testingLLM.value = false
  }
}

// 保存 RabbitMQ 配置
async function saveRabbitMQConfig() {
  savingRabbitMQ.value = true
  try {
    await settingsApi.updateRabbitMQConfig(rabbitmqForm)
    ElMessage.success('RabbitMQ 配置已保存，重启服务后生效')
  } catch (error) {
    ElMessage.error('保存失败：' + (error.response?.data?.detail || error.message))
  } finally {
    savingRabbitMQ.value = false
  }
}

// 保存回调配置
async function saveCallbackConfig() {
  savingCallback.value = true
  try {
    await settingsApi.updateCallbackConfig(callbackForm)
    ElMessage.success('回调配置已保存，重启服务后生效')
  } catch (error) {
    ElMessage.error('保存失败：' + (error.response?.data?.detail || error.message))
  } finally {
    savingCallback.value = false
  }
}

onMounted(async () => {
  // 支持URL参数切换标签
  if (route.query.tab) {
    activeTab.value = route.query.tab
  }
  await loadConfig()
  await loadModelHistory()
})
</script>

<style scoped>
.settings-page {
  max-width: 900px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.form-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.model-input-wrapper {
  display: flex;
  gap: 8px;
  align-items: center;
}

.model-input-wrapper .el-input {
  flex: 1;
}

.restart-tip {
  margin-top: 16px;
}

/* 历史记录弹窗样式 */
.model-history-content {
  max-height: 400px;
  overflow-y: auto;
}

.empty-history {
  padding: 40px 0;
}

.history-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.history-item {
  position: relative;
  padding: 12px 16px;
  background: #f5f7fa;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
}

.history-item:hover {
  background: #ecf5ff;
  transform: translateX(4px);
}

.history-model {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}

.history-url {
  font-size: 12px;
  color: #606266;
  margin-bottom: 4px;
  word-break: break-all;
}

.history-time {
  font-size: 11px;
  color: #909399;
}

.history-apikey {
  font-size: 11px;
  color: #e6a23c;
  margin-bottom: 4px;
  word-break: break-all;
  font-family: monospace;
}

.history-delete {
  position: absolute;
  top: 8px;
  right: 8px;
  opacity: 0;
  transition: opacity 0.2s;
}

.history-item:hover .history-delete {
  opacity: 1;
}

:deep(.el-tab-pane) {
  padding: 0;
}

:deep(.el-card__header) {
  padding: 12px 20px;
}
</style>
