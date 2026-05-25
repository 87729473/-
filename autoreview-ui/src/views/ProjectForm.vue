<template>
  <el-dialog
    :model-value="visible"
    :title="isEdit ? '编辑项目' : '新建项目'"
    width="700px"
    :close-on-click-modal="false"
    @update:model-value="$emit('update:visible', $event)"
    @close="handleClose"
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-width="100px"
      class="project-form"
    >
      <!-- 基本信息 -->
      <el-divider content-position="left">基本信息</el-divider>

      <el-form-item label="项目名称" prop="name">
        <el-input v-model="form.name" placeholder="请输入项目名称" maxlength="50" show-word-limit />
      </el-form-item>

      <el-form-item label="产品名称" prop="productName">
        <el-input v-model="form.productName" placeholder="请输入产品名称" maxlength="50" show-word-limit />
      </el-form-item>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="产品类型" prop="productType">
            <el-select v-model="form.productType" placeholder="请选择" style="width: 100%">
              <el-option
                v-for="(item, index) in productTypeOptions"
                :key="index"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="测评类型" prop="reviewType">
            <el-select v-model="form.reviewType" placeholder="请选择" style="width: 100%">
              <el-option
                v-for="(item, index) in reviewTypeOptions"
                :key="index"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item label="项目描述" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          placeholder="请输入项目描述，帮助AI更好地理解测评需求"
          maxlength="500"
          show-word-limit
        />
      </el-form-item>

      <!-- 素材文件 -->
      <el-divider content-position="left">素材文件</el-divider>

      <el-form-item label="上传素材">
        <el-upload
          action="/api/asset/upload"
          :on-success="handleUploadSuccess"
          :on-remove="handleFileRemove"
          :on-error="handleUploadError"
          :file-list="fileList"
          name="file"
          multiple
          drag
          class="upload-area"
        >
          <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
          <div class="el-upload__text">
            拖拽文件到此处或 <em>点击上传</em>
          </div>
          <template #tip>
            <div class="el-upload__tip">
              支持视频、图片等素材文件，用于生成测评视频
            </div>
          </template>
        </el-upload>
      </el-form-item>

      <!-- 视频配置 -->
      <el-divider content-position="left">视频配置</el-divider>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="视频时长">
            <el-select v-model="form.configParams.duration" placeholder="请选择" style="width: 100%">
              <el-option label="1分钟" :value="60" />
              <el-option label="3分钟" :value="180" />
              <el-option label="5分钟" :value="300" />
              <el-option label="10分钟" :value="600" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="分辨率">
            <el-select v-model="form.configParams.resolution" placeholder="请选择" style="width: 100%">
              <el-option label="720p" :value="0" />
              <el-option label="1080p" :value="1" />
              <el-option label="2K" :value="2" />
              <el-option label="4K" :value="3" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="视频风格">
            <el-select v-model="form.configParams.style" placeholder="请选择" style="width: 100%">
              <el-option label="科技感" :value="0" />
              <el-option label="简约" :value="1" />
              <el-option label="活泼" :value="2" />
              <el-option label="专业" :value="3" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="背景音乐">
            <el-select v-model="form.configParams.bgmType" placeholder="请选择" style="width: 100%">
              <el-option label="电子音乐" :value="0" />
              <el-option label="轻音乐" :value="1" />
              <el-option label="无背景音乐" :value="2" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="自动配音">
            <el-switch v-model="form.configParams.autoVoice" />
          </el-form-item>
        </el-col>
        <el-col :span="12" v-if="form.configParams.autoVoice">
          <el-form-item label="配音音色">
            <el-select v-model="form.configParams.voiceCode" filterable placeholder="选择音色" style="width: 100%">
              <el-option v-for="v in vsVoices" :key="v.code" :label="v.name + ' (' + (v.gender||'') + ')'" :value="v.code">
                <span>{{ v.name }}</span>
                <el-tag size="small" style="float:right" :type="v.gender==='女'?'danger':'primary'">{{ v.gender }}</el-tag>
              </el-option>
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="字幕样式">
            <el-select v-model="form.configParams.subtitleStyle" placeholder="选择样式" style="width: 100%">
              <el-option v-for="s in vsStyles" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="字幕字体">
            <el-select v-model="form.configParams.subtitleFont" filterable placeholder="选择字体" style="width: 100%">
              <el-option v-for="f in vsFonts" :key="f.id" :label="f.name" :value="f.family" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 配音字幕来源提示 -->
      <div class="vs-source-hint">
        <span>🎤 配音字幕配置来自</span>
        <el-link type="primary" @click="$router.push('/voice-subtitle')" :underline="false">
          配音字幕管理
        </el-link>
      </div>
    </el-form>

    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">
        {{ isEdit ? '保存' : '创建' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, watch, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import projectApi from '@/api/project'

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

const emit = defineEmits(['update:visible', 'success'])

// 表单引用
const formRef = ref(null)

// 是否编辑模式
const isEdit = computed(() => !!props.projectId)

// 提交状态
const submitting = ref(false)

// 文件列表
const fileList = ref([])

// 从 localStorage 恢复上次的素材
const STORAGE_KEY = 'project_form_last_materials'

const saveMaterialsToLocal = (files) => {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(files))
  } catch (e) {
    console.warn('保存素材记录失败:', e)
  }
}

