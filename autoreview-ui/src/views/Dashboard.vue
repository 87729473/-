<template>
  <div class="dashboard">
    <el-row :gutter="20">
      <el-col :span="6">
        <el-card class="stat-card" @click="goToProjects">
          <div class="stat-icon blue">
            <el-icon><VideoCamera /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.total }}</div>
            <div class="stat-label">测评项目</div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="6">
        <el-card class="stat-card" @click="goToProjects({ status: 5 })">
          <div class="stat-icon green">
            <el-icon><Check /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.completed }}</div>
            <div class="stat-label">已完成</div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="6">
        <el-card class="stat-card" @click="goToProjects({ status: 'processing' })">
          <div class="stat-icon orange">
            <el-icon><Loading /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.processing }}</div>
            <div class="stat-label">进行中</div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="6">
        <el-card class="stat-card" @click="goToDrafts">
          <div class="stat-icon purple">
            <el-icon><Box /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.draft }}</div>
            <div class="stat-label">草稿</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="mt-20">
      <el-col :span="16">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>最近项目</span>
              <el-button type="primary" size="small" @click="handleCreateProject">
                <el-icon><Plus /></el-icon>
                新建项目
              </el-button>
            </div>
          </template>
          <el-table :data="recentProjects" style="width: 100%" v-loading="loading">
            <el-table-column prop="name" label="项目名称" show-overflow-tooltip />
            <el-table-column prop="productName" label="产品" width="150" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="getStatusType(row.status)" size="small">
                  {{ row.statusName }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="updatedAt" label="更新时间" width="160" />
            <el-table-column label="操作" width="180" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="handleViewProject(row)">查看</el-button>
                <el-button
                  v-if="row.status === 0 || row.status === 2"
                  link
                  type="success"
                  @click="handleGenerateScript(row)"
                >
                  {{ row.status === 2 ? '重新生成' : '生成脚本' }}
                </el-button>
                <el-button
                  v-if="row.status === 2"
                  link
                  type="warning"
                  @click="handleStartEdit(row)"
                >
                  剪辑
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="view-all">
            <el-button link type="primary" @click="goToProjects">
              查看全部项目 <el-icon><ArrowRight /></el-icon>
            </el-button>
          </div>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card>
          <template #header>
            <span>快速操作</span>
          </template>
          <div class="quick-actions">
            <el-button type="primary" plain class="action-btn" @click="handleCreateProject">
              <el-icon><Plus /></el-icon>
              创建测评项目
            </el-button>
            <el-button type="success" plain class="action-btn" @click="handleQuickGenerate">
              <el-icon><MagicStick /></el-icon>
              快速生成脚本
            </el-button>
            <el-button type="warning" plain class="action-btn" @click="handleQuickEdit">
              <el-icon><VideoCamera /></el-icon>
              开始视频剪辑
            </el-button>
            <el-button type="info" plain class="action-btn" @click="goToProjects">
              <el-icon><List /></el-icon>
              查看项目列表
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 创建/编辑项目对话框 -->
    <ProjectForm
      v-model:visible="formVisible"
      :project-id="editingId"
      @success="handleFormSuccess"
    />

    <!-- 项目详情抽屉 -->
    <ProjectDetail
      v-model:visible="detailVisible"
      :project-id="viewingId"
      @edit="handleEditFromDetail"
      @edit-video="handleStartEditFromDetail"
    />

    <!-- 生成脚本对话框 -->
    <GenerateScriptDialog
      v-model="scriptDialogVisible"
      :project="currentProject"
      :initial-config="scriptInitialConfig"
      @success="handleScriptSuccess"
    />

    <!-- 开始剪辑对话框 -->
    <el-dialog
      v-model="editDialogVisible"
      title="开始视频剪辑"
      width="500px"
    >
      <el-form :model="editForm" label-width="100px">
        <el-form-item label="项目">
          <el-select v-model="editForm.projectId" placeholder="选择项目" style="width: 100%">
            <el-option
              v-for="(item, index) in readyProjects"
              :key="index"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="自动剪辑">
          <el-switch v-model="editForm.autoEdit" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="editLoading" @click="confirmStartEdit">
          开始剪辑
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  VideoCamera, Check, Loading, Box, Plus, MagicStick, ArrowRight, List
} from '@element-plus/icons-vue'
import projectApi from '@/api/project'
import ProjectForm from './ProjectForm.vue'
import ProjectDetail from './ProjectDetail.vue'
import GenerateScriptDialog from '@/components/GenerateScriptDialog.vue'

const router = useRouter()

// 统计数据
const stats = reactive({
  total: 0,
  completed: 0,
  processing: 0,
  draft: 0
})

// 项目列表
const loading = ref(false)
const allProjects = ref([])
const recentProjects = computed(() => allProjects.value.slice(0, 5))

// 草稿项目（用于生成脚本）
const draftProjects = computed(() =>
  allProjects.value.filter(p => p.status === 0 || p.status === 2)
)

// 就绪项目（用于剪辑）
const readyProjects = computed(() =>
  allProjects.value.filter(p => p.status === 2)
)

// 对话框控制
const formVisible = ref(false)
const editingId = ref(null)
const detailVisible = ref(false)
const viewingId = ref(null)

