package com.taskflow.api.project;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository
        extends JpaRepository<ProjectMember, ProjectMember.ProjectMemberId> {

    List<ProjectMember> findAllByProjectId(Long projectId);

    boolean existsByProjectIdAndUserId(
            Long projectId,
            Long userId
    );

    java.util.Optional<ProjectMember> findByProjectIdAndUserId(
            Long projectId,
            Long userId
    );

    void deleteByProjectIdAndUserId(
            Long projectId,
            Long userId
    );

    @Query("""
        SELECT pm
        FROM ProjectMember pm
        JOIN FETCH pm.user
        WHERE pm.project.id = :projectId
        ORDER BY pm.joinedAt ASC
        """)
    List<ProjectMember> findMembersWithUserByProjectId(
            @Param("projectId") Long projectId
    );
}