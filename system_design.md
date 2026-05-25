**AutoReview Studio**

数码科技产品测评自动化生产平台

系统架构设计文档

版本：v1.0 日期：2026-05-18

技术栈：Java + Python + Node.js

**一、项目概述与需求分析**

**1.1 项目背景**

随着短视频和科技测评内容的爆发式增长，内容创作者面临着巨大的产能压力。一个完整的产品测评视频通常需要经历：产品资料收集
→ 文案撰写 → 素材拍摄 → 视频剪辑 →
配音合成等多个环节，耗时耗力。本项目旨在构建一套全流程自动化的测评内容生产平台，大幅提升内容创作效率。

**1.2 核心功能需求**

  -------------- -------------------------------- ------------------------------------
  **功能模块**   **子功能**                       **说明**

  用户系统       登录/注册、角色管理、权限控制    支持管理员、编辑、普通用户三种角色

  产品管理       产品信息录入、素材库管理         支持视频、图片、文字参数等多种素材

  文案生成       AI自动生成测评文案、分镜脚本     基于产品参数智能生成结构化文案

  自动剪辑       素材匹配、时间线组织、视频导出   输出MP4成品 + PR/FCP可编辑项目文件

  项目管理       任务调度、进度跟踪、历史记录     全流程任务管理与状态跟踪
  -------------- -------------------------------- ------------------------------------

**1.3 系统数据流**

整个系统的数据流如下：

① 用户登录系统，创建测评项目，录入产品信息（名称、参数、价格等）

② 上传素材（视频片段、产品图片、参数文档）到素材库

③ 系统调用 Python AI 模块，基于产品信息自动生成测评文案和分镜脚本

④ 用户确认/编辑文案后，系统调用 Python 剪辑模块进行自动剪辑

⑤ 剪辑完成后输出 MP4 成品视频和可编辑项目文件

⑥ 用户可预览、下载或直接发布到各平台

**二、系统整体架构**

**2.1 架构概览**

系统采用前后端分离的微服务架构，分为三大核心层：

  ------------------ ----------------------- ------------------------------
  **层级**           **技术**                **职责**

  前端层             Vue3 + Element Plus /   用户界面、项目管理、预览播放
                     Electron                

  后端服务层         Spring Boot +           用户管理、任务调度、API服务
                     MyBatis-Plus            

  AI/剪辑引擎层      Python + FFmpeg +       文案生成、视频剪辑、素材处理
                     MoviePy                 
  ------------------ ----------------------- ------------------------------

**2.2 模块划分**

**2.2.1 用户与认证模块 (auth-service)**

负责用户注册、登录、JWT Token
签发与验证、角色权限管理。支持管理员、编辑、普通用户三种角色，基于 RBAC
模型实现细粒度权限控制。

**2.2.2 产品与素材管理模块 (asset-service)**

管理产品基本信息（名称、品牌、型号、参数规格、价格等），以及关联的多媒体素材库（视频片段、产品图片、参数文档）。素材支持标签分类、智能检索。

**2.2.3 AI文案生成模块 (script-engine)**

Python 微服务，接收产品信息，通过 LLM
生成结构化测评文案。输出包括：开场白、外观评测、性能测试、对比评价、总结推荐等章节，以及对应的分镜脚本。

**2.2.4 自动剪辑模块 (edit-engine)**

Python 微服务，基于分镜脚本和素材库自动组织时间线。通过 FFmpeg/MoviePy
实现视频拼接、转场特效、字幕叠加、配音混音、背景音乐等功能。同时生成 PR
XML 或 FCPXML 可编辑项目文件。

**2.2.5 任务调度模块 (task-scheduler)**

基于消息队列（RabbitMQ/Redis
Stream）的异步任务调度系统。管理文案生成、视频剪辑等耗时任务的排队、执行、进度回调和失败重试。

**2.3 模块间通信**

  --------------- ---------------------------- --------------------------------
  **通信方式**    **场景**                     **说明**

  REST API        前端↔后端、后端↔Python引擎   同步调用，如查询、上传、下载

  消息队列        后端→Python引擎              异步任务，如文案生成、视频剪辑

  WebSocket       后端→前端                    实时进度推送、任务状态通知
  --------------- ---------------------------- --------------------------------

**三、技术选型与技术栈**