const loadMaterialsFromLocal = () => {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved) {
      return JSON.parse(saved)
    }
  } catch (e) {
    console.warn('读取素材记录失败:', e)
  }
  return []
}

// 选项数据
const productTypeOptions = ref([])
const reviewTypeOptions = ref([])

// 表单数据
const form = reactive({
  name: '',
  productName: '',
  productType: null,
  reviewType: null,
  description: '',
  materialFiles: [],
  configParams: {
    duration: 300,
    resolution: 1,
    style: 0,
    bgmType: 0,
    autoVoice: true,
    voiceType: 1,
    voiceCode: '',
    subtitleStyle: 0,
    subtitleFont: ''
  }
})

// 配音字幕管理数据
const vsVoices = ref([])
const vsStyles = ref([])
const vsFonts = ref([])

const VS_API = 'http://localhost:8081/api/voice-subtitle'

const loadVsData = async () => {
  try {
    const [settingsRes, voicesRes, stylesRes, fontsRes] = await Promise.all([
      fetch(VS_API + '/current-settings').then(r => r.json()),
      fetch(VS_API + '/voices').then(r => r.json()),
      fetch(VS_API + '/subtitle-styles').then(r => r.json()),
      fetch(VS_API + '/subtitle-fonts').then(r => r.json())
    ])

    if (settingsRes.code === 200 && settingsRes.data) {
      const s = settingsRes.data
      if (!form.configParams.voiceCode || form.configParams.voiceCode === '') {
        form.configParams.voiceCode = s.voice_code || ''
      }
      if (!form.configParams.subtitleFont || form.configParams.subtitleFont === '') {
        form.configParams.subtitleFont = s.subtitle_font || 'Microsoft YaHei'
      }
    }
    if (voicesRes.code === 200) vsVoices.value = voicesRes.data
    if (stylesRes.code === 200) vsStyles.value = stylesRes.data
    if (fontsRes.code === 200) vsFonts.value = fontsRes.data
  } catch (e) { console.log('加载配音字幕数据失败', e) }
}

// 表单校验规则
const rules = {
  name: [
    { required: true, message: '请输入项目名称', trigger: 'blur' },
    { min: 2, max: 50, message: '长度在 2 到 50 个字符', trigger: 'blur' }
  ],
  productName: [
    { required: true, message: '请输入产品名称', trigger: 'blur' },
    { min: 1, max: 50, message: '长度在 1 到 50 个字符', trigger: 'blur' }
  ],
  productType: [
    { required: true, message: '请选择产品类型', trigger: 'change' }
  ],
  reviewType: [
    { required: true, message: '请选择测评类型', trigger: 'change' }
  ]
}

// 加载选项
const loadOptions = async () => {
  try {
    const [productRes, reviewRes] = await Promise.all([
      projectApi.getProductTypeOptions(),
      projectApi.getReviewTypeOptions()
    ])
    productTypeOptions.value = productRes
    reviewTypeOptions.value = reviewRes
  } catch (error) {
    console.error('加载选项失败:', error)
  }
}

