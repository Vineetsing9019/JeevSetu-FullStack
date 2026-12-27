package com.jeevsetu.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.lang.reflect.RecordComponent;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.jeevsetu.services.PhotoService;

// Every error goes back as an RFC 9457 "problem detail" (content type application/problem+json):
//   { "title": "Conflict", "status": 409, "detail": "...", "message": "..." }
// ("type" is left out, which means "about:blank"). "message" is the same text as "detail":
// React reads "message" and shows it to the user.
// Never a stack trace.
@RestControllerAdvice
public class GlobalExceptionHandler {

    // SLF4J logger: every line gets the time, the level (INFO / WARN / ERROR), this class and the request id
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // true only on the public online demo (smaller photo limit there)
    @Value("${app.demo.show-code:false}")
    private boolean publicDemo;

    // the problem detail for a status and a text (also used by RateLimitFilter)
    public static ProblemDetail problem(HttpStatusCode status, String text) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, text);
        HttpStatus known = HttpStatus.resolve(status.value());
        problem.setTitle(known == null ? "Error" : known.getReasonPhrase());
        problem.setProperty("message", text);
        return problem;
    }

    // the same shape as plain JSON text, for places outside Spring MVC (security, filters).
    // Our messages never contain a double quote or a backslash, so no escaping is needed.
    public static String problemJson(int status, String text) {
        HttpStatus known = HttpStatus.resolve(status);
        String title = known == null ? "Error" : known.getReasonPhrase();
        return "{\"title\":\"" + title + "\",\"status\":" + status
                + ",\"detail\":\"" + text + "\",\"message\":\"" + text + "\"}";
    }

    private ResponseEntity<ProblemDetail> send(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    // small helper: a problem detail with a status and a text
    private ResponseEntity<ProblemDetail> error(HttpStatus status, String text) {
        return send(problem(status, text));
    }

    // errors we throw ourselves: new ResponseStatusException(HttpStatus.CONFLICT, "...")
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleStatus(ResponseStatusException e) {
        String text = e.getReason() == null ? "Something went wrong. Please try again." : e.getReason();
        return send(problem(e.getStatusCode(), text));
    }

    // @Valid failed (JSON body or multipart fields): send the first field's message
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ProblemDetail> handleValidation(BindException e) {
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
    public ResponseEntity<ProblemDetail> handleMethodValidation(HandlerMethodValidationException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the form.");
    }

    // login with an email that is not verified yet (React opens the "enter the code" screen)
    @ExceptionHandler(NotVerifiedException.class)
    public ResponseEntity<ProblemDetail> handleNotVerified(NotVerifiedException e) {
        ProblemDetail problem = problem(HttpStatus.FORBIDDEN, e.getMessage());
        problem.setProperty("code", "NOT_VERIFIED");
        problem.setProperty("email", e.getEmail());
        if (e.getDevCode() != null) {
            problem.setProperty("devCode", e.getDevCode());
        }
        return send(problem);
    }

    // /api/cases/abc, a missing ?param or path value (an id of "%20" = only a space) or a missing multipart part
    @ExceptionHandler({ MethodArgumentTypeMismatchException.class, ServletRequestBindingException.class,
            MissingServletRequestPartException.class, HttpMediaTypeNotSupportedException.class })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the request.");
    }

    // the body is not valid JSON
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleBadJson(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the form.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(NoResourceFoundException e) {
        return error(HttpStatus.NOT_FOUND, "Not found.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethod(HttpRequestMethodNotSupportedException e) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "This action is not allowed here.");
    }

    // the upload is bigger than spring.servlet.multipart.max-file-size / max-request-size
    // (5 MB normally, smaller on the free demo). It was refused before it was read into memory.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleBigFile(MaxUploadSizeExceededException e) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE,
                publicDemo ? PhotoService.DEMO_TOO_BIG : "The upload is too big. A photo can be up to 5 MB.");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ProblemDetail> handleMultipart(MultipartException e) {
        return error(HttpStatus.BAD_REQUEST, "Please check the request.");
    }

    // two requests at the same moment broke a unique rule (e.g. the same flag twice)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDuplicate(DataIntegrityViolationException e) {
        return error(HttpStatus.CONFLICT, "This was already saved.");
    }

    // two people changed the same SOS at the same moment. Covers both the @Version number check
    // in RescueCase (optimistic locking) and MySQL stopping one of two saves that wait for each other (deadlock).
    // The first person wins, the second one is asked to refresh.
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ProblemDetail> handleSameTime(ConcurrencyFailureException e) {
        return error(HttpStatus.CONFLICT, "Someone else just changed this SOS. Please refresh.");
    }

    // anything else: log it for us, plain message for the user
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleAny(Exception e) {
        log.error("Unexpected error", e);       // the stack trace goes to the log, never to the user
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
    }
}
