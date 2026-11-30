<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">检测任务</div>
        <div class="page-desc">任务创建、分配、领取与进度跟踪</div>
      </div>
      <div v-if="canCreate">
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>&nbsp;创建任务
        </el-button>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-select v-model="query.status" placeholder="任务状态" clearable style="width: 160px">
          <el-option label="待检测" value="PENDING" />
          <el-option label="检测中" value="IN_PROGRESS" />
          <el-option label="待审核" value="SUBMITTED" />
          <el-option label="已退回" value="REJECTED" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
        <el-button @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="taskCode" label="任务编号" width="150">
          <template #default="{ row }">
            <span class="code">{{ row.taskCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="样品" min-width="140">
          <template #default="{ row }">{{ sampleName(row.sampleId) }}</template>
        </el-table-column>
        <el-table-column label="检测项目" min-width="120">
          <template #default="{ row }">{{ itemName(row.testItemId) }}</template>
        </el-table-column>
        <el-table-column label="检测人员" width="110">
          <template #default="{ row }">{{ userName(row.assignedUserId) }}</template>
        </el-table-column>
        <el-table-column label="优先级" width="90">
          <template #default="{ row }">{{ PRIORITY_LABEL[row.priority] || row.priority }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :status="row.taskStatus" /></template>
        </el-table-column>
        <el-table-column prop="planFinishTime" label="计划完成" width="170" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.taskStatus === 'PENDING' && isAssignee(row)"
              link
              type="primary"
              @click="start(row)"
            >开始检测</el-button>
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

    <el-dialog v-model="createVisible" title="创建检测任务" width="480px">
      <el-form label-width="100px">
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
        <el-form-item label="检测项目" required>
          <el-select v-model="createForm.testItemId" placeholder="选择检测项目" style="width: 100%">
            <el-option
              v-for="item in items"
              :key="item.id"
              :label="item.itemName"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="检测人员" required>
          <el-select
            v-model="createForm.assignedUserId"
            placeholder="选择检测人员"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="u in testers"
              :key="u.id"
              :label="u.realName"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="createForm.priority" style="width: 100%">
            <el-option label="低" value="LOW" />
            <el-option label="普通" value="NORMAL" />
            <el-option label="高" value="HIGH" />
            <el-option label="紧急" value="URGENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划完成">
          <el-date-picker
            v-model="createForm.planFinishTime"
            type="datetime"
            placeholder="计划完成时间"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import { PRIORITY_LABEL } from '@/types'
import StatusTag from '@/components/StatusTag.vue'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, status: '' })
const items = ref<any[]>([])
const samples = ref<any[]>([])
const users = ref<any[]>([])

const createVisible = ref(false)
const createForm = reactive({
  sampleId: null as number | null,
  testItemId: null as number | null,
  assignedUserId: null as number | null,
  priority: 'NORMAL',
  planFinishTime: ''
})

// 检测人员选项：仅 TESTER 角色
const testers = computed(() => users.value.filter((u) => u.roles?.includes('TESTER')))

const canCreate = computed(() =>
  userStore.hasRole('ADMIN') || userStore.hasRole('LAB_LEADER')
)

onMounted(async () => {
  await load()
  items.value = await request({ url: '/system/item/list' })
  users.value = await request({ url: '/system/user/options' })
  const samplePage: any = await request({ url: '/sample/page', params: { pageNum: 1, pageSize: 1000 } })
  samples.value = samplePage.records || []
})

function sampleName(id: number) {
  return samples.value.find((s) => s.id === id)?.sampleName || `#${id}`
}
function itemName(id: number) {
  return items.value.find((i) => i.id === id)?.itemName || `#${id}`
}
function userName(id: number) {
  return users.value.find((u) => u.id === id)?.realName || `#${id}`
}

async function load() {
  loading.value = true
  try {
    const data: any = await request({ url: '/task/page', params: query })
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

function isAssignee(row: any) {
  return row.assignedUserId === userStore.user?.userId
}

async function start(row: any) {
  await request({ url: `/task/${row.id}/start`, method: 'post' })
  ElMessage.success('任务已开始')
  load()
}

function openCreate() {
  createForm.sampleId = null
  createForm.testItemId = null
  createForm.assignedUserId = null
  createForm.priority = 'NORMAL'
  createForm.planFinishTime = ''
  createVisible.value = true
}

async function doCreate() {
  if (!createForm.sampleId || !createForm.testItemId || !createForm.assignedUserId) {
    ElMessage.warning('请填写完整信息')
    return
  }
  await request({ url: '/task', method: 'post', data: createForm })
  ElMessage.success('任务创建成功')
  createVisible.value = false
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
</style>