// 加载项目详情
const loadProjectDetail = async () => {
  if (!props.projectId) return

  try {
    const detail = await projectApi.getProjectDetail(props.projectId)
    form.name = detail.name
    form.productName = detail.productName
    form.productType = detail.productType
    form.reviewType = detail.reviewType
    form.description = detail.description || ''
    form.materialFiles = detail.materialFiles || []

    if (detail.configParams) {
      Object.assign(form.configParams, detail.configParams)
    }

    // 设置文件列表
    fileList.value = (detail.materialFiles || []).map((file, index) => ({
      name: file,
      url: file,
      uid: -index
    }))
  } catch (error) {
    ElMessage.error('加载项目详情失败：' + error.message)
  }
}

// 文件上传相关
const handleUploadSuccess = (response, file, files) => {
  // response 是后端返回的数据，包含 file_name（原始文件名）
  const originalName = response?.file_name || response?.fileName || file.name
  form.materialFiles.push(originalName)
  saveMaterialsToLocal(form.materialFiles)
  ElMessage.success(`${originalName} 上传成功`)
}

const handleUploadError = (error, file) => {
  ElMessage.error(`${file.name} 上传失败`)
}

const handleFileRemove = (file, files) => {
  // 从 materialFiles 中移除
  const name = file.name || file.response?.file_name || file.response?.fileName
  if (name) {
    form.materialFiles = form.materialFiles.filter(f => f !== name)
  } else {
    form.materialFiles = files.map(f => f.name || f.response?.file_name || f.response?.fileName)
  }
  saveMaterialsToLocal(form.materialFiles)
}

// 提交表单
const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const data = {
      name: form.name,
      productName: form.productName,
      productType: form.productType,
      reviewType: form.reviewType,
      description: form.description,
      materialFiles: form.materialFiles,
      configParams: {
        ...form.configParams,
        // 确保 voiceCode 和 subtitleFont 被持久化
        voiceCode: form.configParams.voiceCode || '',
        subtitleFont: form.configParams.subtitleFont || ''
      }
    }

    if (isEdit.value) {
      await projectApi.updateProject(props.projectId, data)
      ElMessage.success('保存成功')
    } else {
      await projectApi.createProject(data)
      ElMessage.success('创建成功')
    }

    // 保存素材记录到 localStorage
    saveMaterialsToLocal(form.materialFiles)

    emit('success')
    handleClose()
  } catch (error) {
    ElMessage.error(isEdit.value ? '保存失败：' : '创建失败：' + error.message)
  } finally {
    submitting.value = false
  }
}

// 关闭对话框
const handleClose = () => {
  formRef.value?.resetFields()
  // 不清空素材列表，保留上次上传的记录
  emit('update:visible', false)
}

// 监听visible变化
watch(() => props.visible, (val) => {
  if (val) {
    loadOptions()
    loadVsData()  // 加载配音字幕管理数据
    if (props.projectId) {
      loadProjectDetail()
    } else {
      // 重置表单（基本信息），但保留上次的素材
      form.name = ''
      form.productName = ''
      form.productType = null
      form.reviewType = null
      form.description = ''
      form.configParams = {
        duration: 300,
        resolution: 1,
        style: 0,
        bgmType: 0,
        autoVoice: true,
        voiceType: 1,
        voiceCode: '',
        subtitleStyle: 0,
        subtitleFont: ''
      }
      // 恢复上次的素材记录
      const lastMaterials = loadMaterialsFromLocal()
      form.materialFiles = lastMaterials
      fileList.value = lastMaterials.map((file, index) => ({
        name: file,
        url: file,
        uid: -index
      }))
    }
  }
})
</script>

<style scoped>
.project-form {
  max-height: 60vh;
  overflow-y: auto;
  padding-right: 10px;
}

.upload-area {
  width: 100%;
}

.vs-source-hint {
  display: flex; align-items: center; gap: 6px; padding: 6px 12px;
  margin-top: 8px; background: #f0f7ff; border-radius: 4px; font-size: 12px; color: #606266;
}

:deep(.el-upload-dragger) {
  width: 100%;
}
</style>
