package com.ticketbooking.service;

import com.ticketbooking.model.User;
import java.util.List;
import java.util.Optional;

public interface UserService {
    List<User> getAllUsers();
    Optional<User> getUserById(Long id);
    User updateUser(Long id, User user);
    void toggleUserStatus(Long id);
}
