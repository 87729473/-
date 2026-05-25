"""
AI 视频自动剪辑 API 路由
"""
import os
from pathlib import Path
from typing import Optional, List
from fastapi import APIRouter, HTTPException, BackgroundTasks
from pydantic import BaseModel
from loguru import logger

from .video_editor import get_video_editor, EditConfig
from .database import SessionLocal, Asset

router = APIRouter(prefix="/api/video-edit", tags=["video-edit"])

# 剪辑任务存储（简易内存存储）
_edit_tasks: dict = {}
_task_counter = 1


class EditTaskRequest(BaseModel):
    """剪辑任务请求"""
    asset_id: Optional[int] = None  # 素材ID（可选）
    video_file: Optional[str] = None  # 单个视频文件名（兼容）
    video_files: Optional[List[str]] = None  # 多个视频文件名
    target_duration: float = 60.0  # 目标时长（秒）
    min_clip_duration: float = 2.0  # 最小片段时长
    max_clip_duration: float = 10.0  # 最大片段时长
    transition_type: str = "cut"  # 转场类型
    keep_audio: bool = True  # 是否保留原声
    output_resolution: str = "1920x1080"  # 输出分辨率
    output_fps: int = 30  # 输出帧率
    # 项目配置参数
    style: Optional[int] = None  # 视频风格: 0=科技感, 1=简约, 2=活泼, 3=专业
    bgm_type: Optional[int] = None  # 背景音乐: 0=电子音乐, 1=轻音乐, 2=无
    auto_voice: Optional[bool] = None  # 是否自动配音
    voice_type: Optional[int] = None  # 配音类型: 0=男声, 1=女声, 2=AI合成
    subtitle_style: Optional[int] = None  # 字幕样式: 0=简约, 1=科技, 2=卡通


class EditTaskResponse(BaseModel):
    """剪辑任务响应"""
    task_id: int
    status: str
    progress: int
    message: str
    output_url: Optional[str] = None


def _get_asset_path(asset_id: int) -> Optional[str]:
    """根据素材ID获取文件路径"""
    uploads_dir = Path(__file__).parent.parent / "uploads"
    db = SessionLocal()
    try:
        asset = db.query(Asset).filter(Asset.id == asset_id).first()
        if asset and asset.file_path:
            file_name = asset.file_path.replace("/uploads/", "")
            full_path = uploads_dir / file_name
            if full_path.exists():
                return str(full_path)
    finally:
        db.close()
    return None


def _run_edit_task(task_id: int, video_paths: list, config: EditConfig):
    """后台执行剪辑任务"""
    try:
        _edit_tasks[task_id]["status"] = "processing"
        _edit_tasks[task_id]["progress"] = 10
        _edit_tasks[task_id]["message"] = "正在分析视频场景..."

        editor = get_video_editor()

        # 执行自动剪辑（支持多视频）
        if len(video_paths) == 1:
            result = editor.auto_edit(video_paths[0], config)
        else:
            result = editor.auto_edit_multi(video_paths, config)

        _edit_tasks[task_id]["status"] = "completed"
        _edit_tasks[task_id]["progress"] = 100
        _edit_tasks[task_id]["message"] = "剪辑完成！"
        _edit_tasks[task_id]["output_url"] = result["output_url"]
        _edit_tasks[task_id]["result"] = result

        logger.info(f"剪辑任务完成: task_id={task_id}, output={result['output_url']}")

    except Exception as e:
        logger.error(f"剪辑任务失败: task_id={task_id}, error={e}")
        _edit_tasks[task_id]["status"] = "failed"
        _edit_tasks[task_id]["progress"] = 0
        _edit_tasks[task_id]["message"] = f"剪辑失败: {str(e)}"


