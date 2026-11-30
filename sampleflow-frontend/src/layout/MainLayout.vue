<template>
  <el-container class="layout">
    <!-- 侧边栏：深色渐变（规范 §5.7） -->
    <el-aside :width="collapsed ? '64px' : '232px'" class="sider">
      <div class="logo">
        <span class="logo-mark">SF</span>
        <span v-if="!collapsed" class="logo-text">SampleFlow</span>
      </div>
      <el-menu
        :default-active="$route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        background-color="transparent"
        text-color="#94a3b8"
        active-text-color="#0f172a"
        router
        class="menu"
      >
        <el-menu-item
          v-for="item in visibleMenus"
          :key="item.path"
          :index="item.path"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" @click="collapsed = !collapsed">
            <Fold v-if="!collapsed" />
            <Expand v-else />
          </el-icon>
          <span class="crumb">{{ $route.meta.title }}</span>
        </div>
        <div class="header-right">
          <el-dropdown @command="onCommand">
            <span class="user">
              <el-avatar :size="28" class="avatar">{{ avatarText }}</el-avatar>
              <span class="name">{{ userStore.user?.realName || '用户' }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  {{ userStore.user?.username }}（{{ roleText }}）
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()
const collapsed = ref(false)

const menus = [
  { path: '/dashboard', title: '数据看板', icon: 'Odometer' },
  { path: '/sample', title: '样品管理', icon: 'Box' },
  { path: '/sample/register', title: '样品登记', icon: 'Plus' },
  { path: '/sample/scan', title: '扫码查询', icon: 'FullScreen' },
  { path: '/transfer', title: '样品流转', icon: 'Switch' },
  { path: '/task', title: '检测任务', icon: 'List' },
  { path: '/result', title: '检测结果', icon: 'Document' },
  { path: '/review', title: '检测审核', icon: 'Checked' },
  { path: '/report', title: '检测报告', icon: 'Files' },
  { path: '/statistics', title: '数据统计', icon: 'DataAnalysis' },
  { path: '/system/user', title: '用户管理', icon: 'User', role: 'ADMIN' },
  { path: '/system/log', title: '操作日志', icon: 'Tickets', role: 'ADMIN' },
  { path: '/system/credential', title: '凭证管理', icon: 'FullScreen', roles: ['ADMIN', 'SAMPLE_ADMIN', 'LAB_LEADER'] }
]

const visibleMenus = computed(() =>
  menus.filter((m) => {
    if (m.roles) {
      return m.roles.some((r: string) => userStore.hasRole(r))
    }
    return !m.role || userStore.hasRole(m.role)
  })
)

const avatarText = computed(() =>
  (userStore.user?.realName || '用').charAt(0)
)

const roleText = computed(() => {
  const map: Record<string, string> = {
    ADMIN: '系统管理员',
    SAMPLE_ADMIN: '样品管理员',
    TESTER: '检测人员',
    REVIEWER: '审核人员',
    LAB_LEADER: '实验室负责人'
  }
  return (userStore.user?.roles || []).map((r) => map[r] || r).join('、')
})

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.sider {
  background: linear-gradient(180deg, #0f172a 0%, #1e293b 55%, #0b1220 100%);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  transition: width 0.2s;
}
.logo {
  height: 60px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  color: #f8fafc;
  white-space: nowrap;
}
.logo-mark {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: #f8fafc;
  color: #0f172a;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.logo-text {
  font-size: 16px;
  font-weight: 700;
}
.menu {
  border-right: none;
  flex: 1;
}
.menu :deep(.el-menu-item) {
  border-radius: 8px;
  margin: 2px 8px;
}
.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.07);
}
/* 选中项：实心白底 + 深字（规范 §5.7 铁律） */
.menu :deep(.el-menu-item.is-active) {
  background: #ffffff;
  color: #0f172a;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.24);
}

.header {
  background: var(--card);
  border-bottom: 1px solid var(--line-2);
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 60px;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.collapse-btn {
  font-size: 18px;
  cursor: pointer;
  color: var(--slate-500);
}
.crumb {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
}
.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--ink-2);
}
.avatar {
  background: var(--slate-900);
  color: #fff;
  font-size: 13px;
}
.name {
  font-size: 13px;
}
.main {
  padding: var(--space-5);
  overflow-y: auto;
}
</style>
