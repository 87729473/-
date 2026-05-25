<template>
  <div class="script-engine">
    <!-- 服务状态栏 -->
    <el-card class="status-card" shadow="never">
      <div class="status-bar">
        <div class="status-left">
          <span class="status-dot" :class="serviceOnline ? 'online' : 'offline'"></span>
          <span class="status-text">
            AI 文案引擎服务：{{ serviceOnline ? '已连接' : '未连接' }}
          </span>
          <el-tag v-if="serviceOnline" type="success" size="small">在线</el-tag>
          <el-tag v-else type="danger" size="small">离线</el-tag>
          <el-divider direction="vertical" />
          <span class="status-text">
            AI 模型：
            <el-tag v-if="modelSource === 'cloud'" type="primary" size="small" effect="plain">
              <el-icon><Connection /></el-icon> 云端模型
            </el-tag>
            <el-tag v-else :type="localModelOnline ? 'success' : 'warning'" size="small" effect="plain">
              <el-icon><Cpu /></el-icon> 本地模型
              <template v-if="selectedLocalModel">（{{ selectedLocalModel }}）</template>
            </el-tag>
          </span>
          <span v-if="modelSource === 'local'" class="status-dot" :class="localModelOnline ? 'online' : 'offline'"></span>
          <span v-if="modelSource === 'local'" class="status-text">
            {{ localModelOnline ? '已连接' : '未连接' }}
          </span>
        </div>
        <div class="status-right">
          <el-button size="small" @click="checkServiceStatus" :loading="checkingStatus">
            刷新状态
          </el-button>
          <el-button size="small" type="primary" link @click="openApiDocs">
            API 文档
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 生成表单 -->
    <el-card class="form-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>文案生成配置</span>
        </div>
      </template>
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="100px"
        label-position="top"
      >
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="产品名称" prop="product_name">
              <el-input v-model="form.product_name" placeholder="例如：iPhone 16 Pro Max" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="评测类型" prop="review_type">
              <el-select v-model="form.review_type" placeholder="选择评测类型" style="width: 100%">
                <el-option label="开箱评测" :value="0" />
                <el-option label="性能测试" :value="1" />
                <el-option label="对比评测" :value="2" />
                <el-option label="深度体验" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="视频时长（秒）" prop="duration">
              <el-input-number v-model="form.duration" :min="30" :max="600" :step="30" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="文案风格" prop="style">
              <el-select v-model="form.style" placeholder="选择文案风格" style="width: 100%">
                <el-option label="科技极客" :value="0" />
                <el-option label="简约清新" :value="1" />
                <el-option label="轻松活泼" :value="2" />
                <el-option label="专业严谨" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="产品描述" prop="product_description">
          <el-input
            v-model="form.product_description"
            type="textarea"
            :rows="3"
            placeholder="简要描述产品特点、卖点、目标受众等"
          />
        </el-form-item>

        <el-form-item label="自定义提示词（可选）">
          <el-input
            v-model="form.custom_prompt"
            type="textarea"
            :rows="2"
            placeholder="额外的生成要求，例如：重点突出续航测试、加入与上一代对比等"
          />
        </el-form-item>

        <!-- 模型选择 -->
        <el-form-item label="AI 模型来源">
          <div class="model-source-section">
            <el-radio-group v-model="modelSource" @change="onModelSourceChange">
              <el-radio-button value="cloud">
                <el-icon><Connection /></el-icon> 云端 AI 模型
              </el-radio-button>
              <el-radio-button value="local">
                <el-icon><Cpu /></el-icon> 本地大模型
              </el-radio-button>
            </el-radio-group>
            <div v-if="modelSource === 'cloud'" class="model-source-info">
              <el-tag type="info" size="small" effect="plain">
                使用系统设置中配置的云端 AI 模型
              </el-tag>
              <el-button size="small" link type="primary" @click="$router.push('/settings')">
                前往设置
              </el-button>
            </div>
            <div v-if="modelSource === 'local'" class="model-source-info">
              <div class="local-model-select">
                <span class="local-model-label">选择运行中的模型：</span>
                <el-select
                  v-model="selectedLocalModel"
                  placeholder="请选择运行中的本地模型"
                  style="width: 300px"
                  :loading="loadingLocalModels"
                >
                  <el-option
                    v-for="m in localRunningModels"
                    :key="m.id"
                    :label="m.name"
                    :value="m.id"
                  >
                    <span>{{ m.name }}</span>
                    <span style="color: #909399; font-size: 12px; margin-left: 8px">:{{ m.port }}</span>
                  </el-option>
                </el-select>
                <el-button size="small" :icon="Refresh" circle @click="fetchLocalModels" :loading="loadingLocalModels" />
              </div>
              <el-tag v-if="localRunningModels.length === 0 && !loadingLocalModels" type="warning" size="small">
                没有运行中的本地模型，请先在「本地大模型」页面启动模型
              </el-tag>
            </div>
          </div>
        </el-form-item>

        <el-form-item>
          <div class="search-section">
            <div class="search-header">
              <el-switch
                v-model="form.enable_search"
                active-text="启用联网搜索"
                inactive-text=""
                style="--el-switch-on-color: #409eff"
              />
              <span class="search-tip">开启后将自动搜索产品最新信息，确保文案内容准确</span>
            </div>
            <div v-if="form.enable_search" class="search-platforms">
              <div class="platform-label-row">
                <span class="platform-label">选择搜索平台：</span>
                <el-button size="small" :loading="checkingLogin" @click="refreshLoginStatus">
                  <el-icon><Refresh /></el-icon>
                  刷新状态
                </el-button>
              </div>
              <div class="platform-grid">
                <div
                  v-for="platform in platforms"
                  :key="platform.key"
                  class="platform-card"
                  :class="{
                    active: selectedPlatforms.includes(platform.key),
                    'logged-in': platformLoginStatus[platform.key]?.logged_in
                  }"
                  @click="togglePlatform(platform.key)"
                >
                  <div class="platform-icon">{{ platform.icon }}</div>
                  <div class="platform-name">{{ platform.name }}</div>
                  <!-- 登录状态标签（百度不需要登录） -->
                  <div v-if="platform.no_login" class="platform-status">
                    <el-tag type="success" size="small" effect="plain">无需登录</el-tag>
                  </div>
                  <div v-else-if="platformLoginStatus[platform.key]" class="platform-status">
                    <el-tag
                      v-if="platformLoginStatus[platform.key].logged_in"
                      type="success"
                      size="small"
                      effect="plain"
                    >
                      ✓ {{ platformLoginStatus[platform.key].username || '已登录' }}
                    </el-tag>
                    <el-tag
                      v-else
                      type="info"
                      size="small"
                      effect="plain"
                    >
                      未登录
                    </el-tag>
                  </div>
                  <div v-else class="platform-status">
                    <el-tag type="info" size="small" effect="plain">检测中...</el-tag>
                  </div>
                  <!-- 操作按钮（百度不需要登录） -->
                  <span
                    v-if="selectedPlatforms.includes(platform.key) && !platform.no_login"
                    class="platform-login-btn"
                    @click.stop="openPlatformLogin(platform)"
                  >
                    {{ platformLoginStatus[platform.key]?.logged_in ? '重新登录' : '登录' }}
                  </span>
                </div>
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item>
          <div class="form-actions">
            <el-button @click="resetForm">重置</el-button>
            <el-button
              type="primary"
              :loading="generating"
              @click="handleGenerate"
            >
              <el-icon v-if="!generating"><MagicStick /></el-icon>
              {{ generating ? '生成中...' : '生成文案' }}
            </el-button>
          </div>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 生成进度 -->
    <el-card v-if="generating || progressInfo.progress > 0" class="progress-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>生成进度</span>
          <el-button v-if="result" size="small" type="primary" @click="showPreviewDialog = true">
            <el-icon><View /></el-icon>
            查看实时文案
          </el-button>
        </div>
      </template>
      <div class="progress-content">
        <el-progress 
          :percentage="progressInfo.progress" 
          :status="progressInfo.status"
          :stroke-width="20"
          :text-inside="true"
        />
        <div class="progress-message">{{ progressInfo.message }}</div>
      </div>
    </el-card>

    <!-- 生成结果 -->
    <el-card v-if="result && !generating" class="result-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>生成结果</span>
          <div class="result-actions">
            <el-radio-group v-model="resultView" size="small">
              <el-radio-button value="script">文案内容</el-radio-button>
              <el-radio-button value="storyboard">分镜数据</el-radio-button>
            </el-radio-group>
            <el-button size="small" type="primary" plain @click="copyResult">
              <el-icon><CopyDocument /></el-icon>
              复制
            </el-button>
          </div>
        </div>
      </template>

      <!-- 文案内容视图 -->
      <div v-if="resultView === 'script'" class="script-content">
        <h3>{{ result.script_content?.title || '测评脚本' }}</h3>
        <div v-if="result.script_content?.hook" class="script-hook">
          <strong>开场白：</strong>{{ result.script_content.hook }}
        </div>
        <div v-for="(section, index) in (result.script_content?.sections || [])" :key="index" class="script-section">
          <div class="section-header">
            <el-tag size="small" type="primary">{{ section.name || `段落 ${index + 1}` }}</el-tag>
            <span class="section-time">{{ section.time }}</span>
          </div>
          <div class="section-content">{{ section.content }}</div>
        </div>
        <div v-if="result.script_content?.ending" class="script-ending">
          <strong>结束语：</strong>{{ result.script_content.ending }}
        </div>
      </div>

      <!-- 分镜数据视图 -->
      <div v-else class="storyboard-content">
        <div v-for="(shot, index) in (result.storyboard_data?.shots || [])" :key="index" class="scene-item">
          <div class="scene-header">
            <el-tag size="small" type="primary">场景 {{ shot.index || index + 1 }}</el-tag>
            <span class="scene-name">{{ shot.name }}</span>
            <span class="scene-duration">{{ shot.duration }}s</span>
          </div>
          <div class="scene-body">
            <div class="scene-section">
              <strong>画面描述：</strong>
              <span>{{ shot.visual_desc }}</span>
            </div>
            <div class="scene-section">
              <strong>旁白文案：</strong>
              <span>{{ shot.narration }}</span>
            </div>
            <div v-if="shot.subtitle" class="scene-section">
              <strong>字幕文字：</strong>
              <span>{{ shot.subtitle }}</span>
            </div>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 实时预览对话框 -->
    <el-dialog
      v-model="showPreviewDialog"
      title="实时文案预览"
      width="700px"
      :close-on-click-modal="false"
    >
      <div v-if="result" class="preview-content">
        <h3>{{ result.script_content?.title || '测评脚本' }}</h3>
        <div v-if="result.script_content?.hook" class="script-hook">
          <strong>开场白：</strong>{{ result.script_content.hook }}
        </div>
        <div v-for="(section, index) in (result.script_content?.sections || [])" :key="index" class="script-section">
          <div class="section-header">
            <el-tag size="small" type="primary">{{ section.name || `段落 ${index + 1}` }}</el-tag>
            <span class="section-time">{{ section.time }}</span>
          </div>
          <div class="section-content">{{ section.content }}</div>
        </div>
        <div v-if="result.script_content?.ending" class="script-ending">
          <strong>结束语：</strong>{{ result.script_content.ending }}
        </div>
      </div>
      <el-empty v-else description="暂无生成结果" />
      <template #footer>
        <el-button @click="showPreviewDialog = false">关闭</el-button>
        <el-button type="primary" @click="copyResult">
          <el-icon><CopyDocument /></el-icon>
          复制文案
        </el-button>
      </template>
    </el-dialog>

    <!-- 平台登录弹窗 -->
    <el-dialog
      v-model="showLoginDialog"
      :title="loginDialogTitle"
      width="800px"
      :close-on-click-modal="false"
      :destroy-on-close="true"
      @closed="onLoginDialogClosed"
    >
      <div class="login-dialog-body">
        <div class="login-iframe-wrapper">
          <iframe
            v-if="showLoginDialog"
            :src="loginUrl"
            frameborder="0"
            allow="clipboard-write; microphone; camera"
            class="login-iframe"
          ></iframe>
        </div>
        <div class="login-dialog-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>请在弹窗内完成登录，登录成功后点击下方「登录完成」按钮</span>
        </div>
      </div>
      <template #footer>
        <el-button @click="showLoginDialog = false">取消</el-button>
        <el-button type="primary" @click="onLoginComplete">
          登录完成
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, CopyDocument, View, Refresh, InfoFilled, Connection, Cpu } from '@element-plus/icons-vue'
import axios from 'axios'

