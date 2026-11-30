<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">操作日志</div>
        <div class="page-desc">关键业务操作审计记录</div>
      </div>
    </div>

    <div class="sf-card">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="userId" label="操作人" width="100" />
        <el-table-column prop="operationType" label="操作类型" width="160" />
        <el-table-column prop="bizType" label="业务对象" width="100" />
        <el-table-column prop="operationDesc" label="操作描述" min-width="220" />
        <el-table-column prop="operationTime" label="操作时间" width="180" />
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { request } from '@/utils/request'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = 10

onMounted(load)

async function load() {
  loading.value = true
  try {
    const data: any = await request({
      url: '/system/log/page',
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
</script>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
