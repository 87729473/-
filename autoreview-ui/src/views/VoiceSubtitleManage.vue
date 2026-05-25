<template>
  <div class="voice-subtitle-page">
    <el-tabs v-model="activeTab" type="border-card">
      <!-- ===== 配音管理 ===== -->
      <el-tab-pane label="配音管理" name="voice">
        <el-row :gutter="20">
          <!-- 左：音色试听 -->
          <el-col :span="14">
            <el-card shadow="never">
              <template #header><div class="card-header"><span>🔊 音色试听</span></div></template>

              <el-form label-width="80px">
                <el-form-item label="TTS引擎">
                  <el-radio-group v-model="currentProvider" size="small" @change="onProviderChange">
                    <el-radio-button v-for="p in providers" :key="p.id" :value="p.id"
                      :disabled="!p.ready">
                      {{ p.name }}
                    </el-radio-button>
                  </el-radio-group>
                </el-form-item>

                <el-form-item label="选择音色">
                  <!-- Edge 音色 -->
                  <el-radio-group v-model="voiceForm.voiceCode" size="small" v-if="currentProvider === 'edge'">
                    <el-radio-button v-for="v in voices" :key="v.id" :value="v.code">
                      {{ v.name }}
                    </el-radio-button>
                  </el-radio-group>
                  <!-- 豆包音色下拉 -->
                  <div v-else-if="currentProvider === 'doubao'" style="display:flex;gap:8px;flex-wrap:wrap">
                    <span v-for="cat in doubaoCategories" :key="cat" style="font-size:12px;color:#999">{{ cat }}</span>
                    <el-select v-model="voiceForm.voiceCode" filterable placeholder="搜索豆包音色" style="width:320px"
                      popper-class="doubao-voice-dropdown">
                      <el-option-group v-for="cat in doubaoCategories" :key="cat" :label="cat">
                        <el-option v-for="v in doubaoByCat[cat]" :key="v.code" :label="v.name + ' (' + v.gender + ')'" :value="v.code">
                          <span>{{ v.name }}</span>
                          <el-tag size="small" :type="v.gender==='女'?'danger':'primary'" style="float:right">{{ v.gender }}</el-tag>
                        </el-option>
                      </el-option-group>
                    </el-select>
                  </div>
                  <!-- IndexTTS 音色网格 -->
                  <div v-else-if="currentProvider === 'indextts'" style="display:flex;flex-wrap:wrap;gap:6px;max-height:200px;overflow-y:auto">
                    <el-button v-for="v in indexttsVoices" :key="v.code"
                      :type="voiceForm.voiceCode === v.code ? 'primary' : ''" size="small"
                      @click="voiceForm.voiceCode = v.code">
                      {{ v.name?.replace(/\.\w+$/, '') }}
                    </el-button>
                  </div>
                </el-form-item>

                <el-form-item label="语速">
                  <el-slider v-model="voiceForm.rate" :min="-50" :max="50" :step="5"
                    :marks="rateMarks" show-input style="width: 300px" />
                </el-form-item>

                <el-form-item label="音量">
                  <el-slider v-model="voiceForm.volume" :min="-50" :max="50" :step="5"
                    :marks="volMarks" show-input style="width: 300px" />
                </el-form-item>

                <el-form-item label="试听文本">
                  <el-input v-model="voiceForm.text" type="textarea" :rows="4"
                    placeholder="输入要试听的文本内容..." />
                </el-form-item>

                <el-form-item>
                  <el-button type="primary" :loading="ttsLoading" @click="previewVoice">
                    <el-icon><VideoPlay /></el-icon> 试听
                  </el-button>
                  <el-button v-if="ttsAudioUrl" @click="stopPreview">
                    <el-icon><VideoPause /></el-icon> 停止
                  </el-button>
                </el-form-item>
              </el-form>

              <audio v-if="ttsAudioUrl" ref="ttsPlayer" :src="ttsAudioUrl" controls
                style="width:100%;margin-top:10px" @ended="ttsAudioUrl=''" />
            </el-card>
          </el-col>

          <!-- 右：音色列表 -->
          <el-col :span="10">
            <el-card shadow="never">
              <template #header><div class="card-header"><span>📋 {{ currentProvider === 'edge' ? '可用音色' : '豆包音色库' }}</span></div></template>

              <!-- Edge 音色 -->
              <template v-if="currentProvider === 'edge'">
                <div v-for="v in voices" :key="v.id" class="voice-card"
                  :class="{ active: voiceForm.voiceCode === v.code }"
                  @click="voiceForm.voiceCode = v.code">
                  <div class="voice-info">
                    <span class="voice-gender" :class="'gender-' + v.gender">{{ v.gender }}</span>
                    <strong>{{ v.name.replace(/\(.*\)/, '') }}</strong>
                    <span class="voice-style">{{ v.tag }}</span>
                  </div>
                  <el-tag size="small" type="info">{{ v.code }}</el-tag>
                </div>
              </template>

              <!-- 豆包音色 -->
              <template v-else-if="currentProvider === 'doubao'">
                <div style="max-height:400px;overflow-y:auto;padding-right:4px">
                  <div v-for="cat in doubaoCategories" :key="cat" style="margin-bottom:12px">
                    <el-divider content-position="left" style="margin:8px 0;font-size:12px">
                      <el-tag size="small" :type="cat === '角色' ? 'danger' : cat === 'IP仿音' ? 'warning' : cat === '豆包2.0' ? '' : 'info'">{{ cat }}</el-tag>
                    </el-divider>
                    <div v-for="v in doubaoByCat[cat]" :key="v.code" class="voice-card"
                      :class="{ active: voiceForm.voiceCode === v.code }"
                      @click="voiceForm.voiceCode = v.code">
                      <div class="voice-info">
                        <span class="voice-gender" :class="'gender-' + v.gender">{{ v.gender }}</span>
                        <strong>{{ v.name }}</strong>
                      </div>
                      <span style="font-size:11px;color:#999">{{ v.code.substring(0,30) }}...</span>
                    </div>
                  </div>
                </div>
              </template>

              <!-- IndexTTS 音色 + 上传 -->
              <template v-else-if="currentProvider === 'indextts'">
                <div style="margin-bottom:12px">
                  <el-upload
                    :http-request="handleIndexttsUpload"
                    :show-file-list="false"
                    accept=".wav,.mp3,.m4a,.ogg"
                    style="width:100%"
                  >
                    <el-button type="primary" size="small" style="width:100%" :loading="indexttsUploading">
                      + 上传音频创建新音色
                    </el-button>
                  </el-upload>
                  <span style="font-size:11px;color:#999;margin-top:4px;display:block">上传 5-15 秒人声样本自动克隆</span>
                </div>
                <div style="max-height:300px;overflow-y:auto;padding-right:4px">
                  <div v-for="v in indexttsVoices" :key="v.code" class="voice-card"
                    :class="{ active: voiceForm.voiceCode === v.code }"
                    @click="voiceForm.voiceCode = v.code">
                    <div class="voice-info">
                      <strong>{{ v.name?.replace(/\.\w+$/, '') }}</strong>
                    </div>
                    <div style="display:flex;align-items:center;gap:4px">
                      <span style="font-size:10px;color:#999">{{ v.code }}</span>
                      <el-button size="small" type="danger" link @click.stop="deleteIndexttsVoice(v.code, $event)"
                        :loading="deletingVoice === v.code">
                        <el-icon><Delete /></el-icon>
                      </el-button>
                    </div>
                  </div>
                </div>
              </template>
            </el-card>
          </el-col>
        </el-row>

        <!-- 脚本模版 -->
        <el-card shadow="never" style="margin-top:16px">
          <template #header>
            <div class="card-header">
              <span>📝 配音脚本模版</span>
              <span class="card-hint">点击模版填入试听框</span>
            </div>
          </template>
          <el-row :gutter="16">
            <el-col v-for="tpl in scriptTemplates" :key="tpl.id" :span="8" style="margin-bottom:12px">
              <div class="template-card" @click="applyTemplate(tpl)">
                <el-tag size="small" type="primary">{{ tpl.type }}</el-tag>
                <strong style="margin-left:8px">{{ tpl.title }}</strong>
                <p class="template-preview">{{ tpl.content.substring(0, 60) }}...</p>
              </div>
            </el-col>
          </el-row>
        </el-card>

        <!-- 豆包 TTS 配置 -->
        <el-card shadow="never" style="margin-top:16px">
          <template #header>
            <div class="card-header">
              <span>⚙️ 豆包 TTS 配置</span>
              <el-tag size="small" :type="doubaoConfig.loaded && doubaoConfig.appid ? 'success' : 'warning'">
                {{ doubaoConfig.loaded && doubaoConfig.appid ? '已配置' : '未配置' }}
              </el-tag>
            </div>
          </template>
          <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px">
            在<a href="https://console.volcengine.com/speech/service/8" target="_blank" style="color:#409eff">火山引擎控制台</a> → 语音合成 → 创建应用，获取 AppId 和 Access Token。配置将保存到数据库。
          </el-alert>
          <el-form :model="doubaoConfig" label-width="100px" size="small">
            <el-form-item label="AppId" required>
              <el-input v-model="doubaoConfig.appid" placeholder="输入豆包应用的 AppId" />
            </el-form-item>
            <el-form-item label="Access Token" required>
              <el-input v-model="doubaoConfig.token" type="password" show-password placeholder="输入 Access Token" />
            </el-form-item>
            <el-form-item label="Cluster">
              <el-input v-model="doubaoConfig.cluster" placeholder="默认 volcano_tts" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="doubaoSaving" @click="saveDoubaoConfig">
                保存配置
              </el-button>
              <el-button @click="testDoubaoConnection" :loading="doubaoTesting" :disabled="!doubaoConfig.appid">
                测试连接
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- ===== 字幕管理 ===== -->
      <el-tab-pane label="字幕管理" name="subtitle">
        <el-row :gutter="20">
          <!-- 左：字幕编辑 -->
          <el-col :span="16">
            <el-card shadow="never">
              <template #header>
                <div class="card-header">
                  <span>✏️ 字幕编辑器</span>
                  <div>
                    <el-button size="small" @click="addSubtitleRow">+ 添加条目</el-button>
                    <el-button size="small" type="success" @click="exportSrt" :disabled="subtitles.length===0">导出 SRT</el-button>
                    <el-button size="small" @click="parseSrtDialog = true">导入 SRT</el-button>
                  </div>
                </div>
              </template>

              <el-table :data="subtitles" border size="small" max-height="400">
                <el-table-column type="index" width="50" label="#" />
                <el-table-column prop="start" label="开始时间" width="130">
                  <template #default="{ row }">
                    <el-input v-model="row.start" size="small" placeholder="00:00:00,000" />
                  </template>
                </el-table-column>
                <el-table-column prop="end" label="结束时间" width="130">
                  <template #default="{ row }">
                    <el-input v-model="row.end" size="small" placeholder="00:00:00,000" />
                  </template>
                </el-table-column>
                <el-table-column prop="text" label="字幕内容">
                  <template #default="{ row }">
                    <el-input v-model="row.text" size="small" placeholder="字幕文本" />
                  </template>
                </el-table-column>
                <el-table-column width="60">
                  <template #default="{ $index }">
                    <el-button size="small" type="danger" :icon="Delete" circle @click="subtitles.splice($index,1)" />
                  </template>
                </el-table-column>
              </el-table>

              <div v-if="subtitles.length === 0" class="empty-hint">暂无字幕条目，点击"添加条目"或"导入 SRT"开始编辑</div>
            </el-card>
          </el-col>

          <!-- 右：样式预览 -->
          <el-col :span="8">
            <el-card shadow="never">
              <template #header><div class="card-header"><span>🎨 字幕样式</span></div></template>

              <!-- 字体选择 -->
              <div style="margin-bottom:12px">
                <span style="font-size:12px;color:#999;display:block;margin-bottom:6px">字体</span>
                <div v-for="cat in fontCategories" :key="cat" style="margin-bottom:4px">
                  <el-tag size="small" style="margin-bottom:4px">{{ cat }}</el-tag>
                  <div style="display:flex;flex-wrap:wrap;gap:4px">
                    <el-button v-for="f in fontsByCat[cat]" :key="f.id" size="small"
                      :type="previewFont === f.id ? 'primary' : ''" plain
                      @click="previewFont = f.id"
                      :title="f.family">
                      {{ f.name }}
                    </el-button>
                  </div>
                </div>
              </div>

              <el-divider style="margin:8px 0" />

              <!-- 样式选择 -->
              <div style="margin-bottom:12px">
                <span style="font-size:12px;color:#999;display:block;margin-bottom:6px">样式预设</span>
                <div style="display:flex;flex-wrap:wrap;gap:6px">
                  <div v-for="s in subtitleStyles" :key="s.id" class="style-chip"
                    :class="{ active: previewStyle === s.id }"
                    @click="previewStyle = s.id">
                    <div class="chip-dot" :style="{ background: s.color, boxShadow: '0 0 6px '+s.color }" />
                    <span class="chip-name">{{ s.name }}</span>
                    <span class="chip-effect">{{ s.effect }}</span>
                  </div>
                </div>
              </div>

              <el-divider style="margin:8px 0" />

              <!-- 实时预览 -->
              <div class="subtitle-preview" :style="previewStyleObj">
                <p>{{ previewStyleText }}</p>
                <p>{{ previewStyleText2 }}</p>
              </div>

              <div style="margin-top:8px;display:flex;gap:8px;font-size:11px;color:#666">
                <span>{{ previewFontObj?.name || '微软雅黑' }}</span>
                <span>{{ previewStyleObjMeta?.fontSize || '22px' }}</span>
              </div>
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>

    <!-- SRT 导入对话框 -->
    <el-dialog v-model="parseSrtDialog" title="导入 SRT 字幕" width="600px">
      <el-input v-model="srtContent" type="textarea" :rows="12"
        placeholder="粘贴 SRT 字幕内容..." />
      <template #footer>
        <el-button @click="parseSrtDialog = false">取消</el-button>
        <el-button type="primary" @click="importSrt">导入解析</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { VideoPlay, VideoPause, Delete } from '@element-plus/icons-vue'
