package com.finova.banking.security.mapper;

import com.finova.banking.security.dto.UserResponse;
import com.finova.banking.security.entity.Role;
import com.finova.banking.security.entity.User;

import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {

        return new UserResponse(

                user.getId(),

                user.getCustomer() == null
                        ? null
                        : user.getCustomer().getId(),

                user.getEmail(),

                user.getRoles()
                        .stream()
                        .map(Role::getName)
                        .collect(Collectors.toUnmodifiableSet()),

                user.isEnabled(),

                user.getCreatedAt());
    }
}