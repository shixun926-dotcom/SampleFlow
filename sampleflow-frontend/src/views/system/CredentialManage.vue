<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">凭证管理</div>
        <div class="page-desc">二维码/条形码凭证的生成、查看、撤销与补发</div>
      </div>
      <div>
        <el-button type="primary" @click="openGenerate">
          <el-icon><Plus /></el-icon>&nbsp;生成凭证
        </el-button>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-select v-model="query.bizType" placeholder="绑定类型" clearable style="width: 140px">
          <el-option label="样品" value="SAMPLE" />
          <el-option label="任务" value="TASK" />
          <el-option label="报告" value="REPORT" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 140px">
          <el-option label="有效" value="ACTIVE" />
          <el-option label="已过期" value="EXPIRED" />
          <el-option label="已撤销" value="REVOKED" />
          <el-option label="次数用尽" value="EXHAUSTED" />
        </el-select>
        <el-button @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="credentialNo" label="凭证编号" width="150">
          <template #default="{ row }">
            <span class="code">{{ row.credentialNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="绑定对象" width="130">
          <template #default="{ row }">{{ row.bizType }} #{{ row.bizId }}</template>
        </el-table-column>
        <el-table-column label="类型" width="80">
          <template #default="{ row }">{{ row.codeType === 'QR' ? '二维码' : '条形码' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="有效期" width="170">
          <template #default="{ row }">{{ row.expireAt || '永久' }}</template>
        </el-table-column>
        <el-table-column label="扫描次数" width="110">
          <template #default="{ row }">
            {{ row.usedScanCount }} / {{ row.maxScanCount || '∞' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showCode(row)">查看码图</el-button>
            <el-button link type="primary" @click="reissue(row)">补发</el-button>
            <el-button
              v-if="row.status === 'ACTIVE'"
              link
              type="danger"
              @click="revoke(row)"
            >撤销</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        background
        layout="total, prev, pager, next"
        :total="total"
        :page-size="query.pageSize"
        :current-page="query.pageNum"
        @current-change="onPage"
      />
    </div>

    <!-- 生成凭证弹窗 -->
    <el-dialog v-model="genVisible" title="生成凭证" width="460px">
      <el-form label-width="90px">
        <el-form-item label="绑定类型" required>
          <el-select v-model="genForm.bizType" style="width: 100%">
            <el-option label="样品" value="SAMPLE" />
            <el-option label="任务" value="TASK" />
            <el-option label="报告" value="REPORT" />
          </el-select>
        </el-form-item>
        <el-form-item label="绑定ID" required>
          <el-input v-model="genForm.bizId" placeholder="样品/任务/报告 ID" />
        </el-form-item>
        <el-form-item label="码类型">
          <el-radio-group v-model="genForm.codeType">
            <el-radio label="QR">二维码</el-radio>
            <el-radio label="BARCODE">条形码</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="有效期">
          <el-date-picker
            v-model="genForm.expireAt"
            type="datetime"
            placeholder="留空为永久"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="最大次数">
          <el-input-number v-model="genForm.maxScanCount" :min="1" :max="10000" placeholder="留空不限" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="genForm.remark" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button type="primary" @click="doGenerate">生成</el-button>
      </template>
    </el-dialog>

    <!-- 码图展示弹窗 -->
    <el-dialog v-model="codeVisible" title="凭证码图" width="360px">
      <div class="code-box">
        <img v-if="codeImage" :src="codeImage" class="code-img" />
        <div class="code-token">{{ currentCredential?.credentialToken }}</div>
      </div>
      <template #footer>
        <el-button @click="codeVisible = false">关闭</el-button>
        <el-button type="primary" @click="downloadCode">下载</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, bizType: '', status: '' })

const genVisible = ref(false)
const genForm = reactive({
  bizType: 'SAMPLE',
  bizId: '',
  codeType: 'QR',
  expireAt: '' as string | null,
  maxScanCount: null as number | null,
  remark: ''
})

const codeVisible = ref(false)
const codeImage = ref('')
const currentCredential = ref<any>(null)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const data: any = await request({ url: '/credential/page', params: query })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function onPage(p: number) {
  query.pageNum = p
  load()
}

function openGenerate() {
  genForm.bizType = 'SAMPLE'
  genForm.bizId = ''
  genForm.codeType = 'QR'
  genForm.expireAt = null
  genForm.maxScanCount = null
  genForm.remark = ''
  genVisible.value = true
}

async function doGenerate() {
  if (!genForm.bizId) {
    ElMessage.warning('请填写绑定 ID')
    return
  }
  const data: any = await request({
    url: '/credential/generate',
    method: 'post',
    params: {
      bizType: genForm.bizType,
      bizId: genForm.bizId,
      codeType: genForm.codeType,
      expireAt: genForm.expireAt || undefined,
      maxScanCount: genForm.maxScanCount || undefined,
      remark: genForm.remark
    }
  })
  ElMessage.success(`凭证生成成功：${data.credentialNo}`)
  genVisible.value = false
  load()
}

async function showCode(row: any) {
  currentCredential.value = row
  const data: any = await request({ url: `/credential/${row.id}/code-image` })
  codeImage.value = data.image
  codeVisible.value = true
}

function downloadCode() {
  const a = document.createElement('a')
  a.href = codeImage.value
  a.download = `${currentCredential.value?.credentialNo || 'credential'}_code.png`
  a.click()
}

async function revoke(row: any) {
  await ElMessageBox.confirm(`确认撤销凭证 ${row.credentialNo}？撤销后不可恢复`, '撤销确认', { type: 'warning' })
  await request({ url: `/credential/${row.id}/revoke`, method: 'post' })
  ElMessage.success('已撤销')
  load()
}

async function reissue(row: any) {
  await ElMessageBox.confirm(`补发凭证 ${row.credentialNo}？旧凭证将失效`, '补发确认', { type: 'warning' })
  const data: any = await request({ url: `/credential/${row.id}/reissue`, method: 'post' })
  ElMessage.success(`补发成功，新凭证：${data.credentialNo}`)
  load()
}
</script>

<style scoped>
.filter {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}
.code {
  font-weight: 600;
  color: var(--ink);
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.code-box {
  text-align: center;
}
.code-img {
  max-width: 220px;
  height: auto;
}
.code-token {
  margin-top: 8px;
  font-size: 12px;
  color: var(--slate-500);
  word-break: break-all;
}
</style>
