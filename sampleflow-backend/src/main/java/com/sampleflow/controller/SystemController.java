package com.sampleflow.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.*;
import com.sampleflow.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统管理接口（用户/角色/部门/日志/基础数据）
 */
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysDepartmentMapper departmentMapper;
    private final OperationLogMapper logMapper;
    private final SampleCategoryMapper categoryMapper;
    private final SampleLocationMapper locationMapper;
    private final TestItemMapper itemMapper;
    private final PasswordEncoder passwordEncoder;

    // ---------- 用户 ----------

    /**
     * 用户选项列表（登录即可访问，供任务分配、交接等下拉选择）
     * 返回脱敏信息：id、姓名、用户名、角色，不含密码
     */
    @GetMapping("/user/options")
    public ApiResult<List<Map<String, Object>>> userOptions() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1).orderByAsc(SysUser::getId));
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (SysUser u : users) {
            Map<String, Object> m = new java.util.HashMap<>();
            m.put("id", u.getId());
            m.put("realName", u.getRealName());
            m.put("username", u.getUsername());
            // 附加角色编码，便于前端按角色筛选
            List<Long> roleIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getUserId, u.getId()))
                    .stream().map(SysUserRole::getRoleId).toList();
            List<String> roleCodes = roleIds.isEmpty() ? List.of()
                    : roleMapper.selectBatchIds(roleIds).stream().map(SysRole::getRoleCode).toList();
            m.put("roles", roleCodes);
            result.add(m);
        }
        return ApiResult.ok(result);
    }

    @GetMapping("/user/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<Page<SysUser>> userPage(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResult.ok(userMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<SysUser>().orderByDesc(SysUser::getCreateTime)));
    }

    @PostMapping("/user")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<SysUser> createUser(@RequestBody SysUser user) {
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, user.getUsername())) > 0) {
            throw new BusinessException("用户名已存在");
        }
        user.setId(null);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
        return ApiResult.ok(user);
    }

    @PutMapping("/user")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<Void> updateUser(@RequestBody SysUser user) {
        if (user.getPassword() != null && !user.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            user.setPassword(null);
        }
        userMapper.updateById(user);
        return ApiResult.ok();
    }

    // ---------- 角色 ----------

    @GetMapping("/role/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<List<SysRole>> roleList() {
        return ApiResult.ok(roleMapper.selectList(null));
    }

    @PostMapping("/user/{userId}/role/{roleId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<Void> assignRole(@PathVariable Long userId, @PathVariable Long roleId) {
        SysUserRole ur = new SysUserRole();
        ur.setUserId(userId);
        ur.setRoleId(roleId);
        userRoleMapper.insert(ur);
        return ApiResult.ok();
    }

    // ---------- 部门 ----------

    @GetMapping("/department/list")
    public ApiResult<List<SysDepartment>> departmentList() {
        return ApiResult.ok(departmentMapper.selectList(null));
    }

    @PostMapping("/department")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<SysDepartment> createDepartment(@RequestBody SysDepartment dept) {
        dept.setId(null);
        dept.setStatus(1);
        dept.setCreateTime(LocalDateTime.now());
        departmentMapper.insert(dept);
        return ApiResult.ok(dept);
    }

    // ---------- 操作日志 ----------

    @GetMapping("/log/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<Page<OperationLog>> logPage(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResult.ok(logMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<OperationLog>().orderByDesc(OperationLog::getOperationTime)));
    }

    // ---------- 样品分类 ----------

    @GetMapping("/category/list")
    public ApiResult<List<SampleCategory>> categoryList() {
        return ApiResult.ok(categoryMapper.selectList(new LambdaQueryWrapper<SampleCategory>()
                .eq(SampleCategory::getStatus, 1)));
    }

    @PostMapping("/category")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<SampleCategory> createCategory(@RequestBody SampleCategory category) {
        category.setId(null);
        category.setStatus(1);
        category.setCreateTime(LocalDateTime.now());
        categoryMapper.insert(category);
        return ApiResult.ok(category);
    }

    // ---------- 存放位置 ----------

    @GetMapping("/location/list")
    public ApiResult<List<SampleLocation>> locationList() {
        return ApiResult.ok(locationMapper.selectList(new LambdaQueryWrapper<SampleLocation>()
                .eq(SampleLocation::getStatus, 1)));
    }

    @PostMapping("/location")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<SampleLocation> createLocation(@RequestBody SampleLocation location) {
        location.setId(null);
        location.setStatus(1);
        location.setCreateTime(LocalDateTime.now());
        locationMapper.insert(location);
        return ApiResult.ok(location);
    }

    // ---------- 检测项目 ----------

    @GetMapping("/item/list")
    public ApiResult<List<TestItem>> itemList() {
        return ApiResult.ok(itemMapper.selectList(new LambdaQueryWrapper<TestItem>()
                .eq(TestItem::getStatus, 1)));
    }

    @PostMapping("/item")
    @PreAuthorize("hasAnyRole('ADMIN','LAB_LEADER')")
    public ApiResult<TestItem> createItem(@RequestBody TestItem item) {
        item.setId(null);
        item.setStatus(1);
        item.setCreateTime(LocalDateTime.now());
        itemMapper.insert(item);
        return ApiResult.ok(item);
    }
}
