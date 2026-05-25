"""
RabbitMQ 消费者 Worker
监听脚本生成任务队列，异步执行生成任务
"""
import json
import asyncio
import signal
import sys
from typing import Optional
import pika
from loguru import logger
from .config import get_mq_config
from .script_generator import get_script_generator
from .callback import get_callback_service


class ScriptWorker:
    """脚本生成 Worker"""

    def __init__(self):
        self.mq_config = get_mq_config()
        self.generator = get_script_generator()
        self.callback = get_callback_service()
        self.connection: Optional[pika.BlockingConnection] = None
        self.channel: Optional[pika.adapters.blocking_connection.BlockingChannel] = None
        self._running = False

    def connect(self):
        """建立 RabbitMQ 连接"""
        credentials = pika.PlainCredentials(
            self.mq_config.RABBITMQ_USER,
            self.mq_config.RABBITMQ_PASS
        )
        parameters = pika.ConnectionParameters(
            host=self.mq_config.RABBITMQ_HOST,
            port=self.mq_config.RABBITMQ_PORT,
            virtual_host="/",
            credentials=credentials,
            heartbeat=600,
            blocked_connection_timeout=300
        )

        self.connection = pika.BlockingConnection(parameters)
        self.channel = self.connection.channel()

        # 声明队列
        self.channel.queue_declare(
            queue=self.mq_config.RABBITMQ_QUEUE,
            durable=True
        )

        # 声明交换机
        self.channel.exchange_declare(
            exchange=self.mq_config.RABBITMQ_EXCHANGE,
            exchange_type="direct",
            durable=True
        )

        # 绑定队列到交换机
        self.channel.queue_bind(
            queue=self.mq_config.RABBITMQ_QUEUE,
            exchange=self.mq_config.RABBITMQ_EXCHANGE,
            routing_key=self.mq_config.RABBITMQ_ROUTING_KEY
        )

        # 设置预取计数（每次只处理一个任务）
        self.channel.basic_qos(prefetch_count=1)

        logger.info(
            f"RabbitMQ 连接成功: {self.mq_config.RABBITMQ_HOST}:{self.mq_config.RABBITMQ_PORT}"
        )

    def start(self):
        """启动 Worker"""
        self.connect()
        self._running = True

        logger.info("Script Worker 启动，等待任务...")

        self.channel.basic_consume(
            queue=self.mq_config.RABBITMQ_QUEUE,
            on_message_callback=self._on_message,
            auto_ack=False
        )

        # 注册信号处理
        signal.signal(signal.SIGINT, self._on_signal)
        signal.signal(signal.SIGTERM, self._on_signal)

        try:
            self.channel.start_consuming()
        except Exception as e:
            if self._running:
                logger.error(f"Worker 异常退出: {e}")
                raise

    def stop(self):
        """停止 Worker"""
        self._running = False
        logger.info("Script Worker 正在停止...")
        if self.channel:
            self.channel.stop_consuming()
        if self.connection and self.connection.is_open:
            self.connection.close()
        logger.info("Script Worker 已停止")

    def _on_signal(self, signum, frame):
        """信号处理"""
        logger.info(f"收到信号 {signum}，正在停止...")
        self.stop()
        sys.exit(0)

    def _on_message(self, channel, method, properties, body):
        """
        处理消息回调

        消息格式:
        {
            "task_id": 1,
            "project_id": 1,
            "product_name": "小米14 Pro",
            "product_type": 1,
            "review_type": 0,
            "description": "...",
            "duration": 300,
            "style": 0,
            "custom_prompt": "",
            "product_specs": {}
        }
        """
        task_id = None
        project_id = None

        try:
            # 解析消息
            message = json.loads(body.decode("utf-8"))
            task_id = message.get("task_id")
            project_id = message.get("project_id")

            logger.info(
                f"收到任务: task_id={task_id}, project_id={project_id}, "
                f"product={message.get('product_name')}"
            )

            # 更新任务状态为 running
            asyncio.run(self.callback.notify_task_status(task_id, "running", 10))

            # 执行脚本生成
            result = self.generator.generate(
                project_id=message.get("project_id", 0),
                product_name=message.get("product_name", ""),
                product_type=message.get("product_type", 1),
                review_type=message.get("review_type", 0),
                description=message.get("description", ""),
                duration=message.get("duration", 300),
                style=message.get("style", 0),
                custom_prompt=message.get("custom_prompt", ""),
                product_specs=message.get("product_specs")
            )

            # 更新任务状态为 success
            asyncio.run(self.callback.notify_task_status(
                task_id, "success", 100,
                result_data=result
            ))

            # 回调 Java 后端更新项目
            asyncio.run(self.callback.notify_script_success(
                project_id=project_id,
                script_content=result["script_content"],
                storyboard_data=result["storyboard_data"]
            ))

            # 确认消息
            channel.basic_ack(delivery_tag=method.delivery_tag)
            logger.info(f"任务完成: task_id={task_id}, project_id={project_id}")

        except Exception as e:
            logger.error(f"任务处理失败: task_id={task_id}, error={e}")

            # 更新任务状态为 failed
            try:
                asyncio.run(self.callback.notify_task_status(
                    task_id, "failed", 0,
                    error_msg=str(e)
                ))
            except Exception:
                pass

            # 拒绝消息，不重新入队（避免无限重试）
            channel.basic_nack(
                delivery_tag=method.delivery_tag,
                requeue=False
            )


def run_worker():
    """Worker 入口函数"""
    logger.info("=" * 50)
    logger.info("AutoReview Script Engine - Worker")
    logger.info("=" * 50)

    worker = ScriptWorker()
    try:
        worker.start()
    except KeyboardInterrupt:
        worker.stop()
    except Exception as e:
        logger.error(f"Worker 启动失败: {e}")
        sys.exit(1)


if __name__ == "__main__":
    run_worker()
