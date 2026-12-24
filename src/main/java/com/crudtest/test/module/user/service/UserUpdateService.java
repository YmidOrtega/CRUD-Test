package com.crudtest.test.module.user.service;

import com.crudtest.test.infra.errors.exceptions.ConflictException;
import com.crudtest.test.infra.errors.exceptions.UserNotFoundException;
import com.crudtest.test.module.user.dto.UsernameChangeDTO;
import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class UserUpdateService {

    private final UserRepository userRepository;

    public UserUpdateService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    private User getUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("El usuario no existe con el uuid: " + id));
    }

    @Transactional
    public User updateUsername(UsernameChangeDTO usernameChangeDTO) {
        User user = getUserOrThrow(usernameChangeDTO.id());
        if (usernameChangeDTO.username().equals(user.getProfileName())) {
            throw new ConflictException("Ese ya es tu nombre de usuario");
        }
        if (userRepository.existsByUsername(usernameChangeDTO.username())) {
            throw new ConflictException("Ese nombre de usuario ya existe");
        }
        user.setUsername(usernameChangeDTO.username());
        return userRepository.save(user);
    }
}
