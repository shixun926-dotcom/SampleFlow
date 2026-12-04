-- ================================================================
--  SampleFlow 检测样品全生命周期追踪平台 · 数据库初始化脚本（完整版）
--  适用：MySQL 8.0+ / utf8mb4
--  执行方式：在 DataGrip 中打开本文件，选中全部语句执行（或直接运行整个文件）
--  说明：
--    1. 本脚本包含【建库 + 17 张表 + 外键 + 5 角色 + 1 部门 + 5 账号 + 4 检测项目】
--    2. 演示账号密码统一为 sampleflow123（已内置 BCrypt 加密哈希，可直接登录）
--    3. 后端 DataInitializer 检测到账号已存在时会自动跳过，不会与本脚本冲突
--  角色设计：系统管理员 / 样品管理员 / 检测人员 / 审核人员 / 实验室负责人（新增）
-- ================================================================

-- ---------- 1. 建库 ----------
CREATE DATABASE IF NOT EXISTS sampleflow DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE sampleflow;

-- ================================================================
-- 2. 系统管理域（4 张表）
-- ================================================================

-- 部门表
CREATE TABLE sys_department (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    department_name VARCHAR(64) NOT NULL COMMENT '部门名称',
    parent_id       BIGINT      NULL COMMENT '父部门ID，NULL 为顶级',
    status          TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_parent (parent_id),
    CONSTRAINT fk_dept_parent FOREIGN KEY (parent_id) REFERENCES sys_department (id)
) ENGINE=InnoDB COMMENT='部门信息';

-- 角色表
CREATE TABLE sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码',
    role_name   VARCHAR(32)  NOT NULL COMMENT '角色名称',
    description VARCHAR(255) NULL COMMENT '角色描述',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB COMMENT='角色信息';

-- 用户表
CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(32)  NOT NULL COMMENT '登录账号',
    password      VARCHAR(100) NOT NULL COMMENT '密码（BCrypt 加密）',
    real_name     VARCHAR(32)  NOT NULL COMMENT '真实姓名',
    department_id BIGINT       NULL COMMENT '所属部门ID',
    phone         VARCHAR(20)  NULL COMMENT '联系电话',
    email         VARCHAR(64)  NULL COMMENT '邮箱',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_department (department_id),
    CONSTRAINT fk_user_dept FOREIGN KEY (department_id) REFERENCES sys_department (id)
) ENGINE=InnoDB COMMENT='用户信息';

