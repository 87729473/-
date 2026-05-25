"""
联网搜索服务
支持百度、哔哩哔哩、小红书、抖音等多平台搜索
"""
import re
import json
from typing import Optional
from loguru import logger

try:
    import httpx
    HAS_HTTPX = True
except ImportError:
    HAS_HTTPX = False


# 搜索平台定义
SEARCH_PLATFORMS = {
    "baidu": {
        "name": "百度搜索",
        "icon": "🔍",
        "url": "https://www.baidu.com",
        "login_url": "https://passport.baidu.com/v2/?login",
        "color": "#2932e1",
    },
    "bilibili": {
        "name": "哔哩哔哩",
        "icon": "📺",
        "url": "https://www.bilibili.com",
        "login_url": "https://passport.bilibili.com/login",
        "color": "#00a1d6",
    },
    "xiaohongshu": {
        "name": "小红书",
        "icon": "📕",
        "url": "https://www.xiaohongshu.com",
        "login_url": "https://www.xiaohongshu.com",
        "color": "#fe2c55",
    },
    "douyin": {
        "name": "抖音",
        "icon": "🎵",
        "url": "https://www.douyin.com",
        "login_url": "https://www.douyin.com/login",
        "color": "#161823",
    },
    "sogou": {
        "name": "搜狗搜索",
        "icon": "🔎",
        "url": "https://www.sogou.com",
        "login_url": "",
        "color": "#fb6022",
    },
}


