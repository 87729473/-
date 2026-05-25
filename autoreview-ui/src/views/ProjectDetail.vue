<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    title="项目详情"
    width="90%"
    top="5vh"
    :close-on-click-modal="false"
    @close="handleClose"
  >
    <div v-if="loading" class="loading-container">
      <el-icon class="is-loading" :size="40"><Loading /></el-icon>
      <p>加载中...</p>
    </div>

    <div v-else-if="project" class="project-detail">
      <!-- 基本信息 -->
      <el-card class="info-card">
        <template #header>
          <div class="card-header">
            <span>基本信息</span>
            <el-button type="primary" size="small" @click="handleEdit">
              <el-icon><Edit /></el-icon>
              编辑
            </el-button>
          </div>
        </template>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="产品名称">{{ project.productName }}</el-descriptions-item>
          <el-descriptions-item label="产品类型">{{ project.productTypeName }}</el-descriptions-item>
          <el-descriptions-item label="测评类型">{{ project.reviewTypeName }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ project.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="创建者">{{ project.creatorName }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="getProjectStatusType(project.status)">
              {{ project.statusName }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 配置参数 -->
      <el-card class="config-card">
        <template #header>
          <span>配置参数</span>
        </template>
        <el-descriptions :column="4" border>
          <el-descriptions-item label="视频时长">{{ formatDuration(project.configParams?.duration) }}</el-descriptions-item>
          <el-descriptions-item label="分辨率">{{ formatResolution(project.configParams?.resolution) }}</el-descriptions-item>
          <el-descriptions-item label="风格">{{ formatStyle(project.configParams?.style) }}</el-descriptions-item>
          <el-descriptions-item label="BGM">{{ formatBgm(project.configParams?.bgmType) }}</el-descriptions-item>
          <el-descriptions-item label="自动配音">
            {{ project.configParams?.autoVoice ? '是' : '否' }}
          </el-descriptions-item>
          <el-descriptions-item label="配音音色" v-if="project.configParams?.autoVoice">
            {{ project.configParams?.voiceCode || formatVoice(project.configParams?.voiceType) }}
          </el-descriptions-item>
          <el-descriptions-item label="字幕样式">
            {{ formatSubtitleStyle(project.configParams?.subtitleStyle) }}
          </el-descriptions-item>
          <el-descriptions-item label="字幕字体">
            {{ project.configParams?.subtitleFont || '未指定' }}
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 脚本内容 -->
      <el-card class="script-card">
        <template #header>
          <div class="card-header">
            <span>脚本内容</span>
            <div class="header-actions">
              <el-radio-group v-model="generateConfig.modelType" size="small" :disabled="generating">
                <el-radio-button label="cloud">云端大模型</el-radio-button>
                <el-radio-button label="local">本地大模型</el-radio-button>
              </el-radio-group>
              <el-switch
                v-model="generateConfig.enableSearch"
                active-text="联网搜索"
                inactive-text="离线生成"
                :disabled="generating"
              />
              <el-button
                type="primary"
                :loading="generating"
                @click="handleGenerate"
              >
                {{ generating ? '生成中...' : (project.status === 1 ? '生成中' : '生成脚本') }}
              </el-button>
            </div>
          </div>
        </template>

        <!-- 本地模型状态 -->
        <div v-if="generateConfig.modelType === 'local'" class="local-llm-status">
          <el-alert
            v-if="!localLLMStatus.connected"
            title="本地大模型未连接"
            type="warning"
            :closable="false"
            show-icon
          >
            <template #default>
              <p>请确保 NovaMax 服务已启动，访问 <a href="http://localhost:3001" target="_blank">本地大模型</a> 页面管理服务</p>
            </template>
          </el-alert>
          <div v-else class="status-info">
            <el-tag type="success" size="small">
              {{ localLLMStatus.runningCount }} / {{ localLLMStatus.totalCount }} 运行中
            </el-tag>
          </div>
        </div>

        <!-- 生成进度 -->
        <div v-if="generating || project.status === 1" class="generate-progress">
          <el-progress
            :percentage="generatePercent"
            :status="generatePercent >= 100 ? 'success' : ''"
            :stroke-width="20"
            striped
            striped-flow
          />
          <div class="progress-info">
            <p v-if="generateMessage">{{ generateMessage }}</p>
            <p v-if="generateDetail" class="detail">{{ generateDetail }}</p>
            <p v-if="generateConfig.enableSearch">• 联网搜索已开启，正在获取产品最新信息</p>
            <p v-if="generatePhase === 'calling_llm'">• AI 正在撰写内容，此时不可中断</p>
          </div>
        </div>

        <!-- 脚本内容展示 -->
        <div v-if="project.scriptContent" class="script-content">
          <div v-if="project.scriptContent.customPrompt" class="custom-prompt">
            <p><strong>自定义提示：</strong>{{ project.scriptContent.customPrompt }}</p>
          </div>
          <div v-for="(section, index) in project.scriptContent.sections" :key="index" class="script-section">
            <div class="section-header">
              <el-tag size="small">{{ section.time }}</el-tag>
              <span class="section-title">{{ section.title || `段落 ${index + 1}` }}</span>
            </div>
            <p class="section-content">{{ section.content }}</p>
          </div>

          <!-- 参考链接 -->
          <div v-if="project.scriptContent.references && project.scriptContent.references.length > 0" class="references-section">
            <el-divider content-position="left">
              <el-icon><Link /></el-icon>
              联网参考来源（{{ project.scriptContent.references.length }}）
            </el-divider>
            <div class="reference-list">
              <a
                v-for="(ref, idx) in project.scriptContent.references"
                :key="idx"
                :href="ref.url"
                target="_blank"
                rel="noopener noreferrer"
                class="reference-item"
              >
                <el-tag size="small" :type="ref.platform === 'bilibili' ? 'primary' : ref.platform === 'baidu' ? 'danger' : 'info'" effect="plain">
                  {{ ref.platform }}
                </el-tag>
                <span class="ref-title">{{ ref.title }}</span>
                <el-icon class="ref-link-icon"><TopRight /></el-icon>
              </a>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无脚本内容，请先生成" />
      </el-card>

      <!-- 素材文件 -->
      <el-card class="materials-card">
        <template #header>
          <div class="card-header-row">
            <span>素材文件</span>
            <el-button type="primary" size="small" @click="showAddMaterialToProject">
              <el-icon><Plus /></el-icon>
              从素材库选择
            </el-button>
          </div>
        </template>
        <div v-if="project.materialDetails && project.materialDetails.length > 0" class="material-grid">
          <div v-for="(item, index) in project.materialDetails" :key="index" class="material-card-item">
            <!-- 视频缩略图 -->
            <div class="material-thumb" @click="previewMaterial(item)">
              <video
                v-if="item.type === 'video' || isVideo(item.fileName)"
                :src="getMaterialUrl(item.filePath)"
                preload="metadata"
                @loadeddata="($event) => $event.target.currentTime = 1"
              />
              <div v-else class="thumb-placeholder">
                <el-icon :size="32"><Document /></el-icon>
              </div>
              <div class="thumb-overlay">
                <el-icon :size="28"><VideoPlay /></el-icon>
              </div>
              <!-- 时长标签 -->
              <span v-if="item.duration" class="duration-tag">
                {{ formatDuration(item.duration) }}
              </span>
            </div>
            <!-- 文件信息 -->
            <div class="material-info">
              <span class="material-name" :title="item.fileName">{{ item.fileName }}</span>
              <div class="material-meta">
                <span v-if="item.resolution" class="meta-item">{{ item.resolution }}</span>
                <span v-if="item.fileSize" class="meta-item">{{ formatFileSize(item.fileSize) }}</span>
              </div>
            </div>
            <!-- 删除按钮 -->
            <el-button
              class="material-remove-btn"
              type="danger"
              size="small"
              circle
              plain
              @click="removeMaterialFromProject(index)"
            >
              <el-icon><Close /></el-icon>
            </el-button>
          </div>
        </div>
        <el-empty v-else description="暂无素材文件，点击上方按钮从素材库选择" :image-size="60" />
      </el-card>

      <!-- 从素材库选择素材对话框 -->
      <el-dialog v-model="selectMaterialVisible" title="从素材库选择素材" width="700px" append-to-body>
        <div class="select-material-toolbar">
          <el-input
            v-model="materialSearchKeyword"
            placeholder="搜索素材..."
            clearable
            style="width: 240px"
            :prefix-icon="Search"
          />
          <el-radio-group v-model="materialFilterType" size="small">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="video">视频</el-radio-button>
            <el-radio-button value="image">图片</el-radio-button>
          </el-radio-group>
        </div>
        <div class="select-material-grid">
          <div
            v-for="item in filteredAssetList"
            :key="item.id"
            class="select-material-item"
            :class="{ selected: isMaterialSelected(item) }"
            @click="toggleMaterialSelect(item)"
          >
            <div class="select-material-thumb">
              <video
                v-if="item.type === 'video'"
                :src="item.filePath"
                preload="metadata"
                @loadeddata="($event) => $event.target.currentTime = 1"
                muted
              />
              <img v-else-if="item.type === 'image'" :src="item.filePath" />
              <div v-else class="thumb-placeholder">
                <el-icon :size="24"><Document /></el-icon>
              </div>
              <div v-if="isMaterialSelected(item)" class="selected-check">
                <el-icon><Check /></el-icon>
              </div>
              <span v-if="item.duration" class="duration-tag">
                {{ formatDuration(item.duration) }}
              </span>
            </div>
            <div class="select-material-info">
              <span class="material-name" :title="item.fileName">{{ item.fileName }}</span>
              <span v-if="item.resolution" class="meta-text">{{ item.resolution }}</span>
            </div>
          </div>
        </div>
        <el-empty v-if="filteredAssetList.length === 0" description="没有找到素材" :image-size="60" />
        <template #footer>
          <span class="select-count">已选择 {{ selectedNewMaterials.length }} 个素材</span>
          <el-button @click="selectMaterialVisible = false">取消</el-button>
          <el-button type="primary" :disabled="selectedNewMaterials.length === 0" @click="confirmAddMaterialsToProject">
            确定添加
          </el-button>
        </template>
      </el-dialog>

      <!-- 输出视频 -->
      <el-card v-if="project.outputVideoUrl" class="output-card">
        <template #header>
          <div class="card-header">
            <span>输出视频</span>
            <div class="header-actions">
              <el-button type="primary" size="small" @click="downloadOutputVideo">
                <el-icon><Download /></el-icon>
                下载
              </el-button>
              <el-button type="success" size="small" @click="openSmartEditDialog">
                <el-icon><MagicStick /></el-icon>
                智能剪辑
              </el-button>
            </div>
          </div>
        </template>
        <video
          ref="outputVideoRef"
          :src="project.outputVideoUrl"
          controls
          class="output-video"
        />
      </el-card>

      <!-- 智能剪辑按钮（无输出视频时显示） -->
      <el-card v-else class="edit-card">
        <template #header>
          <span>视频剪辑</span>
        </template>
        <el-empty description="暂无输出视频">
          <el-button type="primary" @click="openSmartEditDialog">
            <el-icon><MagicStick /></el-icon>
            开始智能剪辑
          </el-button>
        </el-empty>
      </el-card>
    </div>

    <el-empty v-else description="请选择一个项目" />

    <!-- 素材视频播放对话框 -->
    <el-dialog
      v-model="materialVideoVisible"
      title="素材预览"
      width="600px"
      append-to-body
      @close="stopMaterialVideo"
    >
      <video
        ref="materialVideoRef"
        :src="materialVideoUrl"
        controls
        style="width: 100%"
      />
    </el-dialog>

    <!-- 智能剪辑对话框 -->
    <el-dialog
      v-model="smartEditVisible"
      title="智能剪辑"
      width="80%"
      top="5vh"
      append-to-body
    >
      <div class="smart-edit-content">
        <!-- 素材管理 -->
        <div class="edit-materials-section">
          <div class="section-header">
            <h4>可用素材</h4>
            <el-button type="primary" size="small" @click="showAddMaterialDialog">
              <el-icon><Plus /></el-icon>
              添加素材
            </el-button>
          </div>
          <div v-if="editMaterials.length > 0" class="material-list">
            <div v-for="(file, index) in editMaterials" :key="index" class="material-item">
              <el-icon><VideoCamera /></el-icon>
              <span class="file-name">{{ file }}</span>
              <el-button type="danger" size="small" link @click="removeMaterial(index)">
                <el-icon><Delete /></el-icon>
              </el-button>
            </div>
          </div>
          <el-empty v-else description="暂无素材，请添加" :image-size="60" />
        </div>

        <!-- 剪辑方案预览 -->
        <div v-if="editSegments.length > 0" class="smart-edit-preview">
          <h4>剪辑方案预览</h4>
          <el-table :data="editSegments" border stripe>
            <el-table-column prop="index" label="序号" width="80" />
            <el-table-column prop="time" label="时长" width="100" />
            <el-table-column prop="sourceFile" label="素材文件" />
            <el-table-column prop="script" label="脚本内容" show-overflow-tooltip />
          </el-table>
        </div>

        <!-- 剪辑进度 -->
        <div v-if="editTaskId" class="edit-progress">
          <el-divider />
          <div class="progress-header">
            <span class="progress-title">剪辑进度</span>
            <el-tag :type="editStatus.type">{{ editStatus.text }}</el-tag>
          </div>
          <el-progress :percentage="editProgress" :status="editProgress >= 100 ? 'success' : ''" />
          <p class="progress-message">{{ editMessage }}</p>

          <!-- 剪辑结果 -->
          <div v-if="editOutputUrl" class="edit-result">
            <el-divider />
            <h4>剪辑完成！</h4>
            <video :src="editOutputUrl" controls style="width: 100%; max-height: 300px" />
            <div class="result-actions">
              <el-button type="primary" @click="downloadEditResult">
                <el-icon><Download /></el-icon>
                下载视频
              </el-button>
              <el-button type="success" @click="applyToProject">
                <el-icon><Check /></el-icon>
                应用到项目
              </el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 配音字幕配置 -->
      <div v-if="editSettings" class="edit-settings-bar">
        <span title="配音配置">🎤 {{ editSettings.voice_provider === 'doubao' ? '豆包' : 'Edge' }} · {{ editSettings.voice_code?.substring(0, 20) }}...</span>
        <el-divider direction="vertical" />
        <span title="字幕配置">✏️ 样式{{ editSettings.subtitle_style }} · {{ editSettings.subtitle_font }}</span>
        <el-divider direction="vertical" />
        <span style="color:#999;font-size:11px">配置来自配音字幕管理</span>
      </div>

      <template #footer>
        <el-button @click="smartEditVisible = false">取消</el-button>
        <el-button type="info" :loading="analyzing" @click="analyzeAndEdit">
          生成剪辑方案
        </el-button>
        <el-button
          type="primary"
          :loading="editStarting"
          :disabled="editMaterials.length === 0 || editTaskId !== null"
          @click="startSmartEdit"
        >
          开始剪辑
        </el-button>
      </template>
    </el-dialog>

    <!-- 添加素材对话框 -->
    <el-dialog v-model="addMaterialVisible" title="添加素材" width="500px" append-to-body>
      <el-form label-width="80px">
        <el-form-item label="选择素材">
          <el-select v-model="selectedMaterial" placeholder="请选择视频素材" style="width: 100%">
            <el-option
              v-for="file in availableMaterials"
              :key="file"
              :label="file"
              :value="file"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addMaterialVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmAddMaterial">确定</el-button>
      </template>
    </el-dialog>
  </el-dialog>
</template>

<script setup>
import { ref, watch, computed, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Document,
  VideoPlay,
  Download,
  Edit,
  MagicStick,
  VideoCamera,
  Check,
  Plus,
  Delete,
  Loading,
  Link,
  TopRight,
  Search,
  Close
} from '@element-plus/icons-vue'
import projectApi from '@/api/project'
import assetApi from '@/api/asset'

const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  projectId: {
    type: Number,
    default: null
  }
})

const emit = defineEmits(['update:visible', 'edit', 'edit-video'])

// 项目数据
const project = ref(null)
const loading = ref(false)

// 生成配置
const generateConfig = ref({
  modelType: 'cloud',  // 'cloud' | 'local'
  enableSearch: false
})

// 本地大模型状态
const localLLMStatus = ref({
  connected: false,
  novamaxUrl: '',
  allModels: [],
  runningModels: [],
  runningCount: 0,
  totalCount: 0,
  error: null
})

// 脚本生成实时进度
const generatePhase = ref('')
const generatePercent = ref(0)
const generateMessage = ref('')
const generateDetail = ref('')
let progressPollTimer = null

// 开始轮询生成进度
const startProgressPoll = () => {
  stopProgressPoll()
  progressPollTimer = setInterval(async () => {
    try {
      const res = await projectApi.getGenerateProgress(props.projectId)
      generatePhase.value = res.phase || ''
      generatePercent.value = res.percent || 0
      generateMessage.value = res.message || ''
      generateDetail.value = res.detail || ''

      // 检测生成完成或失败，自动停止轮询并刷新详情
      if (res.phase === 'completed' || res.phase === 'failed' || res.phase === 'idle') {
        stopProgressPoll()
        generating.value = false
        await loadProjectDetail()
        if (res.phase === 'completed') {
          ElMessage.success('脚本生成成功！')
        } else if (res.phase === 'failed') {
          ElMessage.error('脚本生成失败')
        }
      }
    } catch (e) {
      // 忽略轮询错误
    }
  }, 2000)
}

// 停止轮询
const stopProgressPoll = () => {
  if (progressPollTimer) {
    clearInterval(progressPollTimer)
    progressPollTimer = null
  }
  generatePhase.value = ''
  generatePercent.value = 0
  generateMessage.value = ''
  generateDetail.value = ''
}

// 素材视频播放
const materialVideoVisible = ref(false)
const materialVideoUrl = ref('')
const materialVideoRef = ref(null)

// 从素材库选择素材
const selectMaterialVisible = ref(false)
const assetList = ref([])
const materialSearchKeyword = ref('')
const materialFilterType = ref('')
const selectedNewMaterials = ref([])

// 获取素材访问 URL
const getMaterialUrl = (filePath) => {
  if (!filePath) return ''
  const baseUrl = 'http://localhost:8081'
  // 兼容有无前导 / 的情况
  const normalized = filePath.startsWith('/') ? filePath : '/' + filePath
  if (normalized.startsWith('/uploads/')) {
    return baseUrl + normalized
  }
  return baseUrl + '/api/asset/file-proxy?filePath=' + encodeURIComponent(filePath)
}

// 预览素材（复用已有的视频播放对话框）
const previewMaterial = (item) => {
  materialVideoUrl.value = getMaterialUrl(item.filePath)
  materialVideoVisible.value = true
}

// 过滤素材列表
const filteredAssetList = computed(() => {
  let list = assetList.value
  if (materialFilterType.value) {
    list = list.filter(item => item.type === materialFilterType.value)
  }
  if (materialSearchKeyword.value) {
    const kw = materialSearchKeyword.value.toLowerCase()
    list = list.filter(item =>
      (item.fileName && item.fileName.toLowerCase().includes(kw)) ||
      (item.tags && item.tags.some(t => t.toLowerCase().includes(kw)))
    )
  }
  return list
})

// 判断素材是否已选择
const isMaterialSelected = (item) => {
  return selectedNewMaterials.value.some(m => m.id === item.id)
}

// 切换素材选择
const toggleMaterialSelect = (item) => {
  const idx = selectedNewMaterials.value.findIndex(m => m.id === item.id)
  if (idx >= 0) {
    selectedNewMaterials.value.splice(idx, 1)
  } else {
    selectedNewMaterials.value.push(item)
  }
}

// 打开素材选择对话框
const showAddMaterialToProject = async () => {
  selectMaterialVisible.value = true
  selectedNewMaterials.value = []
  materialSearchKeyword.value = ''
  materialFilterType.value = ''
  await loadAssetList()
}

// 加载素材库列表
const loadAssetList = async () => {
  try {
    const res = await assetApi.getAssetList({ pageNum: 1, pageSize: 100 })
    const baseUrl = 'http://localhost:8081'
    assetList.value = (res.list || []).map(item => ({
      ...item,
      filePath: item.filePath
        ? (item.filePath.startsWith('/uploads/')
            ? baseUrl + item.filePath
            : baseUrl + '/api/asset/file-proxy?filePath=' + encodeURIComponent(item.filePath))
        : item.filePath,
    }))
  } catch (error) {
    console.error('加载素材列表失败:', error)
    ElMessage.error('加载素材列表失败')
  }
}

// 确认添加素材到项目
const confirmAddMaterialsToProject = async () => {
  if (selectedNewMaterials.value.length === 0) return
  try {
    // 获取当前项目的素材文件列表
    const currentFiles = project.value.materialFiles || []
    // 提取新素材的 filePath（去掉 baseUrl 前缀）
    const baseUrl = 'http://localhost:8081'
    const newFiles = selectedNewMaterials.value.map(item => {
      let fp = item.filePath || ''
      if (fp.startsWith(baseUrl + '/uploads/')) {
        return fp.substring(baseUrl.length + 1) // -> /uploads/xxx
      }
      if (fp.startsWith(baseUrl)) {
        // file-proxy 路径，提取原始 filePath
        const match = fp.match(/filePath=(.+)$/)
        return match ? decodeURIComponent(match[1]) : fp
      }
      return fp
    })
    // 合并并去重
    const mergedFiles = [...new Set([...currentFiles, ...newFiles])]
    // 更新项目
    await projectApi.updateProject(props.projectId, { materialFiles: mergedFiles })
    selectMaterialVisible.value = false
    ElMessage.success(`已添加 ${selectedNewMaterials.value.length} 个素材`)
    await loadProjectDetail()
  } catch (error) {
    ElMessage.error('添加素材失败：' + (error.message || '未知错误'))
  }
}

// 从项目移除素材
const removeMaterialFromProject = async (index) => {
  try {
    const currentFiles = [...(project.value.materialFiles || [])]
    currentFiles.splice(index, 1)
    await projectApi.updateProject(props.projectId, { materialFiles: currentFiles })
    ElMessage.success('素材已移除')
    await loadProjectDetail()
  } catch (error) {
    ElMessage.error('移除素材失败')
  }
}

// 输出视频引用
const outputVideoRef = ref(null)

// 智能剪辑
const smartEditVisible = ref(false)
const analyzing = ref(false)
const editMaterials = ref([])  // 剪辑使用的素材列表
const editSettings = ref(null)  // 配音字幕管理配置
const editSegments = ref([])
const editTaskId = ref(null)
const editProgress = ref(0)
const editStatus = ref({ type: 'info', text: '等待开始' })
const editMessage = ref('')
const editOutputUrl = ref('')
const editStarting = ref(false)
let editPollInterval = null

// 添加素材
const addMaterialVisible = ref(false)
const selectedMaterial = ref('')
const availableMaterials = ref([])  // 所有可用的素材

// 判断是否为视频文件
const isVideo = (filename) => {
  if (!filename) return false
  const ext = filename.toLowerCase().split('.').pop()
  return ['mp4', 'avi', 'mov', 'mkv', 'wmv', 'flv', 'webm'].includes(ext)
}

// 播放素材视频
const playMaterialVideo = (file) => {
  materialVideoUrl.value = 'http://localhost:8081/uploads/' + file
  materialVideoVisible.value = true
}

const stopMaterialVideo = () => {
  if (materialVideoRef.value) {
    materialVideoRef.value.pause()
    materialVideoRef.value.currentTime = 0
  }
}

// 打开智能剪辑对话框
const openSmartEditDialog = async () => {
  smartEditVisible.value = true
  editSegments.value = []
  editTaskId.value = null
  editProgress.value = 0
  editStatus.value = { type: 'info', text: '等待开始' }
  editMessage.value = ''
  editOutputUrl.value = ''
  // 初始化素材列表（从项目素材中筛选视频）
  const videoFiles = project.value?.materialFiles?.filter(f => isVideo(f)) || []
  editMaterials.value = [...videoFiles]
  // 加载可用素材列表
  loadAvailableMaterials()
  // 加载配音字幕管理配置
  editSettings.value = null
  loadEditSettings()
}

const loadEditSettings = async () => {
  try {
    const res = await fetch('http://localhost:8081/api/voice-subtitle/current-settings')
    const data = await res.json()
    if (data.code === 200) editSettings.value = data.data
  } catch (e) { console.log('加载配音字幕配置失败', e) }
}

// 加载可用素材
const loadAvailableMaterials = async () => {
  try {
    // 从素材库获取所有视频素材
    const response = await fetch('http://localhost:8081/api/asset/list?pageNum=1&pageSize=100')
    const data = await response.json()
    if (data.list) {
      availableMaterials.value = data.list
        .filter(item => item.type === 'video')
        .map(item => {
          // 从 filePath 中提取实际的文件名: uploads/xxx.mp4 -> xxx.mp4
          const filePath = item.filePath || ''
          return filePath.replace('/uploads/', '')
        })
        .filter(name => name && !editMaterials.value.includes(name))
    }
  } catch (error) {
    console.error('加载素材失败:', error)
  }
}

// 显示添加素材对话框
const showAddMaterialDialog = () => {
  selectedMaterial.value = ''
  loadAvailableMaterials()
  addMaterialVisible.value = true
}

// 确认添加素材
const confirmAddMaterial = () => {
  if (selectedMaterial.value) {
    editMaterials.value.push(selectedMaterial.value)
    addMaterialVisible.value = false
    ElMessage.success('素材已添加')
  }
}

// 删除素材
const removeMaterial = (index) => {
  editMaterials.value.splice(index, 1)
  // 如果删除后没有素材了，清空剪辑方案
  if (editMaterials.value.length === 0) {
    editSegments.value = []
  }
}

// 分析项目内容并生成剪辑方案
const analyzeAndEdit = async () => {
  // 检查是否有视频素材
  if (editMaterials.value.length === 0) {
    ElMessage.error('请先添加视频素材')
    return
  }

  // 检查是否有脚本
  const sections = project.value?.scriptContent?.sections || []
  if (sections.length === 0) {
    ElMessage.error('项目没有生成脚本，请先生成脚本')
    return
  }

  analyzing.value = true
  try {
    // 根据脚本段落和素材生成剪辑方案
    const segments = generateEditPlan(sections, editMaterials.value)
    editSegments.value = segments
    ElMessage.success(`已生成剪辑方案，共 ${segments.length} 个片段`)
  } catch (error) {
    ElMessage.error('分析失败：' + error.message)
  } finally {
    analyzing.value = false
  }
}

// 生成剪辑方案
const generateEditPlan = (sections, videoFiles) => {
  const segments = []
  const totalDuration = project.value?.configParams?.duration || 300
  const avgDuration = totalDuration / sections.length

  sections.forEach((section, index) => {
    // 为每个脚本段落分配一个素材视频
    const sourceFile = videoFiles[index % videoFiles.length]

    segments.push({
      index: index + 1,
      script: section.content,
      time: section.time,
      sourceFile: sourceFile,
      startTime: formatTime(index * avgDuration),
      endTime: formatTime((index + 1) * avgDuration),
      duration: Math.round(avgDuration)
    })
  })

  return segments
}

// 格式化时间
const formatTime = (seconds) => {
  const mins = Math.floor(seconds / 60)
  const secs = Math.floor(seconds % 60)
  return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`
}

// 开始智能剪辑
const startSmartEdit = async () => {
  if (editMaterials.value.length === 0) {
    ElMessage.error('没有视频素材')
    return
  }

  // 获取项目配置
  const config = project.value?.configParams || {}

  // 分辨率映射: 0=720p, 1=1080p, 2=2K, 3=4K
  const resolutionMap = { 0: '1280x720', 1: '1920x1080', 2: '2560x1440', 3: '3840x2160' }

  editStarting.value = true
  try {
    // 合并配音字幕管理配置（管理页 → 项目配置 → 默认值）
    const vsSettings = editSettings.value || {}
    const config = project.value?.configParams || {}
    const requestBody = {
        video_files: editMaterials.value,
        target_duration: config.duration || 300,
        min_clip_duration: 2,
        max_clip_duration: 10,
        output_resolution: resolutionMap[config.resolution] || '1920x1080',
        output_fps: 30,
        style: config.style,
        bgm_type: config.bgmType,
        auto_voice: config.autoVoice ?? true,
        voice_type: config.voiceType,
        subtitle_style: config.subtitleStyle ?? 0,
        // 配音字幕管理对接参数（优先用项目配置中选的值）
        voice_provider: vsSettings.voice_provider || 'edge',
        voice_code: config.voiceCode || vsSettings.voice_code || '',
        voice_rate: vsSettings.voice_rate || '+0%',
        voice_volume: vsSettings.voice_volume || '+0%',
        subtitle_font: config.subtitleFont || vsSettings.subtitle_font || 'Microsoft YaHei',
        // 项目参数
        productName: project.value?.productName || '这款产品',
        scriptContent: project.value?.scriptContent || ''
      }
    const response = await fetch('http://localhost:8081/api/video-edit/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(requestBody)
    })
    if (!response.ok) {
      const errorData = await response.json()
      throw new Error(errorData.detail || '创建剪辑任务失败')
    }
    const result = await response.json()
    const data = result.data || result
    editTaskId.value = data.task_id
    editStatus.value = { type: 'warning', text: '处理中' }
    editMessage.value = data.message
    startEditPolling()
  } catch (error) {
    ElMessage.error('创建剪辑任务失败：' + error.message)
  } finally {
    editStarting.value = false
  }
}

const startEditPolling = () => {
  if (editPollInterval) clearInterval(editPollInterval)
  editPollInterval = setInterval(async () => {
    try {
      const response = await fetch(`http://localhost:8081/api/video-edit/task/${editTaskId.value}`)
      const result = await response.json()
      const data = result.data || result
      editProgress.value = data.progress
      editStatus.value = getEditStatusType(data.status)
      editMessage.value = data.message
      if (data.output_url) {
        const baseUrl = 'http://localhost:8081'
        const url = data.output_url.startsWith('/') ? data.output_url : '/' + data.output_url
        editOutputUrl.value = baseUrl + url
      }
      if (data.status === 'completed' || data.status === 'failed') {
        clearInterval(editPollInterval)
        editPollInterval = null
      }
    } catch (error) {
      console.error('轮询失败:', error)
    }
  }, 1000)
}

