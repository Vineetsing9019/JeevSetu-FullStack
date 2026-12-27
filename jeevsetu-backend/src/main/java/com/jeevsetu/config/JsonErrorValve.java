package com.jeevsetu.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ErrorReportValve;

// Tomcat itself refuses some broken addresses (for example /api/cases/%00) before Spring ever sees them,
// and answers with its own HTML page. This small "valve" writes our usual error JSON instead.
// It is switched on in TomcatConfig.
public class JsonErrorValve extends ErrorReportValve {

    @Override
    protected void report(Request request, Response response, Throwable throwable) {
        int status = response.getStatus();
        // only real errors that nobody has answered yet
        if (status < 400 || response.getContentWritten() > 0 || !response.setErrorReported()) {
            return;
        }
        String text = status < 500 ? "Please check the request." : "Something went wrong. Please try again.";
        try {
            response.setContentType("application/problem+json");
            response.setCharacterEncoding("UTF-8");
            response.getOutputStream().write(GlobalExceptionHandler.problemJson(status, text).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | IllegalStateException e) {
            // the connection is already gone: nothing more to do
        }
    }
}
