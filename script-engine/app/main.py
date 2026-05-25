"""
FastAPI 应用入口
AutoReview AI 文案引擎
"""
import sys
from loguru import logger
from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse
from fastapi.staticfiles import StaticFiles
from pathlib import Path
from .config import get_server_config
from .routes import router as api_router
from .asset_routes import router as asset_router
from .video_edit_routes import router as video_edit_router
from .project_routes import router as project_router
from .user_routes import router as user_router
from .database import init_db


def setup_logging():
    """配置日志"""
    config = get_server_config()
    logger.remove()
    logger.add(
        sys.stderr,
        level=config.LOG_LEVEL,
        format="<green>{time:YYYY-MM-DD HH:mm:ss}</green> | "
               "<level>{level: <8}</level> | "
               "<cyan>{name}</cyan>:<cyan>{function}</cyan>:<cyan>{line}</cyan> | "
               "<level>{message}</level>"
    )
    logger.add(
        "logs/script_engine_{time:YYYY-MM-DD}.log",
        rotation="00:00",
        retention="30 days",
        level="INFO",
        encoding="utf-8"
    )


def create_app() -> FastAPI:
    """创建 FastAPI 应用"""
    setup_logging()

    app = FastAPI(
        title="AutoReview Script Engine",
        description="AI 测评文案自动生成服务",
        version="1.0.0",
        docs_url="/docs",
        redoc_url="/redoc"
    )

    # CORS 中间件
    app.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    # 静态文件服务 - 必须在路由之前 mount，否则会被路由拦截
    uploads_dir = Path(__file__).parent.parent / "uploads"
    uploads_dir.mkdir(exist_ok=True)
    app.mount("/uploads", StaticFiles(directory=str(uploads_dir), html=False), name="uploads")

    outputs_dir = Path(__file__).parent.parent / "outputs"
    outputs_dir.mkdir(exist_ok=True)
    app.mount("/outputs", StaticFiles(directory=str(outputs_dir), html=False), name="outputs")

    # 注册路由（放在静态文件 mount 之后）
    app.include_router(api_router)
    app.include_router(asset_router)
    app.include_router(video_edit_router)
    app.include_router(project_router)
    app.include_router(user_router)

    # 根路径重定向到文档页
    @app.get("/", include_in_schema=False)
    async def root():
        return RedirectResponse(url="/docs")

    # 服务信息页
    @app.get("/api", tags=["info"])
    async def service_info():
        return {
            "service": "AutoReview Script Engine",
            "version": "1.0.0",
            "description": "AI 测评文案自动生成服务",
            "docs": "/docs",
            "health": "/api/health",
            "endpoints": [
                "POST /api/generate - 同步生成脚本",
                "POST /api/generate-async - 异步生成脚本",
                "GET  /api/task/{task_id} - 查询任务状态",
                "GET  /api/templates - 获取模板列表",
                "GET  /api/review-types - 获取测评类型",
                "GET  /api/styles - 获取视频风格"
            ]
        }

    # 启动事件
    @app.on_event("startup")
    async def startup_event():
        logger.info("=" * 50)
        logger.info("AutoReview Script Engine 启动中...")
        logger.info("=" * 50)
        
        # 初始化数据库
        try:
            init_db()
            logger.info("数据库初始化完成")
        except Exception as e:
            logger.error(f"数据库初始化失败: {e}")

    # 关闭事件
    @app.on_event("shutdown")
    async def shutdown_event():
        logger.info("AutoReview Script Engine 已停止")

    return app


# 创建应用实例
app = create_app()

if __name__ == "__main__":
    import uvicorn
    config = get_server_config()
    uvicorn.run(
        "app.main:app",
        host=config.API_HOST,
        port=config.API_PORT,
        reload=True
    )
