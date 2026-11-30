<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">扫码查询</div>
        <div class="page-desc">摄像头扫码或手动输入，快速定位样品</div>
      </div>
    </div>

    <el-row :gutter="16">
      <!-- 摄像头扫码区 -->
      <el-col :span="12">
        <div class="sf-card">
          <div class="card-title">摄像头扫码</div>
          <div class="scan-box">
            <div v-if="!scanning" class="scan-placeholder">
              <el-icon :size="40"><Camera /></el-icon>
              <p>点击下方按钮启动摄像头</p>
              <el-button type="primary" @click="startScan">
                <el-icon><VideoCamera /></el-icon>&nbsp;开始扫码
              </el-button>
            </div>
            <div v-else class="scan-live">
              <div ref="readerRef" class="reader"></div>
              <el-button class="stop-btn" @click="stopScan">停止扫码</el-button>
            </div>
          </div>
        </div>
      </el-col>

      <!-- 手动查询区 -->
      <el-col :span="12">
        <div class="sf-card">
          <div class="card-title">手动查询</div>
          <div class="scan-area">
            <el-input
              v-model="token"
              placeholder="粘贴二维码标识或样品编号"
              clearable
              @keyup.enter="search"
            >
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-button type="primary" @click="search">查询</el-button>
          </div>
          <div class="hint">
            <p>提示：</p>
            <ul>
              <li>扫码识别的是样品二维码中的随机标识，不包含敏感检测数据</li>
              <li>也可直接输入样品编号（如 SMP202611300001）查询</li>
              <li>扫码仅返回样品基本信息，敏感数据需登录后按权限获取</li>
            </ul>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 查询结果 -->
    <div v-if="result" class="sf-card result-card">
      <div class="card-title">样品信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="样品编号">{{ result.sampleCode }}</el-descriptions-item>
        <el-descriptions-item label="样品名称">{{ result.sampleName }}</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <StatusTag :status="result.currentStatus" />
        </el-descriptions-item>
      </el-descriptions>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import { Html5Qrcode } from 'html5-qrcode'
import StatusTag from '@/components/StatusTag.vue'

const token = ref('')
const result = ref<any>(null)
const scanning = ref(false)
const readerRef = ref<HTMLElement>()
let scanner: Html5Qrcode | null = null

async function startScan() {
  try {
    scanner = new Html5Qrcode('reader')
    scanning.value = true
    await scanner.start(
      { facingMode: 'environment' }, // 后置摄像头
      { fps: 10, qrbox: { width: 220, height: 220 } },
      onScanSuccess,
      () => {} // 解码失败回调，忽略
    )
  } catch (err: any) {
    scanning.value = false
    ElMessage.error('无法启动摄像头：' + (err?.message || '请检查摄像头权限'))
  }
}

async function onScanSuccess(decodedText: string) {
  // 解码成功，自动停止扫码并查询
  stopScan()
  // 从二维码内容中提取 token（内容形如 http://.../#/sample/scan/{token}）
  const matched = decodedText.match(/scan\/([^?#]+)/)
  const extracted = matched ? matched[1] : decodedText
  token.value = extracted
  ElMessage.success('扫码成功，正在查询样品')
  await search()
}

async function stopScan() {
  if (scanner) {
    try {
      await scanner.stop()
      scanner.clear()
    } catch (e) {
      // 忽略停止异常
    }
    scanner = null
  }
  scanning.value = false
}

async function search() {
  if (!token.value.trim()) {
    ElMessage.warning('请输入二维码标识或样品编号')
    return
  }
  const t = token.value.trim()
  result.value = null
  try {
    // 生成一次性 nonce 防重放
    const nonce = 'scan-' + Date.now() + '-' + Math.random().toString(36).slice(2)
    const scanData: any = await request({
      url: '/credential/scan',
      method: 'post',
      params: { token: t, nonce }
    })
    if (scanData.code !== 'SUCCESS') {
      ElMessage.warning(scanData.message || '扫描验证未通过')
      return
    }
    // 验证通过后，根据绑定类型拉取业务对象详情
    if (scanData.bizType === 'SAMPLE' && scanData.bizId) {
      result.value = await request({ url: `/sample/${scanData.bizId}` })
    } else {
      result.value = scanData
    }
  } catch (e) {
    result.value = null
  }
}

onBeforeUnmount(() => {
  stopScan()
})
</script>

<style scoped>
.card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  margin-bottom: 16px;
}
.scan-box {
  min-height: 300px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.scan-placeholder {
  text-align: center;
  color: var(--slate-400);
}
.scan-placeholder p {
  margin: 12px 0 16px;
  font-size: 13px;
}
.scan-live {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}
.reader {
  width: 100%;
  max-width: 360px;
}
.reader :deep(video) {
  border-radius: var(--radius-md);
}
.scan-area {
  display: flex;
  gap: 12px;
}
.hint {
  margin-top: 20px;
  padding: 16px;
  background: var(--slate-50);
  border-radius: var(--radius-md);
  font-size: 13px;
  color: var(--slate-600);
}
.hint p {
  margin: 0 0 8px;
  font-weight: 600;
}
.hint ul {
  margin: 0;
  padding-left: 20px;
}
.result-card {
  margin-top: 16px;
}
</style>