-- 用户角色关联表（M:N）
CREATE TABLE sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_role (role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE=InnoDB COMMENT='用户角色关联';

-- ================================================================
-- 3. 样品业务域（5 张表）
-- ================================================================

-- 样品分类表
CREATE TABLE sample_category (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_code VARCHAR(32) NOT NULL COMMENT '分类编码',
    category_name VARCHAR(64) NOT NULL COMMENT '分类名称',
    parent_id     BIGINT      NULL COMMENT '父分类ID',
    status        TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB COMMENT='样品分类';

-- 样品存放位置表（新增，解决待确认项 TBC-09）
CREATE TABLE sample_location (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    location_code VARCHAR(32) NOT NULL COMMENT '位置编码',
    location_name VARCHAR(64) NOT NULL COMMENT '位置名称',
    status        TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_location_code (location_code)
) ENGINE=InnoDB COMMENT='样品存放位置';

-- 样品表
CREATE TABLE sample (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    sample_code         VARCHAR(32)  NOT NULL COMMENT '样品编号 SMP+年月日+流水号',
    sample_name         VARCHAR(128) NOT NULL COMMENT '样品名称',
    category_id         BIGINT       NULL COMMENT '分类ID',
    source_unit         VARCHAR(128) NULL COMMENT '送检单位',
    sample_description  VARCHAR(512) NULL COMMENT '样品描述',
    received_time       DATETIME     NULL COMMENT '接收时间',
    current_status      VARCHAR(16)  NOT NULL DEFAULT 'PENDING_REGISTER' COMMENT '当前状态',
    current_location_id BIGINT       NULL COMMENT '当前存放位置ID',
    current_keeper_id   BIGINT       NULL COMMENT '当前保管人ID',
    qr_token            VARCHAR(64)  NOT NULL COMMENT '二维码随机标识',
    create_by           BIGINT       NULL COMMENT '登记人ID',
    create_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    version             INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sample_code (sample_code),
    UNIQUE KEY uk_qr_token (qr_token),
    KEY idx_category (category_id),
    KEY idx_status (current_status),
    KEY idx_keeper (current_keeper_id),
    KEY idx_location (current_location_id),
    CONSTRAINT fk_sample_category FOREIGN KEY (category_id) REFERENCES sample_category (id),
    CONSTRAINT fk_sample_location FOREIGN KEY (current_location_id) REFERENCES sample_location (id),
    CONSTRAINT fk_sample_keeper FOREIGN KEY (current_keeper_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='样品基本信息';

-- 样品交接记录表
CREATE TABLE sample_transfer (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    sample_id       BIGINT       NOT NULL COMMENT '样品ID',
    from_user_id    BIGINT       NOT NULL COMMENT '移交人员ID',
    to_user_id      BIGINT       NOT NULL COMMENT '接收人员ID',
    transfer_time   DATETIME     NULL COMMENT '移交时间',
    receive_time    DATETIME     NULL COMMENT '接收时间',
    transfer_status VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT '交接状态',
    remark          VARCHAR(512) NULL COMMENT '备注',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_sample (sample_id),
    KEY idx_from (from_user_id),
    KEY idx_to (to_user_id),
    CONSTRAINT fk_transfer_sample FOREIGN KEY (sample_id) REFERENCES sample (id),
    CONSTRAINT fk_transfer_from FOREIGN KEY (from_user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_transfer_to FOREIGN KEY (to_user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='样品交接记录';

-- 样品存放记录表（出入库）
CREATE TABLE sample_storage (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    sample_id    BIGINT       NOT NULL COMMENT '样品ID',
    location_id  BIGINT       NOT NULL COMMENT '位置ID',
    action_type  VARCHAR(16)  NOT NULL COMMENT '动作类型：IN 入库 / OUT 出库',
    operator_id  BIGINT       NOT NULL COMMENT '操作人ID',
    storage_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    remark       VARCHAR(512) NULL COMMENT '备注',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_sample (sample_id),
    KEY idx_location (location_id),
    CONSTRAINT fk_storage_sample FOREIGN KEY (sample_id) REFERENCES sample (id),
    CONSTRAINT fk_storage_location FOREIGN KEY (location_id) REFERENCES sample_location (id),
    CONSTRAINT fk_storage_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='样品存放记录';

-- ================================================================
-- 4. 检测业务域（7 张表）
-- ================================================================

-- 检测项目表
CREATE TABLE test_item (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_code      VARCHAR(32)  NOT NULL COMMENT '项目编码',
    item_name      VARCHAR(128) NOT NULL COMMENT '项目名称',
    default_unit   VARCHAR(32)  NULL COMMENT '默认检测单位',
    default_method VARCHAR(128) NULL COMMENT '默认检测方法',
    status         TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 启用 0 停用',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_code (item_code)
) ENGINE=InnoDB COMMENT='检测项目';

-- 检测任务表
CREATE TABLE test_task (
    id                 BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_code          VARCHAR(32) NOT NULL COMMENT '任务编号',
    sample_id          BIGINT      NOT NULL COMMENT '样品ID',
    test_item_id       BIGINT      NOT NULL COMMENT '检测项目ID',
    assigned_user_id   BIGINT      NOT NULL COMMENT '检测人员ID',
    task_status        VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态',
    priority           VARCHAR(16) NOT NULL DEFAULT 'NORMAL' COMMENT '优先级',
    plan_finish_time   DATETIME    NULL COMMENT '计划完成时间',
    actual_finish_time DATETIME    NULL COMMENT '实际完成时间',
    create_by          BIGINT      NULL COMMENT '创建人ID',
    create_time        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    version            INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_code (task_code),
    KEY idx_sample (sample_id),
    KEY idx_item (test_item_id),
    KEY idx_assignee (assigned_user_id),
    KEY idx_status (task_status),
    CONSTRAINT fk_task_sample FOREIGN KEY (sample_id) REFERENCES sample (id),
    CONSTRAINT fk_task_item FOREIGN KEY (test_item_id) REFERENCES test_item (id),
    CONSTRAINT fk_task_assignee FOREIGN KEY (assigned_user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='检测任务';

-- 检测结果表（版本管理：每次提交新增记录，不覆盖）
CREATE TABLE test_result (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id     BIGINT       NOT NULL COMMENT '检测任务ID',
    test_value  VARCHAR(64)  NULL COMMENT '检测结果数值',
    test_unit   VARCHAR(32)  NULL COMMENT '检测单位',
    test_method VARCHAR(128) NULL COMMENT '检测方法',
    test_remark VARCHAR(512) NULL COMMENT '检测备注',
    tester_id   BIGINT       NOT NULL COMMENT '检测人员ID',
    test_time   DATETIME     NULL COMMENT '检测时间',
    version     INT          NOT NULL DEFAULT 1 COMMENT '结果版本',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_task (task_id),
    KEY idx_tester (tester_id),
    CONSTRAINT fk_result_task FOREIGN KEY (task_id) REFERENCES test_task (id),
    CONSTRAINT fk_result_tester FOREIGN KEY (tester_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='检测结果';

-- 检测审核记录表
CREATE TABLE test_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id        BIGINT       NOT NULL COMMENT '检测任务ID',
    result_id      BIGINT       NOT NULL COMMENT '检测结果ID（具体版本）',
    reviewer_id    BIGINT       NOT NULL COMMENT '审核人员ID',
    review_status  VARCHAR(16)  NOT NULL COMMENT '审核结果：APPROVED 通过 / REJECTED 退回',
    review_comment VARCHAR(512) NULL COMMENT '审核意见',
    review_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    PRIMARY KEY (id),
    KEY idx_task (task_id),
    KEY idx_result (result_id),
    KEY idx_reviewer (reviewer_id),
    CONSTRAINT fk_review_task FOREIGN KEY (task_id) REFERENCES test_task (id),
    CONSTRAINT fk_review_result FOREIGN KEY (result_id) REFERENCES test_result (id),
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='检测审核记录';

-- 检测报告表
CREATE TABLE test_report (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    report_no      VARCHAR(32)  NOT NULL COMMENT '报告编号',
    sample_id      BIGINT       NOT NULL COMMENT '样品ID',
    report_path    VARCHAR(255) NULL COMMENT '报告文件路径',
    generated_time DATETIME     NULL COMMENT '生成时间',
    status         VARCHAR(16)  NOT NULL DEFAULT 'GENERATED' COMMENT '报告状态',
    create_by      BIGINT       NULL COMMENT '生成人ID',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_no (report_no),
    KEY idx_sample (sample_id),
    CONSTRAINT fk_report_sample FOREIGN KEY (sample_id) REFERENCES sample (id)
) ENGINE=InnoDB COMMENT='检测报告';

-- 报告—任务关联表（M:N，新增）
CREATE TABLE test_report_item (
    id        BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    report_id BIGINT NOT NULL COMMENT '报告ID',
    task_id   BIGINT NOT NULL COMMENT '任务ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_task (report_id, task_id),
    KEY idx_task (task_id),
    CONSTRAINT fk_ri_report FOREIGN KEY (report_id) REFERENCES test_report (id),
    CONSTRAINT fk_ri_task FOREIGN KEY (task_id) REFERENCES test_task (id)
) ENGINE=InnoDB COMMENT='报告-任务关联';

-- ================================================================
-- 5. 通用域（2 张表）
-- ================================================================

-- 文件信息表
CREATE TABLE file_record (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    biz_type       VARCHAR(32)  NOT NULL COMMENT '业务类型',
    biz_id         BIGINT       NOT NULL COMMENT '业务对象ID',
    file_name      VARCHAR(255) NOT NULL COMMENT '文件名',
    file_path      VARCHAR(512) NOT NULL COMMENT '文件路径',
    file_size      BIGINT       NULL COMMENT '文件大小（字节）',
    upload_user_id BIGINT       NOT NULL COMMENT '上传人ID',
    upload_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (id),
    KEY idx_biz (biz_type, biz_id),
    KEY idx_uploader (upload_user_id),
    CONSTRAINT fk_file_uploader FOREIGN KEY (upload_user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='文件信息';

-- 操作审计日志表
CREATE TABLE operation_log (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id        BIGINT       NOT NULL COMMENT '操作人ID',
    operation_type VARCHAR(32)  NOT NULL COMMENT '操作类型',
    biz_type       VARCHAR(32)  NULL COMMENT '业务类型',
    biz_id         BIGINT       NULL COMMENT '业务对象ID',
    operation_desc VARCHAR(512) NULL COMMENT '操作描述',
    ip             VARCHAR(64)  NULL COMMENT '操作IP',
    operation_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_user (user_id),
    KEY idx_time (operation_time),
    KEY idx_biz (biz_type, biz_id),
    CONSTRAINT fk_log_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB COMMENT='操作审计日志';

-- ------------------------------------------------------------
-- 二维码/条形码凭证表（凭证独立于业务对象，统一承载生成/扫描/失效/撤销）
-- ------------------------------------------------------------
CREATE TABLE qr_credential (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    credential_no   VARCHAR(32)  NOT NULL COMMENT '凭证编号',
    credential_token VARCHAR(64) NOT NULL COMMENT '随机 token（码内定位标识）',
    biz_type        VARCHAR(32)  NOT NULL COMMENT '绑定对象类型：SAMPLE/TASK/REPORT',
    biz_id          BIGINT       NOT NULL COMMENT '绑定对象ID',
    code_type       VARCHAR(16)  NOT NULL DEFAULT 'QR' COMMENT '码类型：QR/BARCODE',
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/EXPIRED/REVOKED/EXHAUSTED',
    issuer_id       BIGINT       NOT NULL COMMENT '生成人ID',
    issued_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
    expire_at       DATETIME     NULL COMMENT '有效期截止（NULL=永久）',
    max_scan_count  INT          NULL COMMENT '最大扫描次数（NULL=不限）',
    used_scan_count INT          NOT NULL DEFAULT 0 COMMENT '已扫描次数',
    remark          VARCHAR(255) NULL COMMENT '用途说明',
    version         INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_credential_no (credential_no),
    UNIQUE KEY uk_credential_token (credential_token),
    KEY idx_biz (biz_type, biz_id),
    KEY idx_status (status),
    KEY idx_issuer (issuer_id)
) ENGINE=InnoDB COMMENT='二维码/条形码凭证';

-- ------------------------------------------------------------
-- 二维码/条形码扫描审计表（防重放 + 可追溯）
-- ------------------------------------------------------------
CREATE TABLE qr_scan_log (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    credential_id    BIGINT       NOT NULL COMMENT '凭证ID',
    credential_token VARCHAR(64)  NOT NULL COMMENT '冗余 token',
    scanner_id       BIGINT       NULL COMMENT '扫描人ID（NULL=匿名）',
    scan_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '扫描时间',
    scan_result      VARCHAR(16)  NOT NULL COMMENT '结果：SUCCESS/EXPIRED/REVOKED/EXHAUSTED/INVALID/DENIED',
    client_ip        VARCHAR(64)  NULL COMMENT '来源IP',
    user_agent       VARCHAR(255) NULL COMMENT '客户端标识',
    nonce            VARCHAR(64)  NOT NULL COMMENT '防重放随机数',
    PRIMARY KEY (id),
    UNIQUE KEY uk_nonce (nonce),
    KEY idx_credential (credential_id),
    KEY idx_token (credential_token),
    KEY idx_scanner (scanner_id),
    KEY idx_time (scan_time)
) ENGINE=InnoDB COMMENT='凭证扫描审计日志';

-- ================================================================
-- 6. 初始化数据
-- ================================================================

-- 6.1 角色（5 个，含新增「实验室负责人」）
INSERT INTO sys_role (role_code, role_name, description) VALUES
('ADMIN',        '系统管理员',   '平台整体管理：用户、角色、部门、系统配置、日志'),
('SAMPLE_ADMIN', '样品管理员',   '样品接收、登记、二维码、入库、出库、交接'),
('TESTER',       '检测人员',     '执行检测任务、录入结果、上传附件、提交'),
('REVIEWER',     '审核人员',     '审核检测结果、退回、填写意见'),
('LAB_LEADER',   '实验室负责人', '创建并分配检测任务（新增角色）');

-- 6.2 初始部门
INSERT INTO sys_department (department_name, parent_id) VALUES ('检测中心', NULL);

-- 6.3 初始用户（密码均为 sampleflow123，已内置 BCrypt 哈希，可直接登录）
-- 哈希值由 BCryptPasswordEncoder 生成，盐随机但校验通用
INSERT INTO sys_user (username, password, real_name, department_id, status) VALUES
('admin',    '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '系统管理员', 1, 1),
('sample',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '样品管理员', 1, 1),
('tester',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '检测人员',   1, 1),
('reviewer', '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '审核人员',   1, 1),
('leader',   '$2a$10$h6rUUNK2TpC5rDGGRnBkNOkWnsbbJb2eiZm9Es0PwZaCG2IbUpAb6', '实验室负责人', 1, 1);

-- 6.4 用户-角色关联（每账号对应一个角色）
-- 说明：系统管理员 admin 额外授予全部角色，便于演示所有功能
INSERT INTO sys_user_role (user_id, role_id) VALUES
-- admin（用户ID=1）绑定全部 5 个角色
(1, 1), (1, 2), (1, 3), (1, 4), (1, 5),
-- sample（用户ID=2）→ 样品管理员（角色ID=2）
(2, 2),
-- tester（用户ID=3）→ 检测人员（角色ID=3）
(3, 3),
-- reviewer（用户ID=4）→ 审核人员（角色ID=4）
(4, 4),
-- leader（用户ID=5）→ 实验室负责人（角色ID=5）
(5, 5);

-- 6.5 初始检测项目示例（4 个）
INSERT INTO test_item (item_code, item_name, default_unit, default_method) VALUES
('ITM_PH',   'pH 值',     '',        '玻璃电极法'),
('ITM_LEAD', '铅含量',    'mg/kg',   '原子吸收法'),
('ITM_COLI', '大肠菌群',  'MPN/100g','平板计数法'),
('ITM_WATER','水分含量',  '%',       '烘干法');

-- 6.6 初始样品分类示例
INSERT INTO sample_category (category_code, category_name, parent_id) VALUES
('C_FOOD',  '食品及饮料样品', NULL),
('C_WATER', '水质检测样品',   NULL),
('C_SOIL',  '土壤及环境样品', NULL),
('C_CHEM',  '化学材料样品',   NULL);

-- 6.7 初始存放位置示例
INSERT INTO sample_location (location_code, location_name) VALUES
('LOC_A01', 'A区-1号冷藏柜'),
('LOC_A02', 'A区-2号常温架'),
('LOC_B01', 'B区-1号恒温柜'),
('LOC_C01', 'C区-化学试剂柜');

-- ================================================================
-- 7. 微信小程序绑定（sys_wx_binding）
-- ================================================================
-- 一个 openid 只允许一条有效绑定；解绑用 status=0 逻辑失效，保留审计痕迹
DROP TABLE IF EXISTS sys_wx_binding;
CREATE TABLE sys_wx_binding (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    openid         VARCHAR(64) NOT NULL COMMENT '小程序 openid',
    unionid        VARCHAR(64) NULL COMMENT '开放平台 unionid',
    user_id        BIGINT      NOT NULL COMMENT '绑定的系统用户 ID',
    bind_time      DATETIME    NULL COMMENT '绑定时间',
    last_login_time DATETIME   NULL COMMENT '最近登录时间',
    status         TINYINT     NOT NULL DEFAULT 1 COMMENT '1=有效 0=已解绑',
    create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_openid (openid),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB COMMENT='微信小程序账号绑定';

-- ================================================================
-- 完成
-- ================================================================
-- 执行完成后可执行以下校验语句确认：
--   SELECT COUNT(*) AS 表数量 FROM information_schema.tables WHERE table_schema='sampleflow';  -- 应为 20
--   SELECT username, real_name FROM sampleflow.sys_user;   -- 应看到 5 个账号
-- ================================================================
