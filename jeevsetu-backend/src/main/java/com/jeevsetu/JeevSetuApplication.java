package com.jeevsetu;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// The app starts here. Run this class in STS: Run As -> Spring Boot App
@SpringBootApplication
public class JeevSetuApplication {

    public static void main(String[] args) {
        // all times in India time, also on the online server
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(JeevSetuApplication.class, args);
    }
}
