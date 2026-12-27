package com.jeevsetu.controllers;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.config.GlobalExceptionHandler;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

// Errors that never reach a controller (a broken address like /api/cases/1;x=1 is stopped earlier, by the
// security firewall) are sent here by the server. This gives them the same problem-detail JSON
// as every other error (GlobalExceptionHandler), instead of Spring's default error page.
@RestController
@Hidden     // not an API for React, so it is not listed in Swagger
public class ApiErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        // opened directly (no error happened): there is nothing here
        HttpStatus status = code instanceof Integer number ? HttpStatus.resolve(number) : HttpStatus.NOT_FOUND;
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String text;
        if (status == HttpStatus.NOT_FOUND) {
            text = "Not found.";
        } else if (status.is4xxClientError()) {
            text = "Please check the request.";
        } else {
            text = "Something went wrong. Please try again.";
        }
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(GlobalExceptionHandler.problem(status, text));
    }
}
