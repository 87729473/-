"""
项目 API 路由
提供项目 CRUD 接口，数据持久化到数据库
"""

from fastapi import APIRouter, Depends, HTTPException, Query, Body
from sqlalchemy.orm import Session
from typing import List, Optional
from datetime import datetime
from pydantic import BaseModel
from loguru import logger

from .database import get_db, Project
from threading import Lock

router = APIRouter(prefix="/api/project", tags=["project"])

# 进度追踪存储
_generate_progress = {}
_progress_lock = Lock()

def update_generate_progress(project_id: int, phase: str, percent: int, message: str, detail: str = ""):
    """更新生成进度"""
    with _progress_lock:
        _generate_progress[project_id] = {
            "phase": phase,
            "percent": min(percent, 100),
            "message": message,
            "detail": detail
        }

def get_generate_progress(project_id: int) -> dict:
    """获取生成进度"""
    with _progress_lock:
        return _generate_progress.get(project_id, {
            "phase": "idle",
            "percent": 0,
            "message": "",
            "detail": ""
        })

def clear_generate_progress(project_id: int):
    """清除生成进度"""
    with _progress_lock:
        _generate_progress.pop(project_id, None)


# 请求/响应模型（使用 camelCase 匹配前端）
class ProjectCreate(BaseModel):
    name: str
    productName: Optional[str] = None
    productType: int = 0
    reviewType: int = 0
    description: Optional[str] = None
    materialFiles: List[str] = []
    configParams: dict = {}


class ProjectUpdate(BaseModel):
    name: Optional[str] = None
    productName: Optional[str] = None
    productType: Optional[int] = None
    reviewType: Optional[int] = None
    description: Optional[str] = None
    materialFiles: Optional[List[str]] = None
    configParams: Optional[dict] = None
    scriptContent: Optional[dict] = None
    outputVideoPath: Optional[str] = None
    status: Optional[int] = None


class ProjectResponse(BaseModel):
    id: int
    name: str
    product_name: Optional[str]
    product_type: int
    review_type: int
    description: Optional[str]
    material_files: List[str]
    config_params: dict
    script_content: Optional[dict]
    output_video_path: Optional[str]
    status: int
    creator_id: int
    creator_name: str
    created_at: datetime
    updated_at: datetime

    class Config:
        from_attributes = True


# 状态映射
STATUS_MAP = {
    0: "草稿",
    1: "生成中",
    2: "待剪辑",
    3: "剪辑中",
    4: "已完成",
    5: "失败"
}

PRODUCT_TYPE_MAP = {
    0: "数码产品",
    1: "家用电器",
    2: "汽车",
    3: "美妆护肤",
    4: "食品饮料",
    5: "其他"
}

REVIEW_TYPE_MAP = {
    0: "开箱体验",
    1: "深度测评",
    2: "对比测评",
    3: "使用教程"
}


def project_to_dict(project: Project) -> dict:
    """将项目对象转换为字典（camelCase 匹配前端）"""
    return {
        "id": project.id,
        "name": project.name,
        "productName": project.product_name,
        "productType": project.product_type,
        "productTypeName": PRODUCT_TYPE_MAP.get(project.product_type, "其他"),
        "reviewType": project.review_type,
        "reviewTypeName": REVIEW_TYPE_MAP.get(project.review_type, "开箱体验"),
        "description": project.description,
        "materialFiles": project.material_files or [],
        "configParams": project.config_params or {},
        "scriptContent": project.script_content,
        "outputVideoPath": project.output_video_path,
        "outputVideoUrl": f"/uploads/{project.output_video_path}" if project.output_video_path else None,
        "status": project.status,
        "statusName": STATUS_MAP.get(project.status, "草稿"),
        "creatorId": project.creator_id,
        "creatorName": project.creator_name,
        "createdAt": project.created_at.isoformat() if project.created_at else None,
        "updatedAt": project.updated_at.isoformat() if project.updated_at else None
    }


def success_response(data=None, message="success"):
    """统一成功响应格式"""
    return {"code": 200, "data": data, "message": message}


