<template>
  <div class="asset-manage">
    <!-- 页面标题 -->
    <div class="page-header">
      <div class="header-left">
        <h2>素材管理</h2>
        <el-radio-group v-model="viewMode" size="small" @change="handleViewModeChange">
          <el-radio-button label="grid">
            <el-icon><Grid /></el-icon>
          </el-radio-button>
          <el-radio-button label="list">
            <el-icon><List /></el-icon>
          </el-radio-button>
        </el-radio-group>
      </div>
      <el-button type="primary" @click="showUploadDialog">
        <el-icon><Upload /></el-icon>
        上传素材
      </el-button>
    </div>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stats-row">
      <el-col :span="4">
        <div class="stat-item" :class="{ active: filterType === '' }" @click="filterByType('')">
          <div class="stat-num">{{ stats.total }}</div>
          <div class="stat-label">全部</div>
        </div>
      </el-col>
      <el-col :span="4">
        <div class="stat-item video" :class="{ active: filterType === 'video' }" @click="filterByType('video')">
          <el-icon><VideoCamera /></el-icon>
          <div class="stat-num">{{ stats.videoCount }}</div>
          <div class="stat-label">视频</div>
        </div>
      </el-col>
      <el-col :span="4">
        <div class="stat-item image" :class="{ active: filterType === 'image' }" @click="filterByType('image')">
          <el-icon><Picture /></el-icon>
          <div class="stat-num">{{ stats.imageCount }}</div>
          <div class="stat-label">图片</div>
        </div>
      </el-col>
      <el-col :span="4">
        <div class="stat-item audio" :class="{ active: filterType === 'audio' }" @click="filterByType('audio')">
          <el-icon><Headset /></el-icon>
          <div class="stat-num">{{ stats.audioCount }}</div>
          <div class="stat-label">音频</div>
        </div>
      </el-col>
      <el-col :span="4">
        <div class="stat-item document" :class="{ active: filterType === 'document' }" @click="filterByType('document')">
          <el-icon><Document /></el-icon>
          <div class="stat-num">{{ stats.documentCount }}</div>
          <div class="stat-label">文档</div>
        </div>
      </el-col>
      <el-col :span="4">
        <div class="stat-item">
          <div class="stat-num">{{ stats.totalSizeDisplay }}</div>
          <div class="stat-label">总大小</div>
        </div>
      </el-col>
    </el-row>

    <!-- 搜索栏 -->
    <el-card class="search-card" shadow="never">
      <el-form :model="searchForm" inline>
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="搜索文件名"
            clearable
            @keyup.enter="handleSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="searchForm.tag"
            placeholder="搜索标签"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item v-if="selectedIds.length > 0 || filteredAssetList.length > 0">
          <el-checkbox
            :model-value="isAllSelected"
            :indeterminate="isIndeterminate"
            @change="handleSelectAll"
          >全选</el-checkbox>
        </el-form-item>
        <el-form-item v-if="selectedIds.length > 0">
          <el-button type="danger" @click="handleBatchDelete">
            <el-icon><Delete /></el-icon>
            批量删除 ({{ selectedIds.length }})
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 分组选择器 -->
    <div v-if="groupedAssets.length > 0" class="group-selector">
      <el-radio-group v-model="selectedGroup" size="small">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button v-for="group in groupedAssets" :key="group.name" :label="group.name">
          {{ group.name }} ({{ group.items.length }})
        </el-radio-button>
      </el-radio-group>
    </div>

    <!-- 网格视图 -->
    <div v-if="viewMode === 'grid'" class="asset-grid" v-loading="loading">
      <div
        v-for="(item, index) in filteredAssetList"
        :key="index"
        class="asset-card"
        :class="{ selected: selectedIds.includes(item.id) }"
        @click.exact="toggleSelect(item.id)"
        @dblclick="handlePreview(item)"
      >
        <!-- 缩略图区域 -->
        <div class="card-thumb" :class="item.type">
          <!-- 视频类型显示播放按钮 -->
          <template v-if="item.type === 'video'">
            <video
              v-if="item.filePath"
              ref="videoPlayers"
              class="video-player"
              :src="item.filePath"
              preload="metadata"
              @click.stop="playVideo(item)"
            ></video>
            <div v-else class="video-placeholder" @click.stop="handlePreview(item)">
              <el-icon class="thumb-icon play-icon"><VideoPlay /></el-icon>
              <span class="play-text">点击播放</span>
            </div>
          </template>
          <el-icon v-else-if="item.type === 'image'" class="thumb-icon"><PictureFilled /></el-icon>
          <el-icon v-else-if="item.type === 'audio'" class="thumb-icon"><Headset /></el-icon>
          <el-icon v-else class="thumb-icon"><Document /></el-icon>

          <!-- 视频时长 -->
          <div v-if="item.durationDisplay" class="duration-badge">
            {{ item.durationDisplay }}
          </div>

          <!-- 选择框 -->
          <div class="select-checkbox">
            <el-checkbox
              :model-value="selectedIds.includes(item.id)"
              @change="(val) => toggleSelect(item.id)"
              @click.stop
            />
          </div>
        </div>

        <!-- 文件信息 -->
        <div class="card-info">
          <div class="card-name" :title="item.fileName">{{ item.fileName }}</div>
          <div class="card-meta">
            <span>{{ item.fileSizeDisplay }}</span>
            <span v-if="item.resolution">{{ item.resolution }}</span>
          </div>
          <div class="card-tags">
            <el-tag
              v-for="(tag, idx) in (item.tags || []).slice(0, 3)"
              :key="idx"
              size="small"
              effect="plain"
              class="tag-item"
            >
              {{ tag }}
            </el-tag>
          </div>
        </div>

        <!-- 操作按钮 -->
        <div class="card-actions"><!-- 操作按钮 -->
          <el-button link size="small" @click.stop="handlePreview(item)">预览</el-button>
          <el-button link size="small" @click.stop="handleEditTags(item)">标签</el-button>
          <el-button v-if="item.type === 'video'" link size="small" type="primary" @click.stop="handleAutoEdit(item)">AI剪辑</el-button>
          <el-button link size="small" type="danger" @click.stop="handleDelete(item)">删除</el-button>
        </div>
      </div>
    </div>

    <!-- 列表视图 -->
    <el-card v-else shadow="never" class="table-card">
      <el-table
        v-loading="loading"
        :data="assetList"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="50" />
        <el-table-column label="类型" width="80">
          <template #default="{ row }">
            <el-icon :size="20" :class="'type-icon-' + row.type">
              <VideoCamera v-if="row.type === 'video'" />
              <Picture v-else-if="row.type === 'image'" />
              <Headset v-else-if="row.type === 'audio'" />
              <Document v-else />
            </el-icon>
          </template>
        </el-table-column>
        <el-table-column prop="fileName" label="文件名" min-width="200" show-overflow-tooltip />
        <el-table-column prop="typeName" label="类型" width="80" />
        <el-table-column prop="fileSizeDisplay" label="大小" width="100" />
        <el-table-column label="时长" width="80">
          <template #default="{ row }">{{ row.durationDisplay || '-' }}</template>
        </el-table-column>
        <el-table-column prop="resolution" label="分辨率" width="120" />
        <el-table-column label="标签" width="200">
          <template #default="{ row }">
            <el-tag
              v-for="(tag, idx) in (row.tags || []).slice(0, 2)"
              :key="idx"
              size="small"
              effect="plain"
              class="tag-item"
            >
              {{ tag }}
            </el-tag>
            <span v-if="row.tags && row.tags.length > 2">+{{ row.tags.length - 2 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="上传时间" width="160" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handlePreview(row)">预览</el-button>
            <el-button link type="primary" @click="handleEditTags(row)">标签</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 分页 -->
    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="pagination.pageNum"
        v-model:page-size="pagination.pageSize"
        :page-sizes="[20, 40, 80]"
        :total="pagination.total"
        layout="total, sizes, prev, pager, next"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <!-- 上传对话框 -->
    <el-dialog v-model="uploadDialogVisible" title="上传素材" width="600px" :close-on-click-modal="false">
      <!-- 上传路径选择 -->
      <div class="storage-selector">
        <span class="storage-label">上传路径：</span>
        <el-radio-group v-model="uploadStorageType" size="small">
          <el-radio-button value="local">
            <el-icon><Monitor /></el-icon>
            本地电脑
          </el-radio-button>
          <el-radio-button value="server">
            <el-icon><Cloudy /></el-icon>
            服务器
          </el-radio-button>
        </el-radio-group>
        <span class="storage-path-hint">
          {{ uploadStorageType === 'local' ? storageConfig.localPath : storageConfig.serverPath }}
        </span>
      </div>

      <!-- 服务器配置摘要（仅当选择服务器时显示） -->
      <div v-if="uploadStorageType === 'server'" class="server-config-summary">
        <div class="server-info-row">
          <el-icon><Connection /></el-icon>
          <span class="server-info-text">
            {{ storageConfig.serverProtocol.toUpperCase() }}://{{ storageConfig.serverHost }}:{{ storageConfig.serverPort }}
          </span>
          <span v-if="storageConfig.serverUsername" class="server-info-user">
            {{ storageConfig.serverUsername }}@{{ storageConfig.serverHost }}
          </span>
          <el-button type="success" link size="small" @click="openRemoteFileBrowser">
            <el-icon><FolderOpened /></el-icon>
            浏览文件
          </el-button>
          <el-button type="primary" link size="small" @click="goToServerConfig">
            <el-icon><Setting /></el-icon>
            配置
          </el-button>
        </div>
        <div v-if="!storageConfig.serverHost" class="server-config-warning">
          <el-icon><WarningFilled /></el-icon>
          服务器未配置，请先
          <el-button type="primary" link size="small" @click="goToServerConfig">配置服务器连接信息</el-button>
        </div>
      </div>

      <el-upload
        ref="uploadRef"
        action="#"
        :auto-upload="false"
        :on-change="handleFileChange"
        :on-remove="handleFileRemove"
        :file-list="uploadFileList"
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
            支持视频(mp4/avi/mov)、图片(jpg/png/gif)、音频(mp3/wav)、文档(pdf/doc)等格式
          </div>
        </template>
      </el-upload>
      <template #footer>
        <el-button @click="uploadDialogVisible = false">取消</el-button>
        <el-button
          v-if="uploadStorageType === 'server'"
          type="primary"
          :loading="uploading"
          :disabled="!storageConfig.serverHost"
          @click="confirmUpload"
        >
          <el-icon><Connection /></el-icon>
          连接服务器并上传文件 ({{ uploadFileList.length }})
        </el-button>
        <el-button
          v-else
          type="primary"
          :loading="uploading"
          @click="confirmUpload"
        >
          开始上传 ({{ uploadFileList.length }} 个文件)
        </el-button>
      </template>
    </el-dialog>

    <!-- 服务器配置弹窗 -->
    <el-dialog v-model="serverConfigDialogVisible" title="服务器连接配置" width="520px" :close-on-click-modal="false" append-to-body>
      <el-form :model="serverForm" label-width="90px" size="default">
        <el-form-item label="协议">
          <el-select v-model="serverForm.protocol" style="width: 100%">
            <el-option value="sftp" label="SFTP（推荐，安全加密）" />
            <el-option value="ftp" label="FTP" />
            <el-option value="smb" label="SMB（局域网共享）" />
          </el-select>
        </el-form-item>
        <el-form-item label="服务器地址">
          <el-input v-model="serverForm.host" placeholder="例如: 192.168.1.100 或 ftp.example.com" />
        </el-form-item>
        <el-form-item label="端口">
          <el-input v-model="serverForm.port" placeholder="默认端口" style="width: 180px" />
          <span class="port-hint">SFTP:22 / FTP:21 / SMB:445</span>
        </el-form-item>
        <el-form-item label="账号">
          <el-input v-model="serverForm.username" placeholder="登录账号" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="serverForm.password" type="password" placeholder="登录密码" show-password style="width: calc(100% - 120px)" />
          <el-button
            type="success"
            :loading="testingConnection"
            @click="testServerConnection"
            style="margin-left: 10px"
          >
            <el-icon><Connection /></el-icon>
            测试连接
          </el-button>
        </el-form-item>
        <el-form-item label="远程目录">
          <el-input v-model="serverForm.remotePath" placeholder="例如: /uploads 或 /home/user/uploads" />
        </el-form-item>
      </el-form>
      <!-- 测试连接结果 -->
      <div v-if="testResult" class="test-result" :class="testResult.success ? 'success' : (testResult.warning ? 'warning' : 'error')">
        <el-icon><component :is="testResult.success ? 'CircleCheckFilled' : (testResult.warning ? 'WarningFilled' : 'CircleCloseFilled')" /></el-icon>
        <span>{{ testResult.message }}</span>
      </div>
      <template #footer>
        <el-button @click="serverConfigDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveServerConfigToBackend">
          <el-icon><Check /></el-icon>
          保存配置
        </el-button>
      </template>
    </el-dialog>

    <!-- 远程文件浏览器弹窗 -->
    <el-dialog v-model="remoteFileBrowserVisible" title="远程文件浏览器" width="750px" :close-on-click-modal="false" append-to-body>
      <!-- 服务器信息栏 -->
      <div class="remote-browser-header">
        <el-icon><Connection /></el-icon>
        <span class="remote-server-info">{{ remoteBrowser.protocol.toUpperCase() }}://{{ remoteBrowser.username }}@{{ remoteBrowser.host }}:{{ remoteBrowser.port }}</span>
        <el-button type="primary" link size="small" @click="showServerConfigFromBrowser">
          <el-icon><Setting /></el-icon>
          修改连接
        </el-button>
      </div>

      <!-- 面包屑导航 -->
      <div class="remote-breadcrumb">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item
            v-for="(crumb, idx) in breadcrumbs"
            :key="idx"
          >
            <span
              class="breadcrumb-link"
              :class="{ active: idx === breadcrumbs.length - 1 }"
              @click="navigateToPath(crumb.path)"
            >{{ crumb.label }}</span>
          </el-breadcrumb-item>
        </el-breadcrumb>
      </div>

      <!-- 文件列表 -->
      <div class="remote-file-list" v-loading="remoteFilesLoading">
        <div v-if="remoteFiles.length === 0 && !remoteFilesLoading" class="remote-empty">
          <el-empty description="当前目录为空" />
        </div>
        <div
          v-for="file in remoteFiles"
          :key="file.path"
          class="remote-file-item"
          :class="{ 'is-dir': file.isDir }"
          @click="file.isDir ? navigateToPath(file.path) : null"
          @dblclick="file.isDir ? null : null"
        >
          <el-icon class="file-icon" :size="24">
            <FolderOpened v-if="file.isDir" />
            <Document v-else-if="isDocFile(file.name)" />
            <PictureFilled v-else-if="isImageFile(file.name)" />
            <VideoCamera v-else-if="isVideoFile(file.name)" />
            <Headset v-else-if="isAudioFile(file.name)" />
            <Document v-else />
          </el-icon>
          <div class="file-info">
            <span class="file-name">{{ file.name }}</span>
            <span class="file-meta">
              <span v-if="!file.isDir" class="file-size">{{ formatFileSize(file.size) }}</span>
              <span class="file-time">{{ file.modifiedTime }}</span>
            </span>
          </div>
          <div v-if="!file.isDir" class="file-actions">
            <el-button type="primary" link size="small" @click.stop="downloadRemoteFile(file)">
              <el-icon><Download /></el-icon>
            </el-button>
          </div>
        </div>
      </div>

      <template #footer>
        <span class="remote-footer-info">共 {{ remoteFiles.length }} 项</span>
        <el-button @click="remoteFileBrowserVisible = false">关闭</el-button>
        <el-button type="primary" @click="refreshRemoteFiles">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </template>
    </el-dialog>

    <!-- 预览对话框 -->
    <el-dialog
      v-model="previewVisible"
      :title="previewAsset?.fileName"
      width="700px"
      class="preview-dialog"
      @close="stopPreviewVideo"
    >
      <div class="preview-content">
        <!-- 视频预览 -->
        <div v-if="previewAsset?.type === 'video'" class="preview-video">
          <video
            v-if="previewAsset?.filePath"
            ref="previewVideoPlayer"
            class="preview-video-player"
            :src="previewAsset.filePath"
            controls
            autoplay
            preload="auto"
            style="width: 100%; max-height: 400px; border-radius: 8px; background: #000;"
          ></video>
          <div v-else class="preview-placeholder">
            <el-icon :size="64"><VideoPlay /></el-icon>
            <p>{{ previewAsset.fileName }}</p>
            <p class="preview-meta">{{ previewAsset.resolution }} | {{ previewAsset.durationDisplay }} | {{ previewAsset.fileSizeDisplay }}</p>
          </div>
        </div>
        <!-- 图片预览 -->
        <div v-else-if="previewAsset?.type === 'image'" class="preview-image">
          <div class="preview-placeholder">
            <el-icon :size="64"><PictureFilled /></el-icon>
            <p>{{ previewAsset.fileName }}</p>
            <p class="preview-meta">{{ previewAsset.resolution }} | {{ previewAsset.fileSizeDisplay }}</p>
          </div>
        </div>
        <!-- 音频预览 -->
        <div v-else-if="previewAsset?.type === 'audio'" class="preview-audio">
          <div class="preview-placeholder">
            <el-icon :size="64"><Headset /></el-icon>
            <p>{{ previewAsset.fileName }}</p>
            <p class="preview-meta">{{ previewAsset.durationDisplay }} | {{ previewAsset.fileSizeDisplay }}</p>
          </div>
        </div>
        <!-- 文档预览 -->
        <div v-else class="preview-doc">
          <div class="preview-placeholder">
            <el-icon :size="64"><Document /></el-icon>
            <p>{{ previewAsset.fileName }}</p>
            <p class="preview-meta">{{ previewAsset.fileSizeDisplay }}</p>
          </div>
        </div>

        <!-- 详细信息 -->
        <el-descriptions :column="2" border class="preview-desc">
          <el-descriptions-item label="文件名">{{ previewAsset?.fileName }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ previewAsset?.typeName }}</el-descriptions-item>
          <el-descriptions-item label="大小">{{ previewAsset?.fileSizeDisplay }}</el-descriptions-item>
          <el-descriptions-item label="分辨率">{{ previewAsset?.resolution || '-' }}</el-descriptions-item>
          <el-descriptions-item label="时长">{{ previewAsset?.durationDisplay || '-' }}</el-descriptions-item>
          <el-descriptions-item label="上传时间">{{ previewAsset?.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="标签" :span="2">
            <el-tag
              v-for="(tag, idx) in (previewAsset?.tags || [])"
              :key="idx"
              size="small"
              class="tag-item"
            >
              {{ tag }}
            </el-tag>
            <span v-if="!previewAsset?.tags?.length">无标签</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>

    <!-- 编辑标签对话框 -->
    <el-dialog v-model="tagDialogVisible" title="编辑标签" width="450px">
      <el-form label-width="80px">
        <el-form-item label="文件">
          <span>{{ tagAsset?.fileName }}</span>
        </el-form-item>
        <el-form-item label="标签">
          <div class="tag-editor">
            <el-tag
              v-for="(tag, index) in editTags"
              :key="index"
              closable
              @close="editTags.splice(index, 1)"
              class="tag-item"
            >
              {{ tag }}
            </el-tag>
            <el-input
              v-if="tagInputVisible"
              ref="tagInputRef"
              v-model="tagInputValue"
              size="small"
              style="width: 100px"
              @keyup.enter="addTag"
              @blur="addTag"
            />
            <el-button v-else size="small" @click="showTagInput">+ 添加标签</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="tagDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="tagSaving" @click="saveTags">保存</el-button>
      </template>
    </el-dialog>

    <!-- AI 自动剪辑对话框 -->
    <el-dialog v-model="editDialogVisible" title="AI 自动剪辑" width="550px">
      <el-form label-width="120px">
        <el-form-item label="文件">
          <span>{{ editAsset?.fileName }}</span>
        </el-form-item>
        <el-form-item label="目标时长">
          <el-slider v-model="editConfig.targetDuration" :min="10" :max="300" :step="5" show-stops />
          <span class="slider-value">{{ editConfig.targetDuration }} 秒</span>
        </el-form-item>
        <el-form-item label="片段时长">
          <div class="duration-range">
            <span>最短: {{ editConfig.minClipDuration }}秒</span>
            <el-slider v-model="editConfig.minClipDuration" :min="1" :max="5" :step="0.5" />
            <span>最长: {{ editConfig.maxClipDuration }}秒</span>
            <el-slider v-model="editConfig.maxClipDuration" :min="5" :max="30" :step="1" />
          </div>
        </el-form-item>
        <el-form-item label="输出分辨率">
          <el-select v-model="editConfig.resolution" style="width: 200px">
            <el-option label="1080p (1920x1080)" value="1920x1080" />
            <el-option label="720p (1280x720)" value="1280x720" />
            <el-option label="4K (3840x2160)" value="3840x2160" />
          </el-select>
        </el-form-item>
        <el-form-item label="帧率">
          <el-radio-group v-model="editConfig.fps">
            <el-radio-button :label="24">24fps</el-radio-button>
            <el-radio-button :label="30">30fps</el-radio-button>
            <el-radio-button :label="60">60fps</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>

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
          <video :src="editOutputUrl" controls style="width: 100%; max-height: 300px; margin: 10px 0;" />
          <el-button type="primary" @click="downloadEditResult">
            <el-icon><Download /></el-icon>
            下载剪辑结果
          </el-button>
        </div>
      </div>

      <template #footer>
        <el-button @click="editDialogVisible = false">关闭</el-button>
        <el-button v-if="!editTaskId" type="primary" :loading="editStarting" @click="startAutoEdit">
          开始剪辑
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Grid, List, Upload, Search, Delete, VideoCamera, Picture, Headset, Document,
  VideoPlay, PictureFilled, UploadFilled, Monitor, Cloudy, Connection, Setting, WarningFilled,
  CircleCheckFilled, CircleCloseFilled, Check, FolderOpened, Download, Refresh
} from '@element-plus/icons-vue'
import assetApi from '@/api/asset'

// 视图模式
const viewMode = ref('grid')

// 筛选
const filterType = ref('')

// 搜索
const searchForm = reactive({
  keyword: '',
  tag: ''
})

// 统计
const stats = reactive({
  total: 0,
  videoCount: 0,
  imageCount: 0,
  audioCount: 0,
  documentCount: 0,
  totalSize: 0,
  totalSizeDisplay: '0 B'
})

// AI 剪辑
const editDialogVisible = ref(false)
const editAsset = ref(null)
const editConfig = reactive({
  targetDuration: 60,
  minClipDuration: 2,
  maxClipDuration: 10,
  resolution: '1920x1080',
  fps: 30
})
const editTaskId = ref(null)
const editProgress = ref(0)
const editStatus = ref({ type: 'info', text: '等待开始' })
const editMessage = ref('')
const editOutputUrl = ref('')
const editStarting = ref(false)
let editPollInterval = null

// 列表
const loading = ref(false)
const assetList = ref([])
const selectedIds = ref([])

// 全选相关计算属性
const isAllSelected = computed(() => {
  const list = filteredAssetList.value
  return list.length > 0 && list.every(item => selectedIds.value.includes(item.id))
})

const isIndeterminate = computed(() => {
  const list = filteredAssetList.value
  return list.length > 0 && selectedIds.value.length > 0 && !isAllSelected.value
})

// 全选/取消全选
const handleSelectAll = (val) => {
  const list = filteredAssetList.value
  if (val) {
    const allIds = list.map(item => item.id)
    // 合并，避免丢失其他页已选的
    const merged = new Set([...selectedIds.value, ...allIds])
    selectedIds.value = [...merged]
  } else {
    // 只取消当前列表中的
    const currentIds = new Set(list.map(item => item.id))
    selectedIds.value = selectedIds.value.filter(id => !currentIds.has(id))
  }
}
const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

// 分组
const selectedGroup = ref('')

// 计算分组后的素材
const groupedAssets = computed(() => {
  const groups = {}
  assetList.value.forEach(item => {
    // 提取文件名前缀（去掉序号、扩展名等）
    const baseName = item.fileName
      .replace(/\.[^/.]+$/, '') // 去掉扩展名
      .replace(/[_-]?\d+$/, '') // 去掉末尾数字
      .replace(/[_-]\d+[_-]/, '_') // 去掉中间数字
      .trim()
    
    if (!groups[baseName]) {
      groups[baseName] = {
        name: baseName,
        items: []
      }
    }
    groups[baseName].items.push(item)
  })
  
  // 只返回包含多个素材的分组
  return Object.values(groups).filter(g => g.items.length > 1)
})

// 过滤后的素材列表
const filteredAssetList = computed(() => {
  if (!selectedGroup.value) {
    return assetList.value
  }
  const group = groupedAssets.value.find(g => g.name === selectedGroup.value)
  return group ? group.items : assetList.value
})

// 上传
const uploadDialogVisible = ref(false)
const uploading = ref(false)
const uploadFileList = ref([])
const uploadRef = ref(null)
const uploadStorageType = ref('local')
const storageConfig = reactive({
  localPath: '',
  serverPath: '',
  serverProtocol: 'sftp',
  serverHost: '',
  serverPort: '22',
  serverUsername: '',
  serverPassword: ''
})

// 服务器配置弹窗
const serverConfigDialogVisible = ref(false)
const serverForm = reactive({
  protocol: 'sftp',
  host: '',
  port: '22',
  username: '',
  password: '',
  remotePath: ''
})
const testingConnection = ref(false)
const testResult = ref(null)

// 打开服务器配置弹窗
const goToServerConfig = () => {
  // 从当前 storageConfig 填充表单
  serverForm.protocol = storageConfig.serverProtocol || 'sftp'
  serverForm.host = storageConfig.serverHost || ''
  serverForm.port = storageConfig.serverPort || '22'
  serverForm.username = storageConfig.serverUsername || ''
  serverForm.password = storageConfig.serverPassword || ''
  serverForm.remotePath = storageConfig.serverPath || ''
  testResult.value = null
  serverConfigDialogVisible.value = true
}

// 测试服务器连接
const testServerConnection = async () => {
  if (!serverForm.host) {
    ElMessage.warning('请输入服务器地址')
    return
  }
  testingConnection.value = true
  testResult.value = null
  try {
    const response = await axios.post('/api/asset/test-connection', {
      protocol: serverForm.protocol,
      host: serverForm.host,
      port: parseInt(serverForm.port) || 22,
      username: serverForm.username,
      password: serverForm.password,
      remotePath: serverForm.remotePath
    })
    const data = response.data
    const msg = data.message || (data.code === 200 ? '连接成功' : '连接失败')
    // 区分：连接成功但目录有问题（警告）、完全失败（错误）
    const isWarning = data.code !== 200 && msg.includes('连接成功')
    testResult.value = {
      success: data.code === 200,
      warning: isWarning,
      message: msg
    }
  } catch (error) {
    testResult.value = {
      success: false,
      message: error.response?.data?.message || '连接失败：无法连接到服务器'
    }
  } finally {
    testingConnection.value = false
  }
}

// 远程文件浏览器
const remoteFileBrowserVisible = ref(false)
const remoteFilesLoading = ref(false)
const remoteFiles = ref([])
const remoteBrowser = reactive({
  protocol: 'sftp',
  host: '',
  port: 22,
  username: '',
  password: '',
  remotePath: '/'
})
const breadcrumbs = ref([])

// 打开远程文件浏览器
const openRemoteFileBrowser = () => {
  remoteBrowser.protocol = storageConfig.serverProtocol || 'sftp'
  remoteBrowser.host = storageConfig.serverHost || ''
  remoteBrowser.port = parseInt(storageConfig.serverPort) || 22
  remoteBrowser.username = storageConfig.serverUsername || ''
  remoteBrowser.password = storageConfig.serverPassword || ''
  remoteBrowser.remotePath = storageConfig.serverPath || '/'
  remoteFileBrowserVisible.value = true
  navigateToPath(remoteBrowser.remotePath)
}

// 从文件浏览器打开服务器配置
const showServerConfigFromBrowser = () => {
  serverForm.protocol = remoteBrowser.protocol
  serverForm.host = remoteBrowser.host
  serverForm.port = String(remoteBrowser.port)
  serverForm.username = remoteBrowser.username
  serverForm.password = remoteBrowser.password
  serverForm.remotePath = remoteBrowser.remotePath
  testResult.value = null
  serverConfigDialogVisible.value = true
}

// 导航到指定路径
const navigateToPath = (path) => {
  remoteBrowser.remotePath = path
  loadRemoteFiles(path)
}

// 加载远程文件列表
const loadRemoteFiles = async (path) => {
  remoteFilesLoading.value = true
  remoteFiles.value = []
  try {
    const response = await axios.post('/api/asset/list-remote', {
      protocol: remoteBrowser.protocol,
      host: remoteBrowser.host,
      port: remoteBrowser.port,
      username: remoteBrowser.username,
      password: remoteBrowser.password,
      remotePath: path
    })
    const data = response.data
    if (data.code === 200) {
      remoteFiles.value = data.data || []
    } else {
      ElMessage.error(data.message || '获取文件列表失败')
    }
  } catch (error) {
    ElMessage.error('获取文件列表失败: ' + (error.response?.data?.message || error.message))
  } finally {
    remoteFilesLoading.value = false
  }
  // 更新面包屑
  updateBreadcrumbs(path)
}

// 更新面包屑
const updateBreadcrumbs = (path) => {
  const crumbs = []
  if (path === '/' || path === '') {
    crumbs.push({ label: '/', path: '/' })
  } else {
    crumbs.push({ label: '/', path: '/' })
    const parts = path.split('/').filter(Boolean)
    let currentPath = ''
    for (const part of parts) {
      currentPath += '/' + part
      crumbs.push({ label: part, path: currentPath })
    }
  }
  breadcrumbs.value = crumbs
}

// 刷新远程文件
const refreshRemoteFiles = () => {
  loadRemoteFiles(remoteBrowser.remotePath)
}

// 文件类型判断
const isImageFile = (name) => /\.(jpg|jpeg|png|gif|bmp|webp|svg)$/i.test(name)
const isVideoFile = (name) => /\.(mp4|avi|mov|mkv|wmv|flv|webm)$/i.test(name)
const isAudioFile = (name) => /\.(mp3|wav|aac|flac|ogg|wma)$/i.test(name)
const isDocFile = (name) => /\.(pdf|doc|docx|xls|xlsx|ppt|pptx|txt|csv)$/i.test(name)

// 格式化文件大小
const formatFileSize = (bytes) => {
  if (bytes === 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  const i = Math.floor(Math.log(bytes) / Math.log(1024))
  return (bytes / Math.pow(1024, i)).toFixed(i > 0 ? 1 : 0) + ' ' + units[i]
}

// 下载远程文件（预留）
const downloadRemoteFile = (file) => {
  ElMessage.info('下载功能开发中: ' + file.name)
}

// 保存服务器配置到后端
const saveServerConfigToBackend = async () => {
  try {
    // 逐个更新配置项
    const configs = [
      { key: 'storage.server_protocol', value: serverForm.protocol },
      { key: 'storage.server_host', value: serverForm.host },
      { key: 'storage.server_port', value: serverForm.port },
      { key: 'storage.server_username', value: serverForm.username },
      { key: 'storage.server_password', value: serverForm.password },
      { key: 'storage.server_path', value: serverForm.remotePath },
    ]
    for (const cfg of configs) {
      await axios.put('/api/config/upsert', {
        configKey: cfg.key,
        configValue: cfg.value
      })
    }
    // 刷新本地缓存
    storageConfig.serverProtocol = serverForm.protocol
    storageConfig.serverHost = serverForm.host
    storageConfig.serverPort = serverForm.port
    storageConfig.serverUsername = serverForm.username
    storageConfig.serverPassword = serverForm.password
    storageConfig.serverPath = serverForm.remotePath
    ElMessage.success('服务器配置已保存')
    serverConfigDialogVisible.value = false
    // 自动打开远程文件浏览器
    openRemoteFileBrowser()
  } catch (error) {
    ElMessage.error('保存配置失败')
  }
}

// 预览
const previewVisible = ref(false)
const previewAsset = ref(null)

// 标签编辑
const tagDialogVisible = ref(false)
const tagSaving = ref(false)
const tagAsset = ref(null)
const editTags = ref([])
const tagInputVisible = ref(false)
const tagInputValue = ref('')
const tagInputRef = ref(null)

// 加载统计
const loadStats = async () => {
  try {
    const data = await assetApi.getAssetStats()
    Object.assign(stats, data)
    stats.totalSizeDisplay = formatFileSize(data.totalSize)
  } catch (error) {
    console.error('加载统计失败:', error)
  }
}

// 加载列表
const loadAssetList = async () => {
  loading.value = true
  try {
    const params = {
      type: filterType.value || undefined,
      keyword: searchForm.keyword || undefined,
      tag: searchForm.tag || undefined,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    const res = await assetApi.getAssetList(params)
    // 拼接文件访问 URL
    const baseUrl = 'http://localhost:8081'
    assetList.value = res.list.map(item => ({
      ...item,
      filePath: item.filePath
        ? (item.filePath.startsWith('/uploads/')
            ? baseUrl + item.filePath
            : baseUrl + '/api/asset/file-proxy?filePath=' + encodeURIComponent(item.filePath))
        : item.filePath,
    }))
    pagination.total = res.total
  } catch (error) {
    ElMessage.error('加载素材列表失败：' + error.message)
  } finally {
    loading.value = false
  }
}

// 按类型筛选
const filterByType = (type) => {
  filterType.value = type
  pagination.pageNum = 1
  loadAssetList()
}

// 搜索
const handleSearch = () => {
  pagination.pageNum = 1
  loadAssetList()
}

// 视图模式切换
const handleViewModeChange = () => {
  selectedIds.value = []
}

// 分页
const handleSizeChange = (size) => {
  pagination.pageSize = size
  loadAssetList()
}

const handlePageChange = (page) => {
  pagination.pageNum = page
  loadAssetList()
}

// 选择
const toggleSelect = (id) => {
  const index = selectedIds.value.indexOf(id)
  if (index > -1) {
    selectedIds.value.splice(index, 1)
  } else {
    selectedIds.value.push(id)
  }
}

const handleSelectionChange = (selection) => {
  selectedIds.value = selection.map(s => s.id)
}

// 上传
const showUploadDialog = async () => {
  uploadFileList.value = []
  // 加载存储配置（包含服务器连接信息）
  try {
    const config = await assetApi.getStorageConfig()
    storageConfig.localPath = config.localPath || '本地默认路径'
    storageConfig.serverPath = config.serverPath || '服务器默认路径'
    storageConfig.serverProtocol = config.serverProtocol || 'sftp'
    storageConfig.serverHost = config.serverHost || ''
    storageConfig.serverPort = config.serverPort || '22'
    storageConfig.serverUsername = config.serverUsername || ''
    storageConfig.serverPassword = config.serverPassword || ''
    // 默认使用配置中的存储提供商
    uploadStorageType.value = config.storageProvider || 'local'
  } catch (e) {
    console.error('加载存储配置失败', e)
  }
  uploadDialogVisible.value = true
}

const handleFileChange = (file, files) => {
  uploadFileList.value = files
}

const handleFileRemove = (file, files) => {
  uploadFileList.value = files
}

const confirmUpload = async () => {
  if (uploadFileList.value.length === 0) {
    ElMessage.warning('请选择要上传的文件')
    return
  }

  // 服务器模式验证配置
  if (uploadStorageType.value === 'server') {
    if (!storageConfig.serverHost) {
      ElMessage.warning('服务器未配置，请先在配置管理中填写服务器连接信息')
      return
    }
  }

  uploading.value = true
  let successCount = 0
  let failCount = 0
  try {
    for (const file of uploadFileList.value) {
      try {
        const params = { storageType: uploadStorageType.value }
        // 服务器模式传递连接配置
        if (uploadStorageType.value === 'server') {
          params.serverConfig = {
            protocol: storageConfig.serverProtocol,
            host: storageConfig.serverHost,
            port: storageConfig.serverPort,
            username: storageConfig.serverUsername,
            password: storageConfig.serverPassword,
            remotePath: storageConfig.serverPath
          }
        }
        await assetApi.uploadFile(file.raw || file, params)
        successCount++
      } catch (error) {
        failCount++
        console.error('上传文件失败:', file.name, error)
      }
    }
    if (failCount === 0) {
      ElMessage.success(`成功上传 ${successCount} 个文件`)
      uploadDialogVisible.value = false
    } else {
      ElMessage.warning(`上传完成：成功 ${successCount} 个，失败 ${failCount} 个`)
    }
    loadAssetList()
    loadStats()
  } catch (error) {
    ElMessage.error('上传失败：' + error.message)
  } finally {
    uploading.value = false
  }
}

// 预览
const handlePreview = (item) => {
  previewAsset.value = item
  previewVisible.value = true
}

// 播放视频
const playVideo = (item) => {
  // 打开预览弹窗播放视频
  previewAsset.value = item
  previewVisible.value = true
}

// 视频播放器引用
const videoPlayers = ref([])
const previewVideoPlayer = ref(null)

// 停止预览视频
const stopPreviewVideo = () => {
  if (previewVideoPlayer.value) {
    previewVideoPlayer.value.pause()
    previewVideoPlayer.value.currentTime = 0
  }
}

// 删除
const handleDelete = async (item) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除 "${item.fileName}" 吗？`,
      '确认删除',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    await assetApi.deleteAsset(item.id)
    ElMessage.success('删除成功')
    loadAssetList()
    loadStats()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败：' + error.message)
    }
  }
}

// 批量删除
const handleBatchDelete = async () => {
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedIds.value.length} 个素材吗？`,
      '确认批量删除',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    await assetApi.batchDeleteAssets(selectedIds.value)
    ElMessage.success('批量删除成功')
    selectedIds.value = []
    loadAssetList()
    loadStats()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('批量删除失败：' + error.message)
    }
  }
}

// 标签编辑
const handleEditTags = (item) => {
  tagAsset.value = item
  editTags.value = [...(item.tags || [])]
  tagInputVisible.value = false
  tagInputValue.value = ''
  tagDialogVisible.value = true
}

const showTagInput = () => {
  tagInputVisible.value = true
  nextTick(() => {
    tagInputRef.value?.focus()
  })
}

const addTag = () => {
  const val = tagInputValue.value.trim()
  if (val && !editTags.value.includes(val)) {
    editTags.value.push(val)
  }
  tagInputVisible.value = false
  tagInputValue.value = ''
}

const saveTags = async () => {
  tagSaving.value = true
  try {
    await assetApi.updateAsset(tagAsset.value.id, { tags: editTags.value })
    ElMessage.success('标签保存成功')
    tagDialogVisible.value = false
    loadAssetList()
  } catch (error) {
    ElMessage.error('保存失败：' + error.message)
  } finally {
    tagSaving.value = false
  }
}

// AI 剪辑
const handleAutoEdit = (item) => {
  editAsset.value = item
  editTaskId.value = null
  editProgress.value = 0
  editStatus.value = { type: 'info', text: '等待开始' }
  editMessage.value = ''
  editOutputUrl.value = ''
  editDialogVisible.value = true
}

const startAutoEdit = async () => {
  editStarting.value = true
  try {
    const response = await fetch('http://localhost:8081/api/video-edit/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        asset_id: editAsset.value.id,
        target_duration: editConfig.targetDuration,
        min_clip_duration: editConfig.minClipDuration,
        max_clip_duration: editConfig.maxClipDuration,
        output_resolution: editConfig.resolution,
        output_fps: editConfig.fps
      })
    })
    const data = await response.json()
    editTaskId.value = data.task_id
    editStatus.value = { type: 'warning', text: '处理中' }
    editMessage.value = data.message

    // 开始轮询进度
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
      const data = await response.json()

      editProgress.value = data.progress
      editStatus.value = getStatusType(data.status)
      editMessage.value = data.message

      if (data.output_url) {
        editOutputUrl.value = 'http://localhost:8081' + data.output_url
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

const getStatusType = (status) => {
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
    a.download = `edited_${editAsset.value.fileName}`
    a.click()
  }
}

