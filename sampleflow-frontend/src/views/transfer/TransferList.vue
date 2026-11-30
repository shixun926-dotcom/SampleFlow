<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">样品流转</div>
        <div class="page-desc">样品交接申请与接收确认，交接历史全程可追溯</div>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-select
          v-model="querySampleId"
          placeholder="选择样品查看交接记录"
          filterable
          clearable
          style="width: 260px"
          @change="load"
        >
          <el-option
            v-for="s in samples"
            :key="s.id"
            :label="`${s.sampleCode} - ${s.sampleName}`"
            :value="s.id"
          />
        </el-select>
        <el-button type="primary" @click="openCreate">发起交接</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="id" label="交接单号" width="100" />
        <el-table-column label="样品" min-width="150">
          <template #default="{ row }">{{ sampleName(row.sampleId) }}</template>
        </el-table-column>
        <el-table-column label="移交人" width="110">
          <template #default="{ row }">{{ userName(row.fromUserId) }}</template>
        </el-table-column>
        <el-table-column label="接收人" width="110">
          <template #default="{ row }">{{ userName(row.toUserId) }}</template>
        </el-table-column>
        <el-table-column prop="transferTime" label="移交时间" width="170" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusTag :status="row.transferStatus" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.transferStatus === 'PENDING' && isReceiver(row)"
              link
              type="primary"
              @click="confirm(row)"
            >确认接收</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="createVisible" title="发起样品交接" width="460px">
      <el-form label-width="90px">
        <el-form-item label="样品" required>
          <el-select
            v-model="createForm.sampleId"
            placeholder="选择样品"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="s in samples"
              :key="s.id"
              :label="`${s.sampleCode} - ${s.sampleName}`"
              :value="s.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="接收人" required>
          <el-select
            v-model="createForm.toUserId"
            placeholder="选择接收人员"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="u in users"
              :key="u.id"
              :label="u.realName"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="createForm.remark" type="textarea" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="doCreate">发起</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const list = ref<any[]>([])
const loading = ref(false)
const querySampleId = ref<number | null>(null)
const samples = ref<any[]>([])
const users = ref<any[]>([])

const createVisible = ref(false)
const createForm = reactive({ sampleId: null as number | null, toUserId: null as number | null, remark: '' })

onMounted(async () => {
  users.value = await request({ url: '/system/user/options' })
  const page: any = await request({ url: '/sample/page', params: { pageNum: 1, pageSize: 1000 } })
  samples.value = page.records || []
})

function sampleName(id: number) {
  return samples.value.find((s) => s.id === id)?.sampleName || `#${id}`
}
function userName(id: number) {
  return users.value.find((u) => u.id === id)?.realName || `#${id}`
}
function isReceiver(row: any) {
  return row.toUserId === userStore.user?.userId
}

async function load() {
  if (!querySampleId.value) {
    list.value = []
    return
  }
  loading.value = true
  try {
    const data: any = await request({
      url: `/transfer/sample/${querySampleId.value}`
    })
    list.value = data.records
  } finally {
    loading.value = false
  }
}

function openCreate() {
  createForm.sampleId = null
  createForm.toUserId = null
  createForm.remark = ''
  createVisible.value = true
}

async function doCreate() {
  if (!createForm.sampleId || !createForm.toUserId) {
    ElMessage.warning('请选择样品和接收人')
    return
  }
  await request({
    url: '/transfer',
    method: 'post',
    params: {
      sampleId: createForm.sampleId,
      toUserId: createForm.toUserId,
      remark: createForm.remark
    }
  })
  ElMessage.success('交接已发起')
  createVisible.value = false
  querySampleId.value = createForm.sampleId
  load()
}

async function confirm(row: any) {
  await request({ url: `/transfer/${row.id}/confirm`, method: 'post' })
  ElMessage.success('已确认接收')
  load()
}
</script>

<style scoped>
.filter {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}
</style>
