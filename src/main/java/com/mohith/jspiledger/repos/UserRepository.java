package com.mohith.jspiledger.repos;

import com.mohith.jspiledger.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query(value = "SELECT * FROM USERS WHERE UID = :id FOR UPDATE", nativeQuery = true)
    User findAndLockUserForUpdate(long id);
}
