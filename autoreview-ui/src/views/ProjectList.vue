<template>
  <div class="project-list">
    <!-- 页面标题 -->
    <div class="page-header">
      <div class="header-left">
        <h2>测评项目管理</h2>
        <el-radio-group v-model="viewMode" size="small" @change="handleViewModeChange">
          <el-radio-button label="all">全部</el-radio-button>
          <el-radio-button label="draft">草稿</el-radio-button>
          <el-radio-button label="processing">进行中</el-radio-button>
          <el-radio-button label="completed">已完成</el-radio-button>
        </el-radio-group>
      </div>
      <el-button type="primary" @click="handleCreate">
        <el-icon><Plus /></el-icon>
        新建项目
      </el-button>
    </div>

    <!-- 搜索筛选区 -->
    <el-card class="search-card" shadow="never">
      <el-form :model="searchForm" inline>
        <el-form-item label="关键词">
          <el-input
            v-model="searchForm.keyword"
            placeholder="项目名称/产品名称"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部状态" clearable>
            <el-option
              v-for="(item, index) in statusOptions"
              :key="index"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="产品类型">
          <el-select v-model="searchForm.productType" placeholder="全部类型" clearable>
            <el-option
              v-for="(item, index) in productTypeOptions"
              :key="index"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="测评类型">
          <el-select v-model="searchForm.reviewType" placeholder="全部类型" clearable>
            <el-option
              v-for="(item, index) in reviewTypeOptions"
              :key="index"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 数据表格 -->
    <el-card class="table-card" shadow="never">
      <el-table
        v-loading="loading"
        :data="projectList"
        stripe
        style="width: 100%"
      >
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="项目名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="productName" label="产品名称" min-width="150" show-overflow-tooltip />
        <el-table-column prop="productTypeName" label="产品类型" width="100" />
        <el-table-column prop="reviewTypeName" label="测评类型" width="100" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)" size="small">
              {{ row.statusName }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="160" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleView(row)">查看</el-button>
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button
              v-if="row.status === 0 || row.status === 2 || row.status === 5"
              link
              type="success"
              @click="handleGenerateScript(row)"
            >
              {{ row.status === 5 ? '重新生成' : row.status === 2 ? '重新生成' : '生成脚本' }}
            </el-button>
            <el-button
              v-if="row.status === 2"
              link
              type="warning"
              @click="handleStartEdit(row)"
            >
              开始剪辑
            </el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <!-- 新建/编辑对话框 -->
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import projectApi from '@/api/project'
import ProjectForm from './ProjectForm.vue'
import ProjectDetail from './ProjectDetail.vue'
import GenerateScriptDialog from '@/components/GenerateScriptDialog.vue'

const route = useRoute()
const router = useRouter()

// 视图模式
const viewMode = ref('all')

// 搜索表单
const searchForm = reactive({
  keyword: '',
  status: null,
  productType: null,
  reviewType: null
})

// 选项数据
const statusOptions = ref([])
const productTypeOptions = ref([])
const reviewTypeOptions = ref([])

// 表格数据
const loading = ref(false)
const projectList = ref([])
const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
})

// 对话框控制
const formVisible = ref(false)
const editingId = ref(null)
const detailVisible = ref(false)
const viewingId = ref(null)

// 生成脚本对话框
const scriptDialogVisible = ref(false)
const currentProject = ref(null)
const scriptInitialConfig = ref(null)

// 生成脚本
const handleGenerateScript = (row, config = null) => {
  currentProject.value = row
  scriptInitialConfig.value = config
  scriptDialogVisible.value = true
}

// 生成脚本成功回调
const handleScriptSuccess = () => {
  loadProjectList()
}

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

// 加载选项数据
const loadOptions = async () => {
  try {
    const [statusRes, productRes, reviewRes] = await Promise.all([
      projectApi.getStatusOptions(),
      projectApi.getProductTypeOptions(),
      projectApi.getReviewTypeOptions()
    ])
    statusOptions.value = statusRes
    productTypeOptions.value = productRes
    reviewTypeOptions.value = reviewRes
  } catch (error) {
    ElMessage.error('加载选项失败：' + error.message)
  }
}

