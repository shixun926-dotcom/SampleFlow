package com.sampleflow.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 前端 SPA 静态资源托管（一键启动）。
 *
 * <p>让后端在 8080 端口同时服务前端构建产物，从而只需启动后端
 * （IDEA 运行 SampleFlowApplication 或 mvn spring-boot:run），
 * 浏览器直接访问 http://localhost:8080 即可使用完整应用，
 * 无需额外启动 Vite 前端服务。</p>
 *
 * <p>前端构建产物目录按以下候选顺序查找（绝对路径，不依赖进程工作目录）：</p>
 * <ol>
 *   <li>系统属性 {@code sampleflow.frontend.dist}（可显式指定）</li>
 *   <li>项目根目录 {@code ../frontend/dist}（相对后端模块目录 sampleflow-backend）</li>
 *   <li>jar 内的 {@code classpath:/static/}（{@code mvn package} 打包产物）</li>
 * </ol>
 *
 * <p>前端默认使用 Vue Router 的 hash 模式，未命中静态文件的路径统一回退
 * index.html，以便兼容 history 模式路由。</p>
 */
@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    private Path resolveExistingDist() {
        List<Path> candidates = new ArrayList<>();
        String explicit = System.getProperty("sampleflow.frontend.dist");
        if (explicit != null && !explicit.isBlank()) {
            candidates.add(Paths.get(explicit).toAbsolutePath());
        }
        candidates.add(Paths.get("../sampleflow-frontend/dist").toAbsolutePath());
        candidates.add(Paths.get("frontend/dist").toAbsolutePath());

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate.resolve("index.html"))) {
                return candidate;
            }
        }
        return null;
    }

    private String[] staticLocations() {
        Path dist = resolveExistingDist();
        if (dist != null) {
            return new String[] {
                    "file:" + dist.toAbsolutePath() + File.separator,
                    "classpath:/static/"
            };
        }
        return new String[] { "classpath:/static/" };
    }

    private Resource resolveIndexResource() {
        Path dist = resolveExistingDist();
        if (dist != null) {
            try {
                return new UrlResource(dist.resolve("index.html").toUri());
            } catch (MalformedURLException ignored) {
                // 忽略，继续尝试 classpath
            }
        }
        ClassPathResource cp = new ClassPathResource("static/index.html");
        try {
            return cp.exists() ? cp : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String[] locations = staticLocations();
        Resource index = resolveIndexResource();

        registry.addResourceHandler("/**")
                .addResourceLocations(locations)
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) {
                        Resource requested = null;
                        try {
                            requested = location.createRelative(resourcePath);
                            if (requested.exists() && requested.isReadable()) {
                                return requested;
                            }
                        } catch (IOException ignored) {
                            // 定位/读取失败按未命中处理
                        }
                        return index;
                    }
                });
    }
}
