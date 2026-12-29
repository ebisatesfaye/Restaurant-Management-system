package com.restaurant.service;

import com.restaurant.dao.UserDao;
import com.restaurant.model.User;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.PasswordUtil;
import com.restaurant.util.TokenManager;
import com.restaurant.util.ValidationUtil;

import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Administrative user management operations.
 */
public class UserService {

    private final UserDao userDao;

    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    public List<User> listAll() throws SQLException {
        return listAll(null, null);
    }

    public List<User> listAll(Integer limit, Integer offset) throws SQLException {
        return userDao.findAll(limit, offset).stream()
                .map(User::withoutPassword)
                .collect(Collectors.toList());
    }

    public User createUser(String rawFullName, String rawEmail, String rawPassword, String rawRole) throws SQLException {
        String fullName = ValidationUtil.requireNonBlank(rawFullName, "Full name", 120);
        String email = ValidationUtil.validateEmail(rawEmail);
        String password = ValidationUtil.validatePassword(rawPassword);
        String role = ValidationUtil.validateRole(rawRole);

        if (userDao.findByEmail(email).isPresent()) {
            throw ApiException.badRequest("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(PasswordUtil.hashPassword(password));
        user.setRole(role);

        return userDao.create(user).withoutPassword();
    }

    public User updateUser(int id, String rawFullName, String rawRole, AuthContext actor) throws SQLException {
        User existing = userDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        String fullName = ValidationUtil.requireNonBlank(rawFullName, "Full name", 120);
        String role = ValidationUtil.validateRole(rawRole);

        if ("ADMIN".equals(existing.getRole()) && !"ADMIN".equals(role)) {
            if (existing.getId() == actor.getUserId()) {
                throw ApiException.badRequest("You cannot remove your own ADMIN role");
            }
            if (userDao.countByRole("ADMIN") <= 1) {
                throw ApiException.badRequest("Cannot demote the last remaining administrator");
            }
        }

        userDao.update(id, fullName, role);
        User updated = userDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        TokenManager.updateUserSessions(updated);
        return updated.withoutPassword();
    }

    public void deleteUser(int id, AuthContext actor) throws SQLException {
        User existing = userDao.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        if (existing.getId() == actor.getUserId()) {
            throw ApiException.badRequest("You cannot delete your own active account");
        }
        if ("ADMIN".equals(existing.getRole()) && userDao.countByRole("ADMIN") <= 1) {
            throw ApiException.badRequest("Cannot delete the last remaining administrator");
        }

        if (!userDao.deleteById(id)) {
            throw ApiException.notFound("User not found");
        }
        TokenManager.revokeUserTokens(id);
    }
}
