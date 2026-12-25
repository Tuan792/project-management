
package com.taskflow.api.project;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.taskflow.api.user.AppUser;

@Service
public class ProjectCreationService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository projectMembers;

    public ProjectCreationService(
            ProjectRepository projects,
            ProjectMemberRepository projectMembers
    ) {
        this.projects = projects;
        this.projectMembers = projectMembers;
    }

    @Transactional
    public Project createProject(
            AppUser user,
            String name,
            String description,
            java.time.LocalDate startDate,
            java.time.LocalDate endDate,
            ProjectStatus status
    ) {
        // Người tạo đồng thời là chủ dự án và người quản lý.
        Project project = new Project(
                user,
                user,
                name,
                description,
                startDate,
                endDate,
                status
        );

        // Lưu dự án trước để database sinh project ID.
        Project savedProject = projects.save(project);

        // Thêm người tạo vào danh sách thành viên với vai trò OWNER.
        ProjectMember ownerMember = new ProjectMember(
                savedProject,
                user,
                ProjectMemberRole.OWNER
        );

        projectMembers.save(ownerMember);

        // Nếu một thao tác phát sinh lỗi runtime, transaction rollback.
        return savedProject;
    }
}