const BASE_URL = 'http://localhost:8081'
const LOCAL_LLM_URL = 'http://127.0.0.1:3001'

// 模型来源选择
const modelSource = ref('cloud')
const localRunningModels = ref([])
const selectedLocalModel = ref('')
const loadingLocalModels = ref(false)
const localModelOnline = ref(false)

// 获取本地运行中的模型列表（从 NovaMax 服务）
async function fetchLocalModels() {
  loadingLocalModels.value = true
  try {
    const res = await axios.get(`${LOCAL_LLM_URL}/api/models`, { timeout: 5000 })
    const data = res.data
    let models = []
    if (data && Array.isArray(data.models)) {
      models = data.models
    } else if (Array.isArray(data)) {
      models = data
    }
    // 只保留运行中的模型
    localRunningModels.value = models.filter(m => m.status === 'running')
    localModelOnline.value = localRunningModels.value.length > 0
    // 如果当前选中的模型不在列表中，清空选择
    if (selectedLocalModel.value) {
      const found = localRunningModels.value.find(m => m.id === selectedLocalModel.value)
      if (!found) selectedLocalModel.value = ''
    }
  } catch (e) {
    localRunningModels.value = []
    localModelOnline.value = false
    console.warn('获取本地模型列表失败:', e)
  } finally {
    loadingLocalModels.value = false
  }
}

