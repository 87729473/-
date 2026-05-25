"""
数据库配置和模型
使用 SQLite 进行数据持久化存储
"""

from sqlalchemy import create_engine, Column, Integer, String, Float, Boolean, DateTime, Text, JSON
from sqlalchemy.ext.declarative import declarative_base
from sqlalchemy.orm import sessionmaker
from datetime import datetime
from pathlib import Path

# 数据库文件路径
DB_PATH = Path(__file__).parent.parent / "data" / "autoreview.db"
DB_PATH.parent.mkdir(exist_ok=True)

# 创建引擎
engine = create_engine(
    f"sqlite:///{DB_PATH}",
    connect_args={"check_same_thread": False},
    echo=False
)

# 会话工厂
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)

# 基类
Base = declarative_base()


class Project(Base):
    """测评项目表"""
    __tablename__ = "projects"
    
    id = Column(Integer, primary_key=True, index=True)
    name = Column(String(200), nullable=False)
    product_name = Column(String(200), nullable=True)
    product_type = Column(Integer, default=0)
    review_type = Column(Integer, default=0)
    description = Column(Text, nullable=True)
    
    # 素材文件列表，JSON格式存储
    material_files = Column(JSON, default=list)
    
    # 视频配置参数
    config_params = Column(JSON, default=dict)
    
    # 脚本内容
    script_content = Column(JSON, nullable=True)
    
    # 输出视频路径
    output_video_path = Column(String(500), nullable=True)
    
    # 状态：0=草稿, 1=生成中, 2=待剪辑, 3=剪辑中, 4=已完成, 5=失败
    status = Column(Integer, default=0)
    
    # 创建者和时间
    creator_id = Column(Integer, default=1)
    creator_name = Column(String(100), default="管理员")
    created_at = Column(DateTime, default=datetime.now)
    updated_at = Column(DateTime, default=datetime.now, onupdate=datetime.now)


class Task(Base):
    """任务状态表"""
    __tablename__ = "tasks"
    
    id = Column(Integer, primary_key=True, index=True)
    task_id = Column(String(100), unique=True, index=True)
    project_id = Column(Integer, nullable=True)
    task_type = Column(String(50), default="generate")  # generate, edit
    status = Column(String(50), default="pending")  # pending, processing, completed, failed
    progress = Column(Float, default=0.0)
    message = Column(Text, nullable=True)
    result = Column(JSON, nullable=True)
    created_at = Column(DateTime, default=datetime.now)
    updated_at = Column(DateTime, default=datetime.now, onupdate=datetime.now)


class User(Base):
    """用户表"""
    __tablename__ = "users"
    
    id = Column(Integer, primary_key=True, index=True)
    username = Column(String(100), unique=True, nullable=False)
    password = Column(String(200), nullable=False)
    nickname = Column(String(100), nullable=True)
    email = Column(String(200), nullable=True)
    role = Column(Integer, default=2)  # 0=管理员, 1=编辑, 2=普通用户
    status = Column(Integer, default=1)  # 0=禁用, 1=启用
    created_at = Column(DateTime, default=datetime.now)
    updated_at = Column(DateTime, default=datetime.now, onupdate=datetime.now)


class Asset(Base):
    """素材表"""
    __tablename__ = "assets"
    
    id = Column(Integer, primary_key=True, index=True)
    file_name = Column(String(500), nullable=False)  # 原始文件名
    unique_name = Column(String(500), unique=True, nullable=False)  # 唯一文件名
    file_path = Column(String(1000), nullable=False)  # 完整路径
    file_size = Column(Integer, default=0)  # 文件大小（字节）
    file_type = Column(String(100), nullable=True)  # MIME类型
    asset_type = Column(String(50), default="video")  # video, image, audio
    duration = Column(Float, nullable=True)  # 视频/音频时长（秒）
    width = Column(Integer, nullable=True)  # 视频/图片宽度
    height = Column(Integer, nullable=True)  # 视频/图片高度
    thumbnail = Column(String(1000), nullable=True)  # 缩略图路径
    description = Column(Text, nullable=True)
    tags = Column(JSON, default=list)  # 标签列表
    creator_id = Column(Integer, default=1)
    creator_name = Column(String(100), default="管理员")
    created_at = Column(DateTime, default=datetime.now)
    updated_at = Column(DateTime, default=datetime.now, onupdate=datetime.now)


# 依赖注入函数
def get_db():
    """获取数据库会话"""
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


def init_db():
    """初始化数据库，创建所有表"""
    Base.metadata.create_all(bind=engine)
    print(f"数据库初始化完成: {DB_PATH}")


if __name__ == "__main__":
    init_db()
