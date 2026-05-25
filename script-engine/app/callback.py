"""
回调服务
生成完成后回调 Java 后端更新项目状态和脚本数据
"""
import json
from typing import Optional
import httpx
from loguru import logger
from .config import get_callback_config


class CallbackService:
    """Java 后端回调服务"""

    def __init__(self):
        config = get_callback_config()
        self.base_url = config.JAVA_BACKEND_URL
        self.timeout = config.CALLBACK_TIMEOUT

    async def notify_script_success(
        self,
        project_id: int,
        script_content: dict,
        storyboard_data: dict
    ) -> bool:
        """
        通知 Java 后端脚本生成成功

        Args:
            project_id: 项目ID
            script_content: 脚本内容
            storyboard_data: 分镜数据

        Returns:
            是否回调成功
        """
        url = f"{self.base_url}/api/project/{project_id}/script-callback"

        payload = {
            "status": 2,  # 脚本待审核
            "scriptContent": json.dumps(script_content, ensure_ascii=False),
            "storyboardData": json.dumps(storyboard_data, ensure_ascii=False)
        }

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.put(url, json=payload)
                if response.status_code == 200:
                    logger.info(f"回调成功: project_id={project_id}")
                    return True
                else:
                    logger.error(
                        f"回调失败: project_id={project_id}, "
                        f"status={response.status_code}, body={response.text}"
                    )
                    return False
        except httpx.TimeoutException:
            logger.error(f"回调超时: project_id={project_id}")
            return False
        except Exception as e:
            logger.error(f"回调异常: project_id={project_id}, error={e}")
            return False

    async def notify_task_status(
        self,
        task_id: int,
        status: str,
        progress: int = 0,
        result_data: Optional[dict] = None,
        error_msg: Optional[str] = None
    ) -> bool:
        """
        通知 Java 后端任务状态更新

        Args:
            task_id: 任务ID
            status: 任务状态 (running/success/failed)
            progress: 进度百分比
            result_data: 结果数据
            error_msg: 错误信息
        """
        url = f"{self.base_url}/api/task/{task_id}/status"

        payload = {
            "status": status,
            "progress": progress,
        }
        if result_data:
            payload["resultData"] = json.dumps(result_data, ensure_ascii=False)
        if error_msg:
            payload["errorMsg"] = error_msg

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                response = await client.put(url, json=payload)
                if response.status_code == 200:
                    logger.info(f"任务状态回调成功: task_id={task_id}, status={status}")
                    return True
                else:
                    logger.error(f"任务状态回调失败: task_id={task_id}, status={response.status_code}")
                    return False
        except Exception as e:
            logger.error(f"任务状态回调异常: task_id={task_id}, error={e}")
            return False


# 全局单例
_callback_service: Optional[CallbackService] = None


def get_callback_service() -> CallbackService:
    """获取回调服务单例"""
    global _callback_service
    if _callback_service is None:
        _callback_service = CallbackService()
    return _callback_service
