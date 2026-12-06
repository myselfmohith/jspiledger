package com.mohith.jspiledger.utils;

import com.mohith.jspiledger.dto.LedgerTransactionDTO;
import com.mohith.jspiledger.dto.LedgerTransactionType;
import com.mohith.jspiledger.dto.ReconciliationDTO;
import com.mohith.jspiledger.exception.InvalidInputException;
import com.mohith.jspiledger.model.LedgerTransaction;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class LedgerReconciliationUtil {

    private static final Logger logger = Logger.getLogger(LedgerReconciliationUtil.class.getName());

    private static final Set<String> HEADERS = Set.of("TID", "PAYER_ID", "RECEIVER_ID", "CURRENCY", "AMOUNT");

    public Map<Long, LedgerTransactionDTO> parseCsvFile(MultipartFile csvFile) {
        Map<String, Integer> headersMap = new HashMap<>();
        Map<Long, LedgerTransactionDTO> transactions = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(csvFile.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = Arrays.stream(line.strip().split(",")).map(String::trim).toArray(String[]::new);
                if (headersMap.isEmpty()) {
                    for (int i = 0; i < parts.length; i++) {
                        if (HEADERS.contains(parts[i])) {
                            headersMap.put(parts[i], i);
                        }
                    }
                    if (headersMap.size() != 4) {
                        throw new InvalidInputException("Invalid header line: " + line);
                    }
                } else {
                    Long transactionId = Long.parseLong(parts[headersMap.get("TID")]);
                    BigDecimal amount = new BigDecimal(parts[headersMap.get("AMOUNT")]);
                    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new InvalidInputException("%d transaction has invalid amount".formatted(transactionId));
                    }
                    LedgerTransactionDTO ledgerTransactionDTO = new LedgerTransactionDTO();
                    ledgerTransactionDTO.setTid(transactionId);
                    ledgerTransactionDTO.setAmount(new BigDecimal(parts[headersMap.get("AMOUNT")]));
                    ledgerTransactionDTO.setPayerID(Long.parseLong(parts[headersMap.get("PAYER_ID")]));
                    ledgerTransactionDTO.setReceiverID(Long.parseLong(parts[headersMap.get("RECEIVER_ID")]));
                    if (transactions.containsKey(transactionId)) {
                        throw new InvalidInputException("Duplicate transactions %s".formatted(transactionId));
                    } else {
                        transactions.put(transactionId, ledgerTransactionDTO);
                    }
                }
            }
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to parse csv file " + csvFile.getOriginalFilename(), e);
            return null;
        }
        return transactions;
    }

    public Map<Long, LedgerTransactionDTO> parseLedgerTransaction(List<LedgerTransaction> ledgerTransactions) {
        Map<Long, LedgerTransaction> stagedTransactions = new HashMap<>();
        Map<Long, LedgerTransactionDTO> transactions = new HashMap<>();

        for (LedgerTransaction ledgerTransaction : ledgerTransactions) {
            if (stagedTransactions.containsKey(ledgerTransaction.getTid())) {
                LedgerTransaction t1 = stagedTransactions.remove(ledgerTransaction.getTid());
                LedgerTransactionDTO ltDTO = new LedgerTransactionDTO();
                if (ledgerTransaction.getAmount().add(t1.getAmount()).compareTo(BigDecimal.ZERO) == 0) {
                    ltDTO.setTid(t1.getTid());
                    ltDTO.setAmount(ledgerTransaction.getAmount().abs());
                    ltDTO.setPayerID(t1.getType() == LedgerTransactionType.DEBIT ? t1.getUser().getUid() : ledgerTransaction.getUser().getUid());
                    ltDTO.setReceiverID(t1.getType() == LedgerTransactionType.CREDIT ? t1.getUser().getUid() : ledgerTransaction.getUser().getUid());
                    ltDTO.setTimeStamp(Instant.ofEpochMilli(t1.getTime()));
                    transactions.put(ledgerTransaction.getTid(), ltDTO);
                } else {
                    throw new IllegalStateException("Invalid amount in transactions: " + ledgerTransaction.getAmount() + " tid: " + ledgerTransaction);
                }
            } else {
                stagedTransactions.put(ledgerTransaction.getTid(), ledgerTransaction);
            }
        }

        if (!stagedTransactions.isEmpty()) {
            throw new IllegalStateException("Missing transactions and id are " + stagedTransactions.keySet());
        }
        return transactions;
    }

    /**
     * Compares the transaction DTO safe
     */
    public ReconciliationDTO computeDiff(Map<Long, LedgerTransactionDTO> ledgerTransactions, Map<Long, LedgerTransactionDTO> inputTransactions, Instant startTime, Instant endTime) {
        Map<Long, LedgerTransactionDTO> stagedInputTransactions = new HashMap<>(inputTransactions);

        ReconciliationDTO diffObj = new ReconciliationDTO();

        for (Map.Entry<Long, LedgerTransactionDTO> entry : ledgerTransactions.entrySet()) {
            Instant transactionTimeInLedger = entry.getValue().getTimeStamp();
            boolean isWithinTimeWindow = transactionTimeInLedger.compareTo(startTime) >= 0 && transactionTimeInLedger.compareTo(endTime) <= 0;

            if (stagedInputTransactions.containsKey(entry.getKey())) {
                LedgerTransactionDTO inputTransaction = stagedInputTransactions.remove(entry.getKey());
                if (inputTransaction.equals(entry.getValue())) {
                    if (!isWithinTimeWindow) {
                        diffObj.addExtrasOutOfWindow(entry.getKey(), transactionTimeInLedger);
                    }
                } else {
                    diffObj.addMisMatched(entry.getKey(), entry.getValue());
                }
            } else {
                // missed transactions
                if (isWithinTimeWindow) {
                    diffObj.addMissed(entry.getKey(), entry.getValue());
                }
            }
        }

        diffObj.addExtras(stagedInputTransactions.keySet());
        return diffObj;
    }
}
