package com.mohith.jspiledger.model;

import com.mohith.jspiledger.dto.Currency;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@ToString
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long uid;

    @NotNull
    @Column(name = "f_name_ear", nullable = false, length = 256)
    private String fName;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Currency currency;

    @Column(precision = 20, scale = 4, nullable = false)
    private BigDecimal balance = BigDecimal.ZERO;
}
