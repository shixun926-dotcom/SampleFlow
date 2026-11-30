package com.sampleflow.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sampleflow.entity.SysRole;
import com.sampleflow.entity.SysUser;
import com.sampleflow.entity.SysUserRole;
import com.sampleflow.mapper.SysRoleMapper;
import com.sampleflow.mapper.SysUserMapper;
import com.sampleflow.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 数据初始化器：首次启动时创建默认账号（5 角色）
 * 默认密码均为 sampleflow123
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        initRoles();
        initUsers();
    }

    private void initRoles() {
        Map<String, String> roles = Map.of(
                "ADMIN", "系统管理员",
                "SAMPLE_ADMIN", "样品管理员",
                "TESTER", "检测人员",
                "REVIEWER", "审核人员",
                "LAB_LEADER", "实验室负责人"
        );
        for (Map.Entry<String, String> e : roles.entrySet()) {
            if (roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, e.getKey())) == 0) {
                SysRole role = new SysRole();
                role.setRoleCode(e.getKey());
                role.setRoleName(e.getValue());
                role.setStatus(1);
                role.setCreateTime(LocalDateTime.now());
                roleMapper.insert(role);
                log.info("初始化角色：{}", e.getValue());
            }
        }
    }

    private void initUsers() {
        Map<String, String[]> users = Map.of(
                "admin", new String[]{"系统管理员", "ADMIN"},
                "sample", new String[]{"样品管理员", "SAMPLE_ADMIN"},
                "tester", new String[]{"检测人员", "TESTER"},
                "reviewer", new String[]{"审核人员", "REVIEWER"},
                "leader", new String[]{"实验室负责人", "LAB_LEADER"}
        );
        for (Map.Entry<String, String[]> e : users.entrySet()) {
            String username = e.getKey();
            if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username)) == 0) {
                SysUser user = new SysUser();
                user.setUsername(username);
                user.setPassword(passwordEncoder.encode("sampleflow123"));
                user.setRealName(e.getValue()[0]);
                user.setDepartmentId(1L);
                user.setStatus(1);
                user.setCreateTime(LocalDateTime.now());
                user.setUpdateTime(LocalDateTime.now());
                userMapper.insert(user);

                // 绑定角色
                SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getRoleCode, e.getValue()[1]));
                if (role != null) {
                    SysUserRole ur = new SysUserRole();
                    ur.setUserId(user.getId());
                    ur.setRoleId(role.getId());
                    userRoleMapper.insert(ur);
                }
                log.info("初始化用户：{} / {}", username, e.getValue()[0]);
            }
        }
    }
}
