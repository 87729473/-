"""
素材管理 API 路由
文件上传、列表、删除、静态文件访问
数据持久化到数据库
"""
import os
import uuid
import time
import shutil
from pathlib import Path
from typing import Optional, List
from fastapi import APIRouter, HTTPException, UploadFile, File, Query, Depends
from sqlalchemy.orm import Session
from loguru import logger

from .database import get_db, Asset

router = APIRouter(prefix="/api/asset", tags=["asset"])

# 上传文件存储目录
UPLOAD_DIR = Path(__file__).parent.parent / "uploads"
UPLOAD_DIR.mkdir(exist_ok=True)


def _get_file_type(filename: str) -> str:
    """根据扩展名判断文件类型"""
    ext = filename.lower().rsplit('.', 1)[-1] if '.' in filename else ''
    video_exts = {'mp4', 'avi', 'mov', 'mkv', 'wmv', 'flv', 'webm', 'm4v', '3gp'}
    image_exts = {'jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg', 'ico', 'tiff'}
    audio_exts = {'mp3', 'wav', 'aac', 'flac', 'ogg', 'wma', 'm4a'}
    if ext in video_exts:
        return 'video'
    elif ext in image_exts:
        return 'image'
    elif ext in audio_exts:
        return 'audio'
    return 'document'


def _get_mime_type(filename: str) -> str:
    """获取 MIME 类型"""
    ext = filename.lower().rsplit('.', 1)[-1] if '.' in filename else ''
    mime_map = {
        'mp4': 'video/mp4', 'avi': 'video/avi', 'mov': 'video/quicktime',
        'mkv': 'video/x-matroska', 'webm': 'video/webm',
        'jpg': 'image/jpeg', 'jpeg': 'image/jpeg', 'png': 'image/png',
        'gif': 'image/gif', 'webp': 'image/webp', 'bmp': 'image/bmp',
        'mp3': 'audio/mpeg', 'wav': 'audio/wav', 'aac': 'audio/aac',
        'flac': 'audio/flac', 'ogg': 'audio/ogg',
        'pdf': 'application/pdf', 'doc': 'application/msword',
        'docx': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    }
    return mime_map.get(ext, 'application/octet-stream')


def _format_size(size_bytes: int) -> str:
    """格式化文件大小"""
    if size_bytes < 1024:
        return f"{size_bytes} B"
    elif size_bytes < 1024 * 1024:
        return f"{size_bytes / 1024:.1f} KB"
    elif size_bytes < 1024 * 1024 * 1024:
        return f"{size_bytes / (1024 * 1024):.1f} MB"
    else:
        return f"{size_bytes / (1024 * 1024 * 1024):.2f} GB"


def asset_to_dict(asset: Asset) -> dict:
    """将素材对象转换为字典"""
    file_type = asset.asset_type or 'document'
    return {
        "id": asset.id,
        "productId": None,
        "projectId": None,
        "type": file_type,
        "fileName": asset.file_name,
        "filePath": asset.file_path,
        "fileSize": asset.file_size,
        "fileSizeDisplay": _format_size(asset.file_size),
        "mimeType": asset.file_type or 'application/octet-stream',
        "thumbnail": asset.thumbnail,
        "duration": asset.duration,
        "durationDisplay": f"{int(asset.duration // 60)}:{int(asset.duration % 60):02d}" if asset.duration else None,
        "resolution": f"{asset.width}x{asset.height}" if asset.width and asset.height else None,
        "width": asset.width,
        "height": asset.height,
        "tags": asset.tags or [],
        "typeName": {"video": "视频", "image": "图片", "audio": "音频", "document": "文档"}.get(file_type, "其他"),
        "userId": asset.creator_id,
        "createdAt": asset.created_at.strftime("%Y-%m-%d %H:%M:%S") if asset.created_at else None,
    }


