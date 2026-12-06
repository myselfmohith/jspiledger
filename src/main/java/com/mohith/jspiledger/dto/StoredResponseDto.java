package com.mohith.jspiledger.dto;

import lombok.Builder;

@Builder
public class StoredResponseDto extends ResponseDto {

    private final Object payload;

    private StoredResponseDto(Object payload) {
        this.payload = payload;
    }

    public static StoredResponseDto of(Object payload) {
        return new StoredResponseDto(payload);
    }

    @Override
    Object toResponseJson() {
        return payload;
    }
}
