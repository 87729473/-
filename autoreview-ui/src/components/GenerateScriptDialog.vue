<template>
  <el-dialog
    v-model="visible"
    title="生成测评脚本"
    width="550px"
    :close-on-click-modal="!loading"
    :close-on-press-escape="!loading"
    :show-close="!loading"
    @closed="handleClosed"
  >
    <!-- 配置区域 -->
    <div v-if="!loading">
      <el-form :model="form" label-width="100px">
        <el-form-item label="项目">
          <span>{{ project?.name }}</span>
        </el-form-item>
        <el-form-item label="大模型">
          <el-radio-group v-model="form.modelType">
            <el-radio-button label="cloud">云端大模型</el-radio-button>
            <el-radio-button label="local">本地大模型</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联网搜索">
          <el-switch
            v-model="form.enableSearch"
            active-text="开启"
            inactive-text="关闭"
          />
        </el-form-item>
        <el-form-item label="自定义提示">
          <el-input
            v-model="form.customPrompt"
            type="textarea"
            :rows="3"
            placeholder="输入自定义提示词，指导AI生成脚本的方向（可选）"
          />
        </el-form-item>
      </el-form>
    </div>

    <!-- 进度展示区域 -->
    <div v-else class="generate-progress">
      <el-progress
        :percentage="progress"
        :stroke-width="18"
        :text-inside="true"
        striped
        striped-flow
        :status="progress === 100 ? 'success' : ''"
      />
      <div class="progress-steps">
        <div
          v-for="(step, index) in steps"
          :key="index"
          class="progress-step"
          :class="{ active: currentStep >= index, done: currentStep > index }"
        >
          <el-icon v-if="currentStep > index"><Check /></el-icon>
          <el-icon v-else-if="currentStep === index" class="is-loading"><Loading /></el-icon>
          <span v-else class="step-number">{{ index + 1 }}</span>
          <span class="step-text">{{ step }}</span>
        </div>
      </div>
      <div class="progress-info">
        <el-icon class="is-loading" style="color: #409eff;"><Loading /></el-icon>
        <span>{{ message }}</span>
      </div>
      <div class="progress-tips">
        <el-alert
          title="提示"
          type="info"
          :closable="false"
        >
          <template #default>
            <p>• AI 正在根据项目配置生成定制化脚本</p>
            <p>• 预计需要 1-3 分钟，请耐心等待</p>
            <p v-if="form.enableSearch">• 联网搜索已开启，正在获取最新产品信息</p>
          </template>
        </el-alert>
      </div>
    </div>

    <template #footer>
      <el-button v-if="!loading" @click="visible = false">取消</el-button>
      <el-button
        v-if="loading"
        type="danger"
        @click="handleCancel"
      >
        终止生成
      </el-button>
      <el-button
        type="primary"
        :loading="loading"
        @click="handleConfirm"
        :disabled="loading"
      >
        {{ loading ? '生成中...' : '开始生成' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, Loading } from '@element-plus/icons-vue'
import projectApi from '@/api/project'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  project: {
    type: Object,
    default: null
  },
  // 外部传入的初始配置（从 ProjectDetail 的生成配置区传递）
  initialConfig: {
    type: Object,
    default: null
  }
})

const emit = defineEmits(['update:modelValue', 'success'])

const visible = ref(false)
const loading = ref(false)

const form = reactive({
  customPrompt: '',
  modelType: 'cloud',
  enableSearch: false
})

// 进度相关
const progress = ref(0)
const currentStep = ref(0)
const message = ref('')
const steps = [
  '解析项目信息',
  '构建提示词',
  'AI 生成脚本',
  '生成分镜数据',
  '保存结果'
]
let progressTimer = null

// 同步 visible
watch(() => props.modelValue, (val) => {
  visible.value = val
})
watch(visible, (val) => {
  emit('update:modelValue', val)
})

// 打开弹窗时初始化
watch(visible, (val) => {
  if (val) {
    form.customPrompt = ''
    form.modelType = props.initialConfig?.modelType || 'cloud'
    form.enableSearch = props.initialConfig?.enableSearch || false
    progress.value = 0
    currentStep.value = 0
    message.value = ''
  }
})

