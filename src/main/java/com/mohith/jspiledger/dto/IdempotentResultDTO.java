package com.mohith.jspiledger.dto;

import com.mohith.jspiledger.model.Idempotency;

public record IdempotentResultDTO(Idempotency idempotencyObject, ResponseDto response) {
    public static IdempotentResultDTO create(Idempotency idempotencyObject, ResponseDto responseDto) {
        return new IdempotentResultDTO(idempotencyObject, responseDto);
    }
}
