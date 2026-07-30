package com.mindbridge.config;

import jakarta.servlet.Filter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.CharacterEncodingFilter;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 层叏灞€配置
 * 强制所有请求使用 UTF-8 编爜，伩免腑文贡鐮? */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/");
    }

    /**
     * CharacterEncodingFilter：己制墍鏈?HTTP 请眰和搷应殑编爜涓?UTF-8
     */
    @Bean
    public FilterRegistrationBean<Filter> characterEncodingFilter() {
        CharacterEncodingFilter filter = new CharacterEncodingFilter();
        filter.setEncoding("UTF-8");
        filter.setForceEncoding(true);       // 同椂作敤浜?request 鍜?response
        filter.setForceRequestEncoding(true);
        filter.setForceResponseEncoding(true);

        FilterRegistrationBean<Filter> bean = new FilterRegistrationBean<>(filter);
        bean.setOrder(Integer.MIN_VALUE);    // 鏈€高紭先骇，湪所有繃婊ゅ櫒之墠鎵褑加
        bean.addUrlPatterns("/*");            // 拦截所路径
        return bean;
    }
}
