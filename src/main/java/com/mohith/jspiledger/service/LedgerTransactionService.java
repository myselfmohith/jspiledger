package com.mohith.jspiledger.service;

import com.mohith.jspiledger.constants.ErrorCodes;
import com.mohith.jspiledger.dto.*;
import com.mohith.jspiledger.model.Idempotency;
import com.mohith.jspiledger.model.LedgerTransaction;
import com.mohith.jspiledger.model.User;
import com.mohith.jspiledger.repos.IdempotencyRepository;
import com.mohith.jspiledger.repos.LedgerTransactionRepository;
import com.mohith.jspiledger.repos.UserRepository;
import com.mohith.jspiledger.utils.CheckSumUtil;
import com.mohith.jspiledger.utils.LedgerReconciliationUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class LedgerTransactionService {

    @Value("${app.transactions.page.size}")
    private int PAGE_SIZE;

    private final IdempotencyRepository idempotencyRepository;
    private final UserRepository userRepository;
    private final LedgerTransactionRepository ledgerTransactionRepository;
    private final ObjectMapper objectMapper;
    private final CheckSumUtil checkSumUtil;
    private final JdbcTemplate jdbcTemplate;
    private final LedgerReconciliationUtil ledgerReconciliationUtil;


    public LedgerTransactionService(IdempotencyRepository idempotencyRepository,
                                    UserRepository userRepository,
                                    LedgerTransactionRepository ledgerTransactionRepository, ObjectMapper objectMapper, CheckSumUtil checkSumUtil, JdbcTemplate jdbcTemplate, LedgerReconciliationUtil ledgerReconciliationUtil) {
        this.idempotencyRepository = idempotencyRepository;
        this.userRepository = userRepository;
        this.ledgerTransactionRepository = ledgerTransactionRepository;
        this.objectMapper = objectMapper;
        this.checkSumUtil = checkSumUtil;
        this.jdbcTemplate = jdbcTemplate;
        this.ledgerReconciliationUtil = ledgerReconciliationUtil;
    }

    public String hashTransferRequest(String idempotencyKey, LedgerTransactionDTO ledgerTransactionDTO) {
        return checkSumUtil.hash(
                idempotencyKey + "|"
                        + ledgerTransactionDTO.getPayerID() + "|"
                        + ledgerTransactionDTO.getReceiverID() + "|"
                        + ledgerTransactionDTO.getAmount() + "|"
                        + ledgerTransactionDTO.getCurrency() + "|"
                        + ledgerTransactionDTO.getTransactionNote()
        );
    }

    public String hashReverseTransactionRequest(String idempotencyKey, Long transactionId) {
        return checkSumUtil.hash(idempotencyKey + "|" + transactionId);
    }

    @Transactional
    public ResponseDto processTransaction(String requestHash, String idempotencyKey, LedgerTransactionDTO transactionInfo) {
        IdempotentResultDTO idempotencyResult = idempotentCheck(idempotencyKey, requestHash);
        if (idempotencyResult.response() != null) {
            return idempotencyResult.response();
        }

        Idempotency idempotencyObject = idempotencyResult.idempotencyObject();
        ResponseDto response = executeTransaction(transactionInfo);
        idempotencyObject.setCompleted(objectMapper.writeValueAsString(response));
        idempotencyRepository.save(idempotencyObject);
        return response;
    }

    @Transactional
    public ResponseDto processReverseTransactionRequest(String requestHash, String idempotencyKey, long transactionId) {
        IdempotentResultDTO idempotencyResult = idempotentCheck(idempotencyKey, requestHash);
        if (idempotencyResult.response() != null) {
            return idempotencyResult.response();
        }

        Idempotency idempotencyObject = idempotencyResult.idempotencyObject();
        ResponseDto response = executeReverseTransactionRequest(transactionId);
        idempotencyObject.setCompleted(objectMapper.writeValueAsString(response));
        idempotencyRepository.save(idempotencyObject);
        return response;
    }

    @Transactional
    public ResponseDto listUserTransactions(long userId, int pageNum) {
        // intensionally used page offset to avoid Spring Page'ing
        return SuccessResponseDTO.create(ledgerTransactionRepository.findByUserId(userId, PAGE_SIZE, pageNum * PAGE_SIZE));
    }


    @Transactional(propagation = Propagation.NOT_SUPPORTED, readOnly = true)
    public ResponseDto reconcileTransactions(Instant startTime, Instant endTime, Map<Long, LedgerTransactionDTO> incomingTransactions) {

        // should propagate 500 status code till user
        Map<Long, LedgerTransactionDTO> ledgerTransactions = ledgerReconciliationUtil.parseLedgerTransaction(ledgerTransactionRepository.findByTimeRange(startTime.minus(1, ChronoUnit.MINUTES).toEpochMilli(), endTime.plus(1, ChronoUnit.MINUTES).toEpochMilli()));

        // stage 1
        ReconciliationDTO reconciliationResult = ledgerReconciliationUtil.computeDiff(ledgerTransactions, incomingTransactions, startTime, endTime);

        // stage 2
        if (!reconciliationResult.getExtras().isEmpty()) {
            Map<Long, LedgerTransactionDTO> missedLedgerTransactions = ledgerReconciliationUtil.parseLedgerTransaction(ledgerTransactionRepository.findBytidIn(reconciliationResult.getExtras()));
            reconciliationResult.stage2(ledgerReconciliationUtil.computeDiff(missedLedgerTransactions, incomingTransactions, Instant.MIN, Instant.MIN));
        }
        return success(reconciliationResult);
    }

    private ResponseDto executeReverseTransactionRequest(long transactionId) {
        if (!ledgerTransactionRepository.findByParentId(transactionId).isEmpty()) {
            return error(ErrorCodes.DOUBLE_REVERSAL_NOT_SUPPORTED, "given transaction is already reversed");
        }

        List<LedgerTransaction> transactions = ledgerTransactionRepository.findBytid(transactionId);
        if (transactions.isEmpty()) {
            return error(ErrorCodes.TRANSACTION_NOT_FOUND, "given transaction id not found");
        }
        if (transactions.size() != 2) {
            return error(ErrorCodes.TRANSACTION_INCONSISTENCY, "URGENT: given transaction is not consistent in records");
        }

        LedgerTransactionDTO transactionInfo = new LedgerTransactionDTO();
        String constructionError;
        if (transactions.get(0).getType() == LedgerTransactionType.CREDIT && transactions.get(1).getType() == LedgerTransactionType.DEBIT) {
            constructionError = constructTransactionRequest(transactionInfo, transactions.get(0), transactions.get(1));
        } else if (transactions.get(0).getType() == LedgerTransactionType.DEBIT && transactions.get(1).getType() == LedgerTransactionType.CREDIT) {
            constructionError = constructTransactionRequest(transactionInfo, transactions.get(1), transactions.get(0));
        } else {
            constructionError = "URGENT: given transaction is not consistent in records";
        }
        if (constructionError != null) {
            return error(ErrorCodes.TRANSACTION_INCONSISTENCY, constructionError);
        }
        ResponseDto responseDto = executeTransaction(transactionInfo);
        if (responseDto instanceof SuccessResponseDTO) {
            long currentTransactionId = ((LedgerTransactionDTO) ((SuccessResponseDTO) responseDto).getPayload()).getTid();
            ledgerTransactionRepository.updateReveredSuccessId(currentTransactionId, transactionId);
        }
        return responseDto;
    }

    private String constructTransactionRequest(LedgerTransactionDTO ledgerTransactionDTO, LedgerTransaction creditedTransaction, LedgerTransaction debitedTransaction) {
        BigDecimal creditedAmount = creditedTransaction.getAmount(), debitedAmount = debitedTransaction.getAmount();
        if (debitedAmount.add(creditedAmount).compareTo(BigDecimal.ZERO) != 0) {
            return "Urgent: Transaction does not add up";
        }

        ledgerTransactionDTO.setPayerID(creditedTransaction.getUser().getUid());
        ledgerTransactionDTO.setReceiverID(debitedTransaction.getUser().getUid());
        ledgerTransactionDTO.setAmount(creditedTransaction.getAmount());
        ledgerTransactionDTO.setCurrency(creditedTransaction.getUser().getCurrency());
        ledgerTransactionDTO.setTransactionNote("REVERSAL" + (creditedTransaction.getDescription() != null ? String.format(": %s", creditedTransaction.getDescription()) : ""));
        return null;
    }

    private IdempotentResultDTO idempotentCheck(String key, String hash) {
        Idempotency idempotencyObject = new Idempotency();
        idempotencyObject.setKey(key);
        idempotencyObject.setHash(hash);

        final boolean inserted = idempotencyRepository.insertIfAbsent(idempotencyObject) == 1;
        if (!inserted) {
            idempotencyObject = idempotencyRepository.findById(idempotencyObject.getKey()).orElseThrow();
            if (!idempotencyObject.getHash().equals(hash)) {
                return IdempotentResultDTO.create(idempotencyObject, error(ErrorCodes.MIS_MATCH_CHECKSUM_FOR_IDEMPOTENCY, "Idempotency key reused with different request"));
            }
            if (idempotencyObject.isCompleted()) {
                return IdempotentResultDTO.create(idempotencyObject, StoredResponseDto.builder().payload(objectMapper.readTree(idempotencyObject.getResponse())).build());
            }
            return IdempotentResultDTO.create(idempotencyObject, success("transaction in progress"));
        }
        return IdempotentResultDTO.create(idempotencyObject, null);
    }

    private ResponseDto executeTransaction(LedgerTransactionDTO transactionInfo) {
        final User[] payerAndReceiver = findAndLockPayerAndReceiver(transactionInfo.getPayerID(), transactionInfo.getReceiverID());
        final User payer = payerAndReceiver[0], receiver = payerAndReceiver[1];

        if (payer == null) {
            return error(ErrorCodes.TRANSACTION_PARTY_NOT_FOUND, "User not found: payer");
        }
        if (receiver == null) {
            return error(ErrorCodes.TRANSACTION_PARTY_NOT_FOUND, "User not found: receiver");
        }
        if (!transactionInfo.getCurrency().equals(payer.getCurrency())) {
            return error(ErrorCodes.CURRENCY_NOT_SUPPORTED, "Currency not supported for payer");
        }
        if (!transactionInfo.getCurrency().equals(receiver.getCurrency())) {
            return error(ErrorCodes.CURRENCY_NOT_SUPPORTED, "Currency not supported for receiver");
        }
        if (transactionInfo.getAmount().compareTo(payer.getBalance()) > 0) {
            return error(ErrorCodes.INSUFFICIENT_FUNDS, "Insufficient funds for user");
        }

        final Instant transactionTime = Instant.now();
        final long currentLedgerTransactionId = getNewTransactionID();
        final LedgerTransaction payerTransaction = new LedgerTransaction();
        payerTransaction.setTid(currentLedgerTransactionId);
        payerTransaction.setUser(payer);
        payerTransaction.setAmount(transactionInfo.getAmount().negate());
        payerTransaction.setType(LedgerTransactionType.DEBIT);
        payerTransaction.setDescription(transactionInfo.getTransactionNote());
        payerTransaction.setTime(transactionTime.toEpochMilli());

        final LedgerTransaction receiverTransaction = new LedgerTransaction();
        receiverTransaction.setTid(currentLedgerTransactionId);
        receiverTransaction.setUser(receiver);
        receiverTransaction.setAmount(transactionInfo.getAmount());
        receiverTransaction.setType(LedgerTransactionType.CREDIT);
        receiverTransaction.setDescription(transactionInfo.getTransactionNote());
        receiverTransaction.setTime(transactionTime.toEpochMilli());

        // we shall explicit set transaction time same
        ledgerTransactionRepository.save(payerTransaction);
        ledgerTransactionRepository.save(receiverTransaction);

        // no need explicit save
        payer.setBalance(payer.getBalance().subtract(transactionInfo.getAmount()));
        receiver.setBalance(receiver.getBalance().add(transactionInfo.getAmount()));

        // todo: publish data change payer, receiver, payerTransaction, receiverTransaction

        transactionInfo.setTid(currentLedgerTransactionId);
        transactionInfo.setTimeStamp(transactionTime);
        return success(transactionInfo);
    }

    private long getNewTransactionID() {
        return jdbcTemplate.queryForObject("select nextval('TRANSACTION_TID_SEQUENCE')", Long.class);
    }

    private User[] findAndLockPayerAndReceiver(long payerId, long receiverId) {
        User payer, receiver;
        if (payerId > receiverId) {
            payer = userRepository.findAndLockUserForUpdate(payerId);
            receiver = userRepository.findAndLockUserForUpdate(receiverId);
        } else {
            receiver = userRepository.findAndLockUserForUpdate(receiverId);
            payer = userRepository.findAndLockUserForUpdate(payerId);
        }
        return new User[]{payer, receiver};
    }

    private static ErrorResponseDto error(ErrorCodes code, String message) {
        return ErrorResponseDto.create(code, message);
    }

    private static SuccessResponseDTO success(Object payload) {
        return SuccessResponseDTO.create(payload);
    }
}
