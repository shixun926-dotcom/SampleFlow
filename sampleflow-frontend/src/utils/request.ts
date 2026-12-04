import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

// 统一响应结构（与后端 ApiResult 对应）
export interface ApiResult<T = any> {
  code: number
  message: string
  data: T
}

const service: AxiosInstance = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截器：注入 token
service.interceptors.request.use((config) => {
  const token = localStorage.getItem('sf_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：统一处理
service.interceptors.response.use(
  (response) => {
    const res = response.data as ApiResult
    if (res.code !== 0) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message))
    }
    return res.data
  },
  (error) => {
    const status = error.response?.status
    const msg = error.response?.data?.message
    if (status === 401) {
      localStorage.removeItem('sf_token')
      localStorage.removeItem('sf_user')
      ElMessage.error('登录已失效，请重新登录')
      router.push('/login')
    } else {
      ElMessage.error(msg || '网络请求异常')
    }
    return Promise.reject(error)
  }
)

export function request<T = any>(config: AxiosRequestConfig): Promise<T> {
  return service(config) as Promise<T>
}

/**
 * 下载二进制文件（如报告 PDF）。
 *
 * <p>走独立 axios 实例，绕过统一响应拦截器的 JSON 解析，
 * 401 等错误状态在此处转为统一提示。</p>
 */
export async function download(config: AxiosRequestConfig, fileName: string): Promise<void> {
  const token = localStorage.getItem('sf_token')
  const res = await service.request({
    ...config,
    responseType: 'blob',
    headers: {
      ...(config.headers || {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    }
  })
  const blob = res.data as Blob
  // 后端以 JSON 返回错误时，响应体是 Blob，需要读出其中的 message
  if (blob.type.includes('application/json')) {
    const text = await blob.text()
    try {
      const parsed = JSON.parse(text) as ApiResult
      ElMessage.error(parsed.message || '下载失败')
    } catch {
      ElMessage.error('下载失败')
    }
    return
  }
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

export default service