@router.post("/create", response_model=EditTaskResponse)
async def create_edit_task(
    request: EditTaskRequest,
    background_tasks: BackgroundTasks
):
    """创建剪辑任务"""
    global _task_counter

    # 收集所有视频路径
    uploads_dir = Path(__file__).parent.parent / "uploads"
    video_paths = []

    if request.video_files:
        for vf in request.video_files:
            fp = uploads_dir / vf
            if fp.exists():
                video_paths.append(str(fp))
            else:
                # 通过数据库 Asset 表匹配原始文件名 -> 实际文件路径
                db = SessionLocal()
                try:
                    asset = db.query(Asset).filter(Asset.file_name == vf).first()
                    if asset and asset.file_path:
                        real_path = uploads_dir / asset.file_path.replace("/uploads/", "")
                        if real_path.exists():
                            video_paths.append(str(real_path))
                            logger.info(f"通过数据库匹配找到文件: {vf} -> {real_path.name}")
                        else:
                            logger.warning(f"数据库记录存在但文件不存在: {real_path}")
                    else:
                        logger.warning(f"视频文件不存在且数据库无记录: {vf}")
                finally:
                    db.close()
    elif request.video_file:
        fp = uploads_dir / request.video_file
        if fp.exists():
            video_paths.append(str(fp))

    if not video_paths and request.asset_id:
        vp = _get_asset_path(request.asset_id)
        if vp:
            video_paths.append(vp)

    if not video_paths:
        files = list(uploads_dir.glob("*.mp4")) if uploads_dir.exists() else []
        logger.warning(f"视频文件不存在. uploads目录文件: {[f.name for f in files[:5]]}")
        raise HTTPException(status_code=404, detail="视频文件不存在，请先上传素材")

    logger.info(f"创建剪辑任务: 视频文件数={len(video_paths)}")

    # 创建任务
    task_id = _task_counter
    _task_counter += 1

    _edit_tasks[task_id] = {
        "id": task_id,
        "status": "pending",
        "progress": 0,
        "message": "等待开始...",
        "output_url": None,
        "result": None
    }

    # 解析分辨率
    try:
        width, height = map(int, request.output_resolution.split("x"))
    except:
        width, height = 1920, 1080

    # 创建配置
    config = EditConfig(
        target_duration=request.target_duration,
        min_clip_duration=request.min_clip_duration,
        max_clip_duration=request.max_clip_duration,
        transition_type=request.transition_type,
        keep_audio=request.keep_audio,
        output_resolution=(width, height),
        output_fps=request.output_fps
    )

    # 后台执行
    background_tasks.add_task(_run_edit_task, task_id, video_paths, config)

    logger.info(f"创建剪辑任务: task_id={task_id}, asset_id={request.asset_id}")

    return EditTaskResponse(
        task_id=task_id,
        status="pending",
        progress=0,
        message="剪辑任务已创建，正在处理..."
    )


@router.get("/task/{task_id}", response_model=EditTaskResponse)
async def get_task_status(task_id: int):
    """获取任务状态"""
    if task_id not in _edit_tasks:
        raise HTTPException(status_code=404, detail="任务不存在")

    task = _edit_tasks[task_id]
    return EditTaskResponse(
        task_id=task_id,
        status=task["status"],
        progress=task["progress"],
        message=task["message"],
        output_url=task.get("output_url")
    )


@router.get("/tasks")
async def list_tasks():
    """获取所有任务列表"""
    return list(_edit_tasks.values())


@router.delete("/task/{task_id}")
async def delete_task(task_id: int):
    """删除任务"""
    if task_id not in _edit_tasks:
        raise HTTPException(status_code=404, detail="任务不存在")

    task = _edit_tasks[task_id]

    # 如果任务完成，删除输出文件
    if task.get("output_url"):
        try:
            file_name = task["output_url"].replace("/outputs/", "")
            file_path = Path(__file__).parent.parent / "outputs" / file_name
            if file_path.exists():
                file_path.unlink()
        except:
            pass

    del _edit_tasks[task_id]
    return {"success": True}


@router.post("/preview-scenes")
async def preview_scenes(asset_id: int):
    """预览场景检测结果（不剪辑，只返回场景信息）"""
    video_path = _get_asset_path(asset_id)
    if not video_path:
        raise HTTPException(status_code=404, detail="素材不存在")

    try:
        editor = get_video_editor()
        scenes = editor.detect_scenes(video_path)

        return {
            "total_scenes": len(scenes),
            "total_duration": sum(s.end_time - s.start_time for s in scenes),
            "scenes": [
                {
                    "start": s.start_time,
                    "end": s.end_time,
                    "duration": s.end_time - s.start_time,
                    "score": s.score,
                    "type": s.type
                }
                for s in scenes
            ]
        }
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"场景检测失败: {str(e)}")
