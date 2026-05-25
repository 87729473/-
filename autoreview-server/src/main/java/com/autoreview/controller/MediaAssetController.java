package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.MediaAssetDTO;
import com.autoreview.entity.MediaAsset;
import com.autoreview.entity.SysConfig;
import com.autoreview.entity.User;
import com.autoreview.mapper.MediaAssetMapper;
import com.autoreview.mapper.SysConfigMapper;
import com.autoreview.service.MediaAssetService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * ç´ æç®¡çæ§å¶å? */
@Slf4j
@RestController
@RequestMapping("/api/asset")
@RequiredArgsConstructor
public class MediaAssetController {

    private final MediaAssetService mediaAssetService;
    private final MediaAssetMapper mediaAssetMapper;
    private final SysConfigMapper sysConfigMapper;

    @Value("${app.upload.path:uploads}")
    private String uploadPath;

    /**
     * ä»æ°æ®åºè¯»åå­å¨éç½®
     */
    private String getStorageConfig(String key, String defaultValue) {
        SysConfig config = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        return config != null && config.getConfigValue() != null && !config.getConfigValue().isEmpty()
                ? config.getConfigValue() : defaultValue;
    }

    /**
     * ä¿å­æä»¶å°æå®å­å¨ä½ç½?     * @param storageType "local" æ?"server"
     */
    private String saveFile(MultipartFile file, String subDir, String storageType, String serverConfigJson) throws Exception {
        String originalFilename = file.getOriginalFilename();
        String ext = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf("."))
                : "";
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;

