<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">样品管理</div>
        <div class="page-desc">样品档案、状态与历史流转记录查询</div>
      </div>
      <div class="actions">
        <el-button type="primary" @click="$router.push('/sample/register')">
          <el-icon><Plus /></el-icon>&nbsp;样品登记
        </el-button>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-input
          v-model="query.keyword"
          placeholder="样品编号 / 名称"
          clearable
          style="width: 240px"
          @keyup.enter="load"
        />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 160px">
          <el-option
            v-for="(label, key) in STATUS_LABEL"
            :key="key"
            :label="label"
            :value="key"
          />
        </el-select>
        <el-button @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="sampleCode" label="样品编号" width="160">
          <template #default="{ row }">
            <span class="code">{{ row.sampleCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sampleName" label="样品名称" min-width="140" />
        <el-table-column prop="sourceUnit" label="送检单位" min-width="140" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusTag :status="row.currentStatus" />
          </template>
        </el-table-column>
        <el-table-column prop="receivedTime" label="接收时间" width="170" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showQr(row)">二维码</el-button>
            <el-button link type="primary" @click="viewDetail(row)">详情</el-button>
            <el-button
              v-if="row.currentStatus === 'PENDING_STORAGE'"
              link
              type="primary"
              @click="openStore(row)"
            >入库</el-button>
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

    <!-- 二维码弹窗：此处为样品身份码，不参与扫码核验 -->
    <el-dialog v-model="qrVisible" title="样品身份码（不用于扫码核验）" width="360px">
      <div class="qr-box">
        <img v-if="qrImage" :src="qrImage" class="qr-img" />
        <div class="qr-code">{{ qrToken }}</div>
      </div>
      <div class="qr-tip">该码仅用于标识样品身份。扫码核验请使用「凭证管理」中生成的凭证码。</div>
      <template #footer>
        <el-button @click="qrVisible = false">关闭</el-button>
        <el-button type="primary" @click="downloadQr">下载</el-button>
      </template>
    </el-dialog>

    <!-- 入库弹窗 -->
    <el-dialog v-model="storeVisible" title="样品入库" width="420px">
      <el-form label-width="90px">
        <el-form-item label="存放位置">
          <el-select v-model="storeForm.locationId" placeholder="选择位置" style="width: 100%">
            <el-option
              v-for="loc in locations"
              :key="loc.id"
              :label="loc.locationName"
              :value="loc.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="storeForm.remark" type="textarea" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="storeVisible = false">取消</el-button>
        <el-button type="primary" @click="doStore">确认入库</el-button>
      </template>
    </el-dialog>

    <!-- 样品详情弹窗 -->
    <el-dialog v-model="detailVisible" title="样品详情" width="520px">
      <el-descriptions :column="2" border v-if="currentSample">
        <el-descriptions-item label="样品编号">{{ currentSample.sampleCode }}</el-descriptions-item>
        <el-descriptions-item label="样品名称">{{ currentSample.sampleName }}</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <StatusTag :status="currentSample.currentStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="送检单位">{{ currentSample.sourceUnit || '—' }}</el-descriptions-item>
        <el-descriptions-item label="接收时间">{{ currentSample.receivedTime || '—' }}</el-descriptions-item>
        <el-descriptions-item label="样品分类">
          {{ categoryName(currentSample.categoryId) }}
        </el-descriptions-item>
        <el-descriptions-item label="存放位置">
          {{ locationName(currentSample.currentLocationId) }}
        </el-descriptions-item>
        <el-descriptions-item label="保管人">
          {{ currentSample.currentKeeperId || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="样品描述" :span="2">
          {{ currentSample.sampleDescription || '—' }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import { STATUS_LABEL } from '@/types'
import StatusTag from '@/components/StatusTag.vue'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })

const qrVisible = ref(false)
const qrImage = ref('')
const qrToken = ref('')
const currentSample = ref<any>(null)

const storeVisible = ref(false)
const storeForm = reactive({ locationId: null as number | null, remark: '' })
const locations = ref<any[]>([])
const categories = ref<any[]>([])

const detailVisible = ref(false)

onMounted(async () => {
  await load()
  locations.value = await request({ url: '/system/location/list' })
  categories.value = await request({ url: '/system/category/list' })
})

function categoryName(id: number) {
  return categories.value.find((c) => c.id === id)?.categoryName || '—'
}
function locationName(id: number) {
  return locations.value.find((l) => l.id === id)?.locationName || '—'
}

async function load() {
  loading.value = true
  try {
    const data: any = await request({
      url: '/sample/page',
      params: query
    })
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

async function showQr(row: any) {
  currentSample.value = row
  const data: any = await request({ url: `/sample/${row.id}/qrcode` })
  qrImage.value = data.image
  qrToken.value = data.qrToken
  qrVisible.value = true
}

function downloadQr() {
  const a = document.createElement('a')
  a.href = qrImage.value
  a.download = `${currentSample.value?.sampleCode || 'sample'}_qrcode.png`
  a.click()
}

function viewDetail(row: any) {
  currentSample.value = row
  detailVisible.value = true
}

function openStore(row: any) {
  currentSample.value = row
  storeForm.locationId = null
  storeForm.remark = ''
  storeVisible.value = true
}

async function doStore() {
  if (!storeForm.locationId) {
    ElMessage.warning('请选择存放位置')
    return
  }
  await request({
    url: `/sample/${currentSample.value.id}/store-in`,
    method: 'post',
    params: { locationId: storeForm.locationId, remark: storeForm.remark }
  })
  ElMessage.success('入库成功')
  storeVisible.value = false
  load()
}
</script>

<style scoped>
.actions {
  display: flex;
  gap: 8px;
}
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
.qr-box {
  text-align: center;
}
.qr-img {
  width: 220px;
  height: 220px;
}
.qr-code {
  margin-top: 8px;
  font-size: 12px;
  color: var(--slate-500);
  word-break: break-all;
}
.qr-tip {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--slate-50, #f8fafc);
  border: 1px solid var(--slate-200, #e2e8f0);
  font-size: 12px;
  line-height: 1.6;
  color: var(--slate-500);
  text-align: left;
}
</style>
