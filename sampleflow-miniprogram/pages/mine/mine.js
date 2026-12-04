const { request, toLogin } = require('../../utils/api')

Page({
  data: {
    profile: null,
    loading: true,
    errorText: ''
  },

  onShow() {
    this.loadProfile()
  },

  loadProfile() {
    const that = this
    this.setData({ loading: true, errorText: '' })
    request({ url: '/api/mini/profile' })
      .then(function (profile) {
        that.setData({ profile: profile, loading: false })
      })
      .catch(function (err) {
        that.setData({ loading: false, errorText: err.message })
      })
  },

  onUnbind() {
    const that = this
    wx.showModal({
      title: '解除绑定',
      content: '解绑后需重新输入账号密码才能登录，确定继续？',
      confirmText: '解绑',
      confirmColor: '#b42318',
      success(res) {
        if (!res.confirm) {
          return
        }
        request({ url: '/api/mini/unbind', method: 'POST' })
          .then(function () {
            getApp().clearAuth()
            wx.showToast({ title: '已解除绑定', icon: 'success' })
            setTimeout(function () {
              toLogin()
            }, 500)
          })
          .catch(function (err) {
            wx.showToast({ title: err.message, icon: 'none' })
          })
      }
    })
  },

  onLogout() {
    getApp().clearAuth()
    toLogin()
  }
})
