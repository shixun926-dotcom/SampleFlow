const { request, BASE_URL } = require('../../utils/api')

Page({
  data: {
    step: 'wx',
    loading: false,
    bindTicket: '',
    username: '',
    password: '',
    errorText: '',
    baseUrl: BASE_URL
  },

  onLoad() {
    const app = getApp()
    if (app.isLoggedIn()) {
      wx.redirectTo({ url: '/pages/scan/scan' })
    }
  },

  onWxLogin() {
    if (this.data.loading) {
      return
    }
    this.setData({ loading: true, errorText: '' })
    const that = this
    wx.login({
      success(res) {
        if (!res.code) {
          that.setData({ loading: false, errorText: '未获取到微信登录凭证，请重试' })
          return
        }
        request({
          url: '/api/mini/login',
          method: 'POST',
          auth: false,
          data: { code: res.code }
        }).then(function (data) {
          that.setData({ loading: false })
          if (data.bound) {
            getApp().setAuth(data.token, data.user)
            wx.reLaunch({ url: '/pages/scan/scan' })
          } else {
            that.setData({ step: 'bind', bindTicket: data.bindTicket })
          }
        }).catch(function (err) {
          // 网络层失败时把实际请求的地址一并抛出，便于真机排查是 IP 写错还是不通
          const msg = err.code === -1 ? err.message + '（' + BASE_URL + '）' : err.message
          that.setData({ loading: false, errorText: msg })
        })
      },
      fail() {
        that.setData({ loading: false, errorText: '微信登录失败，请检查网络后重试' })
      }
    })
  },

  onUsernameInput(e) {
    this.setData({ username: e.detail.value })
  },

  onPasswordInput(e) {
    this.setData({ password: e.detail.value })
  },

  onBind() {
    if (this.data.loading) {
      return
    }
    if (!this.data.username || !this.data.password) {
      this.setData({ errorText: '请填写系统账号与密码' })
      return
    }
    this.setData({ loading: true, errorText: '' })
    const that = this
    request({
      url: '/api/mini/bind',
      method: 'POST',
      auth: false,
      data: {
        bindTicket: this.data.bindTicket,
        username: this.data.username,
        password: this.data.password
      }
    }).then(function (data) {
      getApp().setAuth(data.token, data.user)
      wx.showToast({ title: '绑定成功', icon: 'success' })
      setTimeout(function () {
        wx.reLaunch({ url: '/pages/scan/scan' })
      }, 500)
    }).catch(function (err) {
      that.setData({ loading: false, errorText: err.message })
    })
  },

  onBackToWx() {
    this.setData({ step: 'wx', username: '', password: '', errorText: '' })
  }
})
