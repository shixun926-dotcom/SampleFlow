<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">检测报告</div>
        <div class="page-desc">样品全部检测任务完成后生成检测报告</div>
      </div>
      <div>
        <el-button type="primary" @click="openGenerate">
          <el-icon><Files /></el-icon>&nbsp;生成报告
        </el-button>
      </div>
    </div>

    <div class="sf-card">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="reportNo" label="报告编号" width="180">
          <template #default="{ row }">
            <span class="code">{{ row.reportNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sampleId" label="样品 ID" width="100" />
        <el-table-column prop="generatedTime" label="生成时间" width="180" />
        <el-table-column prop="status" label="状态" width="120" />
        <el-table-column label="报告文件" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.reportPath" type="success" size="small">已生成</el-tag>
            <el-tag v-else type="info" size="small">未生成</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewDetail(row)">查看</el-button>
            <el-button
              link
              type="primary"
              :disabled="!row.reportPath"
              @click="doDownload(row)"
            >
              下载
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        background
        layout="total, prev, pager, next"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNum"
        @current-change="onPage"
      />
    </div>

    <el-dialog v-model="genVisible" title="生成检测报告" width="420px">
      <el-form label-width="90px">
        <el-form-item label="样品 ID" required>
          <el-input v-model="genSampleId" placeholder="样品 ID" />
        </el-form-item>
        <el-alert
          title="仅当该样品下所有检测任务均已完成时才能生成报告"
          type="info"
          :closable="false"
          show-icon
        />
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button type="primary" @click="doGenerate">生成</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { request, download } from '@/utils/request'
import { ElMessage } from 'element-plus'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = 10

const genVisible = ref(false)
const genSampleId = ref('')

onMounted(load)

async function load() {
  loading.value = true
  try {
    const data: any = await request({
      url: '/report/page',
      params: { pageNum: pageNum.value, pageSize }
    })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function onPage(p: number) {
  pageNum.value = p
  load()
}

function openGenerate() {
  genSampleId.value = ''
  genVisible.value = true
}

async function doGenerate() {
  if (!genSampleId.value) {
    ElMessage.warning('请输入样品 ID')
    return
  }
  const data: any = await request({
    url: `/report/generate/${genSampleId.value}`,
    method: 'post'
  })
  ElMessage.success(`报告生成成功：${data.reportNo}`)
  genVisible.value = false
  load()
}

function viewDetail(row: any) {
  ElMessage.info(`报告 ${row.reportNo}（可扩展为报告详情 / PDF 预览）`)
}

async function doDownload(row: any) {
  if (!row.reportPath) {
    ElMessage.warning('该报告尚未生成文件')
    return
  }
  try {
    await download({ url: `/report/${row.id}/download` }, `${row.reportNo}.pdf`)
    ElMessage.success('报告下载已开始')
  } catch (e: any) {
    ElMessage.error(e?.message || '报告下载失败')
  }
}
</script>

<style scoped>
.code {
  font-weight: 600;
  color: var(--ink);
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
