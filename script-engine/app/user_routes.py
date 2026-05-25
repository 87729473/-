"""
用户 API 路由
提供用户 CRUD 接口，数据持久化到数据库
"""

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from datetime import datetime
from pydantic import BaseModel

from .database import get_db, User

router = APIRouter(prefix="/api/user", tags=["user"])


def success_response(data=None, message="success"):
    """统一成功响应格式"""
    return {"code": 200, "data": data, "message": message}


# 请求/响应模型
class UserCreate(BaseModel):
    username: str
    password: str
    nickname: Optional[str] = None
    email: Optional[str] = None
    role: int = 2


class UserUpdate(BaseModel):
    nickname: Optional[str] = None
    email: Optional[str] = None
    role: Optional[int] = None
    status: Optional[int] = None


class PasswordUpdate(BaseModel):
    new_password: str


# 角色和状态映射
ROLE_MAP = {0: "管理员", 1: "编辑", 2: "普通用户"}
STATUS_MAP = {0: "禁用", 1: "启用"}


def user_to_dict(user: User) -> dict:
    """将用户对象转换为字典"""
    return {
        "id": user.id,
        "username": user.username,
        "password": user.password,
        "nickname": user.nickname,
        "email": user.email,
        "role": user.role,
        "roleName": ROLE_MAP.get(user.role, "普通用户"),
        "status": user.status,
        "statusName": STATUS_MAP.get(user.status, "启用"),
        "createdAt": user.created_at.isoformat() if user.created_at else None,
        "updatedAt": user.updated_at.isoformat() if user.updated_at else None
    }


@router.get("/list")
def get_user_list(db: Session = Depends(get_db)):
    """获取用户列表"""
    users = db.query(User).order_by(User.created_at.desc()).all()
    return success_response([user_to_dict(u) for u in users])


@router.get("/{user_id}")
def get_user_detail(user_id: int, db: Session = Depends(get_db)):
    """获取用户详情"""
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    return success_response(user_to_dict(user))


@router.post("/create")
def create_user(user_data: UserCreate, db: Session = Depends(get_db)):
    """创建用户"""
    existing = db.query(User).filter(User.username == user_data.username).first()
    if existing:
        raise HTTPException(status_code=400, detail="用户名已存在")
    
    user = User(
        username=user_data.username,
        password=user_data.password,
        nickname=user_data.nickname,
        email=user_data.email,
        role=user_data.role,
        status=1
    )
    db.add(user)
    db.commit()
    db.refresh(user)
    return success_response(user_to_dict(user))


@router.put("/{user_id}")
def update_user(user_id: int, user_data: UserUpdate, db: Session = Depends(get_db)):
    """更新用户信息"""
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    
    update_data = user_data.dict(exclude_unset=True)
    for key, value in update_data.items():
        setattr(user, key, value)
    
    user.updated_at = datetime.now()
    db.commit()
    db.refresh(user)
    return success_response(user_to_dict(user))


@router.put("/{user_id}/password")
def update_password(user_id: int, pwd_data: PasswordUpdate, db: Session = Depends(get_db)):
    """修改密码"""
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    
    if len(pwd_data.new_password) < 6:
        raise HTTPException(status_code=400, detail="密码至少6位")
    
    user.password = pwd_data.new_password
    user.updated_at = datetime.now()
    db.commit()
    return success_response(message="密码修改成功")


@router.delete("/{user_id}")
def delete_user(user_id: int, db: Session = Depends(get_db)):
    """删除用户"""
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    
    db.delete(user)
    db.commit()
    return success_response(message="删除成功")