// 加载项目列表
const loadProjectList = async () => {
  loading.value = true
  try {
    const params = {
      ...searchForm,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    const res = await projectApi.getProjectList(params)
    projectList.value = res.list
    pagination.total = res.total
  } catch (error) {
    ElMessage.error('加载项目列表失败：' + error.message)
  } finally {
    loading.value = false
  }
}

// 搜索
const handleSearch = () => {
  pagination.pageNum = 1
  loadProjectList()
}

// 重置
const handleReset = () => {
  searchForm.keyword = ''
  searchForm.status = null
  searchForm.productType = null
  searchForm.reviewType = null
  pagination.pageNum = 1
  loadProjectList()
}

// 分页
const handleSizeChange = (size) => {
  pagination.pageSize = size
  loadProjectList()
}

const handlePageChange = (page) => {
  pagination.pageNum = page
  loadProjectList()
}

// 新建项目
const handleCreate = () => {
  editingId.value = null
  formVisible.value = true
}

// 编辑项目
const handleEdit = (row) => {
  editingId.value = row.id
  formVisible.value = true
}

// 查看详情
const handleView = (row) => {
  viewingId.value = row.id
  detailVisible.value = true
}

// 从详情页编辑
const handleEditFromDetail = (id) => {
  detailVisible.value = false
  editingId.value = id
  formVisible.value = true
}

// 删除项目
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除项目 "${row.name}" 吗？此操作不可恢复。`,
      '确认删除',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
    await projectApi.deleteProject(row.id)
    ElMessage.success('删除成功')
    loadProjectList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败：' + error.message)
    }
  }
}

// 开始剪辑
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
    loadProjectList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败：' + error.message)
    }
  }
}

// 从详情页开始剪辑
const handleStartEditFromDetail = (id) => {
  const project = projectList.value.find(p => p.id === id)
  if (project) {
    handleStartEdit(project)
  }
}

// 表单提交成功
const handleFormSuccess = () => {
  loadProjectList()
}

// 处理视图模式切换
const handleViewModeChange = (mode) => {
  switch (mode) {
    case 'draft':
      searchForm.status = 0
      break
    case 'processing':
      searchForm.status = ''
      break
    case 'completed':
      searchForm.status = 5
      break
    default:
      searchForm.status = null
  }
  pagination.pageNum = 1
  loadProjectList()
}

// 监听路由参数
watch(() => route.query.status, (val) => {
  if (val === '0' || val === 0) {
    viewMode.value = 'draft'
    searchForm.status = 0
  } else if (val === '5' || val === 5) {
    viewMode.value = 'completed'
    searchForm.status = 5
  } else if (val === '') {
    viewMode.value = 'processing'
    searchForm.status = ''
  } else {
    viewMode.value = 'all'
    searchForm.status = null
  }
  loadProjectList()
}, { immediate: true })

// 初始化
onMounted(() => {
  loadOptions()
})
</script>

<style scoped>
.project-list {
  padding: 20px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.page-header h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 500;
}

.search-card {
  margin-bottom: 20px;
}

.table-card {
  margin-bottom: 20px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}

/* 生成进度样式 */
.generate-progress {
  padding: 10px 0;
}

.progress-steps {
  display: flex;
  justify-content: space-between;
  margin: 24px 0 16px;
  padding: 0 10px;
}

.progress-step {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: #c0c4cc;
  transition: all 0.3s;
}

.progress-step.active {
  color: #409eff;
}

.progress-step.done {
  color: #67c23a;
}

.progress-step .el-icon {
  font-size: 22px;
}

.progress-step .step-number {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #e4e7ed;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
}

.progress-step.active .step-number {
  background: #409eff;
  color: #fff;
}

.progress-step.done .step-number {
  background: #67c23a;
  color: #fff;
}

.progress-step .step-text {
  text-align: center;
  max-width: 70px;
}

.progress-info {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin: 16px 0;
  font-size: 14px;
  color: #606266;
}

.progress-tips {
  margin-top: 16px;
}

.progress-tips p {
  margin: 4px 0;
  font-size: 12px;
  color: #909399;
}
</style>
