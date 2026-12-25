
package com.taskflow.api.project;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.taskflow.api.user.AppUser;
import com.taskflow.api.user.UserRepository;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectRepository projects;
    private final ProjectMemberRepository projectMembers;
    private final ProjectCreationService projectCreationService;
    private final UserRepository users;

    public ProjectController(
            ProjectRepository projects,
            ProjectMemberRepository projectMembers,
            ProjectCreationService projectCreationService,
            UserRepository users
    ) {
        this.projects = projects;
        this.projectMembers = projectMembers;
        this.projectCreationService = projectCreationService;
        this.users = users;
    }

    public record ProjectRequest(
            String name,
            String description,
            LocalDate startDate,
            LocalDate endDate,
            ProjectStatus status
    ) {
    }

    /**
     * Lấy ID của tài khoản đang đăng nhập.
     */
    private Long userId(Authentication authentication) {
        if (authentication == null
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Bạn chưa đăng nhập"
            );
        }

        return users.findByEmailIgnoreCase(authentication.getName())
                .map(AppUser::getId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Không xác định được tài khoản đăng nhập"
                ));
    }

    /**
     * Chỉ chủ dự án mới được sửa hoặc xóa dự án.
     */
    private Project owned(Long projectId, Long currentUserId) {
        return projects.findByIdAndOwnerId(projectId, currentUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy dự án hoặc bạn không có quyền quản lý"
                ));
    }

    /**
     * Kiểm tra người dùng có tham gia dự án hay không.
     */
    private Project accessible(Long projectId, Long currentUserId) {
        if (!projectMembers.existsByProjectIdAndUserId(
                projectId,
                currentUserId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy dự án hoặc bạn không có quyền truy cập"
            );
        }

        return projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy dự án"
                ));
    }

    /**
     * Chuyển entity thành dữ liệu trả về cho frontend.
     * Tránh trả trực tiếp entity AppUser và các thông tin nhạy cảm.
     */
    private Map<String, Object> dto(Project project) {
        return Map.of(
                "id", project.getId(),
                "name", project.getName(),
                "description", project.getDescription() == null
                        ? ""
                        : project.getDescription(),
                "startDate", project.getStartDate() == null
                        ? ""
                        : project.getStartDate().toString(),
                "endDate", project.getEndDate() == null
                        ? ""
                        : project.getEndDate().toString(),
                "status", project.getStatus().name(),
                "ownerId", project.getOwner().getId(),
                "managerId", project.getManager().getId(),
                "role", projectMembers
                        .findByProjectIdAndUserId(
                                project.getId(),
                                project.getOwner().getId()
                        )
                        .map(member -> member.getMemberRole().name())
                        .orElse(ProjectMemberRole.OWNER.name())
        );
    }

    /**
     * GET /api/projects
     *
     * Lấy tất cả dự án mà người dùng tham gia.
     */
    @GetMapping
    @Transactional(readOnly = true)
    public List<Map<String, Object>> all(
            Authentication authentication
    ) {
        Long currentUserId = userId(authentication);

        return projects
                .findDistinctByMembersUserIdOrderByCreatedAtDesc(
                        currentUserId
                )
                .stream()
                .map(project -> {
                    Map<String, Object> projectDto = dto(project);

                    // Trả đúng vai trò của người đang đăng nhập.
                    String currentRole = projectMembers
                            .findByProjectIdAndUserId(
                                    project.getId(),
                                    currentUserId
                            )
                            .map(member -> member.getMemberRole().name())
                            .orElse("MEMBER");

                    return Map.<String, Object>of(
                            "id", projectDto.get("id"),
                            "name", projectDto.get("name"),
                            "description", projectDto.get("description"),
                            "startDate", projectDto.get("startDate"),
                            "endDate", projectDto.get("endDate"),
                            "status", projectDto.get("status"),
                            "ownerId", projectDto.get("ownerId"),
                            "managerId", projectDto.get("managerId"),
                            "role", currentRole
                    );
                })
                .toList();
    }

    /**
     * POST /api/projects
     *
     * Tạo dự án và thêm người tạo làm OWNER trong cùng transaction.
     */
    @PostMapping
    public Map<String, Object> create(
            @RequestBody ProjectRequest request,
            Authentication authentication
    ) {
        validateRequest(request);

        AppUser user = users
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Không xác định được tài khoản đăng nhập"
                ));

        Project project = projectCreationService.createProject(
                user,
                request.name().trim(),
                request.description(),
                request.startDate(),
                request.endDate(),
                request.status()
        );

        return Map.of(
                "id", project.getId(),
                "name", project.getName(),
                "description", project.getDescription() == null
                        ? ""
                        : project.getDescription(),
                "startDate", project.getStartDate() == null
                        ? ""
                        : project.getStartDate().toString(),
                "endDate", project.getEndDate() == null
                        ? ""
                        : project.getEndDate().toString(),
                "status", project.getStatus().name(),
                "ownerId", project.getOwner().getId(),
                "managerId", project.getManager().getId(),
                "role", ProjectMemberRole.OWNER.name()
        );
    }

    /**
     * GET /api/projects/{id}
     *
     * OWNER và MEMBER đều có thể xem dự án.
     */
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> one(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Long currentUserId = userId(authentication);
        Project project = accessible(id, currentUserId);

        Map<String, Object> projectDto = dto(project);

        String currentRole = projectMembers
                .findByProjectIdAndUserId(id, currentUserId)
                .map(member -> member.getMemberRole().name())
                .orElse("MEMBER");

        return Map.of(
                "id", projectDto.get("id"),
                "name", projectDto.get("name"),
                "description", projectDto.get("description"),
                "startDate", projectDto.get("startDate"),
                "endDate", projectDto.get("endDate"),
                "status", projectDto.get("status"),
                "ownerId", projectDto.get("ownerId"),
                "managerId", projectDto.get("managerId"),
                "role", currentRole
        );
    }

    /**
     * PUT /api/projects/{id}
     *
     * Chỉ OWNER được sửa dự án.
     */
    @PutMapping("/{id}")
    public Map<String, Object> update(
            @PathVariable Long id,
            @RequestBody ProjectRequest request,
            Authentication authentication
    ) {
        validateRequest(request);

        Project project = owned(id, userId(authentication));

        project.update(
                request.name().trim(),
                request.description(),
                request.startDate(),
                request.endDate(),
                request.status()
        );

        Project savedProject = projects.save(project);

        return Map.of(
                "id", savedProject.getId(),
                "name", savedProject.getName(),
                "description", savedProject.getDescription() == null
                        ? ""
                        : savedProject.getDescription(),
                "startDate", savedProject.getStartDate() == null
                        ? ""
                        : savedProject.getStartDate().toString(),
                "endDate", savedProject.getEndDate() == null
                        ? ""
                        : savedProject.getEndDate().toString(),
                "status", savedProject.getStatus().name(),
                "ownerId", savedProject.getOwner().getId(),
                "managerId", savedProject.getManager().getId(),
                "role", ProjectMemberRole.OWNER.name()
        );
    }

    /**
     * DELETE /api/projects/{id}
     *
     * Chỉ OWNER được xóa dự án.
     * Xóa các bản ghi thành viên trước để tránh lỗi khóa ngoại.
     */
    @DeleteMapping("/{id}")
    @Transactional
    public void delete(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Project project = owned(id, userId(authentication));

        List<ProjectMember> members =
                projectMembers.findAllByProjectId(id);

        projectMembers.deleteAll(members);
        projects.delete(project);
    }

    /**
     * Kiểm tra dữ liệu đầu vào.
     */
    private void validateRequest(ProjectRequest request) {
        if (request == null
                || request.name() == null
                || request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tên dự án là bắt buộc"
            );
        }

        if (request.startDate() != null
                && request.endDate() != null
                && request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ngày kết thúc không được trước ngày bắt đầu"
            );
        }
    }
}