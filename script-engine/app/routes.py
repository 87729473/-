"""
API 路由
健康检查、手动触发生成、任务状态查询、模板列表、配置管理
"""
import json
import os
from pathlib import Path
from typing import Optional
from fastapi import APIRouter, HTTPException, BackgroundTasks
from pydantic import BaseModel, Field
from loguru import logger
from .script_generator import get_script_generator
from .prompts import get_available_templates
from .config import get_mq_config, get_llm_config, get_callback_config, get_server_config, LLMConfig, RabbitMQConfig, CallbackConfig, ServerConfig
from .web_search_service import get_search_service, SEARCH_PLATFORMS
import pika

router = APIRouter(prefix="/api", tags=["script-engine"])

# .env 文件路径
ENV_FILE = Path(__file__).parent.parent / ".env"


# ============ 请求/响应模型 ============

class GenerateRequest(BaseModel):
    """手动生成请求"""
    project_id: int = Field(..., description="项目ID")
    product_name: str = Field(..., description="产品名称")
    product_type: int = Field(default=1, description="产品类型: 0软件 1硬件 2服务")
    review_type: int = Field(default=0, description="测评类型: 0开箱 1性能 2对比 3深度")
    description: str = Field(default="", description="项目描述")
    duration: int = Field(default=300, description="目标时长(秒)")
    style: int = Field(default=0, description="视频风格: 0科技 1简约 2活泼 3专业")
    custom_prompt: str = Field(default="", description="自定义提示")
    product_specs: Optional[dict] = Field(default=None, description="产品参数")
    enable_search: bool = Field(default=False, description="是否启用联网搜索")
    search_platforms: Optional[list] = Field(default=None, description="搜索平台列表，如 ['baidu','bilibili']")
    llm_base_url: Optional[str] = Field(default=None, description="动态覆盖LLM Base URL")
    llm_model: Optional[str] = Field(default=None, description="动态覆盖LLM模型名称")
    llm_api_key: Optional[str] = Field(default=None, description="动态覆盖LLM API Key")


class GenerateResponse(BaseModel):
    """生成响应"""
    success: bool
    message: str
    data: Optional[dict] = None


class TaskStatusResponse(BaseModel):
    """任务状态响应"""
    task_id: int
    status: str
    progress: int
    message: str = ""
    result: Optional[dict] = None
    error: Optional[str] = None


# ============ 内存任务存储（简易实现） ============

_task_store: dict = {}

# 进度阶段定义
PROGRESS_STAGES = {
    "init": {"progress": 0, "message": "初始化生成器..."},
    "searching": {"progress": 8, "message": "正在联网搜索产品信息..."},
    "search_done": {"progress": 15, "message": "联网搜索完成..."},
    "prompt": {"progress": 20, "message": "构建提示词..."},
    "llm_start": {"progress": 30, "message": "调用 AI 模型生成中..."},
    "llm_done": {"progress": 75, "message": "AI 生成完成，解析结果..."},
    "post_process": {"progress": 88, "message": "后处理数据..."},
    "storyboard": {"progress": 95, "message": "生成分镜数据..."},
    "done": {"progress": 100, "message": "生成完成！"}
}


def update_task_progress(task_id: int, stage: str, result: dict = None, error: str = None):
    """更新任务进度"""
    stage_info = PROGRESS_STAGES.get(stage, {"progress": 0, "message": stage})
    _task_store[task_id] = {
        "status": "error" if error else ("completed" if stage == "done" else "processing"),
        "progress": stage_info["progress"],
        "message": stage_info["message"],
        "result": result,
        "error": error
    }


# ============ API 端点 ============

@router.get("/health", summary="健康检查")
async def health_check():
    """服务健康检查"""
    return {
        "status": "ok",
        "service": "script-engine",
        "version": "1.0.0"
    }


@router.post("/generate", summary="提交生成任务（异步）")
async def generate_script(request: GenerateRequest, background_tasks: BackgroundTasks):
    """
    提交脚本生成任务，立即返回 task_id，后台异步执行。
    前端通过 GET /api/task/{task_id} 轮询进度。
    """
    task_id = request.project_id

    # 立即标记任务为 pending
    update_task_progress(task_id, "init")

    # 将生成逻辑放到后台线程执行
    background_tasks.add_task(
        _run_generate_task,
        task_id=task_id,
        product_name=request.product_name,
        product_type=request.product_type,
        review_type=request.review_type,
        description=request.description,
        duration=request.duration,
        style=request.style,
        custom_prompt=request.custom_prompt,
        product_specs=request.product_specs,
        enable_search=request.enable_search,
        search_platforms=request.search_platforms,
        llm_base_url=request.llm_base_url,
        llm_model=request.llm_model,
        llm_api_key=request.llm_api_key,
    )

    return GenerateResponse(
        success=True,
        message="任务已提交",
        data={"task_id": task_id}
    )


