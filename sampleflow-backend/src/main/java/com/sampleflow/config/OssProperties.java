package com.sampleflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云 OSS 配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "sampleflow.oss")
public class OssProperties {

    /** OSS 地域节点 */
    private String endpoint = "oss-cn-beijing.aliyuncs.com";

    /** 存储空间名称 */
    private String bucket = "sample-flow";

    /** AccessKey ID（环境变量 OSS_ACCESS_KEY_ID 注入） */
    private String accessKeyId = "";

    /** AccessKey Secret（环境变量 OSS_ACCESS_KEY_SECRET 注入） */
    private String accessKeySecret = "";

    /** 是否启用 OSS（未配置 AccessKey 时自动回退本地存储） */
    private boolean enabled = false;

    /** 是否已配置完整凭证 */
    public boolean isConfigured() {
        return accessKeyId != null && !accessKeyId.isBlank()
                && accessKeySecret != null && !accessKeySecret.isBlank();
    }
}
