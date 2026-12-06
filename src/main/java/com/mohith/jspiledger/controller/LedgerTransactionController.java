package com.mohith.jspiledger.controller;

import com.mohith.jspiledger.constants.ErrorCodes;
import com.mohith.jspiledger.dto.ErrorResponseDto;
import com.mohith.jspiledger.dto.ResponseDto;
import com.mohith.jspiledger.dto.LedgerTransactionDTO;
import com.mohith.jspiledger.service.LedgerTransactionService;
import com.mohith.jspiledger.utils.LedgerReconciliationUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@RequestMapping("/transaction")
@RestController
public class LedgerTransactionController {

    private static final Logger logger = Logger.getLogger(LedgerTransactionController.class.getName());

    @Autowired
    LedgerTransactionService ledgerTransactionService;

    @Autowired
    LedgerReconciliationUtil ledgerReconciliationUtil;

    @PostMapping("/transfer")
    public ResponseDto transferAmount(@RequestHeader("X-APP-IDEM-KEY") @NotNull String idemPotentKey, @RequestBody @Valid LedgerTransactionDTO transactionInfo) {
        final String hash = ledgerTransactionService.hashTransferRequest(idemPotentKey, transactionInfo);
        if (hash == null) {
            return ErrorResponseDto.create(ErrorCodes.HASH_SERVICE_FAILURE);
        }
        try {
            return ledgerTransactionService.processTransaction(hash, idemPotentKey, transactionInfo);
        } catch (Exception e) {
            logger.log(Level.WARNING, e.getMessage(), e);
            return ErrorResponseDto.create(ErrorCodes.UNKNOWN_EXCEPTION);
        }
    }

    @PostMapping("/reverse")
    public ResponseDto reverseTransaction(@RequestHeader("X-APP-IDEM-KEY") @NotNull String idemPotentKey, @RequestParam @NotNull Long transactionId) {
        final String hash = ledgerTransactionService.hashReverseTransactionRequest(idemPotentKey, transactionId);
        if (hash == null) {
            return ErrorResponseDto.create(ErrorCodes.HASH_SERVICE_FAILURE);
        }
        try {
            return ledgerTransactionService.processReverseTransactionRequest(hash, idemPotentKey, transactionId);
        } catch (Exception e) {
            logger.log(Level.WARNING, e.getMessage(), e);
            return ErrorResponseDto.create(ErrorCodes.UNKNOWN_EXCEPTION);
        }
    }

    @GetMapping("/list")
    public ResponseDto listTransactions(@RequestParam @NotNull long userId, @RequestParam(defaultValue = "0") @NotNull int pageNum) {
        return ledgerTransactionService.listUserTransactions(userId, pageNum);
    }

    @PostMapping("/reconcile")
    public ResponseDto reconcileTransactions(@RequestPart @NotNull MultipartFile csvFile, @RequestParam @NotNull Instant startTime, @RequestParam @NotNull Instant endTime) {
        Map<Long, LedgerTransactionDTO> transactions = ledgerReconciliationUtil.parseCsvFile(csvFile);
        if (transactions == null || transactions.isEmpty()) {
            return ErrorResponseDto.create(ErrorCodes.INVALID_CSV_FORMAT, "CSV file is either does not have valid header or in-compactable values");
        }
        return ledgerTransactionService.reconcileTransactions(startTime, endTime, transactions);
    }
}