import axios from 'axios'

const API = 'http://localhost:8081/api/voice-subtitle'

const activeTab = ref('voice')
const ttsLoading = ref(false)
const ttsAudioUrl = ref('')
const ttsPlayer = ref(null)

// TTS 引擎
const providers = ref([])
const currentProvider = ref('edge')

// ===== 配音 =====
const voices = ref([])
const doubaoVoices = ref([])
const voiceForm = ref({ voiceCode: 'zh-CN-XiaoxiaoNeural', rate: 0, volume: 0, text: '你好，欢迎使用AutoReview智能配音系统。' })
const scriptTemplates = ref([])

// 豆包音色分类
const doubaoCategories = computed(() => [...new Set(doubaoVoices.value.map(v => v.cat))])
const doubaoByCat = computed(() => {
  const map = {}
  doubaoVoices.value.forEach(v => {
    if (!map[v.cat]) map[v.cat] = []
    map[v.cat].push(v)
  })
  return map
})

const rateMarks = { '-50': '慢', 0: '标准', 50: '快' }
const volMarks = { '-50': '轻', 0: '标准', 50: '响' }

// 豆包配置
const doubaoConfig = reactive({ appid: '', token: '', cluster: 'volcano_tts', loaded: false })
const doubaoSaving = ref(false)
const doubaoTesting = ref(false)

