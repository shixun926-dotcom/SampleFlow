<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">用户管理</div>
        <div class="page-desc">管理用户账号、角色分配与部门归属</div>
      </div>
      <div>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>&nbsp;新增用户
        </el-button>
      </div>
    </div>

    <div class="sf-card">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="username" label="用户名" width="120" />
        <el-table-column prop="realName" label="姓名" width="120" />
        <el-table-column prop="departmentId" label="部门" width="100" />
        <el-table-column prop="phone" label="电话" width="140" />
        <el-table-column prop="email" label="邮箱" min-width="160" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <StatusTag :status="row.status === 1 ? 'COMPLETED' : 'REJECTED'" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openAssign(row)">分配角色</el-button>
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

    <el-dialog v-model="createVisible" title="新增用户" width="440px">
      <el-form label-width="80px">
        <el-form-item label="用户名" required>
          <el-input v-model="createForm.username" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="createForm.realName" />
        </el-form-item>
        <el-form-item label="密码" required>
          <el-input v-model="createForm.password" show-password />
        </el-form-item>
        <el-form-item label="部门">
          <el-select v-model="createForm.departmentId" style="width: 100%">
            <el-option v-for="d in departments" :key="d.id" :label="d.departmentName" :value="d.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="assignVisible" title="分配角色" width="420px">
      <el-form label-width="80px">
        <el-form-item label="角色">
          <el-select v-model="assignRoleId" style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" @click="doAssign">分配</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { ElMessage } from 'element-plus'
import StatusTag from '@/components/StatusTag.vue'

const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = 10

const departments = ref<any[]>([])
const roles = ref<any[]>([])

const createVisible = ref(false)
const createForm = reactive({
  username: '',
  realName: '',
  password: '',
  departmentId: null as number | null
})

const assignVisible = ref(false)
const assignUserId = ref<number | null>(null)
const assignRoleId = ref<number | null>(null)

onMounted(async () => {
  await load()
  departments.value = await request({ url: '/system/department/list' })
  roles.value = await request({ url: '/system/role/list' })
})

async function load() {
  loading.value = true
  try {
    const data: any = await request({
      url: '/system/user/page',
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

function openCreate() {
  createForm.username = ''
  createForm.realName = ''
  createForm.password = ''
  createForm.departmentId = null
  createVisible.value = true
}

async function doCreate() {
  if (!createForm.username || !createForm.realName || !createForm.password) {
    ElMessage.warning('请填写完整信息')
    return
  }
  await request({ url: '/system/user', method: 'post', data: createForm })
  ElMessage.success('用户创建成功')
  createVisible.value = false
  load()
}

function openAssign(row: any) {
  assignUserId.value = row.id
  assignRoleId.value = null
  assignVisible.value = true
}

async function doAssign() {
  if (!assignRoleId.value) {
    ElMessage.warning('请选择角色')
    return
  }
  await request({
    url: `/system/user/${assignUserId.value}/role/${assignRoleId.value}`,
    method: 'post'
  })
  ElMessage.success('角色分配成功')
  assignVisible.value = false
}
</script>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