@router.get("/list")
def get_project_list(
    page_num: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=100),
    keyword: Optional[str] = None,
    db: Session = Depends(get_db)
):
    """获取项目列表"""
    query = db.query(Project)
    
    if keyword:
        query = query.filter(Project.name.contains(keyword))
    
    total = query.count()
    projects = query.order_by(Project.created_at.desc()).offset((page_num - 1) * page_size).limit(page_size).all()
    
    return success_response({
        "total": total,
        "page_num": page_num,
        "page_size": page_size,
        "list": [project_to_dict(p) for p in projects]
    })


# ==================== 选项接口（必须在 /{project_id} 之前） ====================

@router.get("/status-options")
def get_status_options():
    """获取项目状态选项"""
    options = [
        {"value": 0, "label": "草稿"},
        {"value": 1, "label": "生成中"},
        {"value": 2, "label": "待剪辑"},
        {"value": 3, "label": "剪辑中"},
        {"value": 4, "label": "已完成"},
        {"value": 5, "label": "失败"}
    ]
    return success_response(options)


@router.get("/product-type-options")
def get_product_type_options():
    """获取产品类型选项"""
    options = [
        {"value": 0, "label": "数码产品"},
        {"value": 1, "label": "家用电器"},
        {"value": 2, "label": "汽车"},
        {"value": 3, "label": "美妆护肤"},
        {"value": 4, "label": "食品饮料"},
        {"value": 5, "label": "其他"}
    ]
    return success_response(options)


@router.get("/review-type-options")
def get_review_type_options():
    """获取测评类型选项"""
    options = [
        {"value": 0, "label": "开箱体验"},
        {"value": 1, "label": "深度测评"},
        {"value": 2, "label": "对比测评"},
        {"value": 3, "label": "使用教程"}
    ]
    return success_response(options)


@router.get("/{project_id}")
def get_project_detail(project_id: int, db: Session = Depends(get_db)):
    """获取项目详情"""
    project = db.query(Project).filter(Project.id == project_id).first()
    if not project:
        raise HTTPException(status_code=404, detail="项目不存在")
    return success_response(project_to_dict(project))


@router.post("/create")
def create_project(project_data: ProjectCreate, db: Session = Depends(get_db)):
    """创建项目"""
    project = Project(
        name=project_data.name,
        product_name=project_data.productName,
        product_type=project_data.productType,
        review_type=project_data.reviewType,
        description=project_data.description,
        material_files=project_data.materialFiles,
        config_params=project_data.configParams,
        status=0,
        creator_id=1,
        creator_name="管理员"
    )
    db.add(project)
    db.commit()
    db.refresh(project)
    return success_response(project_to_dict(project))


@router.put("/{project_id}")
def update_project(project_id: int, project_data: ProjectUpdate, db: Session = Depends(get_db)):
    """更新项目"""
    project = db.query(Project).filter(Project.id == project_id).first()
    if not project:
        raise HTTPException(status_code=404, detail="项目不存在")
    
    update_data = project_data.dict(exclude_unset=True)
    # camelCase -> snake_case 字段映射
    field_map = {
        "productName": "product_name",
        "productType": "product_type",
        "reviewType": "review_type",
        "materialFiles": "material_files",
        "configParams": "config_params",
        "scriptContent": "script_content",
        "outputVideoPath": "output_video_path",
    }
    for key, value in update_data.items():
        db_field = field_map.get(key, key)
        setattr(project, db_field, value)
    
    project.updated_at = datetime.now()
    db.commit()
    db.refresh(project)
    return success_response(project_to_dict(project))


@router.delete("/{project_id}")
def delete_project(project_id: int, db: Session = Depends(get_db)):
    """删除项目"""
    project = db.query(Project).filter(Project.id == project_id).first()
    if not project:
        raise HTTPException(status_code=404, detail="项目不存在")
    
    db.delete(project)
    db.commit()
    return success_response(message="删除成功")


