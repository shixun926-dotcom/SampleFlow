package com.sampleflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 微信小程序用户与系统账号的绑定关系
 *
 * <p>一个 openid 只能绑定一个系统账号；一个系统账号同时只允许一条有效绑定。
 * 解绑采用逻辑失效（status=0），保留历史以便审计。</p>
 */
@Data
@TableName("sys_wx_binding")
public class SysWxBinding {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 小程序 openid，全局唯一 */
    private String openid;

    /** 开放平台 unionid，未绑定开放平台时为空 */
    private String unionid;

    /** 绑定的系统用户 ID */
    private Long userId;

    /** 绑定时间 */
    private LocalDateTime bindTime;

    /** 最近登录时间 */
    private LocalDateTime lastLoginTime;

    /** 1=有效 0=已解绑 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
