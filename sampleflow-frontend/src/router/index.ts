import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layout/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '数据看板', icon: 'Odometer' }
      },
      {
        path: 'sample',
        name: 'SampleList',
        component: () => import('@/views/sample/SampleList.vue'),
        meta: { title: '样品管理', icon: 'Box' }
      },
      {
        path: 'sample/register',
        name: 'SampleRegister',
        component: () => import('@/views/sample/SampleRegister.vue'),
        meta: { title: '样品登记', icon: 'Plus' }
      },
      {
        path: 'sample/scan',
        name: 'SampleScan',
        component: () => import('@/views/sample/SampleScan.vue'),
        meta: { title: '扫码查询', icon: 'FullScreen' }
      },
      {
        path: 'transfer',
        name: 'TransferList',
        component: () => import('@/views/transfer/TransferList.vue'),
        meta: { title: '样品流转', icon: 'Switch' }
      },
      {
        path: 'task',
        name: 'TaskList',
        component: () => import('@/views/task/TaskList.vue'),
        meta: { title: '检测任务', icon: 'List' }
      },
      {
        path: 'result',
        name: 'ResultList',
        component: () => import('@/views/task/ResultList.vue'),
        meta: { title: '检测结果', icon: 'Document' }
      },
      {
        path: 'review',
        name: 'ReviewList',
        component: () => import('@/views/task/ReviewList.vue'),
        meta: { title: '检测审核', icon: 'Checked' }
      },
      {
        path: 'report',
        name: 'ReportList',
        component: () => import('@/views/report/ReportList.vue'),
        meta: { title: '检测报告', icon: 'Files' }
      },
      {
        path: 'statistics',
        name: 'Statistics',
        component: () => import('@/views/Statistics.vue'),
        meta: { title: '数据统计', icon: 'DataAnalysis' }
      },
      {
        path: 'system/user',
        name: 'UserManage',
        component: () => import('@/views/system/UserManage.vue'),
        meta: { title: '用户管理', icon: 'User', role: 'ADMIN' }
      },
      {
        path: 'system/log',
        name: 'LogManage',
        component: () => import('@/views/system/LogManage.vue'),
        meta: { title: '操作日志', icon: 'Tickets', role: 'ADMIN' }
      },
      {
        path: 'system/credential',
        name: 'CredentialManage',
        component: () => import('@/views/system/CredentialManage.vue'),
        meta: { title: '凭证管理', icon: 'FullScreen', role: 'ADMIN' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

// 路由守卫：登录校验
router.beforeEach((to, _from, next) => {
  const token = localStorage.getItem('sf_token')
  if (to.path !== '/login' && !token) {
    next('/login')
  } else if (to.path === '/login' && token) {
    next('/')
  } else {
    next()
  }
})

export default router
