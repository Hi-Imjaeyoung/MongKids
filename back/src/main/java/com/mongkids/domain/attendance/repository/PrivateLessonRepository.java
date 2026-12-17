package com.mongkids.domain.attendance.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.mongkids.domain.attendance.entity.PrivateLesson;

public interface PrivateLessonRepository extends JpaRepository<PrivateLesson, Long> {

	// 진행 중인 1:1 수업 (EMP-FR-028), 담당 강사 함께
	@EntityGraph(attributePaths = "staff")
	List<PrivateLesson> findByEndedAtIsNull();
}
