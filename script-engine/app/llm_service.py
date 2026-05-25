"""
LLM 调用服务
封装 OpenAI API 调用，支持重试、超时、错误处理
"""
import json
import re
from typing import Optional
from openai import OpenAI, APITimeoutError, APIConnectionError, RateLimitError
from tenacity import retry, stop_after_attempt, wait_exponential, retry_if_exception_type
from loguru import logger
from .config import get_llm_config


class LLMService:
    """LLM 大模型调用服务"""

    def __init__(self):
        config = get_llm_config()
        self.client = OpenAI(
            api_key=config.LLM_API_KEY,
            base_url=config.LLM_BASE_URL,
            timeout=config.LLM_TIMEOUT,
        )
        self.model = config.LLM_MODEL
        self.max_tokens = config.LLM_MAX_TOKENS
        self.temperature = config.LLM_TEMPERATURE

    @staticmethod
    def create_with_config(base_url: str, model: str, api_key: str = "not-needed", max_tokens: int = 4096, temperature: float = 0.7, timeout: int = 300) -> "LLMService":
        """根据动态配置创建 LLMService 实例"""
        service = LLMService.__new__(LLMService)
        service.client = OpenAI(api_key=api_key, base_url=base_url, timeout=timeout)
        service.model = model
        service.max_tokens = max_tokens
        service.temperature = temperature
        return service

    @retry(
        stop=stop_after_attempt(3),
        wait=wait_exponential(multiplier=1, min=2, max=30),
        retry=retry_if_exception_type((APITimeoutError, APIConnectionError, RateLimitError)),
        before_sleep=lambda retry_state: logger.warning(
            f"LLM 调用失败，第 {retry_state.attempt_number} 次重试... 错误: {retry_state.outcome.exception()}"
        )
    )
    def chat(
        self,
        system_prompt: str,
        user_prompt: str,
        temperature: Optional[float] = None,
        max_tokens: Optional[int] = None
    ) -> str:
        """
        调用 LLM 进行对话

        Args:
            system_prompt: 系统提示词
            user_prompt: 用户提示词
            temperature: 生成温度（可选，覆盖默认值）
            max_tokens: 最大 Token 数（可选，覆盖默认值）

        Returns:
            LLM 返回的文本内容

        Raises:
            Exception: 调用失败且重试耗尽后抛出
        """
        logger.info(f"调用 LLM: model={self.model}")

        response = self.client.chat.completions.create(
            model=self.model,
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt}
            ],
            temperature=temperature or self.temperature,
            max_tokens=max_tokens or self.max_tokens,
        )

        content = response.choices[0].message.content
        usage = response.usage

        logger.info(
            f"LLM 调用成功: "
            f"prompt_tokens={usage.prompt_tokens}, "
            f"completion_tokens={usage.completion_tokens}, "
            f"total_tokens={usage.total_tokens}"
        )

        return content

    def generate_script_json(
        self,
        system_prompt: str,
        user_prompt: str
    ) -> dict:
        """
        生成脚本并解析为 JSON

        Args:
            system_prompt: 系统提示词
            user_prompt: 用户提示词

        Returns:
            解析后的 JSON 字典

        Raises:
            ValueError: JSON 解析失败
            Exception: LLM 调用失败
        """
        raw_content = self.chat(system_prompt, user_prompt)

        # 尝试提取 JSON 内容
        json_str = self._extract_json(raw_content)

        try:
            result = json.loads(json_str)
            logger.info(f"脚本 JSON 解析成功，包含 {len(result.get('sections', []))} 个段落")
            return result
        except json.JSONDecodeError as e:
            logger.error(f"JSON 解析失败: {e}\n原始内容:\n{raw_content[:500]}")
            raise ValueError(f"LLM 返回的内容无法解析为 JSON: {e}")

    def _extract_json(self, content: str) -> str:
        """
        从 LLM 返回内容中提取 JSON 字符串
        支持处理 markdown 代码块包裹的 JSON、嵌套 JSON、<think...> 标签、以及无标签的思考过程
        """
        content = content.strip()

        # 去掉 <think...</think 标签（Qwen3 等模型的思考过程）
        content = re.sub(r'<think[\s\S]*?</think\s*>', '', content)
        # 也处理未闭合的 <think ... 标签（模型可能输出到一半）
        content = re.sub(r'<think[\s\S]*$', '', content)

        # 尝试匹配 ```json ... ``` 代码块
        json_block_pattern = r"```(?:json)?\s*\n?(.*?)\n?\s*```"
        match = re.search(json_block_pattern, content, re.DOTALL)
        if match:
            return match.group(1).strip()

        # 尝试匹配 ``` ... ``` 代码块（无语言标记）
        code_block_pattern = r"```\s*\n?(.*?)\n?\s*```"
        match = re.search(code_block_pattern, content, re.DOTALL)
        if match:
            return match.group(1).strip()

        # 尝试匹配最外层的大括号（处理嵌套情况）
        # 使用栈来找到匹配的括号
        start_idx = content.find('{')
        if start_idx != -1:
            brace_count = 0
            for i in range(start_idx, len(content)):
                if content[i] == '{':
                    brace_count += 1
                elif content[i] == '}':
                    brace_count -= 1
                    if brace_count == 0:
                        # 找到了匹配的闭合括号
                        return content[start_idx:i+1].strip()

        # 直接返回原始内容
        return content


# 全局单例
_llm_service: Optional[LLMService] = None


def get_llm_service() -> LLMService:
    """获取 LLM 服务单例"""
    global _llm_service
    if _llm_service is None:
        _llm_service = LLMService()
    return _llm_service