def _run_generate_task(
    task_id: int,
    product_name: str,
    product_type: int,
    review_type: int,
    description: str,
    duration: int,
    style: int,
    custom_prompt: str,
    product_specs: dict,
    enable_search: bool = False,
    search_platforms: list = None,
    llm_base_url: str = None,
    llm_model: str = None,
    llm_api_key: str = None,
):
    """后台线程中执行的实际生成逻辑"""
    try:
        # 阶段1: 初始化
        update_task_progress(task_id, "init")
        import time
        time.sleep(0.3)

        generator = get_script_generator()

        # 阶段2: 联网搜索（如果启用）
        if enable_search:
            update_task_progress(task_id, "searching")

        # 阶段3: 构建提示词
        update_task_progress(task_id, "prompt")
        time.sleep(0.3)

        # 阶段4: 调用 LLM
        update_task_progress(task_id, "llm_start")

        result = generator.generate(
            project_id=task_id,
            product_name=product_name,
            product_type=product_type,
            review_type=review_type,
            description=description,
            duration=duration,
            style=style,
            custom_prompt=custom_prompt,
            product_specs=product_specs,
            enable_search=enable_search,
            search_platforms=search_platforms,
            llm_base_url=llm_base_url,
            llm_model=llm_model,
            llm_api_key=llm_api_key,
        )

        # 阶段5: LLM 完成
        update_task_progress(task_id, "llm_done")
        time.sleep(0.2)

        # 阶段6: 后处理
        update_task_progress(task_id, "post_process")
        time.sleep(0.2)

        # 阶段7: 完成
        update_task_progress(task_id, "done", result=result)

    except ValueError as e:
        update_task_progress(task_id, "error", error=str(e))
    except Exception as e:
        logger.error(f"脚本生成失败: {e}")
        update_task_progress(task_id, "error", error=f"脚本生成失败: {str(e)}")


@router.post("/generate-async", response_model=GenerateResponse, summary="异步触发生成")
async def generate_script_async(
    request: GenerateRequest,
    background_tasks: BackgroundTasks
):
    """
    通过 RabbitMQ 异步触发脚本生成

    将任务投递到消息队列，由 Worker 异步处理
    """
    try:
        mq_config = get_mq_config()

        # 建立连接
        credentials = pika.PlainCredentials(mq_config.RABBITMQ_USER, mq_config.RABBITMQ_PASS)
        parameters = pika.ConnectionParameters(
            host=mq_config.RABBITMQ_HOST,
            port=mq_config.RABBITMQ_PORT,
            credentials=credentials
        )
        connection = pika.BlockingConnection(parameters)
        channel = connection.channel()

        # 构建消息
        message = json.dumps({
            "task_id": request.project_id,  # 简化处理，用 project_id 作为 task_id
            "project_id": request.project_id,
            "product_name": request.product_name,
            "product_type": request.product_type,
            "review_type": request.review_type,
            "description": request.description,
            "duration": request.duration,
            "style": request.style,
            "custom_prompt": request.custom_prompt,
            "product_specs": request.product_specs
        }, ensure_ascii=False)

        # 发布消息
        channel.basic_publish(
            exchange=mq_config.RABBITMQ_EXCHANGE,
            routing_key=mq_config.RABBITMQ_ROUTING_KEY,
            body=message,
            properties=pika.BasicProperties(
                delivery_mode=2,  # 持久化消息
                content_type="application/json"
            )
        )

        channel.close()
        connection.close()

        logger.info(f"任务已投递到队列: project_id={request.project_id}")

        return GenerateResponse(
            success=True,
            message="任务已投递到队列，请通过任务状态接口查询进度",
            data={"task_id": request.project_id}
        )

    except Exception as e:
        logger.error(f"任务投递失败: {e}")
        raise HTTPException(status_code=500, detail=f"任务投递失败: {str(e)}")


@router.get("/task/{task_id}", response_model=TaskStatusResponse, summary="查询任务状态")
async def get_task_status(task_id: int):
    """查询异步任务的执行状态"""
    task = _task_store.get(task_id)
    if task:
        return TaskStatusResponse(
            task_id=task_id,
            status=task["status"],
            progress=task["progress"],
            message=task.get("message", ""),
            result=task.get("result"),
            error=task.get("error")
        )
    else:
        return TaskStatusResponse(
            task_id=task_id,
            status="unknown",
            progress=0,
            message="任务不存在"
        )


@router.get("/templates", summary="获取可用模板列表")
async def get_templates():
    """获取所有可用的测评模板"""
    templates = get_available_templates()
    return {
        "success": True,
        "data": templates
    }


