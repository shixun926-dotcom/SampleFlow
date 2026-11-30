import { defineStore } from 'pinia'
import { ref } from 'vue'
import { request } from '@/utils/request'
import type { UserInfo } from '@/types'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('sf_token') || '')
  const user = ref<UserInfo | null>(
    localStorage.getItem('sf_user')
      ? JSON.parse(localStorage.getItem('sf_user')!)
      : null
  )

  async function login(username: string, password: string) {
    const data: any = await request({
      url: '/auth/login',
      method: 'post',
      data: { username, password }
    })
    token.value = data.token
    user.value = data.user
    localStorage.setItem('sf_token', data.token)
    localStorage.setItem('sf_user', JSON.stringify(data.user))
    return data
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('sf_token')
    localStorage.removeItem('sf_user')
  }

  function hasRole(role: string): boolean {
    return user.value?.roles?.includes(role) ?? false
  }

  return { token, user, login, logout, hasRole }
})
