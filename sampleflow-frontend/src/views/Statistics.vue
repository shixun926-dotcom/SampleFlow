<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">数据统计</div>
        <div class="page-desc">样品数量、任务完成率、检测效率分析</div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="12">
        <div class="sf-card">
          <div class="card-title">样品状态分布</div>
          <div ref="statusChart" class="chart"></div>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="sf-card">
          <div class="card-title">任务完成率</div>
          <div class="done-line">
            <div class="done-num">{{ overview.taskDoneRate }}%</div>
            <el-progress
              :percentage="overview.taskDoneRate"
              :stroke-width="16"
              :show-text="false"
              color="#12a150"
            />
            <div class="done-desc">
              已完成 {{ overview.taskDone }} / 共 {{ overview.taskTotal }} 个任务
            </div>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { request } from '@/utils/request'
import { STATUS_LABEL } from '@/types'
import * as echarts from 'echarts'

const overview = reactive<any>({})
const statusChart = ref<HTMLElement>()

const TASK_STATUS_COLOR: Record<string, string> = {
  COMPLETED: '#12a150',
  IN_PROGRESS: '#4f6ef7',
  SUBMITTED: '#f59e0b',
  REJECTED: '#f97316',
  PENDING: '#94a3b8'
}

const taskStatusItems = computed(() => {
  const order = ['COMPLETED', 'IN_PROGRESS', 'SUBMITTED', 'REJECTED', 'PENDING']
  const statusCount = overview.taskStatusCount || {}
  return order.map((status) => ({
    status,
    label: STATUS_LABEL[status] || status,
    color: TASK_STATUS_COLOR[status] || '#94a3b8',
    count: statusCount[status] || 0
  }))
})

onMounted(async () => {
  Object.assign(overview, await request({ url: '/statistics/overview' }))
  renderStatus()
})

function renderStatus() {
  const chart = echarts.init(statusChart.value!)
  const entries = Object.entries(overview.statusCount || {})
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { color: '#64748b' } },
    series: [
      {
        type: 'pie',
        radius: ['45%', '70%'],
        data: entries.map(([k, v]) => ({
          name: STATUS_LABEL[k] || k,
          value: v as number
        })),
        label: { color: '#334155' }
      }
    ]
  })
}
</script>

<style scoped>
.card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  margin-bottom: 16px;
}
.chart {
  height: 340px;
}
.done-line {
  padding: 40px 0;
}
.done-num {
  font-size: 40px;
  font-weight: 800;
  color: var(--ink);
  margin-bottom: 12px;
}
.done-desc {
  margin-top: 12px;
  font-size: 13px;
  color: var(--slate-500);
}
.done-detail {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 20px;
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