const loadDoubaoConfig = async () => {
  try {
    const res = await axios.get(API + '/doubao-config')
    if (res.data.code === 200 && res.data.data) {
      doubaoConfig.appid = res.data.data.appid || ''
      doubaoConfig.token = res.data.data.tokenFull || ''
      doubaoConfig.cluster = res.data.data.cluster || 'volcano_tts'
      doubaoConfig.loaded = true
    }
  } catch (e) { console.error('加载豆包配置失败', e) }
}

const saveDoubaoConfig = async () => {
  if (!doubaoConfig.appid.trim() || !doubaoConfig.token.trim()) {
    ElMessage.warning('AppId 和 Token 不能为空')
    return
  }
  doubaoSaving.value = true
  try {
    const res = await axios.post(API + '/doubao-config', {
      appid: doubaoConfig.appid.trim(),
      token: doubaoConfig.token.trim(),
      cluster: doubaoConfig.cluster.trim() || 'volcano_tts'
    })
    if (res.data.code === 200) {
      ElMessage.success('豆包 TTS 配置已保存到数据库')
      doubaoConfig.loaded = true
      // 重新加载 engine 列表以更新 doubao 状态
      const pRes = await axios.get(API + '/providers')
      if (pRes.data.code === 200) providers.value = pRes.data.data
    } else {
      ElMessage.error(res.data.message || '保存失败')
    }
  } catch (e) {
    ElMessage.error('保存失败: ' + e.message)
  } finally { doubaoSaving.value = false }
}