// 确认生成
const handleConfirm = async () => {
  if (!props.project) return

  loading.value = true
  progress.value = 0
  currentStep.value = 0
  message.value = '正在准备...'

  // 启动进度模拟
  const stepMessages = [
    { progress: 5, message: '正在解析项目信息...' },
    { progress: 15, message: '正在构建提示词...' },
    { progress: 25, message: '正在调用 AI 生成脚本...' },
    { progress: 38, message: 'AI 正在撰写测评内容...' },
    { progress: 50, message: 'AI 正在优化脚本结构...' },
    { progress: 62, message: '正在生成分镜数据...' },
    { progress: 72, message: '正在保存结果...' },
    { progress: 80, message: '正在等待 AI 响应...' },
    { progress: 87, message: 'AI 仍在处理中...' },
    { progress: 92, message: '即将完成...' },
    { progress: 95, message: '最后确认中...' },
  ]

  let stepIndex = 0
  let tickCount = 0
  progressTimer = setInterval(() => {
    if (stepIndex < stepMessages.length) {
      progress.value = stepMessages[stepIndex].progress
      message.value = stepMessages[stepIndex].message
      currentStep.value = Math.min(Math.floor(stepIndex / 3), 4)
      stepIndex++
    } else {
      tickCount++
      const waitMessages = ['即将完成...', '正在收尾处理...', 'AI 正在生成最终内容...', '请再稍等片刻...', '正在等待 AI 完成...']
      message.value = waitMessages[tickCount % waitMessages.length]
    }
  }, 5000)

  try {
    await projectApi.generateScript(
      props.project.id,
      form.customPrompt,
      {
        modelType: form.modelType,
        enableSearch: form.enableSearch
      }
    )

    // 完成
    clearInterval(progressTimer)
    progressTimer = null
    progress.value = 100
    currentStep.value = 4
    message.value = '生成完成！'

    setTimeout(() => {
      ElMessage.success('脚本生成成功！')
      visible.value = false
      emit('success')
    }, 500)
  } catch (error) {
    clearInterval(progressTimer)
    progressTimer = null
    progress.value = 0
    currentStep.value = 0
    message.value = ''
    ElMessage.error('生成失败：' + error.message)
  } finally {
    loading.value = false
    if (progressTimer) {
      clearInterval(progressTimer)
      progressTimer = null
    }
  }
}

// 终止生成
const handleCancel = async () => {
  try {
    await ElMessageBox.confirm(
      '确定要终止生成吗？当前进度将丢失。',
      '确认终止',
      {
        confirmButtonText: '确定终止',
        cancelButtonText: '继续生成',
        type: 'warning'
      }
    )

    // 清除进度定时器
    if (progressTimer) {
      clearInterval(progressTimer)
      progressTimer = null
    }

    // 重置状态
    loading.value = false
    progress.value = 0
    currentStep.value = 0
    message.value = ''

    // 重置项目状态为失败
    if (props.project) {
      try {
        await projectApi.updateProject(props.project.id, { status: 5 })
      } catch (e) {
        console.error('重置项目状态失败:', e)
      }
    }

    visible.value = false
    ElMessage.warning('已终止生成')
    emit('success')
  } catch (error) {
    // 用户选择继续生成，不做任何操作
  }
}

// 弹窗关闭后清理
const handleClosed = () => {
  if (progressTimer) {
    clearInterval(progressTimer)
    progressTimer = null
  }
  loading.value = false
  progress.value = 0
  currentStep.value = 0
  message.value = ''
}
</script>

<style scoped>
.generate-progress {
  padding: 10px 0;
}

.progress-steps {
  display: flex;
  justify-content: space-between;
  margin: 20px 0;
  padding: 0 10px;
}

.progress-step {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  opacity: 0.4;
  transition: all 0.3s;
}

.progress-step.active {
  opacity: 1;
}

.progress-step.done {
  opacity: 0.8;
}

.progress-step .el-icon {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  background: #e4e7ed;
  color: #909399;
}

.progress-step.active .el-icon {
  background: #409eff;
  color: #fff;
}

.progress-step.done .el-icon {
  background: #67c23a;
  color: #fff;
}

.step-number {
  font-size: 12px;
  font-weight: 500;
}

.step-text {
  font-size: 12px;
  color: #606266;
  white-space: nowrap;
}

.progress-info {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0;
  color: #409eff;
  font-size: 14px;
}

.progress-tips {
  margin-top: 12px;
}

.progress-tips p {
  margin: 4px 0;
  font-size: 13px;
  color: #606266;
}
</style>