@router.post("/{project_id}/generate-script")
def generate_script(project_id: int, data: Optional[dict] = Body(default=None), db: Session = Depends(get_db)):
    """生成测评脚本（同步）"""
    project = db.query(Project).filter(Project.id == project_id).first()
    if not project:
        raise HTTPException(status_code=404, detail="项目不存在")
    
    if project.status == 1:
        raise HTTPException(status_code=400, detail="脚本正在生成中，请稍后")
    
    # 获取生成配置
    data = data or {}
    custom_prompt = data.get("customPrompt", "")
    model_type = data.get("modelType", "cloud")  # 'cloud' | 'local'
    enable_search = data.get("enableSearch", False)
    logger.info(f"开始生成脚本: project_id={project_id}, modelType={model_type}, enableSearch={enable_search}, data={data}")
    
    # 更新项目状态为生成中
    project.status = 1
    project.script_content = None
    project.updated_at = datetime.now()
    db.commit()
    
    update_generate_progress(project_id, "preparing", 2, "正在准备生成...", "初始化生成环境")
    
    try:
        from .script_generator import ScriptGenerator
        from .config import get_llm_config
        import httpx
        
        llm_config_obj = get_llm_config()
        generator = ScriptGenerator()
        
        config_params = project.config_params or {}
        
        # 定义进度回调（注入到 Generator 中）
        def progress_callback(phase: str, percent: int, message: str, detail: str = ""):
            update_generate_progress(project_id, phase, percent, message, detail)
        
        generator.set_progress_callback(progress_callback)
        
        # 根据 modelType 选择 LLM 配置
        llm_config = {}
        if model_type == "local":
            # 使用本地大模型配置
            base_url = llm_config_obj.LOCAL_LLM_BASE_URL
            model_name = llm_config_obj.LOCAL_LLM_MODEL
            llm_config = {
                "llm_base_url": base_url,
                "llm_model": model_name,
                "llm_api_key": llm_config_obj.LOCAL_LLM_API_KEY
            }
            # 预检测本地模型是否可用
            try:
                health_ok = False
                available_models = []

                # 方式1: OpenAI 兼容格式 /v1/models
                health_url_v1 = base_url.rstrip("/") + "/models"
                try:
                    resp = httpx.get(health_url_v1, timeout=5)
                    if resp.status_code == 200:
                        available_models = [m.get("id", "") for m in resp.json().get("data", [])]
                        health_ok = True
                except (httpx.ConnectError, httpx.TimeoutException):
                    pass

                # 方式2: Ollama 格式 /api/tags
                if not health_ok:
                    health_base = base_url.rstrip("/")
                    if health_base.endswith("/v1"):
                        health_base = health_base[:-3]
                    health_url_ollama = health_base + "/api/tags"
                    try:
                        resp = httpx.get(health_url_ollama, timeout=5)
                        if resp.status_code == 200:
                            available_models = [m.get("name", "") for m in resp.json().get("models", [])]
                            health_ok = True
                    except (httpx.ConnectError, httpx.TimeoutException):
                        pass

                if not health_ok:
                    raise HTTPException(
                        status_code=400,
                        detail=f"无法连接本地模型服务 ({base_url})，请确保本地大模型已启动"
                    )

                # 检查模型是否存在（支持模糊匹配）
                model_found = any(model_name in m for m in available_models)
                if not model_found:
                    # 尝试前缀匹配
                    model_found = any(m.startswith(model_name.split('-GGUF')[0].split('-Q')[0]) for m in available_models)
                if not model_found and available_models:
                    raise HTTPException(
                        status_code=400,
                        detail=f"本地模型「{model_name}」未找到。可用模型: {', '.join(available_models[:5])}"
                    )
            except httpx.ConnectError:
                raise HTTPException(
                    status_code=400,
                    detail=f"无法连接本地模型服务 ({base_url})，请确保本地大模型已启动"
                )
            except httpx.TimeoutException:
                raise HTTPException(status_code=400, detail=f"连接本地模型服务超时 ({base_url})，请检查服务是否正常运行")
            except HTTPException:
                raise
        else:
            # 使用云端大模型配置
            llm_config = {
                "llm_base_url": llm_config_obj.LLM_BASE_URL,
                "llm_model": llm_config_obj.LLM_MODEL,
                "llm_api_key": llm_config_obj.LLM_API_KEY
            }
        
        update_generate_progress(project_id, "generating", 20, "正在调用 AI 生成脚本...", "AI 正在处理中，通常需要 1-3 分钟")
        
        result = generator.generate(
            project_id=project_id,
            product_name=project.product_name or project.name,
            product_type=project.product_type,
            review_type=project.review_type,
            description=project.description or "",
            custom_prompt=custom_prompt,
            product_specs=config_params.get("productSpecs"),
            config_params=config_params,
            enable_search=enable_search,
            **llm_config
        )
        
        update_generate_progress(project_id, "processing", 85, "正在处理生成结果...", "解析和保存脚本内容")
        
        # 保存脚本内容（result 包含 script_content、storyboard_data 和 search_references）
        # script_content 用于前端展示，storyboard_data 用于剪辑引擎
        script_content = result.get("script_content", {})
        # 将参考链接嵌入 script_content 中
        references = result.get("search_references", [])
        if references:
            script_content["references"] = references
        project.script_content = script_content
        project.status = 2  # 待剪辑
        project.updated_at = datetime.now()
        db.commit()
        db.refresh(project)
        
        logger.info(f"脚本生成成功: project_id={project_id}, title={result.get('script_content', {}).get('title', '')}")
        
        return success_response(project_to_dict(project))
    except HTTPException as he:
        # HTTPException 也要重置状态，避免卡在"生成中"
        project.status = 0  # 重置为草稿
        project.updated_at = datetime.now()
        db.commit()
        raise
    except ValueError as e:
        # 搜索无结果等业务逻辑错误
        project.status = 0  # 重置为草稿
        project.updated_at = datetime.now()
        db.commit()
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        project.status = 5  # 失败
        project.script_content = None
        project.updated_at = datetime.now()
        db.commit()
        import traceback
        raise HTTPException(status_code=500, detail=f"脚本生成失败: {str(e)}\n{traceback.format_exc()}")
    finally:
        clear_generate_progress(project_id)


