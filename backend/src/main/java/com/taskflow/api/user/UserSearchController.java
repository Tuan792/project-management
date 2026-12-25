
package com.taskflow.api.user;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserSearchController {

    private final UserRepository users;

    public UserSearchController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(
            @RequestParam String keyword,
            Authentication authentication
    ) {
        if (keyword.isBlank()) {
            return List.of();
        }

        String currentEmail = authentication.getName();

        return users.searchUsers(keyword.trim())
                .stream()
                .filter(user -> !user.getEmail().equalsIgnoreCase(currentEmail))
                .limit(20)
                .map(user -> Map.<String, Object>of(
                        "id", user.getId(),
                        "fullName", user.getFullName(),
                        "email", user.getEmail()
                ))
                .toList();
    }
}
