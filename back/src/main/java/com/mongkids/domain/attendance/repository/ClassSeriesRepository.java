package com.mongkids.domain.attendance.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.attendance.entity.ClassSeries;

public interface ClassSeriesRepository extends JpaRepository<ClassSeries, Long> {

	@EntityGraph(attributePaths = {"institution", "staff"})
	Optional<ClassSeries> findWithInstitutionById(Long id);

	@EntityGraph(attributePaths = "institution")
	List<ClassSeries> findByIdIn(Collection<Long> ids);

	// 기관 표의 진행 중 정기 수업 (EMP-SCR-006). institutionId가 null이면 모든 기관
	@EntityGraph(attributePaths = "staff")
	@Query("""
		select s from ClassSeries s
		where s.lastDate >= :today and (:institutionId is null or s.institution.id = :institutionId)
		""")
	List<ClassSeries> findOngoing(@Param("today") LocalDate today, @Param("institutionId") Long institutionId);

	// 기관 삭제 (EMP-FR-012). 수업 회차를 먼저 지운다
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from ClassSeries s where s.institution.id = :institutionId")
	void deleteByInstitutionId(@Param("institutionId") Long institutionId);
}