function onModelSourceChange(val) {
  if (val === 'local') {
    fetchLocalModels()
  } else {
    localModelOnline.value = false
  }
}

// 服务状态
const serviceOnline = ref(false)
const checkingStatus = ref(false)

// 表单
const formRef = ref(null)
const form = reactive({
  product_name: '',
  review_type: 0,
  product_description: '',
  duration: 180,
  style: 3,
  custom_prompt: '',
  enable_search: false
})

// 搜索平台
const platforms = ref([
  { key: 'baidu', name: '百度搜索', icon: '🔍', url: 'https://www.baidu.com', login_url: '', no_login: true, color: '#2932e1' },
  { key: 'bilibili', name: '哔哩哔哩', icon: '📺', url: 'https://www.bilibili.com', login_url: 'https://passport.bilibili.com/login', color: '#00a1d6' },
  { key: 'xiaohongshu', name: '小红书', icon: '📕', url: 'https://www.xiaohongshu.com', login_url: 'https://www.xiaohongshu.com', color: '#fe2c55' },
  { key: 'douyin', name: '抖音', icon: '🎵', url: 'https://www.douyin.com', login_url: 'https://www.douyin.com/login', color: '#161823' },
])
const selectedPlatforms = ref(['baidu', 'bilibili'])

// 平台登录状态
const platformLoginStatus = reactive({})
const checkingLogin = ref(false)