// 初始化
onMounted(() => {
  loadStats()
  loadAssetList()
})

// 清理
onUnmounted(() => {
  if (editPollInterval) clearInterval(editPollInterval)
})
</script>

<style scoped>
.asset-manage {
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

/* 统计卡片 */
.stats-row {
  margin-bottom: 20px;
}

.stat-item {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 16px 12px;
  border-radius: 8px;
  background: #f5f7fa;
  cursor: pointer;
  transition: all 0.3s;
  flex-direction: column;
}

.stat-item:hover {
  background: #ecf5ff;
}

.stat-item.active {
  background: #ecf5ff;
  box-shadow: 0 0 0 2px #409eff;
}

.stat-item .el-icon {
  font-size: 20px;
}

.stat-item.video .el-icon { color: #409eff; }
.stat-item.image .el-icon { color: #67c23a; }
.stat-item.audio .el-icon { color: #e6a23c; }
.stat-item.document .el-icon { color: #909399; }

.stat-num {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}

.stat-label {
  font-size: 12px;
  color: #909399;
}

/* 搜索栏 */
.search-card {
  margin-bottom: 20px;
}

/* 分组选择器 */
.group-selector {
  margin-bottom: 16px;
  padding: 12px 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

/* 网格视图 */
.asset-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

/* 视频播放器样式 */
.video-player {
  width: 100%;
  height: 100%;
  object-fit: cover;
  cursor: pointer;
}

.video-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.3s;
}

.video-placeholder:hover {
  background: rgba(255, 255, 255, 0.1);
}

.video-placeholder .play-icon {
  font-size: 48px;
  color: #409eff;
  margin-bottom: 8px;
}

.video-placeholder .play-text {
  font-size: 12px;
  color: #909399;
}

.asset-card {
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  overflow: hidden;
  transition: all 0.3s;
  cursor: pointer;
  background: #fff;
}

.asset-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
}

.asset-card.selected {
  border-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.3);
}

.card-thumb {
  height: 140px;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.card-thumb.video { background: linear-gradient(135deg, #1a1a2e, #16213e); }
.card-thumb.image { background: linear-gradient(135deg, #e8f5e9, #c8e6c9); }
.card-thumb.audio { background: linear-gradient(135deg, #fff3e0, #ffe0b2); }
.card-thumb.document { background: linear-gradient(135deg, #f5f5f5, #e0e0e0); }

.thumb-icon {
  font-size: 48px;
  opacity: 0.6;
}

.card-thumb.video .thumb-icon { color: #409eff; }
.card-thumb.image .thumb-icon { color: #67c23a; }
.card-thumb.audio .thumb-icon { color: #e6a23c; }
.card-thumb.document .thumb-icon { color: #909399; }

.duration-badge {
  position: absolute;
  bottom: 8px;
  right: 8px;
  background: rgba(0, 0, 0, 0.7);
  color: #fff;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  font-family: monospace;
}

.select-checkbox {
  position: absolute;
  top: 8px;
  left: 8px;
}

.card-info {
  padding: 12px;
}

.card-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 4px;
}

.card-meta {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: #909399;
  margin-bottom: 8px;
}

.card-tags {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.tag-item {
  margin-right: 0;
}

.card-actions {
  display: flex;
  justify-content: flex-end;
  padding: 8px 12px;
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
}

/* 列表视图 */
.table-card {
  margin-bottom: 20px;
}

.type-icon-video { color: #409eff; }
.type-icon-image { color: #67c23a; }
.type-icon-audio { color: #e6a23c; }
.type-icon-document { color: #909399; }

/* 分页 */
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
}

/* 上传 */
.storage-selector {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  padding: 10px 14px;
  background: #f5f7fa;
  border-radius: 8px;
}

.storage-label {
  font-size: 14px;
  color: #606266;
  font-weight: 500;
  white-space: nowrap;
}

.storage-path-hint {
  font-size: 12px;
  color: #909399;
  margin-left: auto;
  font-family: 'Consolas', 'Monaco', monospace;
}

.server-config-summary {
  margin-bottom: 16px;
  padding: 10px 14px;
  background: #f0f9eb;
  border: 1px solid #e1f3d8;
  border-radius: 8px;
}

.server-info-row {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #67c23a;
}

.server-info-text {
  font-size: 13px;
  font-family: 'Consolas', 'Monaco', monospace;
  color: #606266;
}

.server-info-user {
  font-size: 12px;
  color: #909399;
  margin-left: 8px;
}

.server-config-warning {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  font-size: 13px;
  color: #e6a23c;
}

.port-hint {
  font-size: 12px;
  color: #909399;
  margin-left: 10px;
}

.test-result {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding: 8px 12px;
  border-radius: 6px;
  font-size: 13px;
}

.test-result.success {
  background: #f0f9eb;
  border: 1px solid #e1f3d8;
  color: #67c23a;
}

.test-result.warning {
  background: #fdf6ec;
  border: 1px solid #faecd8;
  color: #e6a23c;
}

.test-result.error {
  background: #fef0f0;
  border: 1px solid #fde2e2;
  color: #f56c6c;
}

/* 远程文件浏览器 */
.remote-browser-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 6px;
  margin-bottom: 12px;
  color: #606266;
}

.remote-server-info {
  font-size: 13px;
  font-family: 'Consolas', 'Monaco', monospace;
}

.remote-breadcrumb {
  padding: 8px 0;
  border-bottom: 1px solid #ebeef5;
  margin-bottom: 8px;
}

.breadcrumb-link {
  cursor: pointer;
  color: #409eff;
}

.breadcrumb-link.active {
  color: #606266;
  cursor: default;
  font-weight: 600;
}

.remote-file-list {
  max-height: 400px;
  overflow-y: auto;
  border: 1px solid #ebeef5;
  border-radius: 6px;
}

.remote-empty {
  padding: 40px 0;
}

.remote-file-item {
  display: flex;
  align-items: center;
  padding: 8px 12px;
  border-bottom: 1px solid #f0f0f0;
  cursor: default;
  transition: background 0.15s;
}

.remote-file-item:last-child {
  border-bottom: none;
}

.remote-file-item:hover {
  background: #f5f7fa;
}

.remote-file-item.is-dir {
  cursor: pointer;
}

.remote-file-item.is-dir:hover {
  background: #ecf5ff;
}

.file-icon {
  color: #909399;
  margin-right: 10px;
  flex-shrink: 0;
}

.remote-file-item.is-dir .file-icon {
  color: #e6a23c;
}

.file-info {
  flex: 1;
  min-width: 0;
}

.file-name {
  display: block;
  font-size: 14px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.file-actions {
  flex-shrink: 0;
  margin-left: 8px;
}

.remote-footer-info {
  font-size: 12px;
  color: #909399;
}

.upload-area {
  width: 100%;
}

:deep(.el-upload-dragger) {
  width: 100%;
}

/* 预览 */
.preview-content {
  text-align: center;
}

.preview-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 40px;
  color: #909399;
  background: #f5f7fa;
  border-radius: 8px;
  margin-bottom: 20px;
}

.preview-placeholder p {
  margin: 0;
}

.preview-meta {
  font-size: 13px;
  color: #c0c4cc;
}

.preview-desc {
  margin-top: 20px;
  text-align: left;
}

/* 标签编辑 */
.tag-editor {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

/* AI 剪辑 */
.slider-value {
  margin-left: 12px;
  color: #409eff;
  font-weight: 500;
}

.duration-range {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.duration-range span {
  font-size: 13px;
  color: #606266;
}

.edit-progress {
  margin-top: 20px;
}

.progress-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.progress-title {
  font-weight: 500;
  color: #303133;
}

.progress-message {
  margin-top: 8px;
  color: #909399;
  font-size: 13px;
}

.edit-result {
  margin-top: 20px;
  text-align: center;
}

.edit-result h4 {
  color: #67c23a;
  margin-bottom: 12px;
}
</style>
