package com.autoreview;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.autoreview.mapper")
public class AutoReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutoReviewApplication.class, args);
    }
}
