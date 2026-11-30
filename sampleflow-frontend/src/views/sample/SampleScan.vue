<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">扫码查询</div>
        <div class="page-desc">通过二维码快速定位样品，或输入样品编号查询</div>
      </div>
    </div>

    <div class="sf-card">
      <div class="scan-area">
        <el-input
          v-model="token"
          placeholder="粘贴二维码标识或样品编号"
          clearable
          style="max-width: 400px"
          @keyup.enter="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" @click="search">查询</el-button>
      </div>

      <div class="hint">
        <p>支持两种方式：</p>
        <ul>
          <li>在样品列表点击「二维码」扫描/识别（手机摄像头 / 电脑摄像头 / 图片识别）</li>
          <li>直接输入样品编号（如 SMP202611300001）查询</li>
        </ul>
        <p class="note">说明：扫码查询仅返回样品基本状态，敏感检测数据需登录后按权限获取。</p>
      </div>

      <el-descriptions v-if="result" :column="2" border class="result">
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
import { ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'

const token = ref('')
const result = ref<any>(null)

async function search() {
  if (!token.value.trim()) {
    ElMessage.warning('请输入二维码标识或样品编号')
    return
  }
  const t = token.value.trim()
  try {
    // 优先尝试按 qr token 查询
    result.value = await request({ url: `/sample/scan/${t}` })
  } catch (e) {
    result.value = null
  }
}
</script>

<style scoped>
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
  margin: 0 0 8px;
  padding-left: 20px;
}
.hint .note {
  color: var(--slate-500);
  font-weight: 400;
}
.result {
  margin-top: 20px;
}
</style>
