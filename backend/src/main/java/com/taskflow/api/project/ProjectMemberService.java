package com.taskflow.api.project;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.taskflow.api.user.AppUser;
import com.taskflow.api.user.UserRepository;

@Service
public class ProjectMemberService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserRepository users;

    public ProjectMemberService(
            ProjectRepository projects,
            ProjectMemberRepository members,
            UserRepository users
    ) {
        this.projects = projects;
        this.members = members;
        this.users = users;
    }

    private Project getProject(Long projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy dự án"
                ));
    }

    private void requireOwner(Long projectId, Long userId) {
        Project project = getProject(projectId);

        if (!project.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ chủ dự án mới được quản lý thành viên"
            );
        }
    }

    /**
     * Lấy danh sách thành viên của dự án.
     * Chỉ người đang tham gia dự án mới được xem.
     */
    @Transactional(readOnly = true)
    public List<ProjectMember> getMembers(
            Long projectId,
            Long currentUserId
    ) {
        if (!members.existsByProjectIdAndUserId(
                projectId,
                currentUserId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn không có quyền xem thành viên của dự án này"
            );
        }

        // JOIN FETCH tải thông tin user để tránh LazyInitializationException.
        return members.findMembersWithUserByProjectId(projectId);
    }

    /**
     * Thêm thành viên vào dự án.
     * Chỉ chủ dự án mới có quyền thêm thành viên.
     */
    @Transactional
    public ProjectMember addMember(
            Long projectId,
            Long currentUserId,
            Long newUserId
    ) {
        requireOwner(projectId, currentUserId);

        AppUser newUser = users.findById(newUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy người dùng"
                ));

        if (members.existsByProjectIdAndUserId(
                projectId,
                newUserId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Người dùng đã là thành viên của dự án"
            );
        }

        Project project = getProject(projectId);

        ProjectMember member = new ProjectMember(
                project,
                newUser,
                ProjectMemberRole.MEMBER
        );

        return members.save(member);
    }

    /**
     * Xóa thành viên khỏi dự án.
     * Chỉ chủ dự án mới có quyền xóa.
     */
    @Transactional
    public void removeMember(
            Long projectId,
            Long currentUserId,
            Long memberUserId
    ) {
        requireOwner(projectId, currentUserId);

        Project project = getProject(projectId);

        if (project.getOwner().getId().equals(memberUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Không thể xóa chủ dự án khỏi danh sách thành viên"
            );
        }

        if (!members.existsByProjectIdAndUserId(
                projectId,
                memberUserId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Người dùng không phải thành viên của dự án"
            );
        }

        members.deleteByProjectIdAndUserId(
                projectId,
                memberUserId
        );
    }
}