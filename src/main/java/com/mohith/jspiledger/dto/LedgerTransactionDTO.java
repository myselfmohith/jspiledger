package com.mohith.jspiledger.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Getter
@Setter
@ToString
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LedgerTransactionDTO {

    private Long tid = null;

    @NotNull(message = "Payer id is null")
    private Long payerID;

    @NotNull(message = "Receiver id is null")
    private Long receiverID;

    @Positive(message = "Amount should be greater than 0")
    private BigDecimal amount;

    @NotNull
    private Currency currency;

    private String transactionNote = null;

    private Instant timeStamp;

    @AssertTrue(message = "Payer and receiver cannot be the same")
    private boolean isDifferentParties() {
        return payerID != null && receiverID != null && !payerID.equals(receiverID);
    }

    public boolean equals(LedgerTransactionDTO other) {
        return Objects.equals(payerID, other.payerID) && Objects.equals(receiverID, other.receiverID) && amount.compareTo(other.amount) == 0;
    }
}
