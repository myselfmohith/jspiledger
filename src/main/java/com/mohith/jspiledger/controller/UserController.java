package com.mohith.jspiledger.controller;

import com.mohith.jspiledger.constants.ErrorCodes;
import com.mohith.jspiledger.dto.ErrorResponseDto;
import com.mohith.jspiledger.dto.ResponseDto;
import com.mohith.jspiledger.dto.SuccessResponseDTO;
import com.mohith.jspiledger.model.User;
import com.mohith.jspiledger.repos.UserRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

@RestController
@RequestMapping("/user")
public class UserController {

    private static final Logger logger = Logger.getLogger(UserController.class.getName());

    @Autowired
    private UserRepository userRepository;

    @PostMapping
    private ResponseDto createUser(@RequestBody @Valid User user) {
        try {
            userRepository.save(user);
            return SuccessResponseDTO.create(user.getUid());
        } catch (Exception e) {
            logger.log(Level.WARNING, e.getMessage(), e);
            return ErrorResponseDto.create(ErrorCodes.UNKNOWN_EXCEPTION);
        }
    }

    @GetMapping
    private ResponseDto getUser(@RequestParam long id) {
        Optional<User> user = userRepository.findById(id);
        if (user.isPresent()) {
            return SuccessResponseDTO.create(user);
        } else {
            return ErrorResponseDto.create(ErrorCodes.USER_NOT_FOUND);
        }
    }

    @GetMapping("/balance")
    private ResponseDto getBalance(@RequestParam long id) {
        // todo: use hot space.
        return null;
    }
}
