package com.jeevsetu.config;

import java.lang.reflect.RecordComponent;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

// Every error goes back to React as { "message": "..." }, so React can show it to the user.
// Never a stack trace.
@RestControllerAdvice
public class GlobalExceptionHandler {

    // small helper: { "message": text } with a status
    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", text);
        return ResponseEntity.status(status).body(body);
    }

    // errors we throw ourselves: new ResponseStatusException(HttpStatus.CONFLICT, "...")
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(ResponseStatusException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", e.getReason() == null ? "Something went wrong. Please try again." : e.getReason());
        return ResponseEntity.status(e.getStatusCode()).body(body);
    }

    // @Valid failed (JSON body or multipart fields): send the first field's message
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(BindException e) {
        FieldError first = firstInFormOrder(e);
        if (first == null) {
            return error(HttpStatus.BAD_REQUEST, "Please check the form.");
        }
        if (first.isBindingFailure()) {
            // e.g. latitude = "abc" could not be turned into a number
            boolean place = first.getField().equals("latitude") || first.getField().equals("longitude");
            return error(HttpStatus.BAD_REQUEST, place ? "Pick the place on the map." : "Please check the form.");
        }
        return error(HttpStatus.BAD_REQUEST, first.getDefaultMessage());
    }

    // The checks run in no fixed order, so we pick the error of the field that comes first in the form
    // (name before phone before city ...), the same field React shows first.
    private FieldError firstInFormOrder(BindException e) {
        Object form = e.getBindingResult().getTarget();
        if (form != null && form.getClass().isRecord()) {
            for (RecordComponent field : form.getClass().getRecordComponents()) {
                FieldError error = e.getBindingResult().getFieldError(field.getName());
                if (error != null) {
                    return error;
                }
            }
        }
        return e.getBindingResult().getFieldError();
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, Object>> handleMethodValidation(HandlerMethodValidationException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the form.");
    }

    // login with an email that is not verified yet
    @ExceptionHandler(NotVerifiedException.class)
    public ResponseEntity<Map<String, Object>> handleNotVerified(NotVerifiedException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", e.getMessage());
        body.put("code", "NOT_VERIFIED");
        body.put("email", e.getEmail());
        if (e.getDevCode() != null) {
            body.put("devCode", e.getDevCode());
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    // /api/cases/abc, a missing ?param or a missing multipart part
    @ExceptionHandler({ MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class, HttpMediaTypeNotSupportedException.class })
    public ResponseEntity<Map<String, Object>> handleBadRequest(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the request.");
    }

    // the body is not valid JSON
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleBadJson(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the form.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NoResourceFoundException e) {
        return error(HttpStatus.NOT_FOUND, "Not found.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMethod(HttpRequestMethodNotSupportedException e) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "This action is not allowed here.");
    }

    // photo bigger than spring.servlet.multipart.max-file-size (5 MB)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleBigFile(MaxUploadSizeExceededException e) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "Photo must be 5 MB or smaller.");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, Object>> handleMultipart(MultipartException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the request.");
    }

    // two requests at the same moment broke a unique rule (e.g. the same flag twice)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicate(DataIntegrityViolationException e) {
        return error(HttpStatus.CONFLICT, "This was already saved.");
    }

    // two people changed the same SOS at the same moment. Covers both the @Version number check
    // in RescueCase (optimistic locking) and MySQL stopping one of two saves that wait for each other (deadlock).
    // The first person wins, the second one is asked to refresh.
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Map<String, Object>> handleSameTime(ConcurrencyFailureException e) {
        return error(HttpStatus.CONFLICT, "Someone else just changed this SOS. Please refresh.");
    }

    // anything else: log it for us, plain message for the user
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleAny(Exception e) {
        System.out.println("[ERROR] " + e);
        e.printStackTrace();
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
    }
}
