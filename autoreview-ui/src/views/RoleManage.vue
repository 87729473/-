<template>
  <div class="role-manage">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>角色管理</span>
          <el-button type="primary" @click="handleAdd">
            <el-icon><Plus /></el-icon>
            新增角色
          </el-button>
        </div>
      </template>

      <el-table :data="roleList" v-loading="loading">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="name" label="角色名称" width="120" />
        <el-table-column prop="code" label="角色编码" width="120" />
        <el-table-column prop="description" label="描述" min-width="150" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="70" />
        <el-table-column prop="createdAt" label="创建时间" width="160">
          <template #default="{ row }">
            {{ formatDate(row.createdAt) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">
              编辑
            </el-button>
            <el-button type="success" link size="small" @click="handlePermission(row)">
              权限
            </el-button>
            <el-button type="danger" link size="small" @click="handleDelete(row)" :disabled="row.code === 'super_admin'">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑角色' : '新增角色'"
      width="500px"
    >
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="80px"
      >
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" :disabled="isEdit" placeholder="请输入角色编码" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="请输入描述" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitLoading">
          确定
        </el-button>
      </template>
    </el-dialog>

    <!-- 分配权限对话框 -->
    <el-dialog
      v-model="permissionDialogVisible"
      title="分配权限"
      width="500px"
    >
      <div class="permission-header">
        <span>角色：<strong>{{ currentRole?.name }}</strong></span>
        <div class="permission-actions">
          <el-button size="small" @click="handleSelectAll">全选</el-button>
          <el-button size="small" @click="handleClearAll">清空</el-button>
        </div>
      </div>
      <el-tree
        ref="treeRef"
        :data="permissionTree"
        :props="{ label: 'label', children: 'children' }"
        show-checkbox
        node-key="id"
        default-expand-all
        :check-strictly="false"
        class="permission-tree"
      />
      <template #footer>
        <el-button @click="permissionDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handlePermissionSubmit" :loading="permissionLoading">
          确定
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getRoleList, createRole, updateRole, deleteRole, assignPermissions, getRolePermissionIds } from '@/api/role'
import { getPermissionTree } from '@/api/permission'

const loading = ref(false)
const roleList = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref()
const currentId = ref(null)

const form = reactive({
  name: '',
  code: '',
  description: '',
  status: 1,
  sort: 0
})

const rules = {
  name: [
    { required: true, message: '请输入角色名称', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { pattern: /^[a-z_]+$/, message: '编码只能包含小写字母和下划线', trigger: 'blur' }
  ]
}

// 权限分配
const permissionDialogVisible = ref(false)
const permissionLoading = ref(false)
const permissionTree = ref([])
const treeRef = ref()
const currentRole = ref(null)

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  const date = new Date(dateStr)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

const fetchRoles = async () => {
  loading.value = true
  try {
    roleList.value = await getRoleList()
  } finally {
    loading.value = false
  }
}

const fetchPermissionTree = async () => {
  permissionTree.value = await getPermissionTree()
}

const handleAdd = () => {
  isEdit.value = false
  if (formRef.value) {
    formRef.value.resetFields()
  }
  Object.assign(form, {
    name: '',
    code: '',
    description: '',
    status: 1,
    sort: 0
  })
  dialogVisible.value = true
}

const handleEdit = (row) => {
  isEdit.value = true
  currentId.value = row.id
  if (formRef.value) {
    formRef.value.resetFields()
  }
  Object.assign(form, {
    name: row.name,
    code: row.code,
    description: row.description,
    status: row.status,
    sort: row.sort
  })
  dialogVisible.value = true
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true

    if (isEdit.value) {
      await updateRole(currentId.value, form)
      ElMessage.success('更新成功')
    } else {
      await createRole(form)
      ElMessage.success('创建成功')
    }

    dialogVisible.value = false
    fetchRoles()
  } catch (error) {
    if (error.message !== 'Validation failed') {
      ElMessage.error(error.message || '操作失败')
    }
  } finally {
    submitLoading.value = false
  }
}

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定要删除角色 "${row.name}" 吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteRole(row.id)
    ElMessage.success('删除成功')
    fetchRoles()
  })
}

// 权限分配
const handlePermission = async (row) => {
  currentRole.value = row
  permissionDialogVisible.value = true

  // 获取权限树
  if (!permissionTree.value.length) {
    await fetchPermissionTree()
  }

  // 获取当前角色的权限
  const permissionIds = await getRolePermissionIds(row.id)
  // 设置选中状态
  setTimeout(() => {
    if (treeRef.value) {
      treeRef.value.setCheckedKeys(permissionIds)
    }
  }, 100)
}

const handleSelectAll = () => {
  if (treeRef.value) {
    const allIds = getAllNodeIds(permissionTree.value)
    treeRef.value.setCheckedKeys(allIds)
  }
}

const handleClearAll = () => {
  if (treeRef.value) {
    treeRef.value.setCheckedKeys([])
  }
}

const getAllNodeIds = (nodes) => {
  let ids = []
  for (const node of nodes) {
    ids.push(node.id)
    if (node.children && node.children.length) {
      ids = ids.concat(getAllNodeIds(node.children))
    }
  }
  return ids
}

const handlePermissionSubmit = async () => {
  permissionLoading.value = true
  try {
    const checkedKeys = treeRef.value.getCheckedKeys()
    // 过滤掉父节点，只保留叶子节点（按钮权限）
    const halfCheckedKeys = treeRef.value.getHalfCheckedKeys()
    // 合并选中和半选中的节点
    const allKeys = [...checkedKeys, ...halfCheckedKeys]

    await assignPermissions(currentRole.value.id, allKeys)
    ElMessage.success('权限分配成功')
    permissionDialogVisible.value = false
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  } finally {
    permissionLoading.value = false
  }
}

onMounted(() => {
  fetchRoles()
})
</script>

<style scoped>
.role-manage {
  padding-bottom: 24px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.permission-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  background: #f5f7fa;
  border-radius: 8px;
  margin-bottom: 16px;
}

.permission-actions {
  display: flex;
  gap: 8px;
}

.permission-tree {
  max-height: 400px;
  overflow-y: auto;
}
</style>
