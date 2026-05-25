"""
AI 自动视频剪辑引擎
功能：场景检测、智能片段选择、视频合成
"""
import os
import cv2
import numpy as np
import shutil
from pathlib import Path
from typing import List, Dict, Tuple, Optional
from dataclasses import dataclass
import subprocess
from loguru import logger


# 查找 ffmpeg 完整路径
FFMPEG_PATH = shutil.which("ffmpeg") or "ffmpeg"
logger.info(f"ffmpeg 路径: {FFMPEG_PATH}")


@dataclass
class SceneSegment:
    start_time: float
    end_time: float
    score: float
    type: str
    keyframe_path: Optional[str] = None


@dataclass
class EditConfig:
    target_duration: float = 60.0
    min_clip_duration: float = 2.0
    max_clip_duration: float = 10.0
    transition_type: str = "cut"
    keep_audio: bool = True
    add_bgm: bool = False
    bgm_path: Optional[str] = None
    output_resolution: Tuple[int, int] = (1920, 1080)
    output_fps: int = 30


class AIVideoEditor:

    def __init__(self, upload_dir: str = "uploads", output_dir: str = "outputs"):
        self.upload_dir = Path(upload_dir)
        self.output_dir = Path(output_dir)
        self.output_dir.mkdir(exist_ok=True)

    def detect_scenes(self, video_path: str, threshold: float = 30.0) -> List[SceneSegment]:
        logger.info(f"开始场景检测: {video_path}")
        cap = cv2.VideoCapture(video_path)
        if not cap.isOpened():
            raise ValueError(f"无法打开视频: {video_path}")

        fps = cap.get(cv2.CAP_PROP_FPS)
        total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        duration = total_frames / fps if fps > 0 else 0

        scenes = []
        prev_frame = None
        scene_start = 0.0
        frame_idx = 0
        sample_interval = 5

        while True:
            ret, frame = cap.read()
            if not ret:
                break
            if frame_idx % sample_interval == 0:
                gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
                gray = cv2.resize(gray, (320, 180))
                if prev_frame is not None:
                    diff = cv2.absdiff(prev_frame, gray)
                    mean_diff = np.mean(diff)
                    if mean_diff > threshold:
                        current_time = frame_idx / fps
                        dur = current_time - scene_start
                        scenes.append(SceneSegment(
                            start_time=scene_start,
                            end_time=current_time,
                            score=self._score(dur),
                            type=self._classify(dur)
                        ))
                        scene_start = current_time
                prev_frame = gray
            frame_idx += 1

        if scene_start < duration:
            dur = duration - scene_start
            scenes.append(SceneSegment(
                start_time=scene_start, end_time=duration,
                score=self._score(dur), type=self._classify(dur)
            ))

        cap.release()
        logger.info(f"场景检测完成，发现 {len(scenes)} 个场景")
        return scenes

    def _score(self, duration: float) -> float:
        if duration < 1.0: return 0.3
        elif duration < 3.0: return 0.7
        elif duration < 8.0: return 1.0
        elif duration < 15.0: return 0.8
        else: return 0.5

    def _classify(self, duration: float) -> str:
        if duration < 2.0: return "transition"
        elif duration > 10.0: return "long_shot"
        else: return "standard"

    def select_best_clips(self, scenes, config, script_segments=None):
        logger.info(f"开始选择片段，目标时长: {config.target_duration}s, 场景数: {len(scenes)}")
        
        # 先按时间排序，确保连续性
        sorted_scenes = sorted(scenes, key=lambda x: x.start_time)
        
        # 合并短场景，确保每个片段至少 min_clip_duration
        merged_scenes = []
        i = 0
        while i < len(sorted_scenes):
            scene = sorted_scenes[i]
            duration = scene.end_time - scene.start_time
            
            # 如果场景太短，尝试与下一个合并
            while duration < config.min_clip_duration and i + 1 < len(sorted_scenes):
                next_scene = sorted_scenes[i + 1]
                # 检查是否连续（间隔小于1秒）
                if next_scene.start_time - scene.end_time < 1.0:
                    scene.end_time = next_scene.end_time
                    duration = scene.end_time - scene.start_time
                    i += 1
                else:
                    break
            
            if duration >= config.min_clip_duration:
                scene.score = self._score(duration)
                merged_scenes.append(scene)
            i += 1
        
        logger.info(f"合并后场景数: {len(merged_scenes)}")
        
        # 按评分排序选择最佳片段
        sorted_scenes = sorted(merged_scenes, key=lambda x: x.score, reverse=True)
        selected = []
        current_duration = 0.0

        for scene in sorted_scenes:
            scene_duration = scene.end_time - scene.start_time
            
            # 限制最大时长
            if scene_duration > config.max_clip_duration:
                scene.end_time = scene.start_time + config.max_clip_duration
                scene_duration = config.max_clip_duration

            # 检查是否超过目标时长
            if current_duration + scene_duration > config.target_duration:
                remaining = config.target_duration - current_duration
                if remaining >= config.min_clip_duration:
                    scene.end_time = scene.start_time + remaining
                    selected.append(scene)
                    current_duration += remaining
                break

            selected.append(scene)
            current_duration += scene_duration
            
            if current_duration >= config.target_duration:
                break

        # 按时间排序
        selected.sort(key=lambda x: x.start_time)
        logger.info(f"选中 {len(selected)} 个片段，总时长: {current_duration:.1f}s")
        return selected

    def _run_ffmpeg(self, cmd: list) -> subprocess.CompletedProcess:
        """统一执行 ffmpeg 命令"""
        logger.info(f"执行: {' '.join(str(c) for c in cmd)}")
        result = subprocess.run(cmd, check=True, capture_output=True, text=True)
        return result

    def extract_clip(self, input_path, output_path, start_time, end_time, config):
        duration = end_time - start_time
        cmd = [
            FFMPEG_PATH, "-y",
            "-ss", str(start_time),
            "-t", str(duration),
            "-i", input_path,
            "-c:v", "libx264", "-preset", "fast", "-crf", "23",
            "-c:a", "aac", "-b:a", "128k",
            "-r", str(config.output_fps),
            "-s", f"{config.output_resolution[0]}x{config.output_resolution[1]}",
            output_path
        ]
        try:
            self._run_ffmpeg(cmd)
            logger.info(f"片段提取成功: {output_path}")
            return output_path
        except subprocess.CalledProcessError as e:
            logger.error(f"片段提取失败: {e.stderr}")
            raise

    def merge_clips(self, clip_paths, output_path, config):
        if len(clip_paths) == 1:
            shutil.copy(clip_paths[0], output_path)
            return output_path

        # 方案：用 ffmpeg filter_complex 串联所有片段（避免 concat 协议问题）
        # 构建 -i 参数和 filter_complex
        inputs = []
        filter_parts = []
        for i, p in enumerate(clip_paths):
            inputs.extend(["-i", p])
            filter_parts.append(f"[{i}:v]")
            filter_parts.append(f"[{i}:a]")

        # 视频拼接 + 音频拼接
        n = len(clip_paths)
        v_concat = "".join(f"[{i}:v]" for i in range(n))
        a_concat = "".join(f"[{i}:a]" for i in range(n))
        filter_str = f"{v_concat}concat=n={n}:v=1:a=0[outv];{a_concat}concat=n={n}:v=0:a=1[outa]"

        cmd = [
            FFMPEG_PATH, "-y",
        ] + inputs + [
            "-filter_complex", filter_str,
            "-map", "[outv]", "-map", "[outa]",
            "-c:v", "libx264", "-preset", "fast", "-crf", "23",
            "-c:a", "aac", "-b:a", "128k",
            "-movflags", "+faststart",  # 允许浏览器快速 seek
            output_path
        ]

        try:
            self._run_ffmpeg(cmd)
            logger.info(f"视频合并成功: {output_path}")
            return output_path
        except subprocess.CalledProcessError as e:
            logger.error(f"视频合并失败: {e.stderr}")
            raise

    def auto_edit(self, video_path, config=None, script_segments=None):
        if config is None:
            config = EditConfig()

        logger.info(f"开始自动剪辑: {video_path}")

        # 1. 场景检测
        scenes = self.detect_scenes(video_path)
        if not scenes:
            raise ValueError("未检测到有效场景")

        # 2. 智能选择片段
        selected_clips = self.select_best_clips(scenes, config, script_segments)
        if not selected_clips:
            raise ValueError("未选中任何片段")

        # 3. 提取片段
        clip_paths = []
        for i, clip in enumerate(selected_clips):
            clip_path = self.output_dir / f"clip_{i:03d}_{os.urandom(4).hex()}.mp4"
            self.extract_clip(
                video_path, str(clip_path),
                clip.start_time, clip.end_time, config
            )
            clip_paths.append(str(clip_path))

        # 4. 合并片段
        output_filename = f"edited_{os.urandom(8).hex()}.mp4"
        output_path = self.output_dir / output_filename
        final_path = self.merge_clips(clip_paths, str(output_path), config)

        # 5. 清理临时片段
        for p in clip_paths:
            try: os.remove(p)
            except: pass

        result = {
            "output_path": final_path,
            "output_url": f"/outputs/{output_filename}",
            "original_scenes": len(scenes),
            "selected_clips": len(selected_clips),
            "clip_details": [
                {"start": c.start_time, "end": c.end_time,
                 "duration": c.end_time - c.start_time,
                 "score": c.score, "type": c.type}
                for c in selected_clips
            ]
        }
        logger.info(f"自动剪辑完成: {final_path}")
        return result

    def auto_edit_multi(self, video_paths: list, config=None, script_segments=None):
        """多视频合并剪辑"""
        if config is None:
            config = EditConfig()
        logger.info(f"开始多视频剪辑，共 {len(video_paths)} 个视频，目标时长: {config.target_duration}s")

        all_clips = []
        for vp in video_paths:
            scenes = self.detect_scenes(vp)
            if scenes:
                clips = self.select_best_clips(scenes, config, script_segments)
                for clip in clips:
                    all_clips.append((vp, clip))

        if not all_clips:
            raise ValueError("未从任何视频中选中有效片段")

        all_clips.sort(key=lambda x: x[1].start_time)

        clip_paths = []
        current_duration = 0.0
        for vp, clip in all_clips:
            if current_duration >= config.target_duration:
                break
            clip_dur = clip.end_time - clip.start_time
            if current_duration + clip_dur > config.target_duration:
                clip.end_time = clip.start_time + (config.target_duration - current_duration)
                clip_dur = config.target_duration - current_duration
            clip_path = self.output_dir / f"clip_{len(clip_paths):03d}_{os.urandom(4).hex()}.mp4"
            self.extract_clip(vp, str(clip_path), clip.start_time, clip.end_time, config)
            clip_paths.append(str(clip_path))
            current_duration += clip_dur

        output_filename = f"edited_{os.urandom(8).hex()}.mp4"
        output_path = self.output_dir / output_filename
        final_path = self.merge_clips(clip_paths, str(output_path), config)

        for p in clip_paths:
            try: os.remove(p)
            except: pass

        result = {
            "output_path": final_path,
            "output_url": f"/outputs/{output_filename}",
            "total_clips": len(clip_paths),
            "total_duration": current_duration,
            "source_videos": len(video_paths)
        }
        logger.info(f"多视频剪辑完成: {final_path}, 时长: {current_duration:.1f}s")
        return result


_video_editor: Optional[AIVideoEditor] = None

def get_video_editor() -> AIVideoEditor:
    global _video_editor
    if _video_editor is None:
        _video_editor = AIVideoEditor()
    return _video_editor
