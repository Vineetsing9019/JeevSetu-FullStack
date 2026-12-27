package com.jeevsetu;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

// The app starts here. Run this class in STS: Run As -> Spring Boot App
// @EnableScheduling turns on the @Scheduled jobs (CaseTimeoutJob, the nightly demo reset in DemoData)
@SpringBootApplication
@EnableScheduling
@EnableCaching      // turns on @Cacheable / @CacheEvict (DirectoryCache: clinics and helplines)
public class JeevSetuApplication {

    public static void main(String[] args) {
        // all times in India time, also on the online server
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(JeevSetuApplication.class, args);
    }
}
