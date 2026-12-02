<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">扫码查询</div>
        <div class="page-desc">手动输入凭证 token，快速定位样品</div>
      </div>
    </div>

    <!-- 手动查询区 -->
    <div class="sf-card">
      <div class="card-title">凭证查询</div>
      <div class="scan-area">
        <el-input
          v-model="token"
          placeholder="粘贴凭证 token"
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
          <li>扫码识别已移交移动端（微信小程序）承担，本页仅支持手动输入 token 查询</li>
          <li>识别的是随机凭证 token，不包含敏感检测数据</li>
          <li>匿名仅预览基本信息且不消耗扫描次数；登录后可按权限执行业务动作</li>
        </ul>
      </div>
    </div>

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
import { ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'

const token = ref('')
const result = ref<any>(null)

async function search() {
  if (!token.value.trim()) {
    ElMessage.warning('请输入凭证 token')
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
  } catch (e: any) {
    result.value = null
    ElMessage.error(e?.message || '网络异常，请稍后重试')
  }
}
</script>

<style scoped>
.card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  margin-bottom: 16px;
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