**3.1 技术栈总览**

  ------------ ------------------- ---------- ------------------------------
  **层级**     **技术**            **版本**   **用途**

  前端         Vue 3 + Element     Vue 3.4+   管理后台界面
               Plus                           

  桌面客户端   Electron            28+        参考腾讯管家风格的桌面应用

  后端框架     Spring Boot         3.2+       核心业务服务

  ORM          MyBatis-Plus        3.5+       数据库操作

  数据库       MySQL               8.0+       业务数据存储

  缓存         Redis               7.0+       缓存、会话、消息队列

  消息队列     RabbitMQ            3.12+      异步任务调度

  文件存储     MinIO               最新       素材、视频文件存储

  AI引擎       Python + OpenAI API 3.11+      文案生成

  视频处理     FFmpeg + MoviePy    FFmpeg 6+  视频剪辑、编码

  语音合成     Edge-TTS / Azure    \-         文案配音生成
               TTS                            
  ------------ ------------------- ---------- ------------------------------

**3.2 关键技术决策说明**

**3.2.1 为什么选择 Java + Python 混合架构**

Java
在企业级应用中生态成熟，特别是用户管理、权限控制、任务调度等方面拥有丰富的框架支持。Python
则在 AI、视频处理领域拥有无可比拟的生态（OpenAI
SDK、FFmpeg、MoviePy、Pillow 等）。两者通过 REST API
和消息队列协作，各发挥所长。

**3.2.2 为什么使用 Electron**

参考腾讯管家 PC 端的页面效果，需要一个富客户端能力的桌面应用。Electron
可以包裵 Vue3
前端，同时提供本地文件系统访问能力，方便素材的本地预览和管理。

**3.2.3 为什么使用 FFmpeg + MoviePy**

FFmpeg 是视频处理领域的事实标准，性能强大且功能全面。MoviePy
提供了更高层的 Pythonic
API，方便快速开发。两者结合可以实现复杂的视频合成、转场、字幕、配音等功能。

**四、数据库设计**

**4.1 核心数据表**

系统共设计 8
张核心数据表，覆盖用户、产品、素材、项目、任务等全部业务场景。

**4.1.1 sys_user 用户表**

  ------------------- ------------------- -------------------------------
  **字段名**          **类型**            **说明**

  id                  BIGINT PK           主键ID

  username            VARCHAR(50)         用户名

  password            VARCHAR(255)        BCrypt加密密码

  nickname            VARCHAR(50)         昵称

  email               VARCHAR(100)        邮箱

  role                TINYINT             角色: 0管理员 1编辑 2普通用户

  status              TINYINT             状态: 0禁用 1启用

  created_at          DATETIME            创建时间

  updated_at          DATETIME            更新时间
  ------------------- ------------------- -------------------------------

**4.1.2 product 产品表**

  ------------------- ------------------- -------------------------------
  **字段名**          **类型**            **说明**

  id                  BIGINT PK           主键ID

  name                VARCHAR(200)        产品名称

  brand               VARCHAR(100)        品牌

  model               VARCHAR(100)        型号

  category            VARCHAR(50)         品类: 手机/电脑/耳机/平板等

  price               DECIMAL(10,2)       价格

  specs               JSON                产品参数规格(JSON格式)

  description         TEXT                产品描述

  user_id             BIGINT FK           创建者ID

  created_at          DATETIME            创建时间
  ------------------- ------------------- -------------------------------

**4.1.3 media_asset 素材表**

  ------------------- ------------------- -------------------------------
  **字段名**          **类型**            **说明**

  id                  BIGINT PK           主键ID

  product_id          BIGINT FK           关联产品ID

  type                VARCHAR(20)         类型: video/image/audio

  file_path           VARCHAR(500)        文件存储路径(MinIO)

  thumbnail           VARCHAR(500)        缩略图路径

  duration            FLOAT               视频时长(秒)

  resolution          VARCHAR(20)         分辨率 如 1920x1080

  tags                JSON                标签数组

  metadata            JSON                额外元数据

  created_at          DATETIME            上传时间
  ------------------- ------------------- -------------------------------

**4.1.4 review_project 测评项目表**

  ------------------- ------------------- ----------------------------------------
  **字段名**          **类型**            **说明**

  id                  BIGINT PK           主键ID

  title               VARCHAR(200)        项目标题

  product_id          BIGINT FK           关联产品

  user_id             BIGINT FK           创建者

  status              VARCHAR(20)         状态:
                                          draft/scripting/editing/rendering/done

  script_content      JSON                生成的文案内容

  storyboard          JSON                分镜脚本

  output_video        VARCHAR(500)        成品视频路径

  output_project      VARCHAR(500)        可编辑项目文件路径

  created_at          DATETIME            创建时间

  updated_at          DATETIME            更新时间
  ------------------- ------------------- ----------------------------------------