// 生成脚本对话框
const scriptDialogVisible = ref(false)
const currentProject = ref(null)
const scriptInitialConfig = ref(null)

// 快速生成脚本
const handleQuickGenerate = () => {
  if (draftProjects.value.length === 0) {
    ElMessage.warning('没有可生成脚本的项目，请先创建项目')
    return
  }
  currentProject.value = draftProjects.value[0] || null
  scriptInitialConfig.value = null
  scriptDialogVisible.value = true
}

// 生成脚本成功回调
const handleScriptSuccess = () => {
  loadStats()
}

// 生成脚本（从表格）
const handleGenerateScript = (row) => {
  currentProject.value = row
  scriptInitialConfig.value = null
  scriptDialogVisible.value = true
}

// 剪辑对话框
const editDialogVisible = ref(false)
const editLoading = ref(false)
const editForm = reactive({
  projectId: null,
  autoEdit: true
})

// 获取状态标签类型
const getStatusType = (status) => {
  const typeMap = {
    0: 'info',
    1: 'primary',
    2: 'warning',
    3: 'primary',
    4: 'primary',
    5: 'success',
    6: 'danger'
  }
  return typeMap[status] || 'info'
}

// 加载统计数据
const loadStats = async () => {
  try {
    const res = await projectApi.getProjectList({ pageSize: 1000 })
    allProjects.value = res.list
    stats.total = res.total
    stats.completed = res.list.filter(p => p.status === 5).length
    stats.processing = res.list.filter(p => p.status >= 1 && p.status <= 4).length
    stats.draft = res.list.filter(p => p.status === 0).length
  } catch (error) {
    console.error('加载统计数据失败:', error)
  }
}

// 跳转到项目列表
const goToProjects = (query = {}) => {
  const queryParams = {}
  if (query.status === 'processing') {
    // 进行中状态包含 1-4
    queryParams.status = ''
  } else if (query.status !== undefined) {
    queryParams.status = query.status
  }
  router.push({ path: '/projects', query: queryParams })
}

// 跳转到草稿项目
const goToDrafts = () => {
  router.push('/drafts')
}

// 创建项目
const handleCreateProject = () => {
  editingId.value = null
  formVisible.value = true
}

// 查看项目
const handleViewProject = (row) => {
  viewingId.value = row.id
  detailVisible.value = true
}

// 编辑项目
const handleEditFromDetail = (id) => {
  detailVisible.value = false
  editingId.value = id
  formVisible.value = true
}

// 快速开始剪辑
const handleQuickEdit = () => {
  if (readyProjects.value.length === 0) {
    ElMessage.warning('没有就绪的项目可剪辑，请先生成脚本')
    return
  }
  editForm.projectId = readyProjects.value[0]?.id || null
  editForm.autoEdit = true
  editDialogVisible.value = true
}

// 确认开始剪辑
const confirmStartEdit = async () => {
  if (!editForm.projectId) {
    ElMessage.warning('请选择项目')
    return
  }
  editLoading.value = true
  try {
    await projectApi.startEditing(editForm.projectId, editForm.autoEdit)
    ElMessage.success('已开始剪辑')
    editDialogVisible.value = false
    loadStats()
  } catch (error) {
    ElMessage.error('操作失败：' + error.message)
  } finally {
    editLoading.value = false
  }
}

// 开始剪辑（从表格）
const handleStartEdit = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定要开始剪辑 "${row.name}" 吗？`,
      '确认开始',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'info'
      }
    )
    await projectApi.startEditing(row.id, true)
    ElMessage.success('已开始剪辑')
    loadStats()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败：' + error.message)
    }
  }
}

// 从详情页开始剪辑
const handleStartEditFromDetail = (id) => {
  detailVisible.value = false
  editForm.projectId = id
  editForm.autoEdit = true
  editDialogVisible.value = true
}

// 表单提交成功
const handleFormSuccess = () => {
  loadStats()
}

// 初始化
onMounted(() => {
  loadStats()
})
</script>

<style scoped>
.dashboard {
  padding-bottom: 24px;
}

.stat-card {
  display: flex;
  align-items: center;
  padding: 20px;
  cursor: pointer;
  transition: all 0.3s;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

.stat-icon {
  width: 60px;
  height: 60px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
  color: #fff;
  margin-right: 16px;
}

.stat-icon.blue { background: linear-gradient(135deg, #1890ff, #36cfc9); }
.stat-icon.green { background: linear-gradient(135deg, #52c41a, #95de64); }
.stat-icon.orange { background: linear-gradient(135deg, #fa8c16, #ffc53d); }
.stat-icon.purple { background: linear-gradient(135deg, #722ed1, #b37feb); }

.stat-info {
  flex: 1;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: #333;
  line-height: 1;
}

.stat-label {
  font-size: 14px;
  color: #999;
  margin-top: 8px;
}

.mt-20 {
  margin-top: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.view-all {
  display: flex;
  justify-content: center;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}

.quick-actions {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.action-btn {
  width: 100%;
  justify-content: flex-start;
  padding: 12px 16px;
  height: auto;
}

.action-btn .el-icon {
  margin-right: 8px;
  font-size: 18px;
}
</style>
