package com.university.sis.controller;

import com.university.sis.service.SisException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Turns business-rule failures into {"success": false, "message": "..."} responses the UI can display. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(SisException.class)
    public ResponseEntity<Map<String, Object>> handle(SisException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("success", false, "message", ex.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class, IllegalArgumentException.class})
    public ResponseEntity<Map<String, Object>> badRequest(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("success", false, "message", "Invalid request: " + ex.getMessage()));
    }
}
