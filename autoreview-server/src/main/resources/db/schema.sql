-- AutoReview Studio 数据库初始化脚本
-- 版本: v1.0
-- 日期: 2026-05-18

-- 创建数据库
CREATE DATABASE IF NOT EXISTS autoreview CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE autoreview;

-- 1. 用户表 sys_user
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT 'BCrypt加密密码',
    nickname VARCHAR(50) DEFAULT NULL COMMENT '昵称',
    email VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    avatar VARCHAR(500) DEFAULT NULL COMMENT '头像URL',
    role TINYINT DEFAULT 2 COMMENT '角色: 0管理员 1编辑 2普通用户',
    status TINYINT DEFAULT 1 COMMENT '状态: 0禁用 1启用',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除: 0正常 1删除',
    INDEX idx_username (username),
    INDEX idx_role (role),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 2. 产品表 product
CREATE TABLE IF NOT EXISTS product (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    name VARCHAR(200) NOT NULL COMMENT '产品名称',
    brand VARCHAR(100) DEFAULT NULL COMMENT '品牌',
    model VARCHAR(100) DEFAULT NULL COMMENT '型号',
    category VARCHAR(50) DEFAULT NULL COMMENT '品类: 手机/电脑/耳机/平板等',
    price DECIMAL(10,2) DEFAULT NULL COMMENT '价格',
    specs JSON DEFAULT NULL COMMENT '产品参数规格(JSON格式)',
    description TEXT DEFAULT NULL COMMENT '产品描述',
    cover_image VARCHAR(500) DEFAULT NULL COMMENT '产品封面图',
    user_id BIGINT NOT NULL COMMENT '创建者ID',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_category (category),
    INDEX idx_brand (brand),
    INDEX idx_user_id (user_id),
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产品表';

-- 3. 素材表 media_asset
CREATE TABLE IF NOT EXISTS media_asset (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    product_id BIGINT DEFAULT NULL COMMENT '关联产品ID',
    project_id BIGINT DEFAULT NULL COMMENT '关联项目ID',
    type VARCHAR(20) NOT NULL COMMENT '类型: video/image/audio/document',
    file_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_path VARCHAR(500) NOT NULL COMMENT '文件存储路径',
    file_size BIGINT DEFAULT NULL COMMENT '文件大小(字节)',
    mime_type VARCHAR(100) DEFAULT NULL COMMENT 'MIME类型',
    thumbnail VARCHAR(500) DEFAULT NULL COMMENT '缩略图路径',
    duration FLOAT DEFAULT NULL COMMENT '视频时长(秒)',
    resolution VARCHAR(20) DEFAULT NULL COMMENT '分辨率 如 1920x1080',
    width INT DEFAULT NULL COMMENT '宽度(像素)',
    height INT DEFAULT NULL COMMENT '高度(像素)',
    tags JSON DEFAULT NULL COMMENT '标签数组',
    metadata JSON DEFAULT NULL COMMENT '额外元数据',
    user_id BIGINT NOT NULL COMMENT '上传者ID',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_product_id (product_id),
    INDEX idx_project_id (project_id),
    INDEX idx_type (type),
    INDEX idx_user_id (user_id),
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE SET NULL,
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='素材表';

-- 4. 测评项目表 review_project
CREATE TABLE IF NOT EXISTS review_project (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    name VARCHAR(200) NOT NULL COMMENT '项目名称',
    product_name VARCHAR(200) NOT NULL COMMENT '产品名称',
    product_type TINYINT DEFAULT 0 COMMENT '产品类型: 0软件 1硬件 2服务',
    review_type TINYINT DEFAULT 0 COMMENT '测评类型: 0开箱 1性能测试 2对比评测 3深度体验',
    description TEXT DEFAULT NULL COMMENT '项目描述',
    status TINYINT DEFAULT 0 COMMENT '状态: 0草稿 1生成脚本中 2脚本待审核 3剪辑中 4渲染中 5已完成 6失败',
    creator_id BIGINT NOT NULL COMMENT '创建者ID',
    product_id BIGINT DEFAULT NULL COMMENT '关联产品ID',
    material_files JSON DEFAULT NULL COMMENT '素材文件路径数组',
    script_content JSON DEFAULT NULL COMMENT '生成的脚本内容',
    storyboard_data JSON DEFAULT NULL COMMENT '分镜数据',
    output_video_path VARCHAR(500) DEFAULT NULL COMMENT '输出视频路径',
    output_project_path VARCHAR(500) DEFAULT NULL COMMENT '可编辑项目文件路径',
    config_params JSON DEFAULT NULL COMMENT '项目参数配置',
    duration INT DEFAULT 300 COMMENT '视频时长(秒)',
    resolution TINYINT DEFAULT 1 COMMENT '分辨率: 0-720p 1-1080p 2-2K 3-4K',
    style TINYINT DEFAULT 0 COMMENT '风格: 0科技感 1简约 2活泼 3专业',
    bgm_type TINYINT DEFAULT 0 COMMENT '背景音乐: 0电子 1轻音乐 2无',
    auto_voice TINYINT DEFAULT 1 COMMENT '自动配音: 0否 1是',
    voice_type TINYINT DEFAULT 1 COMMENT '配音类型: 0男声 1女声 2AI合成',
    subtitle_style TINYINT DEFAULT 0 COMMENT '字幕样式: 0简约 1科技 2卡通',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_status (status),
    INDEX idx_creator_id (creator_id),
    INDEX idx_product_id (product_id),
    INDEX idx_product_type (product_type),
    INDEX idx_review_type (review_type),
    FOREIGN KEY (creator_id) REFERENCES sys_user(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评项目表';

-- 5. 任务队列表 task_queue
CREATE TABLE IF NOT EXISTS task_queue (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    project_id BIGINT NOT NULL COMMENT '关联项目',
    type VARCHAR(30) NOT NULL COMMENT '任务类型: generate_script/auto_edit/tts',
    status VARCHAR(20) DEFAULT 'pending' COMMENT '状态: pending/running/success/failed/cancelled',
    progress INT DEFAULT 0 COMMENT '进度百分比(0-100)',
    input_data JSON DEFAULT NULL COMMENT '输入参数',
    result_data JSON DEFAULT NULL COMMENT '输出结果',
    error_msg TEXT DEFAULT NULL COMMENT '错误信息',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    started_at DATETIME DEFAULT NULL COMMENT '开始时间',
    finished_at DATETIME DEFAULT NULL COMMENT '完成时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_project_id (project_id),
    INDEX idx_type (type),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (project_id) REFERENCES review_project(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务队列表';

-- 6. 系统配置表 sys_config
CREATE TABLE IF NOT EXISTS sys_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    config_key VARCHAR(100) NOT NULL UNIQUE COMMENT '配置键',
    config_value TEXT DEFAULT NULL COMMENT '配置值',
    description VARCHAR(255) DEFAULT NULL COMMENT '配置说明',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置表';

-- 7. 操作日志表 sys_log
CREATE TABLE IF NOT EXISTS sys_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT DEFAULT NULL COMMENT '操作用户ID',
    username VARCHAR(50) DEFAULT NULL COMMENT '操作用户名',
    operation VARCHAR(100) NOT NULL COMMENT '操作描述',
    method VARCHAR(200) DEFAULT NULL COMMENT '请求方法',
    params TEXT DEFAULT NULL COMMENT '请求参数',
    ip VARCHAR(50) DEFAULT NULL COMMENT 'IP地址',
    duration INT DEFAULT NULL COMMENT '执行时长(ms)',
    status TINYINT DEFAULT 1 COMMENT '状态: 0失败 1成功',
    error_msg TEXT DEFAULT NULL COMMENT '错误信息',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- 插入默认管理员账号 (密码: admin123)
-- BCrypt加密后的密码
INSERT INTO sys_user (username, password, nickname, email, role, status) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iAt6Z5EO', '系统管理员', 'admin@autoreview.com', 0, 1)
ON DUPLICATE KEY UPDATE username = username;

-- 插入系统默认配置
INSERT INTO sys_config (config_key, config_value, description) VALUES
('site.name', 'AutoReview Studio', '站点名称'),
('site.logo', '/logo.png', '站点Logo'),
('llm.api_key', '', 'LLM API密钥'),
('llm.model', 'gpt-4', 'LLM模型名称'),
('llm.base_url', 'https://api.openai.com/v1', 'LLM API基础URL'),
('tts.provider', 'edge-tts', 'TTS服务提供商'),
('storage.provider', 'minio', '文件存储提供商'),
('storage.endpoint', 'http://localhost:9000', '存储服务地址'),
('storage.bucket', 'autoreview', '存储Bucket名称'),
('video.default_resolution', '1080p', '默认视频分辨率'),
('video.default_duration', '300', '默认视频时长(秒)')
ON DUPLICATE KEY UPDATE config_key = config_key;

-- 提交事务
COMMIT;