const formRules = {
  product_name: [{ required: true, message: '请输入产品名称', trigger: 'blur' }],
  review_type: [{ required: true, message: '请选择评测类型', trigger: 'change' }],
  product_description: [{ required: true, message: '请输入产品描述', trigger: 'blur' }]
}

// 生成状态
const generating = ref(false)
const result = ref(null)
const resultView = ref('script')
const currentTaskId = ref(null)

// 进度信息
const progressInfo = reactive({
  progress: 0,
  message: '',
  status: '' // '' | 'success' | 'warning' | 'exception'
})

// 预览对话框
const showPreviewDialog = ref(false)

// 登录弹窗
const showLoginDialog = ref(false)
const loginUrl = ref('')
const loginDialogTitle = ref('')
const currentLoginPlatform = ref('')

// 进度轮询定时器
let progressTimer = null

// 检查服务状态
async function checkServiceStatus() {
  checkingStatus.value = true
  try {
    const response = await axios.get(`${BASE_URL}/api`, { timeout: 5000 })
    serviceOnline.value = response.status === 200
  } catch {
    serviceOnline.value = false
  } finally {
    checkingStatus.value = false
  }
}

// 打开 API 文档
function openApiDocs() {
  window.open(`${BASE_URL}/docs`, '_blank')
}

