package com.autoreview.controller;

import com.autoreview.common.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据库管理控制器 - 通用表数据CRUD
 */
@Slf4j
@RestController
@RequestMapping("/api/database")
@RequiredArgsConstructor
public class DatabaseController {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 获取所有表名
     */
    @GetMapping("/tables")
    public Result<List<Map<String, Object>>> getTables() {
        try {
            List<Map<String, Object>> tables = jdbcTemplate.queryForList(
                    "SELECT TABLE_NAME, TABLE_COMMENT, TABLE_ROWS, CREATE_TIME " +
                    "FROM information_schema.TABLES " +
                    "WHERE TABLE_SCHEMA = DATABASE() " +
                    "ORDER BY TABLE_NAME");
            return Result.success(tables);
        } catch (Exception e) {
            log.error("获取表列表失败", e);
            return Result.error("获取表列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取表结构（列信息）
     */
    @GetMapping("/table/{tableName}/columns")
    public Result<List<Map<String, Object>>> getTableColumns(@PathVariable String tableName) {
        try {
            List<Map<String, Object>> columns = jdbcTemplate.queryForList(
                    "SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_KEY, COLUMN_DEFAULT, " +
                    "EXTRA, COLUMN_COMMENT " +
                    "FROM information_schema.COLUMNS " +
                    "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? " +
                    "ORDER BY ORDINAL_POSITION", tableName);
            return Result.success(columns);
        } catch (Exception e) {
            log.error("获取表结构失败: {}", tableName, e);
            return Result.error("获取表结构失败: " + e.getMessage());
        }
    }

    /**
     * 获取表数据（分页）
     */
    @GetMapping("/table/{tableName}/data")
    public Result<Map<String, Object>> getTableData(
            @PathVariable String tableName,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String searchColumn) {

        try {
            // 安全校验：只允许查询当前数据库的表
            List<String> validTables = getValidTableNames();
            if (!validTables.contains(tableName)) {
                return Result.error("无效的表名: " + tableName);
            }

            // 计算总数
            String countSql = "SELECT COUNT(*) FROM `" + tableName + "`";
            if (search != null && !search.isEmpty() && searchColumn != null && !searchColumn.isEmpty()) {
                countSql += " WHERE `" + searchColumn + "` LIKE ?";
            }
            int total;
            if (search != null && !search.isEmpty() && searchColumn != null && !searchColumn.isEmpty()) {
                total = jdbcTemplate.queryForObject(countSql, Integer.class, "%" + search + "%");
            } else {
                total = jdbcTemplate.queryForObject(countSql, Integer.class);
            }

            // 分页查询
            int offset = (page - 1) * size;
            String dataSql = "SELECT * FROM `" + tableName + "`";
            if (search != null && !search.isEmpty() && searchColumn != null && !searchColumn.isEmpty()) {
                dataSql += " WHERE `" + searchColumn + "` LIKE ?";
            }
            dataSql += " LIMIT " + size + " OFFSET " + offset;

            List<Map<String, Object>> data;
            if (search != null && !search.isEmpty() && searchColumn != null && !searchColumn.isEmpty()) {
                data = jdbcTemplate.queryForList(dataSql, "%" + search + "%");
            } else {
                data = jdbcTemplate.queryForList(dataSql);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("total", total);
            result.put("page", page);
            result.put("size", size);
            result.put("data", data);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取表数据失败: {}", tableName, e);
            return Result.error("获取表数据失败: " + e.getMessage());
        }
    }

    /**
     * 新增记录
     */
    @PostMapping("/table/{tableName}/data")
    public Result<Void> insertRow(@PathVariable String tableName, @RequestBody Map<String, Object> data) {
        try {
            List<String> validTables = getValidTableNames();
            if (!validTables.contains(tableName)) {
                return Result.error("无效的表名: " + tableName);
            }

            // 移除自增主键和空值
            List<String> columns = new ArrayList<>();
            List<Object> values = new ArrayList<>();
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                if (entry.getValue() != null && !entry.getValue().toString().isEmpty()) {
                    columns.add("`" + entry.getKey() + "`");
                    values.add(entry.getValue());
                }
            }

            if (columns.isEmpty()) {
                return Result.error("没有有效数据需要插入");
            }

            String sql = "INSERT INTO `" + tableName + "` (" + String.join(", ", columns) + ") VALUES (" +
                    String.join(", ", columns.stream().map(c -> "?").toArray(String[]::new)) + ")";

            jdbcTemplate.update(sql, values.toArray());
            return Result.success();
        } catch (Exception e) {
            log.error("新增记录失败: {}", tableName, e);
            return Result.error("新增记录失败: " + e.getMessage());
        }
    }

    /**
     * 更新记录
     */
    @PutMapping("/table/{tableName}/data")
    public Result<Void> updateRow(@PathVariable String tableName, @RequestBody Map<String, Object> data) {
        try {
            List<String> validTables = getValidTableNames();
            if (!validTables.contains(tableName)) {
                return Result.error("无效的表名: " + tableName);
            }

            // 获取主键列
            String pkColumn = getPrimaryKeyColumn(tableName);
            if (pkColumn == null) {
                return Result.error("无法确定表的主键");
            }

            Object pkValue = data.remove(pkColumn);
            if (pkValue == null) {
                return Result.error("缺少主键值");
            }

            List<String> setClauses = new ArrayList<>();
            List<Object> values = new ArrayList<>();
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                setClauses.add("`" + entry.getKey() + "` = ?");
                values.add(entry.getValue());
            }

            if (setClauses.isEmpty()) {
                return Result.success();
            }

            values.add(pkValue);
            String sql = "UPDATE `" + tableName + "` SET " + String.join(", ", setClauses) +
                    " WHERE `" + pkColumn + "` = ?";

            jdbcTemplate.update(sql, values.toArray());
            return Result.success();
        } catch (Exception e) {
            log.error("更新记录失败: {}", tableName, e);
            return Result.error("更新记录失败: " + e.getMessage());
        }
    }

    /**
     * 删除记录
     */
    @DeleteMapping("/table/{tableName}/data")
    public Result<Void> deleteRow(@PathVariable String tableName, @RequestBody Map<String, Object> params) {
        try {
            List<String> validTables = getValidTableNames();
            if (!validTables.contains(tableName)) {
                return Result.error("无效的表名: " + tableName);
            }

            String pkColumn = getPrimaryKeyColumn(tableName);
            if (pkColumn == null) {
                return Result.error("无法确定表的主键");
            }

            Object pkValue = params.get(pkColumn);
            if (pkValue == null) {
                return Result.error("缺少主键值");
            }

            String sql = "DELETE FROM `" + tableName + "` WHERE `" + pkColumn + "` = ?";
            jdbcTemplate.update(sql, pkValue);
            return Result.success();
        } catch (Exception e) {
            log.error("删除记录失败: {}", tableName, e);
            return Result.error("删除记录失败: " + e.getMessage());
        }
    }

    /**
     * 执行自定义SQL查询（只读）
     */
    @PostMapping("/query")
    public Result<Map<String, Object>> executeQuery(@RequestBody Map<String, String> params) {
        try {
            String sql = params.get("sql");
            if (sql == null || sql.trim().isEmpty()) {
                return Result.error("SQL不能为空");
            }

            // 安全检查：只允许SELECT语句
            String trimmedSql = sql.trim().toUpperCase();
            if (!trimmedSql.startsWith("SELECT") && !trimmedSql.startsWith("SHOW") && !trimmedSql.startsWith("DESCRIBE") && !trimmedSql.startsWith("EXPLAIN")) {
                return Result.error("只允许执行SELECT/SHOW/DESCRIBE/EXPLAIN查询");
            }

            List<Map<String, Object>> data = jdbcTemplate.queryForList(sql);
            Map<String, Object> result = new HashMap<>();
            result.put("total", data.size());
            result.put("data", data);
            return Result.success(result);
        } catch (Exception e) {
            log.error("执行查询失败", e);
            return Result.error("执行查询失败: " + e.getMessage());
        }
    }

    // ========== 辅助方法 ==========

    private List<String> getValidTableNames() {
        return jdbcTemplate.queryForList(
                "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()",
                String.class);
    }

    private String getPrimaryKeyColumn(String tableName) {
        List<Map<String, Object>> pks = jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND CONSTRAINT_NAME = 'PRIMARY'",
                tableName);
        if (!pks.isEmpty()) {
            return (String) pks.get(0).get("COLUMN_NAME");
        }
        // 如果没有显式主键，尝试找第一个叫id的列
        List<Map<String, Object>> cols = jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'id'",
                tableName);
        if (!cols.isEmpty()) {
            return "id";
        }
        return null;
    }
}