const getEditStatusType = (status) => {
  const map = {
    'pending': { type: 'info', text: '等待中' },
    'processing': { type: 'warning', text: '处理中' },
    'completed': { type: 'success', text: '已完成' },
    'failed': { type: 'danger', text: '失败' }
  }
  return map[status] || { type: 'info', text: status }
}

const downloadEditResult = () => {
  if (editOutputUrl.value) {
    const a = document.createElement('a')
    a.href = editOutputUrl.value
    a.download = `edited_${project.value?.name || 'video'}.mp4`
    a.click()
  }
}

// 下载输出视频
const downloadOutputVideo = () => {
  if (project.value?.outputVideoUrl) {
    const a = document.createElement('a')
    a.href = project.value.outputVideoUrl
    a.download = `${project.value.name || 'output'}.mp4`
    a.click()
  }
}

// 应用到项目
const applyToProject = async () => {
  if (project.value && editOutputUrl.value) {
    try {
      // 提取纯路径保存到后端（去掉 baseUrl）
      const baseUrl = 'http://localhost:8081'
      let outputPath = editOutputUrl.value
      if (outputPath.startsWith(baseUrl)) {
        outputPath = outputPath.substring(baseUrl.length)
      }
      await projectApi.updateProject(props.projectId, { outputVideoPath: outputPath, status: 5 })
      ElMessage.success('剪辑结果已应用到项目')
      smartEditVisible.value = false
      // 暂停剪辑对话框中的视频
      document.querySelectorAll('.edit-result video, .edit-preview video').forEach(v => { v.pause() })
      await loadProjectDetail()
    } catch (error) {
      ElMessage.error('保存失败：' + (error.message || '未知错误'))
    }
  }
}

