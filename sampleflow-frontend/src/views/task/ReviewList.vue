<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">检测审核</div>
        <div class="page-desc">对待审核任务复核，通过或退回并填写意见</div>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-select v-model="query.status" placeholder="任务状态" clearable style="width: 180px">
          <el-option label="待审核" value="SUBMITTED" />
        </el-select>
        <el-button @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="taskCode" label="任务编号" width="150">
          <template #default="{ row }">
            <span class="code">{{ row.taskCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sampleId" label="样品 ID" width="100" />
        <el-table-column prop="testItemId" label="检测项目" width="100" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :status="row.taskStatus" /></template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <template v-if="row.taskStatus === 'SUBMITTED'">
              <el-button link type="success" @click="approve(row)">通过</el-button>
              <el-button link type="danger" @click="openReject(row)">退回</el-button>
            </template>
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

    <el-dialog v-model="rejectVisible" title="退回任务" width="440px">
      <el-form label-width="90px">
        <el-form-item label="退回意见" required>
          <el-input
            v-model="rejectComment"
            type="textarea"
            :rows="3"
            placeholder="请填写退回原因，检测人员将据此修改"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" @click="doReject">确认退回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, status: 'SUBMITTED' })

const rejectVisible = ref(false)
const rejectComment = ref('')
const currentTask = ref<any>(null)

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
load()

function onPage(p: number) {
  query.pageNum = p
  load()
}

async function approve(row: any) {
  await ElMessageBox.confirm('确认审核通过该任务？', '审核确认', { type: 'warning' })
  await request({ url: '/result/approve', method: 'post', params: { taskId: row.id } })
  ElMessage.success('已审核通过')
  load()
}

function openReject(row: any) {
  currentTask.value = row
  rejectComment.value = ''
  rejectVisible.value = true
}

async function doReject() {
  if (!rejectComment.value.trim()) {
    ElMessage.warning('请填写退回意见')
    return
  }
  await request({
    url: '/result/reject',
    method: 'post',
    params: { taskId: currentTask.value.id },
    data: { comment: rejectComment.value }
  })
  ElMessage.success('已退回')
  rejectVisible.value = false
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
