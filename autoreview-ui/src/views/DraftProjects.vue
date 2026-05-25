<template>
  <div class="draft-projects">
    <!-- 页面标题 -->
    <div class="page-header">
      <div class="header-left">
        <el-button link @click="goBack">
          <el-icon><ArrowLeft /></el-icon>
          返回
        </el-button>
        <h2>草稿项目</h2>
      </div>
      <el-button type="primary" @click="handleCreate">
        <el-icon><Plus /></el-icon>
        新建项目
      </el-button>
    </div>

    <!-- 草稿项目列表 -->
    <el-card shadow="never">
      <el-empty v-if="!loading && draftList.length === 0" description="暂无草稿项目">
        <el-button type="primary" @click="handleCreate">创建新项目</el-button>
      </el-empty>

      <div v-else class="draft-grid">
        <el-card
          v-for="(item, index) in draftList"
          :key="index"
          class="draft-item"
          shadow="hover"
          @click="handleView(item)"
        >
          <div class="draft-header">
            <div class="draft-icon">
              <el-icon><Document /></el-icon>
            </div>
            <div class="draft-actions">
              <el-dropdown @command="(cmd) => handleCommand(cmd, item)" @click.stop>
                <el-button link>
                  <el-icon><MoreFilled /></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="edit">
                      <el-icon><Edit /></el-icon> 编辑
                    </el-dropdown-item>
                    <el-dropdown-item command="generate">
                      <el-icon><MagicStick /></el-icon> 生成脚本
                    </el-dropdown-item>
                    <el-dropdown-item command="delete" divided>
                      <el-icon><Delete /></el-icon> 删除
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </div>

          <h4 class="draft-title">{{ item.name }}</h4>
          <p class="draft-product">{{ item.productName }}</p>

          <div class="draft-meta">
            <el-tag size="small" effect="plain">{{ item.productTypeName }}</el-tag>
            <el-tag size="small" effect="plain" type="warning">{{ item.reviewTypeName }}</el-tag>
          </div>

          <p class="draft-desc" v-if="item.description">{{ item.description }}</p>

          <div class="draft-footer">
            <div class="draft-date">
              <el-icon><Clock /></el-icon>
              {{ formatDate(item.createdAt) }}
            </div>
            <div class="draft-files" v-if="item.materialFiles && item.materialFiles.length > 0">
              <el-icon><Folder /></el-icon>
              {{ item.materialFiles.length }} 个文件
            </div>
          </div>
        </el-card>
      </div>

      <!-- 分页 -->
      <div class="pagination-wrapper" v-if="pagination.total > pagination.pageSize">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[12, 24, 48]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <!-- 创建/编辑项目对话框 -->
    <ProjectForm
      v-model:visible="formVisible"
      :project-id="editingId"
      @success="loadDraftList"
    />

    <!-- 项目详情抽屉 -->
    <ProjectDetail
      v-model:visible="detailVisible"
      :project-id="viewingId"
      @edit="handleEditFromDetail"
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
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowLeft, Plus, Document, MoreFilled, Edit, MagicStick, Delete,
  Clock, Folder
} from '@element-plus/icons-vue'
import projectApi from '@/api/project'
import ProjectForm from './ProjectForm.vue'
import ProjectDetail from './ProjectDetail.vue'
import GenerateScriptDialog from '@/components/GenerateScriptDialog.vue'

const router = useRouter()

// 数据加载
const loading = ref(false)
const draftList = ref([])
const pagination = reactive({
  pageNum: 1,
  pageSize: 12,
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
const handleGenerate = (item, config = null) => {
  currentProject.value = item
  scriptInitialConfig.value = config
  scriptDialogVisible.value = true
}

// 生成脚本成功回调
const handleScriptSuccess = () => {
  loadDraftList()
}

// 格式化日期
const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr.replace(/-/g, '/'))
  const now = new Date()
  const diff = now - date

  // 小于1小时
  if (diff < 3600000) {
    const minutes = Math.floor(diff / 60000)
    return minutes < 1 ? '刚刚' : `${minutes}分钟前`
  }
  // 小于24小时
  if (diff < 86400000) {
    const hours = Math.floor(diff / 3600000)
    return `${hours}小时前`
  }
  // 小于7天
  if (diff < 604800000) {
    const days = Math.floor(diff / 86400000)
    return `${days}天前`
  }

  return dateStr
}

// 加载草稿列表
const loadDraftList = async () => {
  loading.value = true
  try {
    const res = await projectApi.getProjectList({
      status: 0,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    })
    draftList.value = res.list
    pagination.total = res.total
  } catch (error) {
    ElMessage.error('加载草稿列表失败：' + error.message)
  } finally {
    loading.value = false
  }
}

// 返回
const goBack = () => {
  router.push('/dashboard')
}

// 分页
const handleSizeChange = (size) => {
  pagination.pageSize = size
  loadDraftList()
}

const handlePageChange = (page) => {
  pagination.pageNum = page
  loadDraftList()
}

// 创建项目
const handleCreate = () => {
  editingId.value = null
  formVisible.value = true
}

// 查看项目
const handleView = (item) => {
  viewingId.value = item.id
  detailVisible.value = true
}

// 编辑项目
const handleEdit = (item) => {
  editingId.value = item.id
  formVisible.value = true
}

// 从详情编辑
const handleEditFromDetail = (id) => {
  detailVisible.value = false
  editingId.value = id
  formVisible.value = true
}

// 从详情生成
// 删除项目
const handleDelete = async (item) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除草稿 "${item.name}" 吗？`,
      '确认删除',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
    await projectApi.deleteProject(item.id)
    ElMessage.success('删除成功')
    loadDraftList()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败：' + error.message)
    }
  }
}

// 下拉菜单命令
const handleCommand = (command, item) => {
  switch (command) {
    case 'edit':
      handleEdit(item)
      break
    case 'generate':
      handleGenerate(item)
      break
    case 'delete':
      handleDelete(item)
      break
  }
}

// 初始化
onMounted(() => {
  loadDraftList()
})
</script>

<style scoped>
.draft-projects {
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
  gap: 12px;
}

.page-header h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 500;
}

.draft-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.draft-item {
  cursor: pointer;
  transition: all 0.3s;
}

.draft-item:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

.draft-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 12px;
}

.draft-icon {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  background: linear-gradient(135deg, #909399, #c0c4cc);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 24px;
}

.draft-actions {
  opacity: 0;
  transition: opacity 0.3s;
}

.draft-item:hover .draft-actions {
  opacity: 1;
}

.draft-title {
  margin: 0 0 8px 0;
  font-size: 16px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.draft-product {
  margin: 0 0 12px 0;
  font-size: 13px;
  color: #606266;
}

.draft-meta {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.draft-desc {
  margin: 0 0 16px 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.draft-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 12px;
  border-top: 1px solid #ebeef5;
  font-size: 12px;
  color: #909399;
}

.draft-date,
.draft-files {
  display: flex;
  align-items: center;
  gap: 4px;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 24px;
  padding-top: 24px;
  border-top: 1px solid #ebeef5;
}
</style>
