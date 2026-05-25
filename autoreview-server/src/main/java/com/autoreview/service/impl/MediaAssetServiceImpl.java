package com.autoreview.service.impl;

import com.alibaba.fastjson2.JSON;
import com.autoreview.dto.MediaAssetDTO;
import com.autoreview.entity.MediaAsset;
import com.autoreview.entity.User;
import com.autoreview.mapper.MediaAssetMapper;
import com.autoreview.mapper.UserMapper;
import com.autoreview.service.MediaAssetService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 素材服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaAssetServiceImpl extends ServiceImpl<MediaAssetMapper, MediaAsset> implements MediaAssetService {

    private final MediaAssetMapper mediaAssetMapper;
    private final UserMapper userMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional
    public MediaAssetDTO.AssetResponse createAsset(MediaAssetDTO.CreateRequest request, Long userId) {
        MediaAsset asset = new MediaAsset();
        asset.setProductId(request.getProductId());
        asset.setProjectId(request.getProjectId());
        asset.setType(request.getType());
        asset.setFileName(request.getFileName());
        asset.setFilePath(request.getFilePath());
        asset.setFileSize(request.getFileSize());
        asset.setMimeType(request.getMimeType());
        asset.setThumbnail(request.getThumbnail());
        asset.setDuration(request.getDuration());
        asset.setResolution(request.getResolution());
        asset.setWidth(request.getWidth());
        asset.setHeight(request.getHeight());
        asset.setUserId(userId);

        if (request.getTags() != null) {
            asset.setTags(JSON.toJSONString(request.getTags()));
        }
        if (request.getMetadata() != null) {
            asset.setMetadata(JSON.toJSONString(request.getMetadata()));
        }

        mediaAssetMapper.insert(asset);
        log.info("创建素材成功: id={}, fileName={}", asset.getId(), asset.getFileName());

        return convertToResponse(asset);
    }

    @Override
    @Transactional
    public MediaAssetDTO.AssetResponse updateAsset(Long id, MediaAssetDTO.UpdateRequest request) {
        MediaAsset asset = getById(id);
        if (asset == null) {
            throw new RuntimeException("素材不存在");
        }

        if (request.getTags() != null) {
            asset.setTags(JSON.toJSONString(request.getTags()));
        }
        if (request.getMetadata() != null) {
            asset.setMetadata(JSON.toJSONString(request.getMetadata()));
        }

        mediaAssetMapper.updateById(asset);
        log.info("更新素材成功: id={}", id);

        return convertToResponse(asset);
    }

    @Override
    public MediaAssetDTO.AssetResponse getAssetDetail(Long id) {
        MediaAsset asset = getById(id);
        if (asset == null) {
            throw new RuntimeException("素材不存在");
        }
        return convertToResponse(asset);
    }

    @Override
    public MediaAssetDTO.PageResponse listAssets(MediaAssetDTO.ListRequest request) {
        LambdaQueryWrapper<MediaAsset> wrapper = new LambdaQueryWrapper<>();

        if (request.getProductId() != null) {
            wrapper.eq(MediaAsset::getProductId, request.getProductId());
        }
        if (request.getProjectId() != null) {
            wrapper.eq(MediaAsset::getProjectId, request.getProjectId());
        }
        if (StringUtils.hasText(request.getType())) {
            wrapper.eq(MediaAsset::getType, request.getType());
        }
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.like(MediaAsset::getFileName, request.getKeyword());
        }
        if (StringUtils.hasText(request.getTag())) {
            wrapper.like(MediaAsset::getTags, request.getTag());
        }

        wrapper.orderByDesc(MediaAsset::getCreatedAt);

        Page<MediaAsset> page = new Page<>(request.getPageNum(), request.getPageSize());
        Page<MediaAsset> result = mediaAssetMapper.selectPage(page, wrapper);

        MediaAssetDTO.PageResponse response = new MediaAssetDTO.PageResponse();
        response.setList(result.getRecords().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList()));
        response.setTotal(result.getTotal());
        response.setPageNum((int) result.getCurrent());
        response.setPageSize((int) result.getSize());

        return response;
    }

    @Override
    @Transactional
    public void deleteAsset(Long id) {
        MediaAsset asset = getById(id);
        if (asset == null) {
            throw new RuntimeException("素材不存在");
        }
        mediaAssetMapper.deleteById(id);
        log.info("删除素材成功: id={}, fileName={}", id, asset.getFileName());
    }

    @Override
    @Transactional
    public void batchDeleteAssets(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new RuntimeException("请选择要删除的素材");
        }
        mediaAssetMapper.deleteBatchIds(ids);
        log.info("批量删除素材成功: count={}", ids.size());
    }

    @Override
    public List<MediaAssetDTO.AssetResponse> getAssetsByProductId(Long productId) {
        LambdaQueryWrapper<MediaAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MediaAsset::getProductId, productId)
                .orderByDesc(MediaAsset::getCreatedAt);
        return mediaAssetMapper.selectList(wrapper).stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<MediaAssetDTO.AssetResponse> getAssetsByProjectId(Long projectId) {
        LambdaQueryWrapper<MediaAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MediaAsset::getProjectId, projectId)
                .orderByDesc(MediaAsset::getCreatedAt);
        return mediaAssetMapper.selectList(wrapper).stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public String getTypeName(String type) {
        return switch (type) {
            case "video" -> "视频";
            case "image" -> "图片";
            case "audio" -> "音频";
            case "document" -> "文档";
            default -> "其他";
        };
    }

    private MediaAssetDTO.AssetResponse convertToResponse(MediaAsset asset) {
        MediaAssetDTO.AssetResponse response = new MediaAssetDTO.AssetResponse();
        response.setId(asset.getId());
        response.setProductId(asset.getProductId());
        response.setProjectId(asset.getProjectId());
        response.setType(asset.getType());
        response.setTypeName(getTypeName(asset.getType()));
        response.setFileName(asset.getFileName());
        response.setFilePath(asset.getFilePath());
        response.setFileSize(asset.getFileSize());
        response.setFileSizeDisplay(formatFileSize(asset.getFileSize()));
        response.setMimeType(asset.getMimeType());
        response.setThumbnail(asset.getThumbnail());
        response.setDuration(asset.getDuration());
        response.setDurationDisplay(formatDuration(asset.getDuration()));
        response.setResolution(asset.getResolution());
        response.setWidth(asset.getWidth());
        response.setHeight(asset.getHeight());
        response.setUserId(asset.getUserId());

        // 获取上传者名称
        User uploader = userMapper.selectById(asset.getUserId());
        if (uploader != null) {
            response.setUploaderName(uploader.getNickname() != null ? uploader.getNickname() : uploader.getUsername());
        }

        // 解析JSON字段
        if (StringUtils.hasText(asset.getTags())) {
            response.setTags(JSON.parseArray(asset.getTags(), String.class));
        } else {
            response.setTags(Collections.emptyList());
        }
        if (StringUtils.hasText(asset.getMetadata())) {
            response.setMetadata(JSON.parseObject(asset.getMetadata()));
        }

        if (asset.getCreatedAt() != null) {
            response.setCreatedAt(asset.getCreatedAt().format(DATE_FORMATTER));
        }

        return response;
    }

    /** 格式化文件大小 */
    private String formatFileSize(Long size) {
        if (size == null) return "-";
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return String.format("%.1f KB", size / 1024.0);
        if (size < 1024 * 1024 * 1024) return String.format("%.1f MB", size / (1024.0 * 1024));
        return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
    }

    /** 格式化时长 */
    private String formatDuration(Float duration) {
        if (duration == null) return null;
        int totalSeconds = Math.round(duration);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
