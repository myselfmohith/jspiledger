package com.mohith.jspiledger.dto;

import lombok.Getter;

import java.util.Map;

@Getter
public class SuccessResponseDTO extends ResponseDto {
    private final Object payload;

    private SuccessResponseDTO(Object payload) {
        this.payload = payload;
    }

    public static SuccessResponseDTO create(Object payload) {
        return new SuccessResponseDTO(payload);
    }

    @Override
    Object toResponseJson() {
        return Map.of(
                "status", "success",
                "payload", payload
        );
    }
}
