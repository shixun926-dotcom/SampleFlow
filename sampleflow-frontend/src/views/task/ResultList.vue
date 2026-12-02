<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">检测结果</div>
        <div class="page-desc">录入检测数值、单位、方法与备注并提交审核</div>
      </div>
    </div>

    <div class="sf-card">
      <div class="filter">
        <el-input
          v-model="taskId"
          placeholder="任务 ID"
          style="width: 200px"
          @keyup.enter="loadResults"
        />
        <el-button @click="loadResults">查询结果</el-button>
        <el-button type="primary" @click="openSubmit">录入并提交</el-button>
      </div>

      <!-- 结果版本列表 -->
      <el-table :data="results" v-loading="loading">
        <el-table-column prop="version" label="版本" width="80">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column prop="testValue" label="检测数值" width="140" />
        <el-table-column prop="testUnit" label="单位" width="100" />
        <el-table-column prop="testMethod" label="检测方法" min-width="140" />
        <el-table-column prop="testRemark" label="备注" min-width="140" />
        <el-table-column label="附件" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.attachments && row.attachments.length ? row.attachments.map((a: any) => a.fileName).join('、') : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="testTime" label="检测时间" width="170" />
      </el-table>
    </div>

    <el-dialog v-model="submitVisible" title="录入检测结果" width="520px">
      <el-form label-width="100px">
        <el-form-item label="任务 ID" required>
          <el-input v-model="submitForm.taskId" placeholder="任务 ID" />
        </el-form-item>
        <el-form-item label="检测数值" required>
          <el-input v-model="submitForm.testValue" placeholder="如 6.8" />
        </el-form-item>
        <el-form-item label="检测单位">
          <el-input v-model="submitForm.testUnit" placeholder="如 mg/kg" />
        </el-form-item>
        <el-form-item label="检测方法">
          <el-input v-model="submitForm.testMethod" placeholder="检测方法" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="submitForm.testRemark" type="textarea" />
        </el-form-item>
        <el-form-item label="检测附件">
          <el-upload
            :http-request="customUpload"
            :show-file-list="true"
            :on-remove="onRemoveFile"
            :file-list="fileList"
            multiple
            list-type="text"
          >
            <el-button size="small">
              <el-icon><Upload /></el-icon>&nbsp;上传附件
            </el-button>
            <template #tip>
              <div class="upload-tip">支持图片/文档，单个不超过 20MB，上传至阿里云 OSS</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="submitVisible = false">取消</el-button>
        <el-button type="primary" @click="doSubmit">提交审核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import type { UploadRequestOptions } from 'element-plus'

const taskId = ref('')
const results = ref<any[]>([])
const loading = ref(false)

const submitVisible = ref(false)
const submitForm = reactive({
  taskId: '',
  testValue: '',
  testUnit: '',
  testMethod: '',
  testRemark: ''
})

// 已上传的附件列表（记录 fileId，提交结果后关联）
const fileList = ref<any[]>([])
const uploadedIds = ref<number[]>([])

async function loadResults() {
  if (!taskId.value) return
  loading.value = true
  try {
    results.value = await request({ url: `/result/task/${taskId.value}` })
  } finally {
    loading.value = false
  }
}

function openSubmit() {
  submitForm.taskId = taskId.value
  submitForm.testValue = ''
  submitForm.testUnit = ''
  submitForm.testMethod = ''
  submitForm.testRemark = ''
  fileList.value = []
  uploadedIds.value = []
  submitVisible.value = true
}

// 自定义上传：调用后端 OSS 上传接口，先临时关联到任务，提交结果时再绑定到结果版本
async function customUpload(options: UploadRequestOptions) {
  if (!submitForm.taskId) {
    ElMessage.warning('请先填写任务 ID 再上传附件')
    options.onError?.(new Error('缺少任务 ID') as any)
    return
  }
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('bizType', 'result_attachment')
  formData.append('bizId', submitForm.taskId)
  try {
    const data: any = await request({
      url: '/file/upload',
      method: 'post',
      data: formData,
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    uploadedIds.value.push(data.id)
    options.onSuccess?.(data)
  } catch (e) {
    options.onError?.(e as any)
  }
}

function onRemoveFile(file: any) {
  // 从已上传列表中移除对应记录（简化处理，不真正删除 OSS 文件）
  const idx = fileList.value.findIndex((f) => f.uid === file.uid)
  if (idx >= 0) {
    uploadedIds.value.splice(idx, 1)
  }
}

async function doSubmit() {
  if (!submitForm.taskId || !submitForm.testValue) {
    ElMessage.warning('请填写任务 ID 和检测数值')
    return
  }
  const data: any = await request({
    url: '/result/submit',
    method: 'post',
    params: { taskId: submitForm.taskId },
    data: { ...submitForm, attachmentIds: uploadedIds.value }
  })
  ElMessage.success(`提交成功，版本 v${data.version}`)
  submitVisible.value = false
  taskId.value = submitForm.taskId
  loadResults()
}
</script>

<style scoped>
.filter {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}
.upload-tip {
  font-size: 12px;
  color: var(--slate-500);
  margin-top: 4px;
}
</style>
