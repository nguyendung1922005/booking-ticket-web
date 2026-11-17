package com.ticketbooking.service;

import com.ticketbooking.model.User;

import java.util.List;

public interface UserService {

    User getUserByUsername(String username);

    User getUserById(Long id);

    User updateUserProfile(String username, User updatedUser);

    List<User> getAllUsers();

    void deleteUser(Long id);
}