// 获取状态标签类型
const getProjectStatusType = (status) => {
  const typeMap = {
    0: 'info', 1: 'primary', 2: 'warning',
    3: 'primary', 4: 'primary', 5: 'success', 6: 'danger'
  }
  return typeMap[status] || 'info'
}

// 格式化函数
const formatDuration = (duration) => {
  if (!duration) return ''
  // 如果是数字且小于 1000，认为是秒数，格式化为 mm:ss
  if (typeof duration === 'number' && duration < 1000) {
    const m = Math.floor(duration / 60)
    const s = Math.floor(duration % 60)
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`
  }
  // 否则使用原来的映射（配置参数）
  const map = { 60: '1分钟', 180: '3分钟', 300: '5分钟', 600: '10分钟' }
  return map[duration] || duration + '秒'
}

// 格式化文件大小
const formatFileSize = (bytes) => {
  if (!bytes) return ''
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  if (bytes < 1024 * 1024 * 1024) return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
  return (bytes / (1024 * 1024 * 1024)).toFixed(2) + ' GB'
}
const formatResolution = (resolution) => {
  const map = { 0: '720p', 1: '1080p', 2: '2K', 3: '4K' }
  return map[resolution] || resolution
}
const formatStyle = (style) => {
  const map = { 0: '科技感', 1: '简约', 2: '活泼', 3: '专业' }
  return map[style] || style
}
const formatBgm = (bgm) => {
  const map = { 0: '电子音乐', 1: '轻快音乐', 2: '激情' }
  return map[bgm] || bgm
}
const formatVoice = (voice) => {
  const map = { 0: '男声', 1: '女声', 2: 'AI合成' }
  return map[voice] || voice
}
const formatSubtitleStyle = (idx) => {
  const map = { 0:'简约白字', 1:'科技青字', 2:'卡通黄字', 3:'电影白字', 4:'霓虹粉字',
                5:'新闻白字', 6:'复古金字', 7:'深夜绿字', 8:'暖橙字幕', 9:'冰蓝字幕',
                10:'黑白硬朗', 11:'少女粉白', 12:'极简透明', 13:'手写草书', 14:'抖音白字', 15:'二次元粉' }
  return map[idx] || '简约白字'
}

// 加载项目详情
const loadProjectDetail = async () => {
  if (!props.projectId) return
  loading.value = true
  try {
    const detail = await projectApi.getProjectDetail(props.projectId)
    project.value = detail

    // 如果正在生成中，显示进度
    if (detail.status === 1) {
      startProgressPoll()
    } else {
      stopProgressPoll()
    }
  } catch (error) {
    ElMessage.error('加载项目详情失败：' + error.message)
  } finally {
    loading.value = false
  }
}

// 获取本地大模型状态
const fetchLocalLLMStatus = async () => {
  try {
    const status = await projectApi.getLocalLLMStatus()
    localLLMStatus.value = status
  } catch (e) {
    localLLMStatus.value = {
      connected: false,
      novamaxUrl: '',
      allModels: [],
      runningModels: [],
      runningCount: 0,
      totalCount: 0,
      error: '获取状态失败: ' + e.message
    }
  }
}

// 监听 modelType 变化，切换到本地模型时获取状态
watch(() => generateConfig.value.modelType, (newVal) => {
  if (newVal === 'local') {
    fetchLocalLLMStatus()
  }
})

const handleEdit = () => { emit('edit', props.projectId) }

// 生成脚本 - 直接在详情页内执行
const generating = ref(false)

const handleGenerate = async () => {
  if (!project.value || generating.value) return
  generating.value = true

  // 更新本地状态为生成中，显示进度动画
  project.value.status = 1
  startProgressPoll()

  try {
    await projectApi.generateScript(
      props.projectId,
      '',
      {
        modelType: generateConfig.value.modelType,
        enableSearch: generateConfig.value.enableSearch
      }
    )
    // 后端已异步处理，生成结果由轮询检测
    // 不再立即 loadProjectDetail，避免覆盖进度状态
  } catch (error) {
    stopProgressPoll()
    generating.value = false
    ElMessage.error('生成失败：' + error.message)
    await loadProjectDetail()
  }
}

const handleClose = () => {
  project.value = null
  emit('update:visible', false)
}

watch(() => props.visible, (val) => {
  if (val && props.projectId) {
    loadProjectDetail()
  }
})

onUnmounted(() => {
  if (editPollInterval) clearInterval(editPollInterval)
  stopProgressPoll()
  // 暂停所有视频播放
  document.querySelectorAll('video').forEach(v => {
    v.pause()
    v.src = ''
  })
})
</script>

<style scoped>
.project-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px;
  color: #909399;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}

.local-llm-status {
  margin-bottom: 16px;
}

.status-info {
  display: flex;
  align-items: center;
  gap: 8px;
}

.generate-progress {
  margin-bottom: 16px;
}

.progress-info {
  margin-top: 12px;
  color: #606266;
  font-size: 14px;
}

.progress-info .detail {
  color: #909399;
  font-size: 12px;
}

.script-content {
  margin-top: 16px;
}

.custom-prompt {
  background: #f5f7fa;
  padding: 12px;
  border-radius: 4px;
  margin-bottom: 16px;
}

.script-section {
  margin-bottom: 16px;
  padding: 12px;
  background: #fafafa;
  border-radius: 4px;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.section-title {
  font-weight: 500;
}

.section-content {
  color: #606266;
  line-height: 1.6;
  margin: 0;
}

.references-section {
  margin-top: 20px;
}

.reference-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.reference-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 6px;
  text-decoration: none;
  color: #303133;
  transition: background-color 0.2s;
}

.reference-item:hover {
  background-color: #f5f7fa;
}

.ref-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.ref-link-icon {
  color: #909399;
  font-size: 14px;
}

.material-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.material-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 4px;
}

.file-name {
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 素材卡片网格 */
.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.material-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 16px;
}

.material-card-item {
  position: relative;
  background: #f5f7fa;
  border-radius: 8px;
  overflow: hidden;
  transition: box-shadow 0.2s;
}
.material-card-item:hover {
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}

.material-thumb {
  position: relative;
  width: 100%;
  aspect-ratio: 16/9;
  background: #000;
  cursor: pointer;
  overflow: hidden;
}
.material-thumb video,
.material-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.thumb-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #e4e7ed;
  color: #909399;
}
.thumb-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.3);
  opacity: 0;
  transition: opacity 0.2s;
  color: #fff;
}
.material-thumb:hover .thumb-overlay {
  opacity: 1;
}

.duration-tag {
  position: absolute;
  bottom: 4px;
  right: 4px;
  background: rgba(0, 0, 0, 0.7);
  color: #fff;
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 3px;
}

.material-info {
  padding: 8px 10px;
}
.material-name {
  display: block;
  font-size: 13px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.material-meta {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}
.meta-item {
  font-size: 11px;
  color: #909399;
}

.material-remove-btn {
  position: absolute;
  top: 6px;
  right: 6px;
  z-index: 2;
  opacity: 0;
  transition: opacity 0.2s;
}
.material-card-item:hover .material-remove-btn {
  opacity: 1;
}

/* 素材选择对话框 */
.select-material-toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  align-items: center;
}

.select-material-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
  max-height: 400px;
  overflow-y: auto;
}

.select-material-item {
  border: 2px solid transparent;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s;
  background: #f5f7fa;
}
.select-material-item:hover {
  border-color: #409eff;
}
.select-material-item.selected {
  border-color: #409eff;
  box-shadow: 0 0 0 1px #409eff;
}

.select-material-thumb {
  position: relative;
  width: 100%;
  aspect-ratio: 16/9;
  background: #000;
  overflow: hidden;
}
.select-material-thumb video,
.select-material-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.selected-check {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 22px;
  height: 22px;
  background: #409eff;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 14px;
}

.select-material-info {
  padding: 6px 8px;
}
.meta-text {
  display: block;
  font-size: 11px;
  color: #909399;
  margin-top: 2px;
}

.select-count {
  margin-right: auto;
  color: #606266;
  font-size: 13px;
}

.output-video {
  width: 100%;
  max-height: 400px;
  background: #000;
  border-radius: 4px;
}

/* 智能剪辑样式 */
.smart-edit-content {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.edit-materials-section .section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.smart-edit-preview {
  margin-top: 16px;
}

.edit-progress {
  margin-top: 16px;
}

.edit-settings-bar {
  display: flex; align-items: center; gap: 8px; padding: 8px 16px;
  margin-top: 12px; background: #f5f7fa; border-radius: 6px; font-size: 12px; color: #606266;
}

.progress-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.progress-title {
  font-weight: 500;
}

.progress-message {
  margin-top: 8px;
  color: #606266;
}

.edit-result {
  margin-top: 16px;
}

.result-actions {
  display: flex;
  gap: 12px;
  margin-top: 16px;
}
</style>
