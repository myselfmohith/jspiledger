package com.mohith.jspiledger.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.*;

@Getter
@NoArgsConstructor
public class ReconciliationDTO {

    private final Map<Long, Instant> extrasOutOfWindow = new HashMap<>();

    private final Map<Long, LedgerTransactionDTO> missed = new HashMap<>();

    private final Map<Long, LedgerTransactionDTO> mismatched = new HashMap<>();

    private final Set<Long> extras = new HashSet<>();

    public void addExtrasOutOfWindow(Long id, Instant timestamp) {
        this.extrasOutOfWindow.put(id, timestamp);
    }

    public void addMissed(Long id, LedgerTransactionDTO ledgerInfo) {
        this.missed.put(id, ledgerInfo);
    }

    public void addMisMatched(Long id, LedgerTransactionDTO ledgerInfo) {
        this.mismatched.put(id, ledgerInfo);
    }

    public void addExtras(Set<Long> extras) {
        this.extras.addAll(extras);
    }

    public void stage2(ReconciliationDTO other) {
        this.extrasOutOfWindow.putAll(other.extrasOutOfWindow);
        this.missed.putAll(other.missed);
        this.mismatched.putAll(other.mismatched);

        // removes the extras which are in other
        Iterator<Long> itr = this.extras.iterator();
        while (itr.hasNext()) {
            if (!other.extras.contains(itr.next())) {
                itr.remove();
            }
        }
    }
}