@router.post("/upload")
async def upload_file(file: UploadFile = File(...), db: Session = Depends(get_db)):
    """上传文件"""
    try:
        # 生成唯一文件名防止冲突
        ext = file.filename.rsplit('.', 1)[-1] if '.' in file.filename else ''
        unique_name = f"{uuid.uuid4().hex[:12]}_{int(time.time())}.{ext}"
        file_path = UPLOAD_DIR / unique_name

        # 保存文件
        with open(file_path, "wb") as f:
            content = await file.read()
            f.write(content)

        file_size = len(content)
        file_type = _get_file_type(file.filename)
        mime_type = _get_mime_type(file.filename)

        # 创建数据库记录
        asset = Asset(
            file_name=file.filename,
            unique_name=unique_name,
            file_path=f"/uploads/{unique_name}",
            file_size=file_size,
            file_type=mime_type,
            asset_type=file_type,
            creator_id=1,
            creator_name="管理员"
        )
        db.add(asset)
        db.commit()
        db.refresh(asset)

        logger.info(f"文件上传成功: {file.filename} -> {unique_name} ({_format_size(file_size)})")
        return asset_to_dict(asset)

    except Exception as e:
        logger.error(f"文件上传失败: {e}")
        raise HTTPException(status_code=500, detail=f"上传失败: {str(e)}")


@router.get("/list")
async def get_asset_list(
    type: Optional[str] = Query(None),
    keyword: Optional[str] = Query(None),
    tag: Optional[str] = Query(None),
    pageNum: int = Query(1),
    pageSize: int = Query(20),
    db: Session = Depends(get_db)
):
    """获取素材列表"""
    query = db.query(Asset)

    # 过滤类型
    if type:
        query = query.filter(Asset.asset_type == type)

    # 关键词搜索
    if keyword:
        query = query.filter(Asset.file_name.contains(keyword))

    # 标签过滤
    if tag:
        # SQLite JSON 查询
        query = query.filter(Asset.tags.contains(tag))

    total = query.count()

    # 分页
    assets = query.order_by(Asset.created_at.desc()).offset((pageNum - 1) * pageSize).limit(pageSize).all()

    return {
        "list": [asset_to_dict(a) for a in assets],
        "total": total,
        "pageNum": pageNum,
        "pageSize": pageSize,
    }


@router.get("/stats")
async def get_asset_stats(db: Session = Depends(get_db)):
    """获取素材统计"""
    total = db.query(Asset).count()
    total_size = db.query(Asset).with_entities(Asset.file_size).all()
    total_size = sum(s[0] for s in total_size) if total_size else 0

    type_counts = {}
    for t in ['video', 'image', 'audio', 'document']:
        count = db.query(Asset).filter(Asset.asset_type == t).count()
        type_counts[t] = count

    return {
        "total": total,
        "totalSize": total_size,
        "totalSizeDisplay": _format_size(total_size),
        "videoCount": type_counts.get("video", 0),
        "imageCount": type_counts.get("image", 0),
        "audioCount": type_counts.get("audio", 0),
        "documentCount": type_counts.get("document", 0),
    }


@router.get("/{asset_id}")
async def get_asset_detail(asset_id: int, db: Session = Depends(get_db)):
    """获取素材详情"""
    asset = db.query(Asset).filter(Asset.id == asset_id).first()
    if not asset:
        raise HTTPException(status_code=404, detail="素材不存在")
    return asset_to_dict(asset)


@router.put("/{asset_id}")
async def update_asset(asset_id: int, data: dict, db: Session = Depends(get_db)):
    """更新素材（标签等）"""
    asset = db.query(Asset).filter(Asset.id == asset_id).first()
    if not asset:
        raise HTTPException(status_code=404, detail="素材不存在")

    if "tags" in data:
        asset.tags = data["tags"]

    db.commit()
    db.refresh(asset)
    return asset_to_dict(asset)


@router.delete("/{asset_id}")
async def delete_asset(asset_id: int, db: Session = Depends(get_db)):
    """删除素材"""
    asset = db.query(Asset).filter(Asset.id == asset_id).first()
    if not asset:
        raise HTTPException(status_code=404, detail="素材不存在")

    # 删除物理文件
    file_name = asset.file_path.rsplit('/', 1)[-1]
    file_path = UPLOAD_DIR / file_name
    if file_path.exists():
        file_path.unlink()

    db.delete(asset)
    db.commit()
    return {"success": True}


@router.post("/batch-delete")
async def batch_delete_assets(ids: List[int], db: Session = Depends(get_db)):
    """批量删除素材"""
    deleted = 0
    for aid in ids:
        asset = db.query(Asset).filter(Asset.id == aid).first()
        if asset:
            # 删除物理文件
            file_name = asset.file_path.rsplit('/', 1)[-1]
            file_path = UPLOAD_DIR / file_name
            if file_path.exists():
                file_path.unlink()
            db.delete(asset)
            deleted += 1

    db.commit()
    return {"success": True, "deleted": deleted}
