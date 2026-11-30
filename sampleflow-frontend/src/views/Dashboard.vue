<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">数据看板</div>
        <div class="page-desc">样品全生命周期关键指标总览</div>
      </div>
    </div>

    <!-- 指标卡：色相统一，靠图标语义区分（规范 §5.8） -->
    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <div class="stat-card">
          <div class="ic">
            <el-icon :size="20"><component :is="card.icon" /></el-icon>
          </div>
          <div class="value">{{ card.value }}</div>
          <div class="label">{{ card.label }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt">
      <el-col :span="16">
        <div class="sf-card">
          <div class="card-title">样品状态分布</div>
          <div ref="statusChart" class="chart"></div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="sf-card">
          <div class="card-title">任务完成率</div>
          <div class="done-wrap">
            <div class="done-rate">
              <span class="done-num">{{ overview.taskDoneRate }}%</span>
              <span class="done-desc">已完成 {{ overview.taskDone }} / 共 {{ overview.taskTotal }} 个任务</span>
            </div>
            <!-- 堆叠进度条：已完成 + 各进行中/待处理状态 -->
            <el-progress
              class="done-bar"
              :percentage="overview.taskDoneRate"
              :stroke-width="16"
              :show-text="false"
              color="#12a150"
            />
            <!-- 明细列表：各任务状态数量 -->
            <div class="done-detail">
              <div v-for="item in taskStatusItems" :key="item.status" class="done-item">
                <i class="dot" :style="{ background: item.color }"></i>
                <span class="name">{{ item.label }}</span>
                <span class="count">{{ item.count }}</span>
              </div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { request } from '@/utils/request'
import { STATUS_LABEL } from '@/types'
import * as echarts from 'echarts'

interface Overview {
  sampleTotal: number
  monthNewSample: number
  pendingReview: number
  taskTotal: number
  taskDone: number
  taskDoneRate: number
  reportTotal: number
  statusCount: Record<string, number>
  taskStatusCount: Record<string, number>
}

const overview = ref<Overview>({
  sampleTotal: 0,
  monthNewSample: 0,
  pendingReview: 0,
  taskTotal: 0,
  taskDone: 0,
  taskDoneRate: 0,
  reportTotal: 0,
  statusCount: {},
  taskStatusCount: {}
})

const cards = ref<any[]>([])

const statusChart = ref<HTMLElement>()

// 任务状态 -> 展示颜色（仅已完成用成功色，其余用中性/信息色，遵循「彩色只承载语义」）
const TASK_STATUS_COLOR: Record<string, string> = {
  COMPLETED: '#12a150',
  IN_PROGRESS: '#4f6ef7',
  SUBMITTED: '#f59e0b',
  REJECTED: '#f97316',
  PENDING: '#94a3b8'
}

// 任务状态明细（按固定顺序展示）
const taskStatusItems = computed(() => {
  const order = ['COMPLETED', 'IN_PROGRESS', 'SUBMITTED', 'REJECTED', 'PENDING']
  return order.map((status) => ({
    status,
    label: STATUS_LABEL[status] || status,
    color: TASK_STATUS_COLOR[status] || '#94a3b8',
    count: overview.value.taskStatusCount[status] || 0
  }))
})

onMounted(async () => {
  overview.value = await request({ url: '/statistics/overview' })
  buildCards()
  renderStatus()
})

function buildCards() {
  cards.value = [
    { label: '样品总数', value: overview.value.sampleTotal, icon: 'Box' },
    { label: '本月新增', value: overview.value.monthNewSample, icon: 'Plus' },
    { label: '待审核任务', value: overview.value.pendingReview, icon: 'Checked' },
    { label: '检测报告', value: overview.value.reportTotal, icon: 'Files' }
  ]
}

function renderStatus() {
  const chart = echarts.init(statusChart.value!)
  const entries = Object.entries(overview.value.statusCount)
  const names = entries.map(([k]) => STATUS_LABEL[k] || k)
  const values = entries.map(([, v]) => v)
  // 状态分布用语义主值（规范 §5.9 唯一允许彩色的场景）
  const colors = entries.map(([k]) => {
    const toneMap: Record<string, string> = {
      COMPLETED: '#12a150',
      PENDING_REVIEW: '#f59e0b',
      REVIEW_REJECTED: '#dc3545',
      TESTING: '#4f6ef7',
      IN_PROGRESS: '#4f6ef7'
    }
    return toneMap[k] || '#94a3b8'
  })
  chart.setOption({
    tooltip: { trigger: 'item' },
    series: [
      {
        type: 'pie',
        radius: ['40%', '70%'],
        data: names.map((n, i) => ({ name: n, value: values[i], itemStyle: { color: colors[i] } })),
        label: { color: '#334155' }
      }
    ]
  })
}
</script>

<style scoped>
.mt {
  margin-top: 16px;
}
.card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  margin-bottom: 16px;
}
.chart {
  height: 300px;
}
.stat-card .ic {
  margin-bottom: 12px;
}
.stat-card .value {
  margin-bottom: 4px;
}
.done-wrap {
  padding: 8px 0;
}
.done-rate {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 16px;
}
.done-num {
  font-size: 32px;
  font-weight: 800;
  color: var(--ink);
  line-height: 1;
}
.done-desc {
  font-size: 12.5px;
  color: var(--slate-500);
}
.done-bar {
  margin-bottom: 20px;
}
.done-detail {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.done-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}
.done-item .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}
.done-item .name {
  flex: 1;
  color: var(--ink-2);
}
.done-item .count {
  font-weight: 600;
  color: var(--ink);
}
</style>
