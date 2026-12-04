const { request, extractToken, buildNonce } = require('../../utils/api')

const STATUS_LABELS = {
  PENDING_REGISTER: '待登记',
  PENDING_STORAGE: '待入库',
  IN_STORAGE: '库存中',
  PENDING_ASSIGN: '待分配',
  PENDING_TEST: '待检测',
  TESTING: '检测中',
  PENDING_REVIEW: '待审核',
  REVIEW_REJECTED: '审核退回',
  COMPLETED: '已完成'
}

const BIZ_LABELS = {
  SAMPLE: '样品'
}

const HISTORY_KEY = 'sf_scan_history'

function formatTime(value) {
  if (!value) {
    return '-'
  }
  return String(value).replace('T', ' ').slice(0, 16)
}

Page({
  data: {
    user: null,
    manualToken: '',
    loading: false,
    result: null,
    history: []
  },

  onShow() {
    const app = getApp()
    if (!app.isLoggedIn()) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    this.setData({
      user: app.globalData.user,
      history: wx.getStorageSync(HISTORY_KEY) || []
    })
    this.refreshProfile()
  },

  refreshProfile() {
    const that = this
    request({ url: '/api/mini/profile' })
      .then(function (profile) {
        getApp().setAuth(getApp().globalData.token, profile)
        that.setData({ user: profile })
      })
      .catch(function () {
        // 资料刷新失败不打断主流程，401 已由请求层统一跳登录
      })
  },

  onScan() {
    if (this.data.loading) {
      return
    }
    this.ensureCameraThenScan()
  },

  /**
   * 扫码前先确认相机权限，避免点下去却弹出相册选择。
   * - 已授权：直接进扫码
   * - 从未申请：先 authorize 触发系统授权弹窗
   * - 曾被拒绝：引导去设置页重新开启
   */
  ensureCameraThenScan() {
    const that = this
    wx.getSetting({
      success(res) {
        const granted = res.authSetting['scope.camera']
        if (granted === true) {
          that.doScan()
          return
        }
        if (granted === false) {
          that.promptCameraSetting()
          return
        }
        wx.authorize({
          scope: 'scope.camera',
          success() {
            that.doScan()
          },
          fail() {
            // 授权失败仍交给 scanCode 处理，由微信给出统一提示
            that.doScan()
          }
        })
      },
      fail() {
        that.doScan()
      }
    })
  },

  promptCameraSetting() {
    wx.showModal({
      title: '需要相机权限',
      content: '扫码核验需要使用摄像头，请在设置中允许「摄像头」后重试。',
      confirmText: '去设置',
      success(res) {
        if (res.confirm) {
          wx.openSetting({})
        }
      }
    })
  },

  doScan() {
    const that = this
    wx.scanCode({
      // 只允许相机扫码：false 会开放相册入口，变成「提取本机文件」
      onlyFromCamera: true,
      scanType: ['qrCode', 'barCode'],
      success(res) {
        const token = extractToken(res.result)
        if (!token) {
          wx.showToast({ title: '未能从码中识别出凭证', icon: 'none' })
          return
        }
        that.verify(token)
      },
      fail(err) {
        const msg = (err && err.errMsg) || ''
        if (msg.indexOf('cancel') >= 0) {
          return
        }
        if (msg.indexOf('auth') >= 0 || msg.indexOf('permission') >= 0) {
          that.promptCameraSetting()
          return
        }
        wx.showToast({ title: '扫码失败，请重试', icon: 'none' })
      }
    })
  },

  onTokenInput(e) {
    this.setData({ manualToken: e.detail.value })
  },

  onManualVerify() {
    const token = (this.data.manualToken || '').trim()
    if (!token) {
      wx.showToast({ title: '请输入凭证 token', icon: 'none' })
      return
    }
    this.verify(token)
  },

  verify(token) {
    const that = this
    this.setData({ loading: true, result: null })

    const url = '/api/credential/scan?token=' + encodeURIComponent(token)
      + '&nonce=' + encodeURIComponent(buildNonce())

    request({ url: url, method: 'POST' })
      .then(function (data) {
        if (!data || data.code !== 'SUCCESS') {
          that.finish(false, data, token, null)
          return
        }
        if (data.bizType === 'SAMPLE' && data.bizId) {
          request({ url: '/api/sample/' + data.bizId })
            .then(function (sample) {
              that.finish(true, data, token, sample)
            })
            .catch(function (err) {
              that.finish(true, data, token, null, err.message)
            })
          return
        }
        that.finish(true, data, token, null)
      })
      .catch(function (err) {
        that.setData({ loading: false })
        wx.showToast({ title: err.message || '验证失败', icon: 'none' })
      })
  },

  finish(ok, data, token, sample, extraError) {
    const bizType = (data && data.bizType) || ''
    const bizLabel = BIZ_LABELS[bizType] || bizType || '-'

    let sampleView = null
    if (sample) {
      sampleView = {
        sampleCode: sample.sampleCode || '-',
        sampleName: sample.sampleName || '-',
        statusLabel: STATUS_LABELS[sample.currentStatus] || sample.currentStatus || '-',
        sourceUnit: sample.sourceUnit || '-',
        receivedTime: formatTime(sample.receivedTime),
        description: sample.sampleDescription || ''
      }
    }

    const result = {
      ok: ok,
      code: (data && data.code) || 'SUCCESS',
      message: (data && data.message) || (ok ? '验证通过' : '验证失败'),
      bizLabel: bizLabel,
      credentialNo: (data && data.credentialNo) || '',
      bizId: (data && data.bizId) || '',
      sample: sampleView,
      extraError: extraError || ''
    }

    this.setData({ loading: false, result: result })
    this.pushHistory(ok, result)
  },

  pushHistory(ok, result) {
    const title = result.sample
      ? result.sample.sampleCode + ' ' + result.sample.sampleName
      : result.bizLabel + (result.bizId ? ' #' + result.bizId : '')

    const now = new Date()
    const pad = function (n) { return n < 10 ? '0' + n : String(n) }
    const timeText = pad(now.getMonth() + 1) + '-' + pad(now.getDate()) + ' '
      + pad(now.getHours()) + ':' + pad(now.getMinutes())

    const list = (this.data.history || []).slice()
    list.unshift({
      id: now.getTime().toString(36),
      title: title,
      timeText: timeText,
      ok: ok,
      message: result.message
    })
    const trimmed = list.slice(0, 10)
    wx.setStorageSync(HISTORY_KEY, trimmed)
    this.setData({ history: trimmed })
  },

  onClearHistory() {
    wx.removeStorageSync(HISTORY_KEY)
    this.setData({ history: [] })
  },

  onGoMine() {
    wx.navigateTo({ url: '/pages/mine/mine' })
  }
})
