-- AutoReview Studio 数据库初始化脚本 (MySQL)
-- 版本: v1.0
-- 日期: 2026-05-23
-- 说明: MySQL 8.0+ 兼容版本，包含完整的中文注释

-- ============================================================
-- 1. 用户表 sys_user
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
    nickname VARCHAR(50) DEFAULT NULL COMMENT '昵称',
    email VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    avatar VARCHAR(500) DEFAULT NULL COMMENT '头像URL',
    role TINYINT DEFAULT 2 COMMENT '角色类型(0:超级管理员 1:管理员 2:编辑 3:普通用户)',
    status TINYINT DEFAULT 1 COMMENT '状态(0:禁用 1:正常)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '用户表';
CREATE INDEX IF NOT EXISTS idx_sys_user_username ON sys_user(username);
CREATE INDEX IF NOT EXISTS idx_sys_user_role ON sys_user(role);
CREATE INDEX IF NOT EXISTS idx_sys_user_status ON sys_user(status);

-- ============================================================
-- 2. 产品表 product
-- ============================================================
CREATE TABLE IF NOT EXISTS product (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '产品ID',
    name VARCHAR(200) NOT NULL COMMENT '产品名称',
    brand VARCHAR(100) DEFAULT NULL COMMENT '品牌',
    model VARCHAR(100) DEFAULT NULL COMMENT '型号',
    category VARCHAR(50) DEFAULT NULL COMMENT '品类',
    price DECIMAL(10,2) DEFAULT NULL COMMENT '价格',
    specs TEXT DEFAULT NULL COMMENT '规格参数(JSON)',
    description TEXT DEFAULT NULL COMMENT '产品描述',
    cover_image VARCHAR(500) DEFAULT NULL COMMENT '封面图片URL',
    user_id BIGINT NOT NULL COMMENT '创建用户ID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '产品表';
CREATE INDEX IF NOT EXISTS idx_product_category ON product(category);
CREATE INDEX IF NOT EXISTS idx_product_brand ON product(brand);
CREATE INDEX IF NOT EXISTS idx_product_user_id ON product(user_id);

-- ============================================================
-- 3. 素材表 media_asset
-- ============================================================
CREATE TABLE IF NOT EXISTS media_asset (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '素材ID',
    product_id BIGINT DEFAULT NULL COMMENT '关联产品ID',
    project_id BIGINT DEFAULT NULL COMMENT '关联项目ID',
    type VARCHAR(20) NOT NULL COMMENT '素材类型(video:视频 image:图片 audio:音频)',
    file_name VARCHAR(255) NOT NULL COMMENT '文件名',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    file_size BIGINT DEFAULT NULL COMMENT '文件大小(字节)',
    mime_type VARCHAR(100) DEFAULT NULL COMMENT 'MIME类型',
    thumbnail VARCHAR(500) DEFAULT NULL COMMENT '缩略图路径',
    duration FLOAT DEFAULT NULL COMMENT '时长(秒)',
    resolution VARCHAR(20) DEFAULT NULL COMMENT '分辨率',
    width INT DEFAULT NULL COMMENT '宽度(像素)',
    height INT DEFAULT NULL COMMENT '高度(像素)',
    tags TEXT DEFAULT NULL COMMENT '标签(JSON数组)',
    metadata TEXT DEFAULT NULL COMMENT '元数据(JSON)',
    user_id BIGINT NOT NULL COMMENT '上传用户ID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '素材表';
CREATE INDEX IF NOT EXISTS idx_media_asset_product_id ON media_asset(product_id);
CREATE INDEX IF NOT EXISTS idx_media_asset_project_id ON media_asset(project_id);
CREATE INDEX IF NOT EXISTS idx_media_asset_type ON media_asset(type);
CREATE INDEX IF NOT EXISTS idx_media_asset_user_id ON media_asset(user_id);

-- ============================================================
-- 4. 测评项目表 review_project
-- ============================================================
CREATE TABLE IF NOT EXISTS review_project (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '项目ID',
    name VARCHAR(200) NOT NULL COMMENT '项目名称',
    product_name VARCHAR(200) NOT NULL COMMENT '产品名称',
    product_type TINYINT DEFAULT 0 COMMENT '产品类型(0:数码 1:家电 2:美妆 3:食品 4:其他)',
    review_type TINYINT DEFAULT 0 COMMENT '测评类型(0:开箱 1:性能 2:对比 3:体验)',
    description TEXT DEFAULT NULL COMMENT '项目描述',
    status TINYINT DEFAULT 0 COMMENT '状态(0:草稿 1:进行中 2:暂停 3:生成中 4:完成 5:已发布)',
    creator_id BIGINT NOT NULL COMMENT '创建者ID',
    product_id BIGINT DEFAULT NULL COMMENT '关联产品ID',
    material_files TEXT DEFAULT NULL COMMENT '素材文件列表(JSON)',
    script_content TEXT DEFAULT NULL COMMENT '脚本内容',
    storyboard_data TEXT DEFAULT NULL COMMENT '分镜数据(JSON)',
    output_video_path VARCHAR(500) DEFAULT NULL COMMENT '输出视频路径',
    output_project_path VARCHAR(500) DEFAULT NULL COMMENT '输出工程路径',
    config_params TEXT DEFAULT NULL COMMENT '配置参数(JSON)',
    duration INT DEFAULT 300 COMMENT '视频时长(秒)',
    resolution TINYINT DEFAULT 1 COMMENT '分辨率(0:720p 1:1080p 2:4K)',
    style TINYINT DEFAULT 0 COMMENT '风格(0:科技 1:时尚 2:简约 3:专业)',
    bgm_type TINYINT DEFAULT 0 COMMENT '背景音乐类型(0:电子 1:轻音乐 2:摇滚 3:自定义)',
    auto_voice TINYINT DEFAULT 1 COMMENT '自动配音(0:否 1:是)',
    voice_type TINYINT DEFAULT 1 COMMENT '配音类型(0:男声 1:女声 2:童声)',
    subtitle_style TINYINT DEFAULT 0 COMMENT '字幕样式(0:简约 1:描边 2:阴影)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '测评项目表';
CREATE INDEX IF NOT EXISTS idx_review_project_status ON review_project(status);
CREATE INDEX IF NOT EXISTS idx_review_project_creator_id ON review_project(creator_id);
CREATE INDEX IF NOT EXISTS idx_review_project_product_id ON review_project(product_id);
CREATE INDEX IF NOT EXISTS idx_review_project_product_type ON review_project(product_type);
CREATE INDEX IF NOT EXISTS idx_review_project_review_type ON review_project(review_type);

-- ============================================================
-- 5. 任务队列表 task_queue
-- ============================================================
CREATE TABLE IF NOT EXISTS task_queue (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '任务ID',
    project_id BIGINT NOT NULL COMMENT '关联项目ID',
    type VARCHAR(30) NOT NULL COMMENT '任务类型(script:脚本生成 storyboard:分镜生成 video:视频生成)',
    status VARCHAR(20) DEFAULT 'pending' COMMENT '状态(pending:待处理 processing:处理中 completed:已完成 failed:失败)',
    progress INT DEFAULT 0 COMMENT '进度(0-100)',
    input_data TEXT DEFAULT NULL COMMENT '输入数据(JSON)',
    result_data TEXT DEFAULT NULL COMMENT '结果数据(JSON)',
    error_msg TEXT DEFAULT NULL COMMENT '错误信息',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    started_at TIMESTAMP DEFAULT NULL COMMENT '开始时间',
    finished_at TIMESTAMP DEFAULT NULL COMMENT '完成时间',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '任务队列表';
CREATE INDEX IF NOT EXISTS idx_task_queue_project_id ON task_queue(project_id);
CREATE INDEX IF NOT EXISTS idx_task_queue_type ON task_queue(type);
CREATE INDEX IF NOT EXISTS idx_task_queue_status ON task_queue(status);
CREATE INDEX IF NOT EXISTS idx_task_queue_created_at ON task_queue(created_at);

-- ============================================================
-- 6. 系统配置表 sys_config
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '配置ID',
    config_key VARCHAR(100) NOT NULL UNIQUE COMMENT '配置键',
    config_value TEXT DEFAULT NULL COMMENT '配置值',
    description VARCHAR(255) DEFAULT NULL COMMENT '配置说明',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '系统配置表';
CREATE INDEX IF NOT EXISTS idx_sys_config_key ON sys_config(config_key);

-- ============================================================
-- 7. 操作日志表 sys_log
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '日志ID',
    user_id BIGINT DEFAULT NULL COMMENT '操作用户ID',
    username VARCHAR(50) DEFAULT NULL COMMENT '操作用户名',
    operation VARCHAR(100) NOT NULL COMMENT '操作描述',
    method VARCHAR(200) DEFAULT NULL COMMENT '请求方法',
    params TEXT DEFAULT NULL COMMENT '请求参数',
    ip VARCHAR(50) DEFAULT NULL COMMENT 'IP地址',
    duration INT DEFAULT NULL COMMENT '执行时长(ms)',
    status TINYINT DEFAULT 1 COMMENT '状态(0:失败 1:成功)',
    error_msg TEXT DEFAULT NULL COMMENT '错误信息',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) COMMENT '操作日志表';
CREATE INDEX IF NOT EXISTS idx_sys_log_user_id ON sys_log(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_log_created_at ON sys_log(created_at);

-- ============================================================
-- 8. 角色表 sys_role
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '角色ID',
    name VARCHAR(50) NOT NULL COMMENT '角色名称',
    code VARCHAR(50) NOT NULL UNIQUE COMMENT '角色编码',
    description VARCHAR(255) DEFAULT NULL COMMENT '角色描述',
    status TINYINT DEFAULT 1 COMMENT '状态(0:禁用 1:正常)',
    sort INT DEFAULT 0 COMMENT '排序',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '角色表';
CREATE INDEX IF NOT EXISTS idx_sys_role_code ON sys_role(code);
CREATE INDEX IF NOT EXISTS idx_sys_role_status ON sys_role(status);

-- ============================================================
-- 9. 权限表 sys_permission
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_permission (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '权限ID',
    name VARCHAR(50) NOT NULL COMMENT '权限名称',
    code VARCHAR(100) NOT NULL UNIQUE COMMENT '权限编码',
    type VARCHAR(20) NOT NULL COMMENT '权限类型(menu:菜单 button:按钮)',
    parent_id BIGINT DEFAULT 0 COMMENT '父级ID(0为顶级)',
    path VARCHAR(100) DEFAULT NULL COMMENT '路由路径',
    icon VARCHAR(50) DEFAULT NULL COMMENT '图标',
    sort INT DEFAULT 0 COMMENT '排序',
    status TINYINT DEFAULT 1 COMMENT '状态(0:禁用 1:正常)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记(0:正常 1:已删除)'
) COMMENT '权限表';
CREATE INDEX IF NOT EXISTS idx_sys_permission_code ON sys_permission(code);
CREATE INDEX IF NOT EXISTS idx_sys_permission_type ON sys_permission(type);
CREATE INDEX IF NOT EXISTS idx_sys_permission_parent_id ON sys_permission(parent_id);

-- ============================================================
-- 10. 角色权限关联表 sys_role_permission
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_role_permission (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) COMMENT '角色权限关联表';
CREATE INDEX IF NOT EXISTS idx_sys_role_permission_role_id ON sys_role_permission(role_id);
CREATE INDEX IF NOT EXISTS idx_sys_role_permission_permission_id ON sys_role_permission(permission_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_role_permission ON sys_role_permission(role_id, permission_id);

-- ============================================================
-- 11. 用户角色关联表 sys_user_role
-- ============================================================
CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) COMMENT '用户角色关联表';
CREATE INDEX IF NOT EXISTS idx_sys_user_role_user_id ON sys_user_role(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_role_id ON sys_user_role(role_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_user_role ON sys_user_role(user_id, role_id);

-- ============================================================
-- 初始数据 - 使用 INSERT IGNORE 避免重复插入
-- ============================================================

-- 插入默认管理员账号 (密码: test123)
INSERT IGNORE INTO sys_user (id, username, password, nickname, email, role, status, deleted)
VALUES (1, 'admin', '$2a$10$nVUpbuP032Dfe8j1mXGZweznH57/O4dJWR1mtauqmZ3E6UE6c0TbG', '系统管理员', 'admin@autoreview.com', 0, 1, 0);

-- 插入测试用户 (密码: test123)
INSERT IGNORE INTO sys_user (id, username, password, nickname, email, role, status, deleted)
VALUES (2, 'editor', '$2a$10$nVUpbuP032Dfe8j1mXGZweznH57/O4dJWR1mtauqmZ3E6UE6c0TbG', '编辑用户', 'editor@autoreview.com', 1, 1, 0);

INSERT IGNORE INTO sys_user (id, username, password, nickname, email, role, status, deleted)
VALUES (3, 'user', '$2a$10$nVUpbuP032Dfe8j1mXGZweznH57/O4dJWR1mtauqmZ3E6UE6c0TbG', '普通用户', 'user@autoreview.com', 2, 1, 0);

-- 插入系统默认配置
INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (1, 'site.name', 'AutoReview Studio', '站点名称');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (2, 'site.logo', '/logo.png', '站点Logo');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (3, 'llm.api_key', '', 'LLM API密钥');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (4, 'llm.model', 'gpt-4', 'LLM模型名称');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (5, 'llm.base_url', 'https://api.openai.com/v1', 'LLM API基础URL');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (6, 'llm.max_tokens', '4096', 'LLM最大Token数');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (7, 'llm.temperature', '0.7', 'LLM温度参数');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (8, 'tts.provider', 'edge-tts', 'TTS服务提供商');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (9, 'storage.provider', 'local', '文件存储提供商');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (10, 'storage.endpoint', 'http://localhost:9000', '存储服务地址');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (11, 'storage.bucket', 'autoreview', '存储Bucket名称');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (12, 'video.default_resolution', '1080p', '默认视频分辨率');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (13, 'video.default_duration', '300', '默认视频时长(秒)');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (14, 'rabbitmq.host', 'localhost', 'RabbitMQ主机');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (15, 'rabbitmq.port', '5672', 'RabbitMQ端口');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (16, 'rabbitmq.user', 'guest', 'RabbitMQ用户名');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (17, 'rabbitmq.pass', 'guest', 'RabbitMQ密码');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (18, 'rabbitmq.queue', 'autoreview', 'RabbitMQ队列名');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (19, 'java.backend_url', 'http://localhost:8081', 'Java后端地址');

INSERT IGNORE INTO sys_config (id, config_key, config_value, description)
VALUES (20, 'callback.timeout', '300000', '回调超时时间(ms)');

-- 插入示例产品数据
INSERT IGNORE INTO product (id, name, brand, model, category, price, description, user_id, deleted)
VALUES (1, 'iPhone 16 Pro Max', 'Apple', 'iPhone 16 Pro Max', '手机', 9999.00, '苹果最新旗舰手机，搭载A18 Pro芯片', 1, 0);

INSERT IGNORE INTO product (id, name, brand, model, category, price, description, user_id, deleted)
VALUES (2, 'MacBook Pro 16', 'Apple', 'MacBook Pro 16 M4 Max', '电脑', 27999.00, '苹果专业笔记本电脑，M4 Max芯片', 1, 0);

INSERT IGNORE INTO product (id, name, brand, model, category, price, description, user_id, deleted)
VALUES (3, 'AirPods Pro 3', 'Apple', 'AirPods Pro 3', '耳机', 1899.00, '苹果主动降噪耳机，H3芯片', 1, 0);

INSERT IGNORE INTO product (id, name, brand, model, category, price, description, user_id, deleted)
VALUES (4, 'iPad Pro M4', 'Apple', 'iPad Pro 13 M4', '平板', 8999.00, '苹果超薄平板电脑，M4芯片', 1, 0);

INSERT IGNORE INTO product (id, name, brand, model, category, price, description, user_id, deleted)
VALUES (5, 'Sony WH-1000XM6', 'Sony', 'WH-1000XM6', '耳机', 2999.00, '索尼旗舰降噪耳机', 1, 0);

-- 插入示例测评项目数据
INSERT IGNORE INTO review_project (id, name, product_name, product_type, review_type, description, status, creator_id, product_id, config_params, deleted)
VALUES (1, 'iPhone 16 Pro Max 开箱测评', 'iPhone 16 Pro Max', 1, 0, '全面开箱体验iPhone 16 Pro Max，展示外观设计和配件', 5, 1, 1,
'{"duration":300,"resolution":1,"style":0,"bgmType":0,"autoVoice":1,"voiceType":1,"subtitleStyle":0}', 0);

INSERT IGNORE INTO review_project (id, name, product_name, product_type, review_type, description, status, creator_id, product_id, config_params, deleted)
VALUES (2, 'MacBook Pro M4 性能测试', 'MacBook Pro 16 M4 Max', 1, 1, '全面性能测试MacBook Pro，包括CPU、GPU、续航', 3, 1, 2,
'{"duration":600,"resolution":2,"style":3,"bgmType":1,"autoVoice":1,"voiceType":0,"subtitleStyle":1}', 0);

INSERT IGNORE INTO review_project (id, name, product_name, product_type, review_type, description, status, creator_id, product_id, config_params, deleted)
VALUES (3, 'AirPods Pro 3 vs XM6 对比评测', 'AirPods Pro 3', 1, 2, 'AirPods Pro 3与Sony WH-1000XM6全面对比', 0, 1, 3,
'{"duration":300,"resolution":1,"style":1,"bgmType":0,"autoVoice":1,"voiceType":2,"subtitleStyle":0}', 0);

INSERT IGNORE INTO review_project (id, name, product_name, product_type, review_type, description, status, creator_id, product_id, config_params, deleted)
VALUES (4, 'iPad Pro M4 深度体验', 'iPad Pro 13 M4', 1, 3, '深度体验iPad Pro M4的生产力场景', 1, 1, 4,
'{"duration":300,"resolution":1,"style":2,"bgmType":1,"autoVoice":1,"voiceType":1,"subtitleStyle":2}', 0);

-- 插入示例素材数据
INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (1, 1, 1, 'video', 'iphone_unboxing_raw.mp4', '/uploads/video/iphone_unboxing_raw.mp4', 524288000, 'video/mp4', '/uploads/thumb/iphone_unboxing_raw.jpg', 1800.5, '1920x1080', 1920, 1080, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (2, 1, 1, 'image', 'iphone_box_photo.jpg', '/uploads/image/iphone_box_photo.jpg', 5242880, 'image/jpeg', '/uploads/thumb/iphone_box_photo.jpg', NULL, '4032x3024', 4032, 3024, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (3, 2, 2, 'video', 'macbook_benchmark_raw.mp4', '/uploads/video/macbook_benchmark_raw.mp4', 1073741824, 'video/mp4', '/uploads/thumb/macbook_benchmark_raw.jpg', 3600.0, '3840x2160', 3840, 2160, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (4, 3, 3, 'video', 'airpods_review_raw.mp4', '/uploads/video/airpods_review_raw.mp4', 838860800, 'video/mp4', '/uploads/thumb/airpods_review_raw.jpg', 2400.0, '1920x1080', 1920, 1080, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (5, 3, 3, 'video', 'xm6_review_raw.mp4', '/uploads/video/xm6_review_raw.mp4', 838860800, 'video/mp4', '/uploads/thumb/xm6_review_raw.jpg', 2400.0, '1920x1080', 1920, 1080, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (6, 4, 4, 'video', 'ipad_experience_raw.mp4', '/uploads/video/ipad_experience_raw.mp4', 1048576000, 'video/mp4', '/uploads/thumb/ipad_experience_raw.jpg', 3000.0, '1920x1080', 1920, 1080, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (7, NULL, NULL, 'image', 'bg_tech.png', '/uploads/image/bg_tech.png', 2097152, 'image/png', '/uploads/thumb/bg_tech.png', NULL, '1920x1080', 1920, 1080, 1, 0);

INSERT IGNORE INTO media_asset (id, product_id, project_id, type, file_name, file_path, file_size, mime_type, thumbnail, duration, resolution, width, height, user_id, deleted)
VALUES (8, NULL, NULL, 'audio', 'bgm_electronic.mp3', '/uploads/audio/bgm_electronic.mp3', 5242880, 'audio/mpeg', NULL, 180.0, NULL, NULL, NULL, 1, 0);

-- ============================================================
-- 角色初始数据
-- ============================================================
INSERT IGNORE INTO sys_role (id, name, code, description, status, sort, deleted)
VALUES (1, '超级管理员', 'super_admin', '拥有所有权限', 1, 1, 0);

INSERT IGNORE INTO sys_role (id, name, code, description, status, sort, deleted)
VALUES (2, '管理员', 'admin', '拥有大部分管理权限', 1, 2, 0);

INSERT IGNORE INTO sys_role (id, name, code, description, status, sort, deleted)
VALUES (3, '编辑', 'editor', '内容编辑权限', 1, 3, 0);

INSERT IGNORE INTO sys_role (id, name, code, description, status, sort, deleted)
VALUES (4, '普通用户', 'user', '基础访问权限', 1, 4, 0);

-- ============================================================
-- 权限初始数据 - 菜单权限
-- ============================================================
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (1, '工作台', 'dashboard', 'menu', 0, '/dashboard', 'HomeFilled', 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (2, '测评项目', 'project', 'menu', 0, '/projects', 'VideoCameraFilled', 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (3, '素材管理', 'asset', 'menu', 0, '/assets', 'FolderOpened', 3, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (4, 'AI文案引擎', 'script', 'menu', 0, '/script-engine', 'MagicStick', 4, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (5, '模型配置', 'model', 'menu', 0, '/settings', 'Setting', 5, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (6, '系统管理', 'system', 'menu', 0, NULL, 'Tools', 6, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (7, '用户管理', 'user:manage', 'menu', 6, '/users', 'UserFilled', 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (8, '角色管理', 'role:manage', 'menu', 6, '/roles', 'Avatar', 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (9, '权限管理', 'permission:manage', 'menu', 6, '/permissions', 'Lock', 3, 1, 0);

-- ============================================================
-- 权限初始数据 - 按钮权限
-- ============================================================
-- 用户管理按钮
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (100, '新增用户', 'user:add', 'button', 7, NULL, NULL, 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (101, '编辑用户', 'user:edit', 'button', 7, NULL, NULL, 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (102, '删除用户', 'user:delete', 'button', 7, NULL, NULL, 3, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (103, '修改密码', 'user:password', 'button', 7, NULL, NULL, 4, 1, 0);

-- 角色管理按钮
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (110, '新增角色', 'role:add', 'button', 8, NULL, NULL, 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (111, '编辑角色', 'role:edit', 'button', 8, NULL, NULL, 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (112, '删除角色', 'role:delete', 'button', 8, NULL, NULL, 3, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (113, '分配权限', 'role:permission', 'button', 8, NULL, NULL, 4, 1, 0);

-- 权限管理按钮
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (120, '新增权限', 'permission:add', 'button', 9, NULL, NULL, 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (121, '编辑权限', 'permission:edit', 'button', 9, NULL, NULL, 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (122, '删除权限', 'permission:delete', 'button', 9, NULL, NULL, 3, 1, 0);

-- 测评项目按钮
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (130, '新增项目', 'project:add', 'button', 2, NULL, NULL, 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (131, '编辑项目', 'project:edit', 'button', 2, NULL, NULL, 2, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (132, '删除项目', 'project:delete', 'button', 2, NULL, NULL, 3, 1, 0);

-- 素材管理按钮
INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (140, '上传素材', 'asset:upload', 'button', 3, NULL, NULL, 1, 1, 0);

INSERT IGNORE INTO sys_permission (id, name, code, type, parent_id, path, icon, sort, status, deleted)
VALUES (141, '删除素材', 'asset:delete', 'button', 3, NULL, NULL, 2, 1, 0);

-- ============================================================
-- 角色权限关联初始数据 - 超级管理员拥有所有权限
-- ============================================================
INSERT IGNORE INTO sys_role_permission (role_id, permission_id) 
SELECT 1, id FROM sys_permission WHERE deleted = 0;

-- 管理员权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id) 
SELECT 2, id FROM sys_permission WHERE deleted = 0 AND code NOT IN ('role:delete', 'permission:delete');

-- 编辑权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id) 
SELECT 3, id FROM sys_permission WHERE deleted = 0 AND code IN ('dashboard', 'project', 'asset', 'script', 'project:add', 'project:edit', 'asset:upload', 'asset:delete');

-- 普通用户权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id) 
SELECT 4, id FROM sys_permission WHERE deleted = 0 AND code IN ('dashboard', 'project', 'asset', 'script');

-- ============================================================
-- 用户角色关联初始数据
-- ============================================================
INSERT IGNORE INTO sys_user_role (id, user_id, role_id)
VALUES (1, 1, 1);

INSERT IGNORE INTO sys_user_role (id, user_id, role_id)
VALUES (2, 2, 3);

INSERT IGNORE INTO sys_user_role (id, user_id, role_id)
VALUES (3, 3, 4);
