// 业务类型定义

export interface UserInfo {
  userId: number
  username: string
  realName: string
  roles: string[]
}

export interface Sample {
  id?: number
  sampleCode?: string
  sampleName: string
  categoryId?: number
  sourceUnit?: string
  sampleDescription?: string
  receivedTime?: string
  currentStatus?: string
  currentLocationId?: number
  currentKeeperId?: number
  qrToken?: string
  createTime?: string
}

export interface TestTask {
  id?: number
  taskCode?: string
  sampleId: number
  testItemId: number
  assignedUserId: number
  taskStatus?: string
  priority?: string
  planFinishTime?: string
  actualFinishTime?: string
  createTime?: string
}

export interface TestResult {
  id?: number
  taskId: number
  testValue?: string
  testUnit?: string
  testMethod?: string
  testRemark?: string
  version?: number
  testTime?: string
}

export interface TestReport {
  id?: number
  reportNo?: string
  sampleId?: number
  generatedTime?: string
  status?: string
}

// 状态枚举的中文映射（与后端枚举一致）
export const STATUS_LABEL: Record<string, string> = {
  // 样品状态
  PENDING_REGISTER: '待登记',
  PENDING_STORAGE: '待入库',
  IN_STORAGE: '库存中',
  PENDING_ASSIGN: '待分配',
  PENDING_TEST: '待检测',
  TESTING: '检测中',
  PENDING_REVIEW: '待审核',
  REVIEW_REJECTED: '审核退回',
  COMPLETED: '已完成',
  // 任务状态
  PENDING: '待检测',
  IN_PROGRESS: '检测中',
  SUBMITTED: '待审核',
  REJECTED: '已退回',
  // 审核状态
  APPROVED: '审核通过',
  // 交接状态
  RECEIVED: '已接收'
}

// 状态 -> 语义色 tone（success/warn/serious/crit/info/slate）
export const STATUS_TONE: Record<string, string> = {
  COMPLETED: 'success',
  APPROVED: 'success',
  RECEIVED: 'success',
  PENDING_REVIEW: 'warn',
  SUBMITTED: 'warn',
  REVIEW_REJECTED: 'serious',
  REJECTED: 'serious',
  TESTING: 'info',
  IN_PROGRESS: 'info',
  IN_STORAGE: 'info'
}

// 语义色 tone -> 圆点颜色（仅圆点承载语义色，标签底统一灰）
export const TONE_COLOR: Record<string, string> = {
  success: '#12a150',
  warn: '#f59e0b',
  serious: '#f97316',
  crit: '#dc3545',
  info: '#4f6ef7',
  slate: '#94a3b8'
}

export const PRIORITY_LABEL: Record<string, string> = {
  LOW: '低',
  NORMAL: '普通',
  HIGH: '高',
  URGENT: '紧急'
}
