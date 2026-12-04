package com.sampleflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序配置属性
 *
 * <p>AppSecret 属于敏感凭据，只能通过环境变量 WX_APP_SECRET 注入，
 * 禁止写入仓库任何文件（本仓库为公开仓库）。AppID 本身不是密钥，可明文配置。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "sampleflow.wx")
public class WxProperties {

    /** 小程序 AppID（非密钥，可明文） */
    private String appid = "";

    /** 小程序 AppSecret（密钥，仅通过环境变量注入） */
    private String secret = "";

    /** 是否启用小程序登录；关闭时 /api/mini/login 直接返回 503 */
    private boolean enabled = true;

    /** 微信接口超时时间（毫秒） */
    private int timeoutMs = 5000;

    /** 绑定票据有效期（毫秒），默认 5 分钟 */
    private long bindTicketTtlMs = 300_000L;

    /** 是否已配置完整凭据（缺任一项则不发起远程调用） */
    public boolean isConfigured() {
        return appid != null && !appid.isBlank()
                && secret != null && !secret.isBlank();
    }
}
