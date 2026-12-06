package com.mohith.jspiledger.controller;

import com.mohith.jspiledger.constants.ErrorCodes;
import com.mohith.jspiledger.dto.ErrorResponseDto;
import com.mohith.jspiledger.dto.ResponseDto;
import com.mohith.jspiledger.exception.InvalidInputException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.logging.Level;
import java.util.logging.Logger;

@RestControllerAdvice
public class GlobalControllerAdvice {

    private static final Logger logger = Logger.getLogger(GlobalControllerAdvice.class.getSimpleName());

    @ExceptionHandler(value = {MethodArgumentNotValidException.class, HandlerMethodValidationException.class, MissingServletRequestParameterException.class, HttpMessageNotReadableException.class, InvalidInputException.class})
    public ResponseEntity<ResponseDto> handleInputValidationErrors(Exception ex) {
        String message = null;
        if (ex instanceof MethodArgumentNotValidException) {
            message = ((MethodArgumentNotValidException) ex).getDetailMessageArguments()[0].toString();
        } else if (ex instanceof HandlerMethodValidationException) {
            message = ((HandlerMethodValidationException) ex).getDetailMessageArguments()[0].toString();
        } else if (ex instanceof MissingServletRequestParameterException) {
            message = ((MissingServletRequestParameterException) ex).getParameterName() + " is missing";
        } else if (ex instanceof HttpMessageNotReadableException) {
            message = ex.getLocalizedMessage();
        } else if (ex instanceof InvalidInputException) {
            message = ex.getMessage();
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).
                body(ErrorResponseDto.create(ErrorCodes.INPUT_INVALID, message));
    }


    @ExceptionHandler(value = Exception.class)
    public ResponseEntity<ResponseDto> handleFallBackException(Exception ex) {
        logger.log(Level.SEVERE, ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ErrorResponseDto.create(ErrorCodes.INTERNAL_ERROR));
    }
}
