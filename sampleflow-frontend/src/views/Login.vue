<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand">
        <div class="brand-mark">SF</div>
        <h1>SampleFlow</h1>
        <p>检测样品全生命周期追踪平台</p>
      </div>

      <el-form :model="form" :rules="rules" ref="formRef" @keyup.enter="onSubmit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" size="large">
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            size="large"
            show-password
          >
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-button
          type="primary"
          size="large"
          class="submit"
          :loading="loading"
          @click="onSubmit"
        >
          登 录
        </el-button>
      </el-form>

      <div class="hint">
        <p>演示账号（密码均为 sampleflow123）</p>
        <div class="accounts">
          <span>admin · 系统管理员</span>
          <span>sample · 样品管理员</span>
          <span>tester · 检测人员</span>
          <span>reviewer · 审核人员</span>
          <span>leader · 实验室负责人</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: 'admin',
  password: 'sampleflow123'
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.login(form.username, form.password)
      ElMessage.success('登录成功')
      router.push('/')
    } catch (e) {
      // 错误已由拦截器提示
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  /* 深色横幅渐变（规范 §4.2） */
  background:
    radial-gradient(760px 420px at 92% -30%, rgba(100, 116, 139, 0.5), transparent 62%),
    radial-gradient(520px 360px at 4% 130%, rgba(71, 85, 105, 0.42), transparent 62%),
    linear-gradient(125deg, #0f172a 0%, #1e293b 48%, #0b1220 100%);
}
.login-card {
  width: 400px;
  background: var(--card);
  border-radius: var(--radius-lg);
  box-shadow: var(--sh-3);
  padding: 40px 36px;
}
.brand {
  text-align: center;
  margin-bottom: 28px;
}
.brand-mark {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  background: var(--slate-900);
  color: #fff;
  font-size: 20px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 14px;
}
.brand h1 {
  font-size: 22px;
  font-weight: 700;
  color: var(--ink);
  margin: 0 0 4px;
}
.brand p {
  font-size: 13px;
  color: var(--slate-500);
  margin: 0;
}
.submit {
  width: 100%;
  margin-top: 4px;
}
.hint {
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid var(--line-2);
  font-size: 12px;
  color: var(--slate-500);
}
.hint p {
  margin: 0 0 8px;
}
.accounts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
}
</style>