// 切换搜索平台
function togglePlatform(key) {
  const index = selectedPlatforms.value.indexOf(key)
  if (index > -1) {
    selectedPlatforms.value.splice(index, 1)
  } else {
    selectedPlatforms.value.push(key)
  }
}

// 打开平台登录弹窗
function openPlatformLogin(platform) {
  currentLoginPlatform.value = platform.key
  loginUrl.value = platform.login_url
  loginDialogTitle.value = `登录 - ${platform.name}`
  showLoginDialog.value = true
}

// 登录完成 - 用户确认已登录，直接标记状态
function onLoginComplete() {
  const platformKey = currentLoginPlatform.value
  showLoginDialog.value = false

  if (platformKey) {
    // 用户确认已登录，直接标记为已登录
    const platform = platforms.value.find(p => p.key === platformKey)
    platformLoginStatus[platformKey] = {
      logged_in: true,
      username: platform ? platform.name + '用户' : '已登录',
      message: '已登录'
    }
    ElMessage.success(`${platform?.name || platformKey} 登录成功！`)
  }

  loginUrl.value = ''
  currentLoginPlatform.value = ''
}

// 登录弹窗关闭回调
function onLoginDialogClosed() {
  loginUrl.value = ''
  currentLoginPlatform.value = ''
}

// 刷新登录状态（保留但不再作为主要方式）
async function refreshLoginStatus() {
  checkingLogin.value = true
  try {
    const response = await axios.get(`${BASE_URL}/api/search-platforms/status`, {
      timeout: 60000
    })
    if (response.data.success) {
      const statusData = response.data.data
      for (const [key, value] of Object.entries(statusData)) {
        platformLoginStatus[key] = value
      }
    }
  } catch (error) {
    console.error('检测登录状态失败:', error)
  } finally {
    checkingLogin.value = false
  }
}

// 开始进度轮询
function startProgressPolling(taskId) {
  stopProgressPolling()
  progressTimer = setInterval(async () => {
    try {
      const response = await axios.get(`${BASE_URL}/api/task/${taskId}`)
      const data = response.data
      
      progressInfo.progress = data.progress
      progressInfo.message = data.message || ''
      
      if (data.status === 'completed') {
        progressInfo.status = 'success'
        result.value = data.result
        stopProgressPolling()
        generating.value = false
        ElMessage.success('文案生成成功！')
      } else if (data.status === 'error') {
        progressInfo.status = 'exception'
        progressInfo.message = data.error || '生成失败'
        stopProgressPolling()
        generating.value = false
        ElMessage.error(data.error || '生成失败')
      }
    } catch (error) {
      console.error('查询进度失败:', error)
    }
  }, 500) // 每500ms查询一次
}

// 停止进度轮询
function stopProgressPolling() {
  if (progressTimer) {
    clearInterval(progressTimer)
    progressTimer = null
  }
}

