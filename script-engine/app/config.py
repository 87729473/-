"""
配置管理模块
从环境变量 / .env 文件加载所有配置
"""
from pydantic_settings import BaseSettings, SettingsConfigDict
from pydantic import Field
from functools import lru_cache


class LLMConfig(BaseSettings):
    """LLM 大模型配置"""
    # 云端大模型配置
    LLM_API_KEY: str = Field(default="", description="OpenAI API Key")
    LLM_MODEL: str = Field(default="gpt-4", description="模型名称")
    LLM_BASE_URL: str = Field(default="https://api.openai.com/v1", description="API 基础地址")
    LLM_MAX_TOKENS: int = Field(default=4096, description="最大生成 Token 数")
    LLM_TEMPERATURE: float = Field(default=0.7, description="生成温度")
    LLM_TIMEOUT: int = Field(default=120, description="请求超时(秒)")
    
    # 本地大模型配置
    LOCAL_LLM_BASE_URL: str = Field(default="http://localhost:11434/v1", description="本地大模型 API 地址")
    LOCAL_LLM_MODEL: str = Field(default="llama3", description="本地大模型名称")
    LOCAL_LLM_API_KEY: str = Field(default="ollama", description="本地大模型 API Key")

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")


class RabbitMQConfig(BaseSettings):
    """RabbitMQ 消息队列配置"""
    RABBITMQ_HOST: str = Field(default="localhost")
    RABBITMQ_PORT: int = Field(default=5672)
    RABBITMQ_USER: str = Field(default="autoreview")
    RABBITMQ_PASS: str = Field(default="autoreview123")
    RABBITMQ_QUEUE: str = Field(default="script_generate_queue")
    RABBITMQ_EXCHANGE: str = Field(default="autoreview.exchange")
    RABBITMQ_ROUTING_KEY: str = Field(default="script.generate")

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")


class CallbackConfig(BaseSettings):
    """回调配置"""
    JAVA_BACKEND_URL: str = Field(default="http://localhost:8080", description="Java 后端地址")
    CALLBACK_TIMEOUT: int = Field(default=30, description="回调超时(秒)")

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")


class ServerConfig(BaseSettings):
    """服务配置"""
    API_HOST: str = Field(default="0.0.0.0")
    API_PORT: int = Field(default=8001)
    LOG_LEVEL: str = Field(default="INFO")

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")


@lru_cache()
def get_llm_config() -> LLMConfig:
    return LLMConfig()


@lru_cache()
def get_mq_config() -> RabbitMQConfig:
    return RabbitMQConfig()


@lru_cache()
def get_callback_config() -> CallbackConfig:
    return CallbackConfig()


@lru_cache()
def get_server_config() -> ServerConfig:
    return ServerConfig()