const testDoubaoConnection = async () => {
  doubaoTesting.value = true
  try {
    const res = await axios.post(API + '/tts-preview', {
      provider: 'doubao',
      voice: doubaoVoices.value[0]?.code || 'zh_female_vv_mars_bigtts',
      text: '豆包TTS连接测试成功。'
    })
    if (res.data.code === 200) {
      ElMessage.success('豆包 TTS 连接正常！')
    } else {
      ElMessage.error(res.data.message || '连接失败')
    }
  } catch (e) {
    ElMessage.error('连接测试失败: ' + e.message)
  } finally { doubaoTesting.value = false }
}

const previewVoice = async () => {
  if (!voiceForm.value.text.trim()) { ElMessage.warning('请输入试听文本'); return }
  ttsLoading.value = true
  try {
    const res = await axios.post(API + '/tts-preview', {
      provider: currentProvider.value,
      voice: voiceForm.value.voiceCode,
      text: voiceForm.value.text,
      rate: voiceForm.value.rate + '%',
      volume: voiceForm.value.volume + '%'
    })
    if (res.data.code === 200 && res.data.data) {
      ttsAudioUrl.value = res.data.data.url || res.data.data
    } else {
      ElMessage.error(res.data.message || 'TTS生成失败')
    }
  } catch (e) {
    ElMessage.error('TTS请求失败: ' + e.message)
  } finally { ttsLoading.value = false }
}

