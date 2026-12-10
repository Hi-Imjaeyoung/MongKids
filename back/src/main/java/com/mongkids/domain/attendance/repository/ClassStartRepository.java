package com.mongkids.domain.attendance.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.attendance.entity.ClassStart;
import com.mongkids.domain.attendance.entity.ClassStartStatus;

public interface ClassStartRepository extends JpaRepository<ClassStart, Long> {

	Optional<ClassStart> findByClassSessionId(Long classSessionId);

	boolean existsByClassSessionId(Long classSessionId);

	// 기록이 있는 수업 (EMP-FR-026 묶음 수정에서 제외)
	@Query("select c.classSession.id from ClassStart c where c.classSession.id in :ids")
	List<Long> findClassSessionIdsIn(@Param("ids") Collection<Long> ids);

	List<ClassStart> findByClassSessionIdIn(Collection<Long> classSessionIds);

	// 관리자 승인 대기 목록 (EMP-FR-011)
	@EntityGraph(attributePaths = {"classSession", "classSession.institution", "classSession.staff"})
	List<ClassStart> findByStatusOrderByStartedAtAsc(ClassStartStatus status);

	// 기관 삭제 (EMP-FR-012)
	long countByClassSessionInstitutionId(Long institutionId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
		delete from ClassStart c
		where c.classSession.id in (select s.id from ClassSession s where s.institution.id = :institutionId)
		""")
	void deleteByInstitutionId(@Param("institutionId") Long institutionId);
}
