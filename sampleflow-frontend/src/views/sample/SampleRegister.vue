<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">样品登记</div>
        <div class="page-desc">录入样品档案，系统自动生成唯一样品编号与二维码</div>
      </div>
    </div>

    <div class="sf-card form-wrap">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-row :gutter="24">
          <el-col :span="12">
            <el-form-item label="样品名称" prop="sampleName">
              <el-input v-model="form.sampleName" placeholder="请输入样品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="样品分类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="选择分类" style="width: 100%">
                <el-option
                  v-for="c in categories"
                  :key="c.id"
                  :label="c.categoryName"
                  :value="c.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="送检单位">
          <el-input v-model="form.sourceUnit" placeholder="送检单位名称" />
        </el-form-item>

        <el-form-item label="样品描述">
          <el-input
            v-model="form.sampleDescription"
            type="textarea"
            :rows="3"
            placeholder="样品外观、规格、数量等描述信息"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="loading" @click="onSubmit">提交登记</el-button>
          <el-button @click="$router.back()">返回</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { request } from '@/utils/request'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const categories = ref<any[]>([])

const form = reactive({
  sampleName: '',
  categoryId: null as number | null,
  sourceUnit: '',
  sampleDescription: ''
})

const rules: FormRules = {
  sampleName: [{ required: true, message: '请输入样品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择样品分类', trigger: 'change' }]
}

onMounted(async () => {
  categories.value = await request({ url: '/system/category/list' })
})

async function onSubmit() {
  await formRef.value?.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const data: any = await request({
        url: '/sample',
        method: 'post',
        data: form
      })
      ElMessage.success(`登记成功，样品编号：${data.sampleCode}`)
      router.push('/sample')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.form-wrap {
  max-width: 860px;
}
</style>