const onProviderChange = async (provider) => {
  try {
    const res = await axios.get(API + '/voices', { params: { provider } })
    if (res.data.code === 200) {
      if (provider === 'edge') {
        voices.value = res.data.data
        voiceForm.value.voiceCode = voices.value[0]?.code || ''
      } else if (provider === 'doubao') {
        doubaoVoices.value = res.data.data
        voiceForm.value.voiceCode = doubaoVoices.value[0]?.code || ''
      } else if (provider === 'indextts') {
        indexttsVoices.value = res.data.data
        voiceForm.value.voiceCode = indexttsVoices.value[0]?.code || ''
      }
    }
  } catch (e) { console.error(e) }
}

// IndexTTS
const indexttsVoices = ref([])
const indexttsUploading = ref(false)
const deletingVoice = ref(null)

const deleteIndexttsVoice = async (voiceId, event) => {
  event.stopPropagation()
  deletingVoice.value = voiceId
  try {
    await ElMessageBox.confirm('确定删除该音色？此操作不可恢复', '删除音色', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
    })
    const res = await axios.delete(API + '/indextts-voice/' + encodeURIComponent(voiceId))
    if (res.data.code === 200) {
      ElMessage.success('音色已删除')
      await onProviderChange('indextts')
    } else {
      ElMessage.error(res.data.message || '删除失败')
    }
  } catch (e) {
    if (e !== 'cancel') ElMessage.error('删除失败: ' + e.message)
  } finally { deletingVoice.value = null }
}

const handleIndexttsUpload = async (options) => {
  const { file } = options
  indexttsUploading.value = true
  try {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('name', file.name.replace(/\.[^/.]+$/, ''))
    const res = await axios.post(API + '/indextts-upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    if (res.data.code === 200) {
      ElMessage.success(res.data.data?.message || '音色创建成功！')
      await onProviderChange('indextts')
    } else {
      ElMessage.error(res.data.message || '音色创建失败')
    }
  } catch (e) {
    ElMessage.error('创建失败: ' + e.message)
  } finally { indexttsUploading.value = false }
}

