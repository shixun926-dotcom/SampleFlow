package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sampleflow.common.BusinessException;
import com.sampleflow.config.WxProperties;
import com.sampleflow.entity.SysUser;
import com.sampleflow.entity.SysWxBinding;
import com.sampleflow.mapper.SysUserMapper;
import com.sampleflow.mapper.SysWxBindingMapper;
import com.sampleflow.security.JwtUtil;
import com.sampleflow.security.LoginUser;
import com.sampleflow.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信小程序登录与账号绑定服务
 *
 * <p>登录链路：小程序 wx.login 拿 code → 服务端调 code2Session 换 openid →
 * 已绑定则直接签发业务 JWT；未绑定则返回短期绑定票据，由用户输入系统账号密码完成绑定。</p>
 *
 * <p>安全约定：AppSecret 只在服务端使用且不落日志；openid 不是登录凭据，
 * 必须与系统账号密码完成绑定后才能获得业务令牌。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniAuthService {

    private final WxProperties wx;
    private final SysWxBindingMapper bindingMapper;
    private final SysUserMapper userMapper;
    private final UserDetailsServiceImpl userDetailsService;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    private HttpClient httpClient;

    /**
     * 小程序登录：用 wx.login 的 code 换取身份，返回是否已绑定。
     *
     * @return 已绑定：{bound:true, token, user}；未绑定：{bound:false, bindTicket}
     */
    public Map<String, Object> login(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(400, "缺少登录凭证 code");
        }
        if (!wx.isEnabled()) {
            throw new BusinessException(503, "小程序登录未启用");
        }
        if (!wx.isConfigured()) {
            throw new BusinessException(503, "服务端未配置小程序 AppID/AppSecret");
        }

        WxSession session = code2Session(code);
        SysWxBinding binding = bindingMapper.selectOne(new LambdaQueryWrapper<SysWxBinding>()
                .eq(SysWxBinding::getOpenid, session.openid())
                .eq(SysWxBinding::getStatus, 1));

        Map<String, Object> result = new HashMap<>();
        if (binding == null) {
            result.put("bound", false);
            result.put("bindTicket", jwtUtil.generateBindTicket(session.openid(), wx.getBindTicketTtlMs()));
            return result;
        }

        SysUser user = userMapper.selectById(binding.getUserId());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(403, "绑定的系统账号已被停用，请联系管理员");
        }

        binding.setLastLoginTime(LocalDateTime.now());
        binding.setUpdateTime(LocalDateTime.now());
        bindingMapper.updateById(binding);

        result.put("bound", true);
        result.put("token", issueToken(user));
        result.put("user", userInfo(user));
        return result;
    }

    /**
     * 绑定系统账号：校验账号密码后，把 openid 与该账号关联并签发业务令牌。
     */
    @Transactional
    public Map<String, Object> bind(String bindTicket, String username, String password) {
        if (bindTicket == null || bindTicket.isBlank()) {
            throw new BusinessException(400, "缺少绑定票据，请重新进入小程序");
        }
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BusinessException(400, "请输入系统账号与密码");
        }

        String openid = jwtUtil.parseBindTicket(bindTicket);

        LoginUser loginUser;
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
            loginUser = (LoginUser) auth.getPrincipal();
        } catch (Exception e) {
            // 统一文案，避免暴露「账号是否存在」
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (!loginUser.isEnabled()) {
            throw new BusinessException(403, "该账号已被停用");
        }

        Long userId = loginUser.getUserId();

        // 同一账号已绑定其它微信：要求先解绑，避免一号多端冒充
        SysWxBinding boundByUser = bindingMapper.selectOne(new LambdaQueryWrapper<SysWxBinding>()
                .eq(SysWxBinding::getUserId, userId)
                .eq(SysWxBinding::getStatus, 1));
        if (boundByUser != null && !openid.equals(boundByUser.getOpenid())) {
            throw new BusinessException(409, "该账号已绑定其它微信，请先在原微信中解绑");
        }

        SysWxBinding boundByOpenid = bindingMapper.selectOne(new LambdaQueryWrapper<SysWxBinding>()
                .eq(SysWxBinding::getOpenid, openid)
                .eq(SysWxBinding::getStatus, 1));
        if (boundByOpenid != null && !userId.equals(boundByOpenid.getUserId())) {
            throw new BusinessException(409, "该微信已绑定其它账号，请联系管理员处理");
        }

        if (boundByUser == null) {
            SysWxBinding record = new SysWxBinding();
            record.setOpenid(openid);
            record.setUserId(userId);
            record.setBindTime(LocalDateTime.now());
            record.setLastLoginTime(LocalDateTime.now());
            record.setStatus(1);
            record.setCreateTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());
            bindingMapper.insert(record);
        } else {
            boundByUser.setLastLoginTime(LocalDateTime.now());
            boundByUser.setUpdateTime(LocalDateTime.now());
            bindingMapper.updateById(boundByUser);
        }

        // 绑定是匿名请求，必须显式传操作人，否则审计取不到登录上下文
        auditService.log(userId, "WX_BIND", "sys_user", userId, "微信绑定小程序账号");

        SysUser user = userMapper.selectById(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("token", jwtUtil.generateToken(user.getId(), user.getUsername(),
                userDetailsService.loadRoles(user.getId())));
        result.put("user", userInfo(user));
        return result;
    }

    /**
     * 解绑当前账号（逻辑失效，保留审计痕迹）。
     */
    @Transactional
    public void unbind(Long userId) {
        SysWxBinding binding = bindingMapper.selectOne(new LambdaQueryWrapper<SysWxBinding>()
                .eq(SysWxBinding::getUserId, userId)
                .eq(SysWxBinding::getStatus, 1));
        if (binding == null) {
            throw new BusinessException(404, "当前账号未绑定微信");
        }
        binding.setStatus(0);
        binding.setUpdateTime(LocalDateTime.now());
        bindingMapper.updateById(binding);
        auditService.log(userId, "WX_UNBIND", "sys_user", userId, "微信解除小程序绑定");
    }

    /**
     * 当前登录用户在小程序侧的资料。
     */
    public Map<String, Object> profile(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        Map<String, Object> info = userInfo(user);
        SysWxBinding binding = bindingMapper.selectOne(new LambdaQueryWrapper<SysWxBinding>()
                .eq(SysWxBinding::getUserId, userId)
                .eq(SysWxBinding::getStatus, 1));
        info.put("wxBound", binding != null);
        info.put("bindTime", binding == null ? null : binding.getBindTime());
        return info;
    }

    private String issueToken(SysUser user) {
        return jwtUtil.generateToken(user.getId(), user.getUsername(),
                userDetailsService.loadRoles(user.getId()));
    }

    private Map<String, Object> userInfo(SysUser user) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("userId", user.getId());
        info.put("username", user.getUsername());
        info.put("realName", user.getRealName());
        List<String> roles = userDetailsService.loadRoles(user.getId());
        info.put("roles", roles);
        info.put("roleLabels", roleLabels(roles));
        return info;
    }

    private List<String> roleLabels(List<String> roles) {
        Map<String, String> dict = Map.of(
                "ADMIN", "系统管理员",
                "SAMPLE_ADMIN", "样品管理员",
                "TESTER", "检测人员",
                "REVIEWER", "审核人员",
                "LAB_LEADER", "实验室负责人");
        List<String> labels = new ArrayList<>();
        for (String role : roles) {
            labels.add(dict.getOrDefault(role, role));
        }
        return labels;
    }

    /**
     * 调用微信 code2Session 换取 openid。
     *
     * <p>接口文档：GET https://api.weixin.qq.com/sns/jscode2session
     * 参数 appid / secret / js_code / grant_type=authorization_code。
     * 请求 URL 含 secret，禁止打印到日志。</p>
     */
    private WxSession code2Session(String code) {
        String url = "https://api.weixin.qq.com/sns/jscode2session"
                + "?appid=" + URLEncoder.encode(wx.getAppid(), StandardCharsets.UTF_8)
                + "&secret=" + URLEncoder.encode(wx.getSecret(), StandardCharsets.UTF_8)
                + "&js_code=" + URLEncoder.encode(code, StandardCharsets.UTF_8)
                + "&grant_type=authorization_code";

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(wx.getTimeoutMs()))
                .GET()
                .build();

        String body;
        try {
            HttpResponse<String> response = client().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("code2Session HTTP 状态异常：{}", response.statusCode());
                throw new BusinessException(502, "微信登录服务暂时不可用，请稍后重试");
            }
            body = response.body();
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("code2Session 被中断");
            throw new BusinessException(502, "微信登录请求被中断，请重试");
        } catch (Exception e) {
            // 记录异常类型，不记录请求 URL（含 secret）
            log.warn("code2Session 调用失败：{}", e.getClass().getSimpleName());
            throw new BusinessException(502, "无法连接微信服务器，请检查服务端网络");
        }

        JsonNode node;
        try {
            node = objectMapper.readTree(body);
        } catch (Exception e) {
            log.warn("code2Session 返回无法解析");
            throw new BusinessException(502, "微信返回数据异常，请稍后重试");
        }

        int errcode = node.path("errcode").asInt(0);
        if (errcode != 0) {
            log.warn("code2Session 业务失败 errcode={} errmsg={}", errcode, node.path("errmsg").asText(""));
            throw new BusinessException(502, wxErrorMessage(errcode));
        }

        String openid = node.path("openid").asText("");
        if (openid.isBlank()) {
            log.warn("code2Session 未返回 openid");
            throw new BusinessException(502, "微信登录失败：未获取到用户标识");
        }
        return new WxSession(openid, node.path("session_key").asText(""), node.path("unionid").asText(""));
    }

    /**
     * 微信错误码映射（仅覆盖官方文档列出的错误码，其余原样透出，便于排查）。
     */
    private String wxErrorMessage(int errcode) {
        return switch (errcode) {
            case -1 -> "微信系统繁忙，请稍后重试";
            case 40029 -> "登录凭证已失效，请重新进入小程序";
            case 40226 -> "当前微信账号存在风险，已被限制登录";
            case 45011 -> "登录过于频繁，请稍后再试";
            default -> "微信登录失败（errcode=" + errcode + "）";
        };
    }

    private HttpClient client() {
        if (httpClient == null) {
            httpClient = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(wx.getTimeoutMs()))
                    .build();
        }
        return httpClient;
    }

    private record WxSession(String openid, String sessionKey, String unionid) {
    }
}