class WebSearchService:
    """联网搜索服务"""

    def __init__(self):
        self.timeout = 15
        self.headers = {
            "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8",
            "Accept-Encoding": "gzip, deflate",
        }

    def get_platforms(self) -> list:
        """获取所有可用的搜索平台信息"""
        return [
            {"key": k, **v}
            for k, v in SEARCH_PLATFORMS.items()
        ]

    def check_login_status(self, platform: str) -> dict:
        """
        检测平台登录状态

        Args:
            platform: 平台标识 (baidu, bilibili, xiaohongshu, douyin)

        Returns:
            {"logged_in": bool, "username": str|None, "message": str}
        """
        checkers = {
            "baidu": self._check_baidu_login,
            "bilibili": self._check_bilibili_login,
            "xiaohongshu": self._check_xiaohongshu_login,
            "douyin": self._check_douyin_login,
        }
        checker = checkers.get(platform)
        if not checker:
            return {"logged_in": False, "username": None, "message": "不支持的平台"}
        try:
            return checker()
        except Exception as e:
            logger.warning(f"[{platform}] 登录状态检测失败: {e}")
            return {"logged_in": False, "username": None, "message": f"检测失败: {str(e)}"}

    def check_all_login_status(self) -> dict:
        """检测所有平台登录状态"""
        result = {}
        for platform in SEARCH_PLATFORMS:
            result[platform] = self.check_login_status(platform)
        return result

    def _check_baidu_login(self) -> dict:
        """检测百度登录状态"""
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                # 方法1：检查首页是否包含已登录标识
                resp = client.get("https://www.baidu.com/", headers=self.headers)
                if resp.status_code == 200:
                    html = resp.text
                    # 已登录标识
                    if "s-top-username" in html or "s-top-login-new" not in html:
                        # 尝试提取用户名
                        import re
                        name_match = re.search(r's-top-username[^>]*>([^<]*)<', html)
                        if name_match:
                            username = name_match.group(1).strip()
                            return {"logged_in": True, "username": username, "message": "已登录"}
                        return {"logged_in": True, "username": None, "message": "已登录"}
                return {"logged_in": False, "username": None, "message": "未登录"}
        except Exception as e:
            return {"logged_in": False, "username": None, "message": f"检测失败: {str(e)}"}

    def _check_bilibili_login(self) -> dict:
        """检测B站登录状态"""
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://api.bilibili.com/x/web-interface/nav",
                    headers=self.headers
                )
                if resp.status_code == 200:
                    data = resp.json()
                    if data.get("code") == 0:
                        info = data.get("data", {})
                        is_login = info.get("isLogin", False)
                        if is_login:
                            username = info.get("uname", "")
                            mid = info.get("mid", "")
                            return {
                                "logged_in": True,
                                "username": username,
                                "message": f"已登录 (UID: {mid})"
                            }
                return {"logged_in": False, "username": None, "message": "未登录"}
        except Exception as e:
            return {"logged_in": False, "username": None, "message": f"检测失败: {str(e)}"}

    def _check_xiaohongshu_login(self) -> dict:
        """检测小红书登录状态"""
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://edith.xiaohongshu.com/api/sns/web/v1/user/selfinfo",
                    headers={
                        **self.headers,
                        "Origin": "https://www.xiaohongshu.com",
                        "Referer": "https://www.xiaohongshu.com/",
                    }
                )
                if resp.status_code == 200:
                    data = resp.json()
                    if data.get("code") == 0 and data.get("data"):
                        nickname = data.get("data", {}).get("nickname", "")
                        return {"logged_in": True, "username": nickname, "message": "已登录"}
                return {"logged_in": False, "username": None, "message": "未登录"}
        except Exception as e:
            return {"logged_in": False, "username": None, "message": f"检测失败: {str(e)}"}

    def _check_douyin_login(self) -> dict:
        """检测抖音登录状态"""
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://www.douyin.com/passport/general/login_guiding_strategy/",
                    headers={
                        **self.headers,
                        "Referer": "https://www.douyin.com/",
                    }
                )
                if resp.status_code == 200:
                    data = resp.json()
                    # 如果返回需要登录引导，说明未登录
                    if data.get("status_code") == 0:
                        strategy = data.get("data", {})
                        # 如果有策略且需要登录，说明未登录
                        if strategy.get("need_login", False) or strategy.get("login_type"):
                            return {"logged_in": False, "username": None, "message": "未登录"}
                        else:
                            return {"logged_in": True, "username": None, "message": "已登录"}
                return {"logged_in": False, "username": None, "message": "未登录"}
        except Exception as e:
            return {"logged_in": False, "username": None, "message": f"检测失败: {str(e)}"}

    def search(self, query: str, platforms: list = None, max_results: int = 5) -> list:
        """
        多平台搜索

        Args:
            query: 搜索关键词
            platforms: 搜索平台列表，如 ["baidu", "bilibili"]
            max_results: 每个平台最大返回结果数

        Returns:
            搜索结果列表
        """
        if not HAS_HTTPX:
            logger.warning("httpx 未安装，联网搜索不可用")
            return []

        if platforms is None:
            platforms = ["baidu", "bilibili", "xiaohongshu", "douyin"]

        all_results = []
        platform_source = {
            "baidu": self._baidu_search,
            "bilibili": self._bilibili_search,
            "xiaohongshu": self._xiaohongshu_search,
            "douyin": self._douyin_search,
            "sogou": self._sogou_search,
        }

        for platform in platforms:
            search_func = platform_source.get(platform)
            if search_func:
                try:
                    results = search_func(query, max_results)
                    for r in results:
                        r["platform"] = platform
                        r["platform_name"] = SEARCH_PLATFORMS.get(platform, {}).get("name", platform)
                    all_results.extend(results)
                    logger.info(f"[{platform}] 搜索完成: query={query}, results={len(results)}")
                except Exception as e:
                    logger.warning(f"[{platform}] 搜索失败: {e}")

        return all_results

    def _baidu_search(self, query: str, max_results: int) -> list:
        """百度搜索 - 使用桌面端页面"""
        results = []
        try:
            desktop_headers = {
                **self.headers,
                "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            }
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://www.baidu.com/s",
                    params={"wd": query, "rn": max_results},
                    headers=desktop_headers
                )
                if resp.status_code == 200:
                    html = resp.text

                    # 方式1: 匹配 result 容器 (<!-- 结尾)
                    blocks = re.findall(
                        r'<div[^>]*class="[^"]*result[^"]*"[^>]*c-container[^"]*>(.*?)</div>\s*<!--',
                        html, re.DOTALL
                    )
                    if not blocks:
                        # 方式2: 匹配所有 c-container
                        blocks = re.findall(
                            r'<div[^>]*class="[^"]*c-container[^"]*"[^>]*>(.*?)</div>\s*</div>',
                            html, re.DOTALL
                        )

                    for block in blocks[:max_results]:
                        # 跳过百度自身的结果项
                        block_lower = block.lower()
                        if any(skip in block_lower for skip in ['passport.baidu.com/login', '百度文库', '百度百科 - 快照']):
                            continue

                        # 提取标题 - 多种格式
                        title = ""
                        title_match = re.search(r'<h3[^>]*>\s*<a[^>]*>(.*?)</a>', block, re.DOTALL)
                        if not title_match:
                            title_match = re.search(r'<a[^>]*>\s*<em[^>]*>(.*?)</em>', block, re.DOTALL)
                        if not title_match:
                            title_match = re.search(r'<a[^>]*>([^<]{8,})</a>', block, re.DOTALL)
                        if title_match:
                            title = self._clean_html(title_match.group(1)).strip()

                        # 提取链接
                        url = ""
                        url_match = re.search(r'href="(http[^"]*)"', block)
                        if url_match:
                            url = url_match.group(1)

                        # 提取摘要
                        snippet = ""
                        snippet_patterns = [
                            r'<span[^>]*class="content-right[^"]*"[^>]*>(.*?)</span>',
                            r'<div[^>]*class="c-abstract[^"]*"[^>]*>(.*?)</div>',
                            r'<span[^>]*class="c-span-last[^"]*"[^>]*>(.*?)</span>',
                            r'<div[^>]*class="c-span18[^"]*"[^>]*>(.*?)</div>',
                            r'<p[^>]*class="c-line-clamp[^"]*"[^>]*>(.*?)</p>',
                        ]
                        for pat in snippet_patterns:
                            sm = re.search(pat, block, re.DOTALL)
                            if sm:
                                snippet = self._clean_html(sm.group(1)).strip()
                                break

                        if title and len(title) > 4 and '百度' not in title:
                            # 过滤登录/注册等无关项
                            skip_titles = ['登录', '注册', '立即注册', '手写', '语音', '拍照']
                            if title.strip() not in skip_titles:
                                results.append({
                                    "title": title,
                                    "snippet": snippet[:200] if snippet else title,
                                    "url": url
                                })

                    logger.info(f"百度搜索完成: query={query}, results={len(results)}")
        except Exception as e:
            logger.warning(f"百度搜索失败: {e}")

        return results

    def _baidu_search_desktop(self, query: str, max_results: int) -> list:
        """百度桌面端搜索（备用）"""
        results = []
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://www.baidu.com/s",
                    params={"wd": query, "rn": max_results},
                    headers=self.headers
                )
                if resp.status_code == 200:
                    html = resp.text

                    # 方法1: 匹配 result 容器
                    blocks = re.findall(
                        r'<div[^>]*class="[^"]*result[^"]*"[^>]*>(.*?)</div>\s*<!--',
                        html, re.DOTALL
                    )
                    if not blocks:
                        blocks = re.findall(
                            r'<div[^>]*class="[^"]*c-container[^"]*"[^>]*>(.*?)</div>',
                            html, re.DOTALL
                        )

                    for block in blocks[:max_results]:
                        title_match = re.search(r'<a[^>]*>(.*?)</a>', block, re.DOTALL)
                        url_match = re.search(r'<a[^>]*href="([^"]*)"', block)
                        snippet_match = re.search(
                            r'<span[^>]*class="content-right[^"]*"[^>]*>(.*?)</span>',
                            block, re.DOTALL
                        )
                        if not snippet_match:
                            snippet_match = re.search(
                                r'<div[^>]*class="c-abstract[^"]*"[^>]*>(.*?)</div>',
                                block, re.DOTALL
                            )
                        if not snippet_match:
                            snippet_match = re.search(
                                r'<div[^>]*class="[^"]*c-span-last[^"]*"[^>]*>(.*?)</div>',
                                block, re.DOTALL
                        )

                        if title_match:
                            title = self._clean_html(title_match.group(1)).strip()
                            url = url_match.group(1) if url_match else ""
                            snippet = ""
                            if snippet_match:
                                snippet = self._clean_html(snippet_match.group(1)).strip()
                            if not snippet:
                                snippet = title

                            if title and len(title) > 4:
                                results.append({
                                    "title": title,
                                    "snippet": snippet[:200],
                                    "url": url
                                })
        except Exception as e:
            logger.warning(f"百度桌面端搜索失败: {e}")

        return results

    def _bilibili_search(self, query: str, max_results: int) -> list:
        """哔哩哔哩搜索（使用API）"""
        results = []
        try:
            bilibili_headers = {
                **self.headers,
                "Referer": "https://www.bilibili.com",
                "Origin": "https://www.bilibili.com",
            }
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                # B站搜索API
                resp = client.get(
                    "https://api.bilibili.com/x/web-interface/search/type",
                    params={
                        "search_type": "video",
                        "keyword": query,
                        "page": 1,
                        "page_size": max_results,
                    },
                    headers=bilibili_headers
                )
                if resp.status_code == 200:
                    data = resp.json()
                    if data.get("code") == 0:
                        items = data.get("data", {}).get("result", []) or []
                        for item in items[:max_results]:
                            title = self._clean_html(item.get("title", ""))
                            description = item.get("description", "")
                            url = f"https://www.bilibili.com/video/{item.get('bvid', '')}"
                            author = item.get("author", "")
                            play = item.get("play", 0)
                            danmaku = item.get("video_review", 0)

                            snippet = f"{description}"
                            if author:
                                snippet += f" | UP主: {author}"
                            if play:
                                snippet += f" | 播放: {self._format_num(play)}"
                            if danmaku:
                                snippet += f" | 弹幕: {self._format_num(danmaku)}"

                            results.append({
                                "title": title,
                                "snippet": snippet[:200],
                                "url": url
                            })

                    logger.info(f"B站搜索完成: query={query}, results={len(results)}")
                else:
                    logger.warning(f"B站搜索返回非200状态: {resp.status_code}")
        except Exception as e:
            logger.warning(f"B站搜索失败: {e}")

        return results

    def _xiaohongshu_search(self, query: str, max_results: int) -> list:
        """小红书搜索"""
        results = []
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                # 小红书网页搜索
                resp = client.get(
                    "https://www.xiaohongshu.com/search_result",
                    params={"keyword": query, "source": "web_search_result_notes"},
                    headers=self.headers
                )
                if resp.status_code == 200:
                    html = resp.text
                    # 尝试从页面中提取数据
                    # 小红书使用 SSR，数据可能在 script 标签中
                    note_pattern = r'"id":"([^"]*)"[^}]*"title":"([^"]*)"[^}]*"desc":"([^"]*)"'
                    matches = re.findall(note_pattern, html)

                    for note_id, title, desc in matches[:max_results]:
                        title = self._clean_html_json(title)
                        desc = self._clean_html_json(desc)
                        url = f"https://www.xiaohongshu.com/explore/{note_id}"

                        results.append({
                            "title": title,
                            "snippet": desc[:200] if desc else title,
                            "url": url
                        })

                    # 如果正则没匹配到，尝试从 __INITIAL_STATE__ 提取
                    if not results:
                        state_match = re.search(r'window\.__INITIAL_STATE__\s*=\s*(\{.*?\});', html, re.DOTALL)
                        if state_match:
                            try:
                                state_str = state_match.group(1)
                                state_data = json.loads(state_str)
                                notes = state_data.get("search", {}).get("notes", [])
                                for note in notes[:max_results]:
                                    note_data = note.get("note", {})
                                    note_id = note_data.get("noteId", "")
                                    title = note_data.get("title", "")
                                    desc = note_data.get("desc", "")
                                    url = f"https://www.xiaohongshu.com/explore/{note_id}"

                                    results.append({
                                        "title": title,
                                        "snippet": desc[:200] if desc else title,
                                        "url": url
                                    })
                            except (json.JSONDecodeError, KeyError):
                                pass

                    logger.info(f"小红书搜索完成: query={query}, results={len(results)}")
        except Exception as e:
            logger.warning(f"小红书搜索失败: {e}")

        return results

    def _douyin_search(self, query: str, max_results: int) -> list:
        """抖音搜索"""
        results = []
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                # 抖音网页搜索
                resp = client.get(
                    "https://www.douyin.com/search/" + httpx.URL(query).path,
                    headers=self.headers
                )
                if resp.status_code == 200:
                    html = resp.text
                    # 抖音使用 SSR，尝试从 RENDER_DATA 提取
                    render_match = re.search(r'<script id="RENDER_DATA" type="application/json">(.*?)</script>', html)
                    if render_match:
                        try:
                            import urllib.parse
                            render_str = urllib.parse.unquote(render_match.group(1))
                            render_data = json.loads(render_str)
                            
                            # 遍历查找视频数据
                            for key, value in render_data.items():
                                if isinstance(value, dict):
                                    data_list = value.get("data", [])
                                    if isinstance(data_list, list):
                                        for item in data_list[:max_results]:
                                            if isinstance(item, dict):
                                                aweme = item.get("aweme_info", item)
                                                title = aweme.get("desc", "")
                                                video_id = aweme.get("aweme_id", "")
                                                author = aweme.get("author", {}).get("nickname", "")
                                                stats = aweme.get("statistics", {})
                                                digg = stats.get("digg_count", 0)
                                                comment = stats.get("comment_count", 0)
                                                share = stats.get("share_count", 0)

                                                url = f"https://www.douyin.com/video/{video_id}"
                                                snippet = f"{title}"
                                                if author:
                                                    snippet += f" | 作者: {author}"
                                                snippet += f" | 点赞: {self._format_num(digg)} | 评论: {self._format_num(comment)} | 分享: {self._format_num(share)}"

                                                results.append({
                                                    "title": title[:50],
                                                    "snippet": snippet[:200],
                                                    "url": url
                                                })
                                        if results:
                                            break
                        except (json.JSONDecodeError, KeyError, Exception) as e:
                            logger.warning(f"抖音搜索结果解析失败: {e}")

                    logger.info(f"抖音搜索完成: query={query}, results={len(results)}")
        except Exception as e:
            logger.warning(f"抖音搜索失败: {e}")

        return results

    def _sogou_search(self, query: str, max_results: int) -> list:
        """搜狗搜索 - 百度被封时的备用方案"""
        results = []
        try:
            with httpx.Client(timeout=self.timeout, follow_redirects=True) as client:
                resp = client.get(
                    "https://www.sogou.com/web",
                    params={"query": query},
                    headers={
                        **self.headers,
                        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                    }
                )
                if resp.status_code == 200:
                    html = resp.text
                    # Check if blocked
                    if "验证码" in html or "antispider" in html:
                        logger.warning("搜狗搜索被反爬限制")
                        return []

                    blocks = re.findall(r'class="vrwrap"(.*?)</div>\s*</div>', html, re.DOTALL)
                    for block in blocks[:max_results]:
                        # Extract title
                        title_m = re.search(r'<h3[^>]*>(.*?)</h3>', block, re.DOTALL)
                        title = re.sub(r'<[^>]+>', '', title_m.group(1)).strip() if title_m else ""

                        # Extract URL
                        url_m = re.search(r'<a[^>]*href="(https?://[^"]*)"', block)
                        url = url_m.group(1) if url_m else ""

                        # Extract snippet - try multiple patterns
                        snippet = ""
                        for pattern in [
                            r'class="str-text-info"[^>]*>(.*?)</p>',
                            r'class="str_info"[^>]*>(.*?)</p>',
                            r'<p[^>]*class="str[^"]*"[^>]*>(.*?)</p>',
                            r'class="space-txt"[^>]*>(.*?)</p>',
                        ]:
                            snippet_m = re.search(pattern, block, re.DOTALL)
                            if snippet_m:
                                snippet = re.sub(r'<[^>]+>', '', snippet_m.group(1)).strip()
                                break

                        if title and url:
                            results.append({
                                "title": title,
                                "url": url,
                                "snippet": snippet[:200],
                                "platform": "sogou",
                            })
                    logger.info(f"搜狗搜索完成: query={query}, results={len(results)}")
        except Exception as e:
            logger.warning(f"搜狗搜索失败: {e}")

        return results

    def search_product_info(self, product_name: str, review_type: int = 0, platforms: list = None) -> tuple:
        """
        搜索产品信息并格式化为上下文文本

        Args:
            product_name: 产品名称
            review_type: 测评类型
            platforms: 搜索平台列表

        Returns:
            (context_text, references) 元组
            - context_text: 格式化的搜索结果文本
            - references: 参考链接列表 [{"title": ..., "url": ..., "platform": ...}, ...]
        """
        if platforms is None:
            platforms = ["sogou", "baidu", "bilibili"]

        # 构建搜索关键词 - 增加更多关键词以获取更全面的信息
        search_queries = [
            f"{product_name} 参数 配置 规格",
            f"{product_name} 评测 体验 怎么样",
            f"{product_name} 价格 上市时间",
            f"{product_name} 优缺点 值得买吗",
        ]

        all_results = []
        for q in search_queries:
            results = self.search(q, platforms=platforms, max_results=5)
            all_results.extend(results)

        if not all_results:
            return "", []

        # 去重
        seen = set()
        unique_results = []
        for r in all_results:
            key = r.get("title", "")[:30]
            if key and key not in seen:
                seen.add(key)
                unique_results.append(r)

        # 提取参考链接（只保留有 url 的）
        references = []
        for r in unique_results[:8]:
            if r.get("url"):
                references.append({
                    "title": r.get("title", ""),
                    "url": r.get("url", ""),
                    "platform": r.get("platform_name", "未知"),
                    "snippet": r.get("snippet", "")[:100]
                })

        # 按平台分组格式化
        platform_groups = {}
        for r in unique_results[:8]:
            p = r.get("platform_name", "未知")
            if p not in platform_groups:
                platform_groups[p] = []
            platform_groups[p].append(r)

        context_parts = ["## 实时联网搜索结果\n以下是来自多个平台的最新信息：\n"]
        for platform_name, items in platform_groups.items():
            context_parts.append(f"### 来源: {platform_name}")
            for i, r in enumerate(items, 1):
                context_parts.append(f"- **{r.get('title', '')}**: {r.get('snippet', '')}")
                if r.get("url"):
                    context_parts.append(f"  链接: {r['url']}")
            context_parts.append("")

        context_text = "\n".join(context_parts)
        logger.info(f"联网搜索完成: product={product_name}, platforms={platforms}, info_count={len(unique_results)}")

        return context_text, references

    @staticmethod
    def _clean_html(text: str) -> str:
        """清理 HTML 标签"""
        if not text:
            return ""
        text = re.sub(r'<[^>]+>', '', text)
        text = text.replace('&amp;', '&').replace('&lt;', '<').replace('&gt;', '>')
        text = text.replace('&quot;', '"').replace('&#39;', "'").replace('&nbsp;', ' ')
        text = re.sub(r'\s+', ' ', text)
        return text.strip()

    @staticmethod
    def _clean_html_json(text: str) -> str:
        """清理 JSON 字符串中的转义"""
        if not text:
            return ""
        text = text.replace('\\n', ' ').replace('\\r', '').replace('\\t', ' ')
        text = text.replace('<em class="search-result-highlight">', '').replace('</em>', '')
        text = re.sub(r'\s+', ' ', text)
        return text.strip()

    @staticmethod
    def _format_num(num) -> str:
        """格式化数字"""
        if not num:
            return "0"
        num = int(num)
        if num >= 10000:
            return f"{num / 10000:.1f}万"
        return str(num)


# 全局单例
_search_service: Optional[WebSearchService] = None


def get_search_service() -> WebSearchService:
    """获取搜索服务单例"""
    global _search_service
    if _search_service is None:
        _search_service = WebSearchService()
    return _search_service