@router.get("/{project_id}/generate-progress")
def query_generate_progress(project_id: int):
    """查询脚本生成进度（前端轮询用）"""
    return get_generate_progress(project_id)


@router.get("/{project_id}/generate-status")
def get_generate_status(project_id: int, db: Session = Depends(get_db)):
    """获取脚本生成状态"""
    project = db.query(Project).filter(Project.id == project_id).first()
    if not project:
        raise HTTPException(status_code=404, detail="项目不存在")
    
    return success_response({
        "status": project.status,
        "statusName": STATUS_MAP.get(project.status, "未知"),
        "hasScript": bool(project.script_content),
        "updatedAt": project.updated_at.isoformat() if project.updated_at else None
    })


@router.get("/local-llm/status")
def get_local_llm_status():
    """获取本地大模型连接状态（NovaMax 服务）"""
    from .config import get_llm_config
    import httpx
    
    config = get_llm_config()
    
    # NovaMax 服务地址（从环境变量或默认值）
    import os
    novamax_url = os.getenv("NOVAMAX_URL", "http://127.0.0.1:3001")
    
    # 尝试连接 NovaMax 服务
    connected = False
    all_models = []
    running_models = []
    error_msg = None
    
    try:
        with httpx.Client(timeout=5.0) as client:
            response = client.get(f"{novamax_url}/api/models")
            if response.status_code == 200:
                data = response.json()
                # API 返回 {models: [...]} 格式
                models = data.get("models", []) if isinstance(data, dict) else data
                all_models = models
                running_models = [m for m in models if m.get("status") == "running"]
                connected = True
    except Exception as e:
        error_msg = str(e)
    
    return success_response({
        "connected": connected,
        "novamaxUrl": novamax_url,
        "allModels": all_models,
        "runningModels": running_models,
        "runningCount": len(running_models),
        "totalCount": len(all_models),
        "error": error_msg
    })