**4.1.5 task_queue 任务队列表**

  ------------------- ------------------- --------------------------------
  **字段名**          **类型**            **说明**

  id                  BIGINT PK           主键ID

  project_id          BIGINT FK           关联项目

  type                VARCHAR(30)         任务类型:
                                          generate_script/auto_edit/tts

  status              VARCHAR(20)         状态:
                                          pending/running/success/failed

  progress            INT                 进度百分比(0-100)

  input_data          JSON                输入参数

  result_data         JSON                输出结果

  error_msg           TEXT                错误信息

  retry_count         INT                 重试次数

  created_at          DATETIME            创建时间

  started_at          DATETIME            开始时间

  finished_at         DATETIME            完成时间
  ------------------- ------------------- --------------------------------

**五、Java后端核心代码逻辑**

**5.1 项目结构**

> autoreview-server/
>
> src/main/java/com/autoreview/
>
> config/ \# 配罾类 (Security, Redis, RabbitMQ, MinIO)
>
> controller/ \# 控制器层 (REST API 入口)
>
> service/ \# 业务逻辑层
>
> mapper/ \# MyBatis-Plus 数据访问层
>
> entity/ \# 数据库实体类
>
> dto/ \# 数据传输对象
>
> security/ \# JWT + Spring Security 认证
>
> mq/ \# 消息队列生产者/消费者
>
> websocket/ \# WebSocket 进度推送
>
> client/ \# Python引擎 HTTP客户端
>
> exception/ \# 全局异常处理
>
> src/main/resources/
>
> application.yml \# 主配置文件
>
> mapper/ \# MyBatis XML映射文件

**5.2 登录认证流程**

登录流程基于 Spring Security + JWT 实现：

① 用户提交用户名和密码

② AuthController 接收请求，调用 AuthService 验证

③ 验证成功后生成 JWT Token（含用户ID、角色、过期时间）

④ 前端后续请求携带 Token 在 Header 中

⑤ JwtAuthFilter 拦截请求，解析 Token 并设置安全上下文

⑥ 接口级权限控制通过 \@PreAuthorize 注解实现

**5.3 核心 Controller 代码逻辑**

**5.3.1 AuthController - 认证控制器**

