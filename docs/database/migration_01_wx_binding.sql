-- ================================================================
-- SampleFlow 增量迁移脚本：微信小程序账号绑定表
-- 适用：已按 schema.sql 初始化过（19 张表）的现有数据库
-- 幂等：可重复执行
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < migration_01_wx_binding.sql
-- ================================================================

USE sampleflow;

CREATE TABLE IF NOT EXISTS sys_wx_binding (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    openid          VARCHAR(64) NOT NULL COMMENT '小程序 openid',
    unionid         VARCHAR(64) NULL COMMENT '开放平台 unionid',
    user_id         BIGINT      NOT NULL COMMENT '绑定的系统用户 ID',
    bind_time       DATETIME    NULL COMMENT '绑定时间',
    last_login_time DATETIME    NULL COMMENT '最近登录时间',
    status          TINYINT     NOT NULL DEFAULT 1 COMMENT '1=有效 0=已解绑',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_openid (openid),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB COMMENT='微信小程序账号绑定';

-- 校验：应返回 1
-- SELECT COUNT(*) FROM information_schema.tables
--  WHERE table_schema='sampleflow' AND table_name='sys_wx_binding';
