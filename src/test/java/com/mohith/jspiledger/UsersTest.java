package com.mohith.jspiledger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.mohith.jspiledger.dto.Currency;
import com.mohith.jspiledger.model.User;
import com.mohith.jspiledger.repos.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UsersTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void createUserSavesIt() throws Exception {
        String body = createUser("""
                {"fName": "Jane Doe", "currency": "EUR"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andReturn().getResponse().getContentAsString();

        long id = ((Number) JsonPath.read(body, "$.payload")).longValue();
        assertTrue(userRepository.existsById(id));
    }

    @Test
    void createUserWithoutNameIsRejected() throws Exception {
        createUser("""
                {"currency": "USD"}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void createUserWithoutCurrencyIsRejected() throws Exception {
        createUser("""
                {"fName": "Jane Doe"}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void createUserWithUnknownCurrencyIsRejected() throws Exception {
        createUser("""
                {"fName": "Jane Doe", "currency": "XYZ"}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void getUserReturnsIt() throws Exception {
        User user = saveUser();

        mockMvc.perform(get("/user").param("id", String.valueOf(user.getUid())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.payload.currency").value("USD"));
    }

    @Test
    void getUnknownUserReturnsNotFound() throws Exception {
        mockMvc.perform(get("/user").param("id", "-1"))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value("USER_NOT_FOUND"));
    }

    private ResultActions createUser(String json) throws Exception {
        return mockMvc.perform(post("/user")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private User saveUser() {
        User user = new User();
        user.setFName("Test User");
        user.setCurrency(Currency.USD);
        user.setBalance(new BigDecimal("1000"));
        return userRepository.saveAndFlush(user);
    }

    // Out of scope
    // 1. Delete users (not implemented)
    // 2. Update user info (not implemented)
}
