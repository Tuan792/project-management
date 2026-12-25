
package com.taskflow.api.project;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    // Lấy dự án do người dùng sở hữu.
    List<Project> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Project> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerId(Long ownerId);

    // Lấy dự án mà người dùng có tham gia với vai trò OWNER hoặc MEMBER.
    List<Project> findDistinctByMembersUserIdOrderByCreatedAtDesc(
            Long userId
    );
}