# AI 文案引擎 (Script Engine)

基于 FastAPI + OpenAI 的测评文案自动生成服务。

## 功能

- 根据产品信息和测评类型，自动生成测评脚本
- 支持多种测评类型：开箱、性能测试、对比评测、深度体验
- 生成配套的分镜数据（时间轴、画面描述、旁白文案）
- 通过 RabbitMQ 异步处理任务
- 生成完成后回调 Java 后端更新项目状态

## 项目结构

```
script-engine/
├── app/
│   ├── __init__.py
│   ├── main.py              # FastAPI 入口
│   ├── config.py            # 配置管理
│   ├── prompts.py           # Prompt 模板引擎
│   ├── llm_service.py       # LLM 调用服务
│   ├── script_generator.py  # 脚本生成核心逻辑
│   ├── worker.py            # RabbitMQ 消费者
│   ├── callback.py          # 回调服务
│   └── routes.py            # API 路由
├── requirements.txt
├── Dockerfile
└── .env.example
```

## 快速启动

```bash
# 安装依赖
pip install -r requirements.txt

# 配置环境变量
cp .env.example .env

# 启动 API 服务
uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload

# 启动 Worker（另一个终端）
python -m app.worker
```

## API 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /health | 健康检查 |
| POST | /api/generate | 手动触发生成 |
| GET | /api/task/{task_id} | 查询任务状态 |
| GET | /api/templates | 获取可用模板列表 |
