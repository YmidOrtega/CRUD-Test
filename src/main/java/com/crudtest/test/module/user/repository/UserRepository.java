package com.crudtest.test.module.user.repository;

import com.crudtest.test.module.user.model.Status;
import com.crudtest.test.module.user.model.User;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository <User, Long> {
    
    boolean existsByUsername(@NotBlank String username);

    Page<User> findByActiveTrueAndStatus(Status status, Pageable pagination);

    Optional<User> findByEmail(String email);

    Optional<User> findByUuid(String uuid);

}