const stopPreview = () => {
  if (ttsPlayer.value) { ttsPlayer.value.pause(); ttsPlayer.value.currentTime = 0 }
  ttsAudioUrl.value = ''
}

const applyTemplate = (tpl) => {
  voiceForm.value.text = tpl.content
  ElMessage.success('已填入: ' + tpl.title)
}

// ===== 字幕 =====
const subtitles = ref([])
const previewStyle = ref(0)
const previewFont = ref('msyh')
const subtitleStyles = ref([])
const subtitleFonts = ref([])
const parseSrtDialog = ref(false)
const srtContent = ref('')

const fontCategories = computed(() => [...new Set(subtitleFonts.value.map(f => f.cat))])
const fontsByCat = computed(() => {
  const map = {}
  subtitleFonts.value.forEach(f => {
    if (!map[f.cat]) map[f.cat] = []
    map[f.cat].push(f)
  })
  return map
})
const previewFontObj = computed(() => subtitleFonts.value.find(f => f.id === previewFont.value))

const previewStyleObj = computed(() => {
  const s = subtitleStyles.value.find(x => x.id === previewStyle.value)
  const f = previewFontObj.value
  const fontFamily = f ? f.family : (s ? s.fontFamily : 'Microsoft YaHei')
  const fontSize = s ? s.fontSize : '22px'
  if (!s) return { color: '#FFFFFF', textShadow: '1px 1px 2px #000', fontSize, fontFamily }
  const shadow = s.outline && s.outline !== 'none'
    ? `1px 1px 0 ${s.outline}, -1px -1px 0 ${s.outline}, 1px -1px 0 ${s.outline}, -1px 1px 0 ${s.outline}`
    : '1px 1px 2px #000'
  return {
    color: s.color,
    fontSize: fontSize,
    fontFamily: fontFamily,
    textShadow: shadow,
    background: s.bgColor || 'transparent'
  }
})
const previewStyleObjMeta = computed(() => subtitleStyles.value.find(x => x.id === previewStyle.value))
const previewStyleText = computed(() => {
  const s = subtitleStyles.value.find(x => x.id === previewStyle.value)
  return s ? s.previewText : '预览字幕'
})
const previewStyleText2 = 'AutoReview 智能字幕系统'

const addSubtitleRow = () => {
  const last = subtitles.value[subtitles.value.length - 1]
  const start = last ? last.end : '00:00:00,000'
  const end = shiftTime(start, 3)
  subtitles.value.push({ start, end, text: '' })
}

const shiftTime = (time, addSec) => {
  const m = time.match(/(\d+):(\d+):(\d+)[,.](\d+)/)
  if (!m) return '00:00:03,000'
  let h = +m[1], min = +m[2], s = +m[3], ms = +m[4]
  s += addSec
  if (s >= 60) { min++; s -= 60 }
  if (min >= 60) { h++; min -= 60 }
  return `${String(h).padStart(2,'0')}:${String(min).padStart(2,'0')}:${String(s).padStart(2,'0')},${String(ms).padStart(3,'0')}`
}