@router.get("/search-platforms", summary="获取搜索平台列表")
async def get_search_platforms():
    """获取所有可用的联网搜索平台"""
    platforms = get_search_service().get_platforms()
    return {
        "success": True,
        "data": platforms
    }


@router.get("/search-platforms/status", summary="检测所有平台登录状态")
async def check_platforms_login_status():
    """检测所有搜索平台的登录状态"""
    status = get_search_service().check_all_login_status()
    return {
        "success": True,
        "data": status
    }


@router.get("/search-platforms/{platform}/status", summary="检测单个平台登录状态")
async def check_platform_login_status(platform: str):
    """检测指定搜索平台的登录状态"""
    status = get_search_service().check_login_status(platform)
    return {
        "success": True,
        "data": status
    }


@router.get("/review-types", summary="获取测评类型列表")
async def get_review_types():
    """获取所有测评类型"""
    types = [
        {"value": 0, "name": "开箱测评", "description": "适合新品开箱展示", "suggested_duration": 300},
        {"value": 1, "name": "性能测试", "description": "适合性能导向测评", "suggested_duration": 360},
        {"value": 2, "name": "对比评测", "description": "适合多产品横向对比", "suggested_duration": 420},
        {"value": 3, "name": "深度体验", "description": "适合长期使用体验", "suggested_duration": 600}
    ]
    return {"success": True, "data": types}


@router.get("/styles", summary="获取视频风格列表")
async def get_styles():
    """获取所有视频风格"""
    styles = [
        {"value": 0, "name": "科技感", "description": "深色背景、蓝色调、动态特效"},
        {"value": 1, "name": "简约", "description": "白色背景、简洁排版、留白"},
        {"value": 2, "name": "活泼", "description": "明亮色彩、快节奏、动效丰富"},
        {"value": 3, "name": "专业", "description": "沉稳色调、数据图表、权威感"}
    ]
    return {"success": True, "data": styles}


# ============ 配置管理 API ============

class LLMConfigUpdate(BaseModel):
    """LLM 配置更新请求"""
    LLM_API_KEY: str = Field(default="", description="API Key")
    LLM_MODEL: str = Field(default="gpt-4", description="模型名称")
    LLM_BASE_URL: str = Field(default="https://api.openai.com/v1", description="API 基础地址")
    LLM_MAX_TOKENS: int = Field(default=4096, description="最大生成 Token 数")
    LLM_TEMPERATURE: float = Field(default=0.7, description="生成温度", ge=0, le=2)


class RabbitMQConfigUpdate(BaseModel):
    """RabbitMQ 配置更新请求"""
    RABBITMQ_HOST: str = Field(default="localhost")
    RABBITMQ_PORT: int = Field(default=5672)
    RABBITMQ_USER: str = Field(default="autoreview")
    RABBITMQ_PASS: str = Field(default="autoreview123")
    RABBITMQ_QUEUE: str = Field(default="script_generate_queue")


class CallbackConfigUpdate(BaseModel):
    """回调配置更新请求"""
    JAVA_BACKEND_URL: str = Field(default="http://localhost:8080")
    CALLBACK_TIMEOUT: int = Field(default=30)


class AllConfigResponse(BaseModel):
    """所有配置响应"""
    llm: dict
    rabbitmq: dict
    callback: dict
    server: dict


