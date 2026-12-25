
package com.taskflow.api.project;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.taskflow.api.user.UserRepository;

@RestController
@RequestMapping("/api/projects/{projectId}/members")
public class ProjectMemberController {

    private final ProjectMemberService memberService;
    private final UserRepository users;

    public ProjectMemberController(
            ProjectMemberService memberService,
            UserRepository users
    ) {
        this.memberService = memberService;
        this.users = users;
    }

    public record AddMemberRequest(Long userId) {
    }

    private Long currentUserId(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Không xác định được tài khoản đăng nhập"
                ))
                .getId();
    }

    @GetMapping
    public List<Map<String, Object>> getMembers(
            @PathVariable Long projectId,
            Authentication authentication
    ) {
        return memberService.getMembers(
                        projectId,
                        currentUserId(authentication)
                )
                .stream()
                .map(member -> Map.<String, Object>of(
                        "userId", member.getUser().getId(),
                        "fullName", member.getUser().getFullName(),
                        "email", member.getUser().getEmail(),
                        "role", member.getMemberRole().name(),
                        "joinedAt", member.getJoinedAt().toString()
                ))
                .toList();
    }

    @PostMapping
    public Map<String, Object> addMember(
            @PathVariable Long projectId,
            @RequestBody AddMemberRequest request,
            Authentication authentication
    ) {
        if (request.userId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "userId là bắt buộc"
            );
        }

        ProjectMember member = memberService.addMember(
                projectId,
                currentUserId(authentication),
                request.userId()
        );

        return Map.of(
                "success", true,
                "message", "Thêm thành viên thành công",
                "userId", member.getUser().getId(),
                "fullName", member.getUser().getFullName(),
                "email", member.getUser().getEmail(),
                "role", member.getMemberRole().name()
        );
    }

    @DeleteMapping("/{userId}")
    public Map<String, Object> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long userId,
            Authentication authentication
    ) {
        memberService.removeMember(
                projectId,
                currentUserId(authentication),
                userId
        );

        return Map.of(
                "success", true,
                "message", "Xóa thành viên thành công"
        );
    }
}
