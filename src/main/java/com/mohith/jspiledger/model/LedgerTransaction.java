package com.mohith.jspiledger.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mohith.jspiledger.dto.LedgerTransactionType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "transactions")
public class LedgerTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(nullable = false)
    private long tid;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uid", nullable = false)
    private User user;

    @Column(nullable = false)
    private LedgerTransactionType type;

    @Column(nullable = false, precision = 20, scale = 4)
    private BigDecimal amount;

    @Column(name = "description_ear")
    private String description;

    @Column(name = "parent_id")
    private Long parentTID;

    @Column(nullable = false)
    private long time = Instant.now().toEpochMilli();
}
