package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.service.VideoProcessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 视频剪辑控制器 - 真实的FFmpeg多素材合并 + Edge-TTS配音 + 字幕渲染
 */
@Slf4j
@RestController
@RequestMapping("/api/video-edit")
@RequiredArgsConstructor
public class VideoEditController {

    private final VideoProcessService videoProcessService;

    /**
     * 创建剪辑任务
     */
    @PostMapping("/create")
    public Result<Map<String, Object>> createEditTask(@RequestBody Map<String, Object> request) {
        log.info("创建剪辑任务: {}", request);
        Map<String, Object> result = videoProcessService.createTask(request);
        return Result.success(result);
    }

    /**
     * 获取任务状态
     */
    @GetMapping("/task/{taskId}")
    public Result<Map<String, Object>> getTaskStatus(@PathVariable String taskId) {
        Map<String, Object> result = videoProcessService.getTaskStatus(taskId);
        if (result == null) {
            return Result.error("任务不存在");
        }
        return Result.success(result);
    }
}
