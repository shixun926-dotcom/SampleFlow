const TOKEN_KEY = 'sf_token'
const USER_KEY = 'sf_user'

App({
  globalData: {
    token: '',
    user: null
  },

  onLaunch() {
    const token = wx.getStorageSync(TOKEN_KEY)
    const user = wx.getStorageSync(USER_KEY)
    if (token) {
      this.globalData.token = token
      this.globalData.user = user || null
    }
  },

  setAuth(token, user) {
    this.globalData.token = token || ''
    this.globalData.user = user || null
    wx.setStorageSync(TOKEN_KEY, token || '')
    if (user) {
      wx.setStorageSync(USER_KEY, user)
    } else {
      wx.removeStorageSync(USER_KEY)
    }
  },

  clearAuth() {
    this.globalData.token = ''
    this.globalData.user = null
    wx.removeStorageSync(TOKEN_KEY)
    wx.removeStorageSync(USER_KEY)
  },

  isLoggedIn() {
    return !!this.globalData.token
  }
})
