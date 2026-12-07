package com.mongkids.domain.attendance.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.attendance.entity.ClassStartAttempt;

public interface ClassStartAttemptRepository extends JpaRepository<ClassStartAttempt, Long> {

	boolean existsByClassSessionId(Long classSessionId);

	// 기록이 있는 수업 (EMP-FR-026 묶음 수정에서 제외)
	@Query("select a.classSession.id from ClassStartAttempt a where a.classSession.id in :ids")
	List<Long> findClassSessionIdsIn(@Param("ids") Collection<Long> ids);

	// 기관 삭제 (EMP-FR-012)
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
		delete from ClassStartAttempt a
		where a.classSession.id in (select s.id from ClassSession s where s.institution.id = :institutionId)
		""")
	void deleteByInstitutionId(@Param("institutionId") Long institutionId);
}
