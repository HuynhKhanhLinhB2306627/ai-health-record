package com.healthrecord.healthrecord.service;

import com.healthrecord.healthrecord.dto.RegistrationDto;
import com.healthrecord.healthrecord.entity.User;

public interface UserService {
    User registerUser(RegistrationDto registrationDto);
    User findByEmail(String email);
}