package com.mohith.jspiledger.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@ToString
@Entity
public class Idempotency {

    @Id
    private String key;

    @Column(name = "request_hash", length = 64)
    private String hash;

    @Column(nullable = false)
    private short status = 1; // 2 -> for completed

    private String response;

    @Column(nullable = false)
    private long time = Instant.now().toEpochMilli();

    public boolean isProcessing() {
        return status == 1;
    }

    public boolean isCompleted() {
        return status == 2;
    }

    public void setCompleted(String response) {
        this.status = 2;
        this.response = response;
    }
}