def _read_env_file() -> dict:
    """读取 .env 文件内容"""
    config = {}
    if ENV_FILE.exists():
        with open(ENV_FILE, "r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if line and not line.startswith("#") and "=" in line:
                    key, value = line.split("=", 1)
                    config[key.strip()] = value.strip()
    return config


def _write_env_file(config: dict):
    """写入 .env 文件"""
    lines = []
    # 定义配置项顺序和分组
    sections = {
        "# LLM 配置": ["LLM_API_KEY", "LLM_MODEL", "LLM_BASE_URL", "LLM_MAX_TOKENS", "LLM_TEMPERATURE", "LLM_TIMEOUT"],
        "# RabbitMQ 配置": ["RABBITMQ_HOST", "RABBITMQ_PORT", "RABBITMQ_USER", "RABBITMQ_PASS", "RABBITMQ_QUEUE", "RABBITMQ_EXCHANGE", "RABBITMQ_ROUTING_KEY"],
        "# Java 后端回调地址": ["JAVA_BACKEND_URL", "CALLBACK_TIMEOUT"],
        "# 服务配置": ["API_HOST", "API_PORT", "LOG_LEVEL"]
    }
    
    for section_header, keys in sections.items():
        lines.append(section_header)
        for key in keys:
            value = config.get(key, "")
            lines.append(f"{key}={value}")
        lines.append("")
    
    with open(ENV_FILE, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


@router.get("/config", response_model=AllConfigResponse, summary="获取所有配置")
async def get_all_config():
    """获取当前所有配置（敏感信息会脱敏）"""
    llm = get_llm_config()
    mq = get_mq_config()
    callback = get_callback_config()
    server = get_server_config()
    
    return AllConfigResponse(
        llm={
            "LLM_API_KEY": llm.LLM_API_KEY[:8] + "****" if len(llm.LLM_API_KEY) > 8 else "****",
            "LLM_MODEL": llm.LLM_MODEL,
            "LLM_BASE_URL": llm.LLM_BASE_URL,
            "LLM_MAX_TOKENS": llm.LLM_MAX_TOKENS,
            "LLM_TEMPERATURE": llm.LLM_TEMPERATURE
        },
        rabbitmq={
            "RABBITMQ_HOST": mq.RABBITMQ_HOST,
            "RABBITMQ_PORT": mq.RABBITMQ_PORT,
            "RABBITMQ_USER": mq.RABBITMQ_USER,
            "RABBITMQ_PASS": "****",
            "RABBITMQ_QUEUE": mq.RABBITMQ_QUEUE
        },
        callback={
            "JAVA_BACKEND_URL": callback.JAVA_BACKEND_URL,
            "CALLBACK_TIMEOUT": callback.CALLBACK_TIMEOUT
        },
        server={
            "API_HOST": server.API_HOST,
            "API_PORT": server.API_PORT,
            "LOG_LEVEL": server.LOG_LEVEL
        }
    )


@router.put("/config/llm", summary="更新 LLM 配置")
async def update_llm_config(config: LLMConfigUpdate):
    """更新 LLM 大模型配置"""
    try:
        current = _read_env_file()
        current["LLM_API_KEY"] = config.LLM_API_KEY
        current["LLM_MODEL"] = config.LLM_MODEL
        current["LLM_BASE_URL"] = config.LLM_BASE_URL
        current["LLM_MAX_TOKENS"] = str(config.LLM_MAX_TOKENS)
        current["LLM_TEMPERATURE"] = str(config.LLM_TEMPERATURE)
        _write_env_file(current)
        
        # 清除缓存，下次请求会重新加载
        get_llm_config.cache_clear()
        
        logger.info("LLM 配置已更新")
        return {"success": True, "message": "配置已保存，重启服务后生效"}
    except Exception as e:
        logger.error(f"更新 LLM 配置失败: {e}")
        raise HTTPException(status_code=500, detail=f"配置保存失败: {str(e)}")


@router.put("/config/rabbitmq", summary="更新 RabbitMQ 配置")
async def update_rabbitmq_config(config: RabbitMQConfigUpdate):
    """更新 RabbitMQ 配置"""
    try:
        current = _read_env_file()
        current["RABBITMQ_HOST"] = config.RABBITMQ_HOST
        current["RABBITMQ_PORT"] = str(config.RABBITMQ_PORT)
        current["RABBITMQ_USER"] = config.RABBITMQ_USER
        current["RABBITMQ_PASS"] = config.RABBITMQ_PASS
        current["RABBITMQ_QUEUE"] = config.RABBITMQ_QUEUE
        _write_env_file(current)
        
        get_mq_config.cache_clear()
        
        logger.info("RabbitMQ 配置已更新")
        return {"success": True, "message": "配置已保存，重启服务后生效"}
    except Exception as e:
        logger.error(f"更新 RabbitMQ 配置失败: {e}")
        raise HTTPException(status_code=500, detail=f"配置保存失败: {str(e)}")


@router.put("/config/callback", summary="更新回调配置")
async def update_callback_config(config: CallbackConfigUpdate):
    """更新回调配置"""
    try:
        current = _read_env_file()
        current["JAVA_BACKEND_URL"] = config.JAVA_BACKEND_URL
        current["CALLBACK_TIMEOUT"] = str(config.CALLBACK_TIMEOUT)
        _write_env_file(current)
        
        get_callback_config.cache_clear()
        
        logger.info("回调配置已更新")
        return {"success": True, "message": "配置已保存，重启服务后生效"}
    except Exception as e:
        logger.error(f"更新回调配置失败: {e}")
        raise HTTPException(status_code=500, detail=f"配置保存失败: {str(e)}")


@router.post("/config/test-llm", summary="测试 LLM 连接")
async def test_llm_connection():
    """测试 LLM API 连接是否正常"""
    try:
        from openai import OpenAI
        llm = get_llm_config()
        
        client = OpenAI(
            api_key=llm.LLM_API_KEY,
            base_url=llm.LLM_BASE_URL
        )
        
        # 发送一个简单的测试请求
        response = client.chat.completions.create(
            model=llm.LLM_MODEL,
            messages=[{"role": "user", "content": "Hi"}],
            max_tokens=10
        )
        
        return {"success": True, "message": "LLM 连接测试成功"}
    except Exception as e:
        return {"success": False, "message": f"连接失败: {str(e)}"}
