package com.mohith.jspiledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mohith.jspiledger.dto.Currency;
import com.mohith.jspiledger.model.User;
import com.mohith.jspiledger.repos.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransactionsTest {

    private static final BigDecimal START_BALANCE = new BigDecimal("1000");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private User payer;
    private User receiver;

    @BeforeEach
    void setUp() {
        payer = createUser("Test Payer");
        receiver = createUser("Test Receiver");
    }

    @Test
    void transferMovesMoneyBetweenUsers() throws Exception {
        transfer(newKey(), payer.getUid(), receiver.getUid(), "250")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));

        assertBalance(payer, "750");
        assertBalance(receiver, "1250");
    }

    @Test
    void sameIdempotencyKeyDoesNotTransferTwice() throws Exception {
        String key = newKey();

        transfer(key, payer.getUid(), receiver.getUid(), "100").andExpect(status().isOk());
        transfer(key, payer.getUid(), receiver.getUid(), "100").andExpect(status().isOk());

        assertBalance(payer, "900");
        assertBalance(receiver, "1100");
    }

    @Test
    void insufficientFundsIsRejected() throws Exception {
        transfer(newKey(), payer.getUid(), receiver.getUid(), "5000")
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_FUNDS"));

        assertBalance(payer, "1000");
        assertBalance(receiver, "1000");
    }

    @Test
    void nonPositiveAmountIsRejected() throws Exception {
        transfer(newKey(), payer.getUid(), receiver.getUid(), "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INPUT_INVALID"));
    }

    @Test
    void unknownUserIsRejected() throws Exception {
        transfer(newKey(), payer.getUid(), -1L, "10")
                .andExpect(jsonPath("$.errorCode").value("TRANSACTION_PARTY_NOT_FOUND"));

        assertBalance(payer, "1000");
    }

    @Test
    void listIsEmptyForUserWithoutTransactions() throws Exception {
        list(payer.getUid(), 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payload", hasSize(0)));
    }

    @Test
    void listShowsTransferForBothUsers() throws Exception {
        transfer(newKey(), payer.getUid(), receiver.getUid(), "50").andExpect(status().isOk());

        list(payer.getUid(), 0).andExpect(jsonPath("$.payload", hasSize(1)));
        list(receiver.getUid(), 0).andExpect(jsonPath("$.payload", hasSize(1)));
    }

    @Test
    void listIsPaginated() throws Exception {
        for (int i = 0; i < 12; i++) {
            transfer(newKey(), payer.getUid(), receiver.getUid(), "1").andExpect(status().isOk());
        }

        list(payer.getUid(), 0).andExpect(jsonPath("$.payload", hasSize(10)));
        list(payer.getUid(), 1).andExpect(jsonPath("$.payload", hasSize(2)));
        list(payer.getUid(), 2).andExpect(jsonPath("$.payload", hasSize(0)));
    }

    private ResultActions list(long userId, int pageNum) throws Exception {
        return mockMvc.perform(get("/transaction/list")
                .param("userId", String.valueOf(userId))
                .param("pageNum", String.valueOf(pageNum)));
    }

    private ResultActions transfer(String key, long payerId, long receiverId, String amount) throws Exception {
        return mockMvc.perform(post("/transaction/transfer")
                .header("X-APP-IDEM-KEY", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "payerID": %d,
                          "receiverID": %d,
                          "amount": %s,
                          "currency": "USD",
                          "transactionNote": "test"
                        }
                        """.formatted(payerId, receiverId, amount)));
    }

    private User createUser(String name) {
        User user = new User();
        user.setFName(name);
        user.setCurrency(Currency.USD);
        user.setBalance(START_BALANCE);
        return userRepository.saveAndFlush(user);
    }

    private void assertBalance(User user, String expected) {
        BigDecimal actual = userRepository.findById(user.getUid()).orElseThrow().getBalance();
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "balance of " + user.getFName());
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }
}
