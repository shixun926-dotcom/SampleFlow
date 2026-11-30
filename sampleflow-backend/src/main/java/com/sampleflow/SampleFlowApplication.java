package com.sampleflow;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SampleFlow 后端应用启动类
 */
@SpringBootApplication
@MapperScan("com.sampleflow.mapper")
public class SampleFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(SampleFlowApplication.class, args);
    }
}