> \@RestController
>
> \@RequestMapping(\"/api/auth\")
>
> public class AuthController {
>
> \@PostMapping(\"/login\")
>
> public Result\<LoginVO\> login(@RequestBody LoginDTO dto) {
>
> // 1. 校验用户名密码
>
> // 2. BCrypt匹配密码
>
> // 3. 生成JWT Token
>
> // 4. 返回Token + 用户信息
>
> }
>
> \@PostMapping(\"/register\")
>
> public Result\<Void\> register(@RequestBody RegisterDTO dto) {
>
> // 1. 校验用户名是否已存在
>
> // 2. BCrypt加密密码
>
> // 3. 保存用户信息
>
> }
>
> }

**5.3.2 ProductController - 产品管理**

> \@RestController
>
> \@RequestMapping(\"/api/product\")
>
> public class ProductController {
>
> \@PostMapping // 创建产品
>
> \@GetMapping(\"/{id}\") // 查询产品详情
>
> \@PutMapping(\"/{id}\") // 更新产品信息
>
> \@DeleteMapping(\"/{id}\") // 删除产品
>
> \@GetMapping(\"/list\") // 分页查询产品列表
>
> \@PostMapping(\"/{id}/assets\") // 上传素材到产品
>
> \@GetMapping(\"/{id}/assets\") // 获取产品素材列表
>
> }

**5.3.3 ProjectController - 测评项目管理**

> \@RestController
>
> \@RequestMapping(\"/api/project\")
>
> public class ProjectController {
>
> \@PostMapping // 创建测评项目
>
> \@PostMapping(\"/{id}/generate-script\") // 触发AI文案生成
>
> \@PutMapping(\"/{id}/script\") // 更新/编辑文案
>
> \@PostMapping(\"/{id}/auto-edit\") // 触发自动剪辑
>
> \@GetMapping(\"/{id}/progress\") // 查询任务进度
>
> \@GetMapping(\"/{id}/preview\") // 预览成品视频
>
> \@GetMapping(\"/{id}/download\") // 下载成品/项目文件
>
> }

**5.4 任务调度流程**

当用户触发"生成文案"或"自动剪辑"时，后端执行以下流程：

① Controller 接收请求，创建 task_queue 记录（状态: pending）

② 将任务消息发送到 RabbitMQ 对应的 Exchange

③ Python 引擎消费消息，更新任务状态为 running

④ Python 引擎处理过程中，通过 HTTP 回调更新进度

⑤ 后端收到进度更新，通过 WebSocket 推送给前端

⑥ 任务完成后更新状态为 success/failed，保存结果

**5.5 关键配置 (application.yml)**

> server:
>
> port: 8080
>
> spring:
>
> datasource:
>
> url: jdbc:mysql://localhost:3306/autoreview
>
> username: root
>
> password: \${DB_PASSWORD}
>
> jwt:
>
> secret: \${JWT_SECRET}
>
> expiration: 86400000 \# 24小时
>
> minio:
>
> endpoint: http://localhost:9000
>
> bucket: autoreview
>
> rabbitmq:
>
> host: localhost
>
> port: 5672
>
> python-engine:
>
> script-url: http://localhost:8001/api/generate-script
>
> edit-url: http://localhost:8002/api/auto-edit

**六、Python AI文案生成模块**

**6.1 模块架构**

文案生成模块是一个独立的 Python FastAPI 服务，监听 8001
端口。核心流程为：接收产品信息 → 构建 Prompt → 调用 LLM → 解析结果 →
输出结构化文案。

**6.2 项目结构**

> script-engine/
>
> main.py \# FastAPI 入口
>
> services/
>
> llm_client.py \# LLM API 调用封装
>
> script_generator.py \# 文案生成核心逻辑
>
> prompt_templates.py \# Prompt 模板管理
>
> storyboard_builder.py \# 分镜脚本构建
>
> models/
>
> schemas.py \# Pydantic 数据模型
>
> config.py \# 配置管理

**6.3 核心数据模型**

> \# schemas.py - 文案生成的数据结构
>
> class StoryboardScene(BaseModel):
>
> scene_id: int \# 镜头序号
>
> duration: float \# 时长(秒)
>
> narration: str \# 配音文字
>
> visual_desc: str \# 画面描述
>
> asset_tags: list\[str\] \# 需要的素材标签
>
> transition: str \# 转场效果: fade/slide/zoom/cut
>
> subtitle: str \# 字幕文字
>
> bgm_mood: str \# 背景音乐情绪
>
> class ReviewScript(BaseModel):
>
> title: str \# 视频标题
>
> hook: str \# 开场钩子(3秒内抓住注意力)
>
> sections: list\[ScriptSection\] \# 文案章节
>
> storyboard: list\[StoryboardScene\] \# 分镜脚本
>
> total_duration: float \# 预估总时长
>
> outro: str \# 结尾号召词

**6.4 文案生成核心逻辑**

> \# script_generator.py - 核心生成流程
>
> class ScriptGenerator:
>
> def \_\_init\_\_(self, llm_client):
>
> self.llm = llm_client
>
> async def generate(self, product_info: dict) -\> ReviewScript:
>
> \# Step 1: 根据产品品类选择Prompt模板
>
> template = self.\_select_template(product_info\[\'category\'\])
>
> \# Step 2: 填充产品信息到模板
>
> prompt = template.format(\*\*product_info)
>
> \# Step 3: 调用LLM生成文案
>
> raw_response = await self.llm.chat(prompt)
>
> \# Step 4: 解析并结构化
>
> script = self.\_parse_response(raw_response)
>
> \# Step 5: 生成分镜脚本
>
> script.storyboard = self.\_build_storyboard(script)
>
> return script

**6.5 Prompt 模板设计**

针对数码科技产品设计了专用的 Prompt
模板，确保生成的文案具有专业性和结构化：

模板包含以下要求：

\- 开场钩子：3秒内用精炼的话语抓住观众注意力

\- 外观评测：包装、做工、手感、屏幕等外观特点

\- 性能测试：姄合产品品类的核心性能指标

\- 对比评价：与同类产品或上代的对比

\- 优缺点分析：客观分析优势和不足

\- 总结推荐：给出明确的购买建议和适用人群

**七、Python/FFmpeg自动剪辑模块**

**7.1 模块架构**

自动剪辑模块是一个独立的 Python FastAPI 服务，监听 8002
端口。核心流程为：接收分镜脚本 + 素材列表 → 素材匹配 → 时间线组织 →
FFmpeg 合成 → 输出成果。

**7.2 项目结构**

> edit-engine/
>
> main.py \# FastAPI 入口
>
> services/
>
> asset_matcher.py \# 素材智能匹配
>
> timeline_builder.py \# 时间线构建
>
> video_composer.py \# 视频合成核心
>
> subtitle_renderer.py \# 字幕渲染
>
> audio_mixer.py \# 配音+背景音乐混音
>
> project_exporter.py \# 导出PR/FCP项目文件
>
> tts_service.py \# 语音合成服务
>
> config.py

**7.3 素材匹配策略**

素材匹配是自动剪辑的核心难点。系统采用多维度匹配策略：

① 标签匹配：分镜脚本中的 asset_tags 与素材库中的 tags 进行匹配

② 时长筛选：根据镜头 duration 筛选时长合适的素材

③ 质量评分：优先选择分辨率高、画面清晰的素材

④ 去重：同一素材不在相邻镜头中重复使用

⑤ 回退策略：无法匹配时使用产品图片 + Ken Burns 特效补充

**7.4 视频合成核心流程**

> \# video_composer.py - 视频合成核心
>
> class VideoComposer:
>
> def compose(self, timeline: Timeline) -\> str:
>
> \# Step 1: 生成配音音频 (TTS)
>
> narration_audio = self.tts.generate(timeline.narrations)
>
> \# Step 2: 根据配音时长调整视频片段时长
>
> adjusted_clips = self.\_adjust_clip_duration(
>
> timeline.clips, narration_audio
>
> \# Step 3: 添加转场特效
>
> clips_with_transitions = self.\_add_transitions(
>
> adjusted_clips, timeline.transitions)
>
> \# Step 4: 叠加字幕
>
> video_with_subs = self.subtitle_renderer.render(
>
> clips_with_transitions, timeline.subtitles)
>
> \# Step 5: 混合配音 + 背景音乐
>
> final = self.audio_mixer.mix(
>
> video_with_subs, narration_audio, bgm_path)
>
> \# Step 6: 导出成品视频 (MP4 H.264)
>
> output_path = self.\_export(final, \"output.mp4\")
>
> \# Step 7: 生成可编辑项目文件
>
> self.project_exporter.export_premiere(timeline, \"output.prproj\")
>
> self.project_exporter.export_fcp(timeline, \"output.fcpxml\")
>
> return output_path

**7.5 FFmpeg 核心命令示例**

视频拼接 + 配音混音的典型 FFmpeg 命令：

> \# 视频拼接 + 配音混音 + 字幕叠加
>
> ffmpeg -i clip1.mp4 -i clip2.mp4 -i clip3.mp4 \\
>
> -i narration.mp3 -i bgm.mp3 \\
>
> -filter_complex \"
>
> \[0:v\]scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2\[v0\];
>
> \[1:v\]scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2\[v1\];
>
> \[2:v\]scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2\[v2\];
>
> \[v0\]\[v1\]xfade=transition=fade:duration=0.5:offset=5\[t1\];
>
> \[t1\]\[v2\]xfade=transition=slideleft:duration=0.5:offset=10\[outv\];
>
> \[3:a\]volume=1.0\[narr\];
>
> \[4:a\]volume=0.15,afade=t=out:st=25:d=3\[bgm\];
>
> \[narr\]\[bgm\]amix=inputs=2:duration=first\[outa\]
>
> \" -map \"\[outv\]\" -map \"\[outa\]\" \\
>
> -vf
> \"subtitles=subs.srt:force_style=\'FontSize=24,PrimaryColour=&H00FFFFFF\'\"
> \\
>
> -c:v libx264 -preset medium -crf 23 \\
>
> -c:a aac -b:a 192k \\
>
> -pix_fmt yuv420p -shortest output.mp4

**八、Node.js前端界面设计**

**8.1 设计风格参考**

参考腾讯电脑管家 PC 端的页面设计风格，主要特点包括：

\- 左侧导航栏：深色背景 + 图标菜单，支持折叠

\- 顶部工具栏：搜索、通知、用户头像

\- 主内容区：卡片式布局，圆角设计，柔和配色

\- 状态指示：彩色进度条、状态标签

\- 配色方案：主色调 #1890FF，背景 #F0F2F5，侧边栏 #001529

**8.2 页面结构**

  -------------- ----------------------- -----------------------------------
  **页面**       **路由**                **功能说明**

  登录页         /login                  用户名/密码登录，品牌展示

  工作台         /dashboard              项目统计、任务概览、快捷操作

  产品管理       /products               产品CRUD、素材上传、参数配置

  测评项目       /projects               项目列表、状态筛送、操作入口

  文案编辑       /projects/:id/script    文案查看/编辑、分镜预览

  剪辑工作台     /projects/:id/edit      时间线预览、素材管理、任务监控

  用户管理       /admin/users            用户列表、角色分配、账号启用/禁用

  系统设置       /settings               个人信息、引擎配置、存储管理
  -------------- ----------------------- -----------------------------------

**8.3 前端项目结构**

> autoreview-ui/
>
> src/
>
> views/ \# 页面组件
>
> Login.vue \# 登录页
>
> Dashboard.vue \# 工作台
>
> ProductList.vue \# 产品列表
>
> ProductDetail.vue \# 产品详情
>
> ProjectList.vue \# 项目列表
>
> ScriptEditor.vue \# 文案编辑器
>
> EditWorkbench.vue \# 剪辑工作台
>
> UserManage.vue \# 用户管理
>
> components/ \# 公共组件
>
> SideNav.vue \# 侧边导航
>
> TopBar.vue \# 顶部工具栏
>
> AssetUploader.vue \# 素材上传组件
>
> TimelinePreview.vue \# 时间线预览组件
>
> TaskProgress.vue \# 任务进度组件
>
> store/ \# Pinia 状极管理
>
> api/ \# API 请求封装
>
> router/ \# 路由配置
>
> utils/ \# 工具函数

**九、系统部署与运维**

**9.1 部署架构**

推荐使用 Docker Compose 进行一键化部署，包含以下服务：

  ------------------- --------------- -----------------------------------
  **服务**            **端口**        **说明**

  MySQL               3306            业务数据库

  Redis               6379            缓存 + 会话 + 消息队列

  RabbitMQ            5672/15672      异步任务消息队列

  MinIO               9000            对象存储服务

  Java Backend        8080            Spring Boot 后端服务

  Script Engine       8001            Python AI文案生成服务

  Edit Engine         8002            Python 视频剪辑服务

  Nginx               80/443          反向代理 + 静态资源
  ------------------- --------------- -----------------------------------

**9.2 Docker Compose 配置示例**

> version: \'3.8\'
>
> services:
>
> mysql:
>
> image: mysql:8.0
>
> environment: { MYSQL_ROOT_PASSWORD: \${DB_PASS}, MYSQL_DATABASE:
> autoreview }
>
> volumes: \[mysql_data:/var/lib/mysql\]
>
> redis:
>
> image: redis:7-alpine
>
> rabbitmq:
>
> image: rabbitmq:3-management
>
> minio:
>
> image: minio/minio
>
> command: server /data
>
> volumes: \[minio_data:/data\]
>
> java-backend:
>
> build: ./autoreview-server
>
> ports: \[\"8080:8080\"\]
>
> depends_on: \[mysql, redis, rabbitmq, minio\]
>
> script-engine:
>
> build: ./script-engine
>
> ports: \[\"8001:8001\"\]
>
> depends_on: \[rabbitmq, minio\]
>
> edit-engine:
>
> build: ./edit-engine
>
> ports: \[\"8002:8002\"\]
>
> deploy:
>
> resources: { limits: { cpus: \'4\', memory: 8G } } \# 剪辑需要较多资源

**9.3 性能与扩展**

剪辑引擎是资源消耗大户，建议：

\- 剪辑服务支持水平扩展，通过 RabbitMQ 负载均衡分配任务

\- 启用 FFmpeg GPU 硬件加速（NVIDIA CUDA）

\- 素材文件采用 CDN 加速分发

\- 剪辑结果异步通知，避免前端轮询

**十、开发路线图**

  --------------- ---------- ------------------------------ ------------
  **阶段**        **周期**   **交付物**                     **优先级**

  P0 - 基础架构   2周        Java后端脚手架 + 数据库 +      最高
                             登录认证                       

  P1 - 产品管理   1周        产品CRUD + 素材上传 +          高
                             MinIO集成                      

  P2 - AI文案引擎 2周        Python文案生成服务 + 分镜脚本  高

  P3 - 剪辑引擎   3周        FFmpeg视频合成 + 字幕 + 配音   高

  P4 - 前端界面   2周        Electron桌面客户端 + 全部页面  中

  P5 - 任务调度   1周        RabbitMQ集成 + 进度推送        中

  P6 - 导出与发布 1周        PR/FCP项目导出 + 平台发布      中

  P7 - 测试与优化 2周        全流程测试 + 性能优化          中
  --------------- ---------- ------------------------------ ------------

总预估开发周期：约 14 周（3.5个月），建议 2-3 人团队协作开发。
