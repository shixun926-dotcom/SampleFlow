/**
 * 请求封装与扫码工具
 *
 * 后端统一响应体：{ code: number, message: string, data: any }
 *   code === 0 表示成功；业务异常同样返回 HTTP 200 + code 非 0（见 GlobalExceptionHandler），
 *   因此不能只看 statusCode，必须解析 body.code。
 */
const { BASE_URL } = require('./config')

const TOKEN_KEY = 'sf_token'
const USER_KEY = 'sf_user'

function toLogin() {
  const pages = getCurrentPages()
  const current = pages.length ? pages[pages.length - 1].route : ''
  if (current === 'pages/login/login') {
    return
  }
  wx.redirectTo({ url: '/pages/login/login' })
}

function clearAuthStorage() {
  wx.removeStorageSync(TOKEN_KEY)
  wx.removeStorageSync(USER_KEY)
}

function request(options) {
  const opts = options || {}
  const method = opts.method || 'GET'
  const needAuth = opts.auth !== false
  const token = wx.getStorageSync(TOKEN_KEY)

  const header = Object.assign({ 'Content-Type': 'application/json' }, opts.header || {})
  if (needAuth && token) {
    header.Authorization = 'Bearer ' + token
  }

  return new Promise(function (resolve, reject) {
    wx.request({
      url: BASE_URL + opts.url,
      method: method,
      data: opts.data || {},
      header: header,
      timeout: 15000,
      success: function (res) {
        if (res.statusCode === 401) {
          clearAuthStorage()
          const app = getApp()
          if (app && app.globalData) {
            app.globalData.token = ''
            app.globalData.user = null
          }
          toLogin()
          reject({ code: 401, message: '登录已失效，请重新登录' })
          return
        }

        const body = res.data
        if (!body || typeof body.code === 'undefined') {
          reject({ code: res.statusCode, message: '服务端返回格式异常（HTTP ' + res.statusCode + '）' })
          return
        }
        if (body.code === 0) {
          resolve(body.data)
          return
        }
        reject({ code: body.code, message: body.message || '请求失败' })
      },
      fail: function (err) {
        const hint = err && err.errMsg ? err.errMsg : '未知错误'
        reject({ code: -1, message: '无法连接服务端：' + hint })
      }
    })
  })
}

/**
 * 从扫码结果中提取凭证 token。
 *
 * 实际码面内容：后端 CredentialService.codeImage() 把 credential_token 原文
 * 直接编码进二维码/条形码，不含 URL 前缀，因此通常是 32 位十六进制字符串。
 * 下面兼容三种形态，便于以后改成 URL 形式时仍可用：
 * - 纯 token：原样返回
 * - 形如 ...?token=xxx：取 token 参数
 * - 形如 http://host/#/sample/scan/xxx：取路径最后一段
 *
 * 注意：样品列表里「二维码」按钮给出的是 sample.qr_token（样品身份码），
 * 与凭证 token 是两套完全独立的编码，拿它核验必然返回「凭证无效」。
 */
function extractToken(raw) {
  if (!raw) {
    return ''
  }
  let text = String(raw).trim()
  if (text.indexOf('token=') >= 0) {
    const part = text.split('token=')[1]
    text = part.split('&')[0]
    return decodeURIComponent(text).trim()
  }
  if (text.indexOf('/') >= 0) {
    const segments = text.split('/').filter(function (s) { return s.length > 0 })
    return segments.length ? segments[segments.length - 1] : ''
  }
  return text
}

/**
 * 生成 nonce：后端按唯一约束做防重放，重复 nonce 会被判为 DENIED，
 * 因此每次扫码必须使用新的 nonce。
 */
function buildNonce() {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 10)
}

module.exports = {
  BASE_URL: BASE_URL,
  request: request,
  extractToken: extractToken,
  buildNonce: buildNonce,
  toLogin: toLogin
}
