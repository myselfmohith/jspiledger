package com.mohith.jspiledger.dto;

import com.mohith.jspiledger.constants.ErrorCodes;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
public class ErrorResponseDto extends ResponseDto {

    private final ErrorCodes code;

    private final String message;

    private ErrorResponseDto(ErrorCodes code, String message) {
        this.code = code;
        this.message = message;
    }

    public static ErrorResponseDto create(ErrorCodes code) {
        return new ErrorResponseDto(code, null);
    }

    public static ErrorResponseDto create(ErrorCodes code, String message) {
        return new ErrorResponseDto(code, message);
    }

    @Override
    Object toResponseJson() {
        Map<String, Object> map = new HashMap<>();
        map.put("status", "error");
        map.put("errorCode", code.name());
        if (message != null) {
            map.put("message", message);
        }
        return map;
    }
}