        if ("server".equals(storageType)) {
            return uploadFileToServer(file, subDir, serverConfigJson, storedName);
        } else {
            return saveFileToDisk(file, subDir);
        }
    }

    /**
     * ç¡®ä¿ä¸ä¼ ç®å½å­å¨
     */
    private void ensureUploadDir(String subDir) {
        File dir = new File(uploadPath + File.separator + subDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /**
     * ä¿å­æä»¶å°ç£ç?     */
    
    /**
     * Upload file to remote server via SFTP/FTP
     */
    private String uploadFileToServer(MultipartFile file, String subDir, String serverConfigJson, String storedName) throws Exception {
        String protocol = getStorageConfig("storage.server_protocol", "sftp");
        String host = getStorageConfig("storage.server_host", "");
        int port = Integer.parseInt(getStorageConfig("storage.server_port", "22"));
        String username = getStorageConfig("storage.server_username", "");
        String password = getStorageConfig("storage.server_password", "");
        String remoteBasePath = getStorageConfig("storage.server_path", "/");

        if (serverConfigJson != null && !serverConfigJson.isEmpty()) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                java.util.Map<String, Object> cfg = mapper.readValue(serverConfigJson, java.util.Map.class);
                if (cfg.get("protocol") != null) protocol = (String) cfg.get("protocol");
                if (cfg.get("host") != null) host = (String) cfg.get("host");
                if (cfg.get("port") != null) port = Integer.parseInt(cfg.get("port").toString());
                if (cfg.get("username") != null) username = (String) cfg.get("username");
                if (cfg.get("password") != null) password = (String) cfg.get("password");
                if (cfg.get("remotePath") != null) remoteBasePath = (String) cfg.get("remotePath");
            } catch (Exception e) {
                log.warn("Failed to parse serverConfig JSON: {}", e.getMessage());
            }
        }

        String remoteDir = remoteBasePath.endsWith("/") ? remoteBasePath + subDir : remoteBasePath + "/" + subDir;
        String remoteFilePath = remoteDir + "/" + storedName;

        log.info("Uploading to remote: {}://{}:{}{} as {}", protocol, host, port, remoteFilePath, username);

        if ("sftp".equalsIgnoreCase(protocol)) {
            uploadToSftp(file, host, port, username, password, remoteDir, remoteFilePath);
        } else if ("ftp".equalsIgnoreCase(protocol)) {
            uploadToFtp(file, host, port, username, password, remoteDir, storedName);
        } else {
            throw new RuntimeException("Unsupported protocol: " + protocol);
        }

        return remoteFilePath;
    }

    private void uploadToSftp(MultipartFile file, String host, int port, String username, String password,
                               String remoteDir, String remoteFilePath) throws Exception {
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        com.jcraft.jsch.Session session = null;
        com.jcraft.jsch.Channel channel = null;
        try {
            com.jcraft.jsch.JSch jsch = new com.jcraft.jsch.JSch();
            session = jsch.getSession(username, host, port);
            if (password != null && !password.isEmpty()) {
                session.setPassword(password);
            }
            session.setConfig(config);
            session.connect(10000);
            channel = session.openChannel("sftp");
            channel.connect(10000);
            com.jcraft.jsch.ChannelSftp sftp = (com.jcraft.jsch.ChannelSftp) channel;

            try {
                sftp.cd(remoteDir);
            } catch (Exception e) {
                mkdirsSftp(sftp, remoteDir);
                sftp.cd(remoteDir);
            }

            try (java.io.InputStream is = file.getInputStream()) {
                sftp.put(is, remoteFilePath);
            }
            log.info("SFTP upload success: {}", remoteFilePath);
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private void mkdirsSftp(com.jcraft.jsch.ChannelSftp sftp, String path) throws Exception {
        String[] parts = path.split("/");
        String current = "";
        for (String part : parts) {
            if (part.isEmpty()) continue;
            current += "/" + part;
            try { sftp.cd(current); } catch (Exception e1) {
                try { sftp.mkdir(current); } catch (Exception ignored) {}
                try { sftp.cd(current); } catch (Exception ignored) {}
            }
        }
        try { sftp.cd("/"); } catch (Exception ignored) {}
    }

    private void uploadToFtp(MultipartFile file, String host, int port, String username, String password,
                               String remoteDir, String storedName) throws Exception {
        org.apache.commons.net.ftp.FTPClient ftp = new org.apache.commons.net.ftp.FTPClient();
        ftp.connect(host, port);
        if (!ftp.login(username, password)) {
            ftp.disconnect();
            throw new RuntimeException("FTP login failed");
        }
        ftp.enterLocalPassiveMode();
        ftp.setFileType(org.apache.commons.net.ftp.FTP.BINARY_FILE_TYPE);
        try { ftp.makeDirectory(remoteDir); } catch (Exception ignored) {}
        try (java.io.InputStream is = file.getInputStream()) {
            ftp.storeFile(remoteDir + "/" + storedName, is);
        }
        ftp.logout();
        ftp.disconnect();
        log.info("FTP upload success: {}/{}", remoteDir, storedName);
    }

    private String saveFileToDisk(MultipartFile file, String subDir) throws IOException {
        ensureUploadDir(subDir);
        String originalFilename = file.getOriginalFilename();
        String ext = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf("."))
                : "";
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
        String fullPath = uploadPath + File.separator + subDir + File.separator + storedName;
        file.transferTo(new File(fullPath));
        return "/uploads/" + subDir + "/" + storedName;
    }

    /**
     * ä¸ä¼ æä»¶
     */
    @PostMapping("/upload")
    public Result<MediaAssetDTO.UploadResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false, defaultValue = "local") String storageType,
            @RequestParam(required = false) String serverConfig,
            @AuthenticationPrincipal User user) {

        // å¼åæ¨¡å¼ï¼å¦æç¨æ·æªç»å½ï¼ä½¿ç¨é»è®¤ç¨æ·ID
        Long userId = user != null ? user.getId() : 1L;
        log.info("ä¸ä¼ æä»¶: fileName={}, size={}, userId={}, storageType={}", file.getOriginalFilename(), file.getSize(), userId, storageType);

        // å¤æ­æä»¶ç±»å
        String mimeType = file.getContentType();
        String originalFilename = file.getOriginalFilename();
        String ext = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf("."))
                : "";
        String type = detectFileType(mimeType, ext);

        // 按类型保存到不同子目录
        String subDir = type != null ? type : "other";
        String filePath;
        try {
            filePath = saveFile(file, subDir, storageType, serverConfig);
        } catch (Exception e) {
            log.error("ä¿å­æä»¶å¤±è´¥: {}", originalFilename, e);
            throw new RuntimeException("æä»¶ä¿å­å¤±è´¥: " + e.getMessage());
        }

        MediaAssetDTO.CreateRequest request = new MediaAssetDTO.CreateRequest();
        request.setFileName(originalFilename);
        request.setFilePath(filePath);
        request.setType(type);
        request.setFileSize(file.getSize());
        request.setMimeType(mimeType);
        request.setProductId(productId);
        request.setProjectId(projectId);

        MediaAssetDTO.AssetResponse asset = mediaAssetService.createAsset(request, userId);

        MediaAssetDTO.UploadResponse response = new MediaAssetDTO.UploadResponse();
        response.setId(asset.getId());
        response.setFileName(asset.getFileName());
        response.setFilePath(asset.getFilePath());
        response.setType(asset.getType());
        response.setFileSize(asset.getFileSize());
        response.setThumbnail(asset.getThumbnail());

        return Result.success(response);
    }

    /**
     * æ¹éä¸ä¼ æä»¶
     */
    @PostMapping("/upload-batch")
    public Result<List<MediaAssetDTO.UploadResponse>> uploadFiles(
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false, defaultValue = "local") String storageType,
            @RequestParam(required = false) String serverConfig,
            @AuthenticationPrincipal User user) {

        // å¼å'æ¨¡å¼'ï¼šå¦'æžœç"¨æˆ·æœªç™»å½•ï¼Œä½¿ç"¨é»˜è®¤ç"¨æˆ·ID
        Long userId = user != null ? user.getId() : 1L;
        log.info("æ‰¹é‡ä¸Šä¼ æ–‡ä»¶: count={}, userId={}, storageType={}", files.length, userId, storageType);

        List<MediaAssetDTO.UploadResponse> results = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                String originalFilename = file.getOriginalFilename();
                String ext = originalFilename != null && originalFilename.contains(".")
                        ? originalFilename.substring(originalFilename.lastIndexOf("."))
                        : "";
                String mimeType = file.getContentType();
                String type = detectFileType(mimeType, ext);

        // 按类型保存到不同子目录
        String subDir = type != null ? type : "other";
                String filePath = saveFile(file, subDir, storageType, serverConfig);

                MediaAssetDTO.CreateRequest request = new MediaAssetDTO.CreateRequest();
                request.setFileName(originalFilename);
                request.setFilePath(filePath);
                request.setType(type);
                request.setFileSize(file.getSize());
                request.setMimeType(mimeType);
                request.setProductId(productId);
                request.setProjectId(projectId);

                MediaAssetDTO.AssetResponse asset = mediaAssetService.createAsset(request, userId);

                MediaAssetDTO.UploadResponse response = new MediaAssetDTO.UploadResponse();
                response.setId(asset.getId());
                response.setFileName(asset.getFileName());
                response.setFilePath(asset.getFilePath());
                response.setType(asset.getType());
                response.setFileSize(asset.getFileSize());
                results.add(response);
            } catch (Exception e) {
                log.error("ä¸ä¼ æä»¶å¤±è´¥: {}", file.getOriginalFilename(), e);
            }
        }

        return Result.success(results);
    }

    /**
     * è·åç´ æè¯¦æ
     */
    @GetMapping("/{id}")
    public Result<MediaAssetDTO.AssetResponse> getAssetDetail(@PathVariable Long id) {
        MediaAssetDTO.AssetResponse response = mediaAssetService.getAssetDetail(id);
        return Result.success(response);
    }

    /**
     * åé¡µæ¥è¯¢ç´ æåè¡¨
     */
    @GetMapping("/list")
    public Result<MediaAssetDTO.PageResponse> listAssets(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {

        MediaAssetDTO.ListRequest request = new MediaAssetDTO.ListRequest();
        request.setProductId(productId);
        request.setProjectId(projectId);
        request.setType(type);
        request.setKeyword(keyword);
        request.setTag(tag);
        request.setPageNum(pageNum);
        request.setPageSize(pageSize);

        MediaAssetDTO.PageResponse response = mediaAssetService.listAssets(request);
        return Result.success(response);
    }

    /**
     * æ´æ°ç´ æä¿¡æ¯
     */
    @PutMapping("/{id}")
    public Result<MediaAssetDTO.AssetResponse> updateAsset(
            @PathVariable Long id,
            @RequestBody MediaAssetDTO.UpdateRequest request) {
        MediaAssetDTO.AssetResponse response = mediaAssetService.updateAsset(id, request);
        return Result.success(response);
    }

    /**
     * å é¤ç´ æ
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteAsset(@PathVariable Long id) {
        log.info("å é¤ç´ æ: id={}", id);
        mediaAssetService.deleteAsset(id);
        return Result.success();
    }

    /**
     * æ¹éå é¤ç´ æ
     */
    @DeleteMapping("/batch")
    public Result<Void> batchDeleteAssets(@RequestBody List<Long> ids) {
        log.info("æ¹éå é¤ç´ æ: count={}", ids.size());
        mediaAssetService.batchDeleteAssets(ids);
        return Result.success();
    }

    /**
     * æ ¹æ®äº§åIDè·åç´ æ
     */
    @GetMapping("/product/{productId}")
    public Result<List<MediaAssetDTO.AssetResponse>> getAssetsByProductId(@PathVariable Long productId) {
        List<MediaAssetDTO.AssetResponse> list = mediaAssetService.getAssetsByProductId(productId);
        return Result.success(list);
    }

    /**
     * æ ¹æ®é¡¹ç®IDè·åç´ æ
     */
    @GetMapping("/project/{projectId}")
    public Result<List<MediaAssetDTO.AssetResponse>> getAssetsByProjectId(@PathVariable Long projectId) {
        List<MediaAssetDTO.AssetResponse> list = mediaAssetService.getAssetsByProjectId(projectId);
        return Result.success(list);
    }

    /**
     * è·åæä»¶ç±»åéé¡¹
     */
    @GetMapping("/type-options")
    public Result<List<Map<String, Object>>> getTypeOptions() {
        List<Map<String, Object>> options = new ArrayList<>();

        Map<String, Object> video = new HashMap<>();
        video.put("value", "video");
        video.put("label", "è§é¢");
        video.put("icon", "VideoCamera");
        options.add(video);

        Map<String, Object> image = new HashMap<>();
        image.put("value", "image");
        image.put("label", "å¾ç");
        image.put("icon", "Picture");
        options.add(image);

        Map<String, Object> audio = new HashMap<>();
        audio.put("value", "audio");
        audio.put("label", "é³é¢");
        audio.put("icon", "Headset");
        options.add(audio);

        Map<String, Object> document = new HashMap<>();
        document.put("value", "document");
        document.put("label", "ææ¡£");
        document.put("icon", "Document");
        options.add(document);

        return Result.success(options);
    }

    /**
     * è·åç´ æç»è®¡ä¿¡æ¯
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> getAssetStats(@AuthenticationPrincipal User user) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", mediaAssetMapper.selectCount(null));
        stats.put("videoCount", mediaAssetMapper.selectCount(new LambdaQueryWrapper<MediaAsset>().eq(MediaAsset::getType, "video")));
        stats.put("imageCount", mediaAssetMapper.selectCount(new LambdaQueryWrapper<MediaAsset>().eq(MediaAsset::getType, "image")));
        stats.put("audioCount", mediaAssetMapper.selectCount(new LambdaQueryWrapper<MediaAsset>().eq(MediaAsset::getType, "audio")));
        stats.put("documentCount", mediaAssetMapper.selectCount(new LambdaQueryWrapper<MediaAsset>().eq(MediaAsset::getType, "document")));

        // 查询总大小
        List<MediaAsset> allAssets = mediaAssetMapper.selectList(new LambdaQueryWrapper<MediaAsset>().select(MediaAsset::getFileSize));
        long totalSize = allAssets.stream().mapToLong(a -> a.getFileSize() != null ? a.getFileSize() : 0L).sum();
        stats.put("totalSize", totalSize);
        return Result.success(stats);
    }

    /**
     * è·åå­å¨éç½®ï¼ä¾åç«¯ä¸ä¼ å¯¹è¯æ¡ä½¿ç¨ï¼
     */
    @GetMapping("/storage-config")
    public Result<Map<String, String>> getStorageConfig() {
        Map<String, String> config = new HashMap<>();
        config.put("storageProvider", getStorageConfig("storage.provider", "local"));
        config.put("localPath", uploadPath);
        config.put("serverPath", getStorageConfig("storage.server_path", "D:/autoreview-uploads"));
        config.put("storageEndpoint", getStorageConfig("storage.endpoint", ""));
        config.put("storageBucket", getStorageConfig("storage.bucket", ""));
        // æå¡å¨è¿æ¥éç½?        config.put("serverProtocol", getStorageConfig("storage.server_protocol", "sftp"));
        config.put("serverHost", getStorageConfig("storage.server_host", ""));
        config.put("serverPort", getStorageConfig("storage.server_port", "22"));
        config.put("serverUsername", getStorageConfig("storage.server_username", ""));
        config.put("serverPassword", getStorageConfig("storage.server_password", ""));
        return Result.success(config);
    }

    /**
     * 测试服务器连接
     */
    @PostMapping("/test-connection")
    public Result<String> testConnection(@RequestBody java.util.Map<String, Object> params) {
        String protocol = (String) params.getOrDefault("protocol", "sftp");
        String host = (String) params.get("host");
        Integer port = params.get("port") != null ? Integer.parseInt(params.get("port").toString()) : 22;
        String username = (String) params.get("username");
        String password = (String) params.get("password");
        String remotePath = (String) params.getOrDefault("remotePath", "/uploads");

        if (host == null || host.isBlank()) {
            return Result.error("服务器地址不能为空");
        }

        log.info("测试服务器连接: {}://{}:{}@{}:{}", protocol, username, password != null ? "***" : "null", host, port);

        try {
            if ("sftp".equalsIgnoreCase(protocol)) {
                testSftpConnection(host, port, username, password, remotePath);
            } else if ("ftp".equalsIgnoreCase(protocol)) {
                testFtpConnection(host, port, username, password, remotePath);
            } else if ("smb".equalsIgnoreCase(protocol)) {
                testSmbConnection(host, port, username, password, remotePath);
            } else {
                return Result.error("不支持的协议: " + protocol);
            }
            return Result.success("连接成功！服务器 " + host + ":" + port + " 可正常访问");
        } catch (Exception e) {
            log.error("服务器连接测试失败: {}://{}:{}", protocol, host, port, e);
            return Result.error("连接失败: " + e.getMessage());
        }
    }

    /**
     * 列出远程服务器文件
     */
    @PostMapping("/list-remote")
    public Result<java.util.List<java.util.Map<String, Object>>> listRemoteFiles(@RequestBody java.util.Map<String, Object> params) {
        String protocol = (String) params.getOrDefault("protocol", "sftp");
        String host = (String) params.get("host");
        Integer port = params.get("port") != null ? Integer.parseInt(params.get("port").toString()) : 22;
        String username = (String) params.get("username");
        String password = (String) params.get("password");
        String remotePath = (String) params.getOrDefault("remotePath", "/");

        if (host == null || host.isBlank()) {
            return Result.error("服务器地址不能为空");
        }

        try {
            java.util.List<java.util.Map<String, Object>> files;
            if ("sftp".equalsIgnoreCase(protocol)) {
                files = listSftpFiles(host, port, username, password, remotePath);
            } else if ("ftp".equalsIgnoreCase(protocol)) {
                files = listFtpFiles(host, port, username, password, remotePath);
            } else {
                return Result.error("不支持的协议: " + protocol);
            }
            return Result.success(files);
        } catch (Exception e) {
            log.error("列出远程文件失败: {}://{}:{}", protocol, host, port, e);
            return Result.error("获取文件列表失败: " + e.getMessage());
        }
    }

    private java.util.List<java.util.Map<String, Object>> listSftpFiles(String host, int port, String username, String password, String remotePath) throws Exception {
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        com.jcraft.jsch.Session session = null;
        com.jcraft.jsch.Channel channel = null;
        try {
            com.jcraft.jsch.JSch jsch = new com.jcraft.jsch.JSch();
            session = jsch.getSession(username, host, port);
            if (password != null && !password.isEmpty()) {
                session.setPassword(password);
            }
            session.setConfig(config);
            session.connect(10000);
            channel = session.openChannel("sftp");
            channel.connect(10000);
            com.jcraft.jsch.ChannelSftp sftp = (com.jcraft.jsch.ChannelSftp) channel;

            // 切换到目标目录
            try {
                sftp.cd(remotePath);
            } catch (Exception e) {
                throw new RuntimeException("无法访问目录: " + remotePath);
            }

            java.util.List<java.util.Map<String, Object>> files = new java.util.ArrayList<>();
            @SuppressWarnings("unchecked")
            java.util.Vector<com.jcraft.jsch.ChannelSftp.LsEntry> entries = sftp.ls(remotePath);

            for (com.jcraft.jsch.ChannelSftp.LsEntry entry : entries) {
                java.util.Map<String, Object> fileInfo = new java.util.HashMap<>();
                String name = entry.getFilename();
                // 跳过 . 和 ..
                if (".".equals(name) || "..".equals(name)) continue;

                boolean isDir = entry.getAttrs().isDir();
                fileInfo.put("name", name);
                fileInfo.put("isDir", isDir);
                fileInfo.put("size", isDir ? 0 : entry.getAttrs().getSize());
                fileInfo.put("path", remotePath.endsWith("/") ? remotePath + name : remotePath + "/" + name);
                fileInfo.put("modifiedTime", entry.getAttrs().getMtimeString());
                fileInfo.put("permissions", entry.getAttrs().getPermissionsString());
                files.add(fileInfo);
            }

            // 排序：目录在前，文件在后，各自按名称排序
            files.sort((a, b) -> {
                boolean aDir = (boolean) a.get("isDir");
                boolean bDir = (boolean) b.get("isDir");
                if (aDir != bDir) return aDir ? -1 : 1;
                return ((String) a.get("name")).compareToIgnoreCase((String) b.get("name"));
            });

            return files;
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private java.util.List<java.util.Map<String, Object>> listFtpFiles(String host, int port, String username, String password, String remotePath) throws Exception {
        org.apache.commons.net.ftp.FTPClient ftp = new org.apache.commons.net.ftp.FTPClient();
        ftp.setConnectTimeout(10000);
        ftp.connect(host, port);
        if (!ftp.login(username, password)) {
            ftp.disconnect();
            throw new RuntimeException("FTP登录失败");
        }
        try {
            org.apache.commons.net.ftp.FTPFile[] ftpFiles = ftp.listFiles(remotePath);
            java.util.List<java.util.Map<String, Object>> files = new java.util.ArrayList<>();
            for (org.apache.commons.net.ftp.FTPFile ftpFile : ftpFiles) {
                String name = ftpFile.getName();
                if (".".equals(name) || "..".equals(name)) continue;
                boolean isDir = ftpFile.isDirectory();
                java.util.Map<String, Object> fileInfo = new java.util.HashMap<>();
                fileInfo.put("name", name);
                fileInfo.put("isDir", isDir);
                fileInfo.put("size", isDir ? 0 : ftpFile.getSize());
                fileInfo.put("path", remotePath.endsWith("/") ? remotePath + name : remotePath + "/" + name);
                fileInfo.put("modifiedTime", ftpFile.getTimestamp().toString());
                files.add(fileInfo);
            }
            files.sort((a, b) -> {
                boolean aDir = (boolean) a.get("isDir");
                boolean bDir = (boolean) b.get("isDir");
                if (aDir != bDir) return aDir ? -1 : 1;
                return ((String) a.get("name")).compareToIgnoreCase((String) b.get("name"));
            });
            return files;
        } finally {
            ftp.logout();
            ftp.disconnect();
        }
    }

    private void testSftpConnection(String host, int port, String username, String password, String remotePath) throws Exception {
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        com.jcraft.jsch.Session session = null;
        com.jcraft.jsch.Channel channel = null;
        try {
            com.jcraft.jsch.JSch jsch = new com.jcraft.jsch.JSch();
            session = jsch.getSession(username, host, port);
            if (password != null && !password.isEmpty()) {
                session.setPassword(password);
            }
            session.setConfig(config);
            session.connect(10000);
            channel = session.openChannel("sftp");
            channel.connect(10000);
            com.jcraft.jsch.ChannelSftp sftp = (com.jcraft.jsch.ChannelSftp) channel;
            // 获取用户主目录，验证SFTP通道正常
            String home = sftp.getHome();
            // 尝试访问远程目录，仅检查权限，不强制创建
            if (remotePath != null && !remotePath.isEmpty()) {
                try {
                    sftp.cd(remotePath);
                } catch (Exception e) {
                    // 目录不存在或无权限，仅作为提示信息，不作为连接失败
                    throw new RuntimeException("\u8fde\u63a5\u6210\u529f\uff0c\u4f46\u8fdc\u7a0b\u76ee\u5f55 " + remotePath + " \u4e0d\u5b58\u5728\u6216\u65e0\u6743\u9650\u8bbf\u95ee\uff08\u5f53\u524d\u7528\u6237\u4e3b\u76ee\u5f55: " + home + "\uff09");
                }
            }
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private void testFtpConnection(String host, int port, String username, String password, String remotePath) throws Exception {
        org.apache.commons.net.ftp.FTPClient ftp = new org.apache.commons.net.ftp.FTPClient();
        ftp.setConnectTimeout(5000);
        ftp.connect(host, port);
        if (!ftp.login(username, password)) {
            ftp.disconnect();
            throw new RuntimeException("FTP登录失败，请检查账号密码");
        }
        ftp.logout();
        ftp.disconnect();
    }

    private void testSmbConnection(String host, int port, String username, String password, String remotePath) throws Exception {
        // SMB连接测试 - 简单的socket连通性检查
        try (java.net.Socket socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress(host, port), 5000);
        }
    }


    /**
     * File proxy - stream remote server files to browser for preview/playback
     * Supports Range header for video seeking
     */
    @GetMapping("/file-proxy")
    public void fileProxy(@RequestParam String filePath, jakarta.servlet.http.HttpServletResponse response) throws Exception {
        // Only proxy remote paths (not local /uploads/ paths)
        if (filePath == null || filePath.startsWith("/uploads/")) {
            response.sendError(404, "File not found");
            return;
        }

        String protocol = getStorageConfig("storage.server_protocol", "sftp");
        String host = getStorageConfig("storage.server_host", "");
        int port = Integer.parseInt(getStorageConfig("storage.server_port", "22"));
        String username = getStorageConfig("storage.server_username", "");
        String password = getStorageConfig("storage.server_password", "");

        // Determine content type
        String contentType = "application/octet-stream";
        String lowerPath = filePath.toLowerCase();
        if (lowerPath.endsWith(".mp4")) contentType = "video/mp4";
        else if (lowerPath.endsWith(".avi")) contentType = "video/x-msvideo";
        else if (lowerPath.endsWith(".mov")) contentType = "video/quicktime";
        else if (lowerPath.endsWith(".mkv")) contentType = "video/x-matroska";
        else if (lowerPath.endsWith(".webm")) contentType = "video/webm";
        else if (lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg")) contentType = "image/jpeg";
        else if (lowerPath.endsWith(".png")) contentType = "image/png";
        else if (lowerPath.endsWith(".gif")) contentType = "image/gif";
        else if (lowerPath.endsWith(".mp3")) contentType = "audio/mpeg";
        else if (lowerPath.endsWith(".wav")) contentType = "audio/wav";
        else if (lowerPath.endsWith(".pdf")) contentType = "application/pdf";

        // Handle Range header for video seeking
        jakarta.servlet.http.HttpServletRequest request =
                ((org.springframework.web.context.request.ServletRequestAttributes) org.springframework.web.context.request.RequestContextHolder.currentRequestAttributes()).getRequest();
        String rangeHeader = request.getHeader("Range");

        if ("sftp".equalsIgnoreCase(protocol)) {
            proxySftpFile(host, port, username, password, filePath, contentType, rangeHeader, response);
        } else if ("ftp".equalsIgnoreCase(protocol)) {
            proxyFtpFile(host, port, username, password, filePath, contentType, rangeHeader, response);
        } else {
            response.sendError(500, "Unsupported protocol: " + protocol);
        }
    }

    private void proxySftpFile(String host, int port, String username, String password,
                                 String remoteFilePath, String contentType, String rangeHeader,
                                 jakarta.servlet.http.HttpServletResponse response) throws Exception {
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        com.jcraft.jsch.Session session = null;
        com.jcraft.jsch.Channel channel = null;
        try {
            com.jcraft.jsch.JSch jsch = new com.jcraft.jsch.JSch();
            session = jsch.getSession(username, host, port);
            if (password != null && !password.isEmpty()) {
                session.setPassword(password);
            }
            session.setConfig(config);
            session.connect(10000);
            channel = session.openChannel("sftp");
            channel.connect(10000);
            com.jcraft.jsch.ChannelSftp sftp = (com.jcraft.jsch.ChannelSftp) channel;

            com.jcraft.jsch.SftpATTRS attrs;
            try {
                attrs = sftp.stat(remoteFilePath);
            } catch (Exception e) {
                response.sendError(404, "File not found on remote server");
                return;
            }

            long fileSize = attrs.getSize();
            jakarta.servlet.http.HttpServletResponse httpResponse = response;

            if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                // Range request for video seeking
                String rangeValue = rangeHeader.substring("bytes=".length());
                String[] ranges = rangeValue.split("-");
                long start = Long.parseLong(ranges[0].trim());
                long end = ranges.length > 1 && !ranges[1].trim().isEmpty()
                        ? Long.parseLong(ranges[1].trim()) : fileSize - 1;
                if (end >= fileSize) end = fileSize - 1;
                long contentLength = end - start + 1;

                httpResponse.setStatus(206);
                httpResponse.setHeader("Content-Type", contentType);
                httpResponse.setHeader("Content-Length", String.valueOf(contentLength));
                httpResponse.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileSize);
                httpResponse.setHeader("Accept-Ranges", "bytes");
                httpResponse.setHeader("Cache-Control", "no-cache");

                try (java.io.InputStream is = sftp.get(remoteFilePath);
                     java.io.OutputStream os = httpResponse.getOutputStream()) {
                    is.skip(start);
                    byte[] buffer = new byte[8192];
                    long remaining = contentLength;
                    while (remaining > 0) {
                        int toRead = (int) Math.min(buffer.length, remaining);
                        int bytesRead = is.read(buffer, 0, toRead);
                        if (bytesRead == -1) break;
                        os.write(buffer, 0, bytesRead);
                        remaining -= bytesRead;
                    }
                    os.flush();
                }
            } else {
                // Full file request
                httpResponse.setStatus(200);
                httpResponse.setHeader("Content-Type", contentType);
                httpResponse.setHeader("Content-Length", String.valueOf(fileSize));
                httpResponse.setHeader("Accept-Ranges", "bytes");
                httpResponse.setHeader("Cache-Control", "no-cache");

                try (java.io.InputStream is = sftp.get(remoteFilePath);
                     java.io.OutputStream os = httpResponse.getOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = is.read(buffer)) != -1) {
                        os.write(buffer, 0, bytesRead);
                    }
                    os.flush();
                }
            }
        } finally {
            if (channel != null) channel.disconnect();
            if (session != null) session.disconnect();
        }
    }

    private void proxyFtpFile(String host, int port, String username, String password,
                               String remoteFilePath, String contentType, String rangeHeader,
                               jakarta.servlet.http.HttpServletResponse response) throws Exception {
        org.apache.commons.net.ftp.FTPClient ftp = new org.apache.commons.net.ftp.FTPClient();
        ftp.connect(host, port);
        if (!ftp.login(username, password)) {
            ftp.disconnect();
            response.sendError(401, "FTP login failed");
            return;
        }
        ftp.enterLocalPassiveMode();
        ftp.setFileType(org.apache.commons.net.ftp.FTP.BINARY_FILE_TYPE);

        jakarta.servlet.http.HttpServletResponse httpResponse = response;
        try (java.io.InputStream is = ftp.retrieveFileStream(remoteFilePath);
             java.io.OutputStream os = httpResponse.getOutputStream()) {
            if (is == null) {
                httpResponse.sendError(404, "File not found on FTP server");
                return;
            }
            httpResponse.setStatus(200);
            httpResponse.setHeader("Content-Type", contentType);
            httpResponse.setHeader("Accept-Ranges", "bytes");
            httpResponse.setHeader("Cache-Control", "no-cache");

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                os.write(buffer, 0, bytesRead);
            }
            os.flush();
        } finally {
            ftp.completePendingCommand();
            ftp.logout();
            ftp.disconnect();
        }
    }

    /** 根据MIME类型和扩展名判断文件类型 */
    private String detectFileType(String mimeType, String ext) {
        if (mimeType == null) mimeType = "";
        ext = ext.toLowerCase();

        if (mimeType.startsWith("video/") || ext.matches("\\.(mp4|avi|mov|mkv|wmv|flv|webm)$")) {
            return "video";
        }
        if (mimeType.startsWith("image/") || ext.matches("\\.(jpg|jpeg|png|gif|bmp|webp|svg)$")) {
            return "image";
        }
        if (mimeType.startsWith("audio/") || ext.matches("\\.(mp3|wav|aac|flac|ogg|wma)$")) {
            return "audio";
        }
        return "document";
    }
}
