package com.jeevsetu.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.jeevsetu.DemoData;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Until the sample data is ready (first start), every /api call answers 503 "starting up",
// so nobody sees an empty list. React waits and tries again. /api/ping always answers.
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                if (DemoData.ready) {
                    return true;
                }
                response.setStatus(503);
                response.setCharacterEncoding("UTF-8");   // else Tomcat writes ISO-8859-1 and a non-English letter breaks
                response.setContentType("application/problem+json");
                response.getWriter().write(GlobalExceptionHandler.problemJson(503, "JeevSetu is starting up, please try again in a few seconds."));
                return false;
            }
        }).addPathPatterns("/api/**").excludePathPatterns("/api/ping");
    }
}