const exportSrt = () => {
  let srt = ''
  subtitles.value.forEach((sub, i) => {
    srt += `${i + 1}\n${sub.start} --> ${sub.end}\n${sub.text}\n\n`
  })
  const blob = new Blob([srt], { type: 'text/plain;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = 'subtitles.srt'
  a.click()
  ElMessage.success('SRT 文件已导出')
}

const importSrt = async () => {
  if (!srtContent.value.trim()) { ElMessage.warning('请粘贴 SRT 内容'); return }
  try {
    const res = await axios.post(API + '/parse-srt', { content: srtContent.value })
    if (res.data.code === 200) {
      subtitles.value = res.data.data
      ElMessage.success(`导入成功，共 ${res.data.data.length} 条字幕`)
      parseSrtDialog.value = false
    } else {
      ElMessage.error(res.data.message || '解析失败')
    }
  } catch (e) {
    ElMessage.error('解析请求失败')
  }
}

// ===== 数据加载 =====
onMounted(async () => {
  try {
    const [pRes, vRes, tRes, sRes, fRes] = await Promise.all([
      axios.get(API + '/providers'),
      axios.get(API + '/voices', { params: { provider: 'edge' } }),
      axios.get(API + '/script-templates'),
      axios.get(API + '/subtitle-styles'),
      axios.get(API + '/subtitle-fonts')
    ])
    if (pRes.data.code === 200) {
      providers.value = pRes.data.data
      const doubaoReady = pRes.data.data.find(x => x.id === 'doubao')?.ready
      if (doubaoReady) currentProvider.value = 'doubao'
    }
    if (vRes.data.code === 200) voices.value = vRes.data.data
    if (tRes.data.code === 200) scriptTemplates.value = tRes.data.data
    if (sRes.data.code === 200) subtitleStyles.value = sRes.data.data
    if (fRes.data.code === 200) subtitleFonts.value = fRes.data.data

    // 预加载豆包音色列表
    const dvRes = await axios.get(API + '/voices', { params: { provider: 'doubao' } })
    if (dvRes.data.code === 200) doubaoVoices.value = dvRes.data.data

    // 预加载 IndexTTS 音色
    try {
      const ivRes = await axios.get(API + '/voices', { params: { provider: 'indextts' } })
      if (ivRes.data.code === 200) indexttsVoices.value = ivRes.data.data
    } catch (e) {}

    // 加载豆包配置
    await loadDoubaoConfig()
  } catch (e) { console.error('加载数据失败', e) }
})
</script>

<style scoped>
.voice-subtitle-page { padding: 0; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.card-hint { color: #999; font-size: 12px; }

.voice-card { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px;
  border: 1px solid #e8e8e8; border-radius: 6px; margin-bottom: 8px; cursor: pointer; transition: .2s; }
.voice-card:hover { border-color: #409eff; background: #f0f7ff; }
.voice-card.active { border-color: #409eff; background: #e6f4ff; }
.voice-gender { display: inline-block; padding: 1px 8px; border-radius: 3px; font-size: 11px; margin-right: 8px; }
.gender-女 { background: #fff0f5; color: #e8398e; }
.gender-男 { background: #e6f4ff; color: #1677ff; }
.gender-AI { background: #f0f5ff; color: #722ed1; }
.voice-style { color: #999; font-size: 12px; margin-left: 8px; }

.template-card { padding: 12px; border: 1px solid #e8e8e8; border-radius: 6px; cursor: pointer; transition: .2s; }
.template-card:hover { border-color: #409eff; background: #f0f7ff; }
.template-preview { color: #666; font-size: 13px; margin-top: 6px; }

.subtitle-preview { padding: 40px 20px; border-radius: 8px; text-align: center;
  min-height: 120px; display: flex; flex-direction: column; justify-content: center; gap: 12px; }
.subtitle-preview p { margin: 0; }

/* 样式芯片 */
.style-chip { display: inline-flex; align-items: center; gap: 4px; padding: 4px 10px;
  border: 1.5px solid #e0e0e0; border-radius: 20px; cursor: pointer; transition: .2s;
  white-space: nowrap; }
.style-chip:hover { border-color: #409eff; background: #ecf5ff; }
.style-chip.active { border-color: #409eff; background: #d9ecff; box-shadow: 0 0 6px rgba(64,158,255,.3); }
.chip-dot { width: 12px; height: 12px; border-radius: 50%; flex-shrink: 0; }
.chip-name { font-size: 12px; font-weight: 500; }
.chip-effect { font-size: 10px; color: #999; }

.style-card { display: flex; align-items: center; gap: 10px; padding: 8px 10px;
  border: 1px solid #e8e8e8; border-radius: 6px; margin-bottom: 8px; cursor: pointer; transition: .2s; }
.style-card:hover, .style-card.active { border-color: #409eff; background: #f0f7ff; }
.style-dot { width: 16px; height: 16px; border-radius: 50%; border: 2px solid rgba(0,0,0,.1); }

.empty-hint { text-align: center; padding: 40px; color: #999; font-size: 14px; }
</style>
