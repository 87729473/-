<template>
  <div class="database-manage">
    <!-- 左侧表列表 -->
    <div class="table-list-panel">
      <div class="panel-header">
        <h3>数据表</h3>
        <el-button size="small" :icon="Refresh" @click="loadTables" :loading="tablesLoading" circle />
      </div>
      <el-input
        v-model="tableSearch"
        placeholder="搜索表名..."
        prefix-icon="Search"
        clearable
        size="small"
        class="table-search"
      />
      <div class="table-list">
        <div
          v-for="table in filteredTables"
          :key="table.TABLE_NAME"
          class="table-item"
          :class="{ active: selectedTable === table.TABLE_NAME }"
          @click="selectTable(table.TABLE_NAME)"
        >
          <el-icon><Grid /></el-icon>
          <div class="table-info">
            <span class="table-name">{{ table.TABLE_NAME }}</span>
            <span class="table-comment">{{ table.TABLE_COMMENT || '无注释' }}</span>
          </div>
          <span class="table-rows">{{ table.TABLE_ROWS || 0 }} 行</span>
        </div>
        <el-empty v-if="filteredTables.length === 0" description="无匹配的表" :image-size="60" />
      </div>
    </div>

    <!-- 右侧数据面板 -->
    <div class="data-panel">
      <!-- 未选择表时 -->
      <div v-if="!selectedTable" class="empty-state">
        <el-icon :size="64" color="#c0c4cc"><Coin /></el-icon>
        <p>请从左侧选择一个数据表</p>
      </div>

      <!-- 已选择表时 -->
      <template v-else>
        <!-- 表信息栏 -->
        <div class="data-header">
          <div class="header-left">
            <h3>{{ selectedTable }}</h3>
            <el-tag size="small" type="info">{{ columns.length }} 个字段</el-tag>
            <el-tag size="small" type="success">{{ total }} 条记录</el-tag>
          </div>
          <div class="header-right">
            <el-button size="small" :icon="Refresh" @click="loadData" :loading="dataLoading">刷新</el-button>
            <el-button size="small" type="primary" :icon="Plus" @click="openAddDialog">新增</el-button>
          </div>
        </div>

        <!-- 搜索栏 -->
        <div class="search-bar">
          <el-select v-model="searchColumn" placeholder="搜索列" size="small" clearable style="width: 150px">
            <el-option
              v-for="col in searchableColumns"
              :key="col.COLUMN_NAME"
              :label="col.COLUMN_COMMENT || col.COLUMN_NAME"
              :value="col.COLUMN_NAME"
            />
          </el-select>
          <el-input
            v-model="searchText"
            placeholder="输入搜索关键词..."
            size="small"
            clearable
            style="width: 250px"
            @keyup.enter="handleSearch"
          >
            <template #append>
              <el-button :icon="Search" @click="handleSearch" />
            </template>
          </el-input>
        </div>

        <!-- 数据表格 -->
        <div class="data-table-wrapper">
          <el-table
            :data="tableData"
            v-loading="dataLoading"
            border
            stripe
            size="small"
            max-height="calc(100vh - 320px)"
            style="width: 100%"
          >
            <el-table-column type="index" label="#" width="50" fixed />
            <el-table-column
              v-for="col in columns"
              :key="col.COLUMN_NAME"
              :prop="col.COLUMN_NAME"
              :label="col.COLUMN_COMMENT || col.COLUMN_NAME"
              :min-width="getColumnWidth(col)"
              show-overflow-tooltip
            >
              <template #default="{ row }">
                <span v-if="col.COLUMN_KEY === 'PRI'" class="pk-badge">
                  {{ row[col.COLUMN_NAME] }}
                </span>
                <span v-else-if="isLongText(col, row[col.COLUMN_NAME])" class="long-text">
                  {{ truncateText(row[col.COLUMN_NAME]) }}
                </span>
                <span v-else>{{ row[col.COLUMN_NAME] }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="openEditDialog(row)">编辑</el-button>
                <el-popconfirm title="确定删除此记录？" @confirm="handleDelete(row)">
                  <template #reference>
                    <el-button size="small" link type="danger">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 分页 -->
        <div class="pagination-bar">
          <el-pagination
            v-model:current-page="currentPage"
            v-model:page-size="pageSize"
            :total="total"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            size="small"
            @size-change="loadData"
            @current-change="loadData"
          />
        </div>
      </template>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'add' ? '新增记录' : '编辑记录'"
      width="600px"
      destroy-on-close
    >
      <el-form :model="formData" label-width="120px" size="default">
        <el-form-item
          v-for="col in editableColumns"
          :key="col.COLUMN_NAME"
          :label="col.COLUMN_COMMENT || col.COLUMN_NAME"
          :required="col.IS_NULLABLE === 'NO' && col.COLUMN_KEY !== 'PRI'"
        >
          <!-- 长文本用 textarea -->
          <el-input
            v-if="isTextType(col.COLUMN_TYPE)"
            v-model="formData[col.COLUMN_NAME]"
            type="textarea"
            :rows="3"
            :placeholder="getPlaceholder(col)"
          />
          <!-- 数字类型 -->
          <el-input-number
            v-else-if="isNumberType(col.COLUMN_TYPE)"
            v-model="formData[col.COLUMN_NAME]"
            :placeholder="getPlaceholder(col)"
            style="width: 100%"
          />
          <!-- 普通输入 -->
          <el-input
            v-else
            v-model="formData[col.COLUMN_NAME]"
            :placeholder="getPlaceholder(col)"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">
          {{ dialogMode === 'add' ? '新增' : '保存' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Plus, Search, Grid, Coin } from '@element-plus/icons-vue'
import { getTables, getTableColumns, getTableData, insertRow, updateRow, deleteRow } from '@/api/database'

// 表列表
const tables = ref([])
const tablesLoading = ref(false)
const tableSearch = ref('')
const selectedTable = ref('')
const filteredTables = computed(() => {
  if (!tableSearch.value) return tables.value
  const keyword = tableSearch.value.toLowerCase()
  return tables.value.filter(t =>
    t.TABLE_NAME.toLowerCase().includes(keyword) ||
    (t.TABLE_COMMENT && t.TABLE_COMMENT.toLowerCase().includes(keyword))
  )
})

// 表数据
const columns = ref([])
const tableData = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const dataLoading = ref(false)
const searchColumn = ref('')
const searchText = ref('')

// 弹窗
const dialogVisible = ref(false)
const dialogMode = ref('add')
const formData = ref({})
const submitLoading = ref(false)

// 可搜索的列（排除主键、二进制等）
const searchableColumns = computed(() => {
  return columns.value.filter(col =>
    !['TINYBLOB', 'BLOB', 'MEDIUMBLOB', 'LONGBLOB'].includes(col.COLUMN_TYPE.toUpperCase())
  )
})

// 可编辑的列（排除自增主键）
const editableColumns = computed(() => {
  return columns.value.filter(col => {
    // 排除自增主键
    if (col.COLUMN_KEY === 'PRI' && col.EXTRA && col.EXTRA.toUpperCase().includes('AUTO_INCREMENT')) {
      return false
    }
    return true
  })
})

// 加载表列表
async function loadTables() {
  tablesLoading.value = true
  try {
    tables.value = await getTables()
  } catch (e) {
    console.error(e)
  } finally {
    tablesLoading.value = false
  }
}

// 选择表
async function selectTable(tableName) {
  selectedTable.value = tableName
  currentPage.value = 1
  searchText.value = ''
  searchColumn.value = ''
  await Promise.all([loadColumns(), loadData()])
}

// 加载表结构
async function loadColumns() {
  try {
    columns.value = await getTableColumns(selectedTable.value)
  } catch (e) {
    console.error(e)
  }
}

// 加载数据
async function loadData() {
  dataLoading.value = true
  try {
    const res = await getTableData(selectedTable.value, {
      page: currentPage.value,
      size: pageSize.value,
      search: searchText.value || undefined,
      searchColumn: searchColumn.value || undefined
    })
    tableData.value = res.data || []
    total.value = res.total || 0
  } catch (e) {
    console.error(e)
  } finally {
    dataLoading.value = false
  }
}

// 搜索
function handleSearch() {
  currentPage.value = 1
  loadData()
}

// 新增
function openAddDialog() {
  dialogMode.value = 'add'
  formData.value = {}
  // 设置默认值
  columns.value.forEach(col => {
    if (col.COLUMN_DEFAULT !== null && col.COLUMN_DEFAULT !== undefined) {
      formData.value[col.COLUMN_NAME] = col.COLUMN_DEFAULT
    } else {
      formData.value[col.COLUMN_NAME] = null
    }
  })
  dialogVisible.value = true
}

// 编辑
function openEditDialog(row) {
  dialogMode.value = 'edit'
  formData.value = { ...row }
  dialogVisible.value = true
}

// 提交
async function handleSubmit() {
  submitLoading.value = true
  try {
    if (dialogMode.value === 'add') {
      await insertRow(selectedTable.value, formData.value)
      ElMessage.success('新增成功')
    } else {
      await updateRow(selectedTable.value, { ...formData.value })
      ElMessage.success('更新成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {
    console.error(e)
  } finally {
    submitLoading.value = false
  }
}

// 删除
async function handleDelete(row) {
  try {
    await deleteRow(selectedTable.value, row)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
    console.error(e)
  }
}

// 判断列宽
function getColumnWidth(col) {
  const type = col.COLUMN_TYPE.toUpperCase()
  if (type.includes('TEXT') || type.includes('BLOB')) return 200
  if (type.includes('VARCHAR') && parseInt(type.match(/\d+/)?.[0]) > 100) return 180
  if (type.includes('INT') || type.includes('BIGINT')) return 100
  if (type.includes('DECIMAL') || type.includes('FLOAT') || type.includes('DOUBLE')) return 120
  if (type.includes('TIMESTAMP') || type.includes('DATETIME')) return 170
  return 120
}

// 判断是否长文本
function isLongText(col, value) {
  if (!value) return false
  const type = col.COLUMN_TYPE.toUpperCase()
  if (type.includes('TEXT') || type.includes('BLOB')) return true
  if (type.includes('VARCHAR') && String(value).length > 50) return true
  return false
}

function truncateText(val) {
  const str = String(val)
  return str.length > 60 ? str.substring(0, 60) + '...' : str
}

function isTextType(columnType) {
  const type = columnType.toUpperCase()
  return type.includes('TEXT') || type.includes('BLOB') ||
    (type.includes('VARCHAR') && parseInt(type.match(/\d+/)?.[0]) > 200)
}

function isNumberType(columnType) {
  const type = columnType.toUpperCase()
  return type.includes('INT') || type.includes('FLOAT') || type.includes('DOUBLE') || type.includes('DECIMAL')
}

function getPlaceholder(col) {
  return col.COLUMN_COMMENT || col.COLUMN_NAME
}

onMounted(() => {
  loadTables()
})
</script>

<style scoped>
.database-manage {
  display: flex;
  height: calc(100vh - 120px);
  gap: 16px;
}

/* 左侧表列表 */
.table-list-panel {
  width: 280px;
  min-width: 280px;
  background: #fff;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  border-bottom: 1px solid #f0f0f0;
}

.panel-header h3 {
  margin: 0;
  font-size: 16px;
  color: #303133;
}

.table-search {
  padding: 8px 16px;
}

.table-list {
  flex: 1;
  overflow-y: auto;
  padding: 4px 8px;
}

.table-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.2s;
}

.table-item:hover {
  background: #f5f7fa;
}

.table-item.active {
  background: #ecf5ff;
  border-left: 3px solid #409eff;
}

.table-item .el-icon {
  color: #909399;
  flex-shrink: 0;
}

.table-item.active .el-icon {
  color: #409eff;
}

.table-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.table-name {
  font-size: 13px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.table-comment {
  font-size: 11px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.table-rows {
  font-size: 11px;
  color: #c0c4cc;
  flex-shrink: 0;
}

/* 右侧数据面板 */
.data-panel {
  flex: 1;
  background: #fff;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
  min-width: 0;
}

.empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  color: #c0c4cc;
}

.empty-state p {
  font-size: 14px;
  margin: 0;
}

.data-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid #f0f0f0;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.header-left h3 {
  margin: 0;
  font-size: 16px;
  color: #303133;
}

.header-right {
  display: flex;
  gap: 8px;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 20px;
  border-bottom: 1px solid #f0f0f0;
}

.data-table-wrapper {
  flex: 1;
  padding: 0 20px;
  overflow: hidden;
}

.pk-badge {
  font-weight: 600;
  color: #409eff;
}

.long-text {
  color: #909399;
  font-size: 12px;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  padding: 12px 20px;
  border-top: 1px solid #f0f0f0;
}
</style>
