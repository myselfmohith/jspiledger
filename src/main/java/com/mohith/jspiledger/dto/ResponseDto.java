package com.mohith.jspiledger.dto;


import com.fasterxml.jackson.annotation.JsonValue;

public abstract class ResponseDto {

    @JsonValue
    abstract Object toResponseJson();
}
