package com.fashion.commerce.media.persistence;

import com.fashion.commerce.media.domain.MediaAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MediaAssignmentRepository extends JpaRepository<MediaAssignment, UUID> {

    List<MediaAssignment> findByTargetTypeAndTargetIdOrderByPositionAsc(String targetType, UUID targetId);

    List<MediaAssignment> findByMedia_Id(UUID mediaId);
}