// 生成文案
async function handleGenerate() {
  // 表单验证
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请填写必填项后再生成')
    return
  }

  // 检查服务状态
  if (!serviceOnline.value) {
    ElMessage.warning('服务未连接，请先检查服务状态')
    return
  }

  // 检查本地模型选择
  if (modelSource.value === 'local' && !selectedLocalModel.value) {
    ElMessage.warning('请选择一个运行中的本地模型')
    return
  }

  generating.value = true
  result.value = null

  // 重置进度
  progressInfo.progress = 0
  progressInfo.message = '准备提交任务...'
  progressInfo.status = ''

  const taskId = Date.now()
  currentTaskId.value = taskId

  try {
    // 构造请求数据
    const payload = {
      project_id: taskId,
      product_name: form.product_name,
      product_type: 1,
      review_type: form.review_type,
      description: form.product_description,
      duration: form.duration,
      style: form.style,
      custom_prompt: form.custom_prompt || '',
      product_specs: null,
      enable_search: form.enable_search,
      search_platforms: form.enable_search ? [...selectedPlatforms.value] : null
    }

    // 如果选择本地模型，添加动态 LLM 配置
    if (modelSource.value === 'local' && selectedLocalModel.value) {
      const localModel = localRunningModels.value.find(m => m.id === selectedLocalModel.value)
      if (localModel) {
        payload.llm_base_url = `http://127.0.0.1:${localModel.port}/v1`
        payload.llm_model = selectedLocalModel.value
        payload.llm_api_key = 'not-needed'
      }
    }

    // 1. 提交任务（立即返回）
    const submitResp = await axios.post(`${BASE_URL}/api/generate`, payload, {
      timeout: 10000
    })

    if (!submitResp.data.success) {
      throw new Error(submitResp.data.message || '任务提交失败')
    }

    progressInfo.message = '任务已提交，开始生成...'

    // 2. 开始轮询进度（不再等待生成完成）
    startProgressPolling(taskId)

  } catch (error) {
    console.error('提交失败:', error)
    progressInfo.status = 'exception'
    generating.value = false

    let errorMsg = '任务提交失败，请检查服务状态'
    if (error.response) {
      const detail = error.response.data?.detail
      if (typeof detail === 'string') {
        errorMsg = detail
      } else if (detail && typeof detail === 'object') {
        errorMsg = JSON.stringify(detail)
      }
    } else if (error.message) {
      errorMsg = error.message
    }

    progressInfo.message = errorMsg
    ElMessage.error(errorMsg)
  }
}

// 重置表单
function resetForm() {
  formRef.value?.resetFields()
  result.value = null
  progressInfo.progress = 0
  progressInfo.message = ''
  progressInfo.status = ''
}

// 复制结果
async function copyResult() {
  if (!result.value) return
  try {
    const text = resultView.value === 'script'
      ? JSON.stringify(result.value.script_content, null, 2)
      : JSON.stringify(result.value.storyboard_data, null, 2)
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制到剪贴板')
  } catch {
    ElMessage.error('复制失败')
  }
}

// 监听联网搜索开关，开启时初始化各平台状态为未登录
watch(() => form.enable_search, (val) => {
  if (val) {
    // 初始化为未登录状态（实际登录状态由用户登录后确认）
    for (const p of platforms.value) {
      if (!platformLoginStatus[p.key]) {
        platformLoginStatus[p.key] = {
          logged_in: false,
          username: null,
          message: '未登录'
        }
      }
    }
  }
})

// 初始化
onMounted(() => {
  checkServiceStatus()
  // 如果默认是本地模型，检测本地模型状态
  if (modelSource.value === 'local') {
    fetchLocalModels()
  }
})

// 清理
onUnmounted(() => {
  stopProgressPolling()
})
</script>

<style scoped>
.script-engine {
  max-width: 1200px;
}

.status-card {
  margin-bottom: 20px;
}

.status-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.status-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.status-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  display: inline-block;
}

.status-dot.online {
  background: #52c41a;
  box-shadow: 0 0 6px rgba(82, 196, 26, 0.5);
}

.status-dot.offline {
  background: #ff4d4f;
  box-shadow: 0 0 6px rgba(255, 77, 79, 0.5);
}

.status-text {
  font-size: 14px;
  color: #333;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.form-card {
  margin-bottom: 20px;
}

.form-actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.model-source-section {
  width: 100%;
}

.model-source-info {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.local-model-select {
  display: flex;
  align-items: center;
  gap: 8px;
}

.local-model-label {
  font-size: 14px;
  color: #4e5969;
  white-space: nowrap;
}

.search-section {
  width: 100%;
  box-sizing: border-box;
}

.search-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  background: #f0f9ff;
  border: 1px solid #d6eaf8;
  border-radius: 8px;
}

.search-tip {
  font-size: 13px;
  color: #606266;
}

.search-platforms {
  margin-top: 12px;
  padding: 16px;
  background: #fafafa;
  border: 1px solid #e8e8e8;
  border-radius: 8px;
}

.platform-label {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  margin-bottom: 12px;
}

.platform-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.platform-card {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 12px;
  background: #fff;
  border: 2px solid #e4e7ed;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.2s;
}

.platform-card:hover {
  border-color: #409eff;
  box-shadow: 0 2px 8px rgba(64, 158, 255, 0.15);
}

.platform-card.active {
  border-color: #409eff;
  background: #ecf5ff;
}

.platform-card.logged-in {
  border-color: #67c23a;
  background: #f0f9eb;
}

.platform-card.logged-in.active {
  border-color: #409eff;
  background: #ecf5ff;
  box-shadow: 0 0 0 2px rgba(103, 194, 58, 0.3);
}

.platform-icon {
  font-size: 28px;
}

.platform-name {
  font-size: 13px;
  color: #303133;
  font-weight: 500;
}

.platform-status {
  margin-top: 4px;
}

.platform-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.platform-login-btn {
  position: absolute;
  top: 6px;
  right: 6px;
  font-size: 12px;
  color: #409eff;
  text-decoration: none;
  cursor: pointer;
  padding: 2px 6px;
  border-radius: 4px;
  transition: background 0.2s;
}

.platform-login-btn:hover {
  background: #ecf5ff;
  color: #337ecc;
}

.progress-card {
  margin-bottom: 20px;
}

.progress-content {
  padding: 10px 0;
}

.progress-message {
  margin-top: 12px;
  text-align: center;
  color: #606266;
  font-size: 14px;
}

.result-card {
  margin-bottom: 20px;
}

.result-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.script-content {
  padding: 10px 0;
}

.script-content h3 {
  margin: 0 0 16px 0;
  font-size: 18px;
  color: #303133;
}

.script-hook,
.script-ending {
  padding: 12px;
  background: #f5f7fa;
  border-radius: 6px;
  margin-bottom: 12px;
  font-size: 14px;
  line-height: 1.6;
}

.script-section {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  margin-bottom: 12px;
  overflow: hidden;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  background: #f5f7fa;
  border-bottom: 1px solid #e4e7ed;
}

.section-time {
  font-size: 13px;
  color: #909399;
  font-family: monospace;
}

.section-content {
  padding: 16px;
  font-size: 14px;
  line-height: 1.8;
  color: #303133;
}

.storyboard-content {
  max-height: 600px;
  overflow-y: auto;
}

.scene-item {
  border: 1px solid #e8e8e8;
  border-radius: 8px;
  margin-bottom: 12px;
  overflow: hidden;
}

.scene-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  background: #f5f7fa;
  border-bottom: 1px solid #e8e8e8;
}

.scene-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}

.scene-duration {
  font-size: 12px;
  color: #909399;
  background: #e8e8e8;
  padding: 2px 8px;
  border-radius: 4px;
}

.scene-body {
  padding: 16px;
}

.scene-section {
  margin-bottom: 8px;
  font-size: 14px;
  line-height: 1.6;
  color: #555;
}

.scene-section:last-child {
  margin-bottom: 0;
}

.scene-section strong {
  color: #303133;
}

.preview-content {
  max-height: 500px;
  overflow-y: auto;
}

.preview-content h3 {
  margin: 0 0 16px 0;
  font-size: 18px;
  color: #303133;
}

.login-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.login-iframe-wrapper {
  width: 100%;
  height: 500px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  overflow: hidden;
}

.login-iframe {
  width: 100%;
  height: 100%;
  border: none;
}

.login-dialog-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  background: #fdf6ec;
  border: 1px solid #faecd8;
  border-radius: 6px;
  color: #e6a23c;
  font-size: 13px;
}
</style>
