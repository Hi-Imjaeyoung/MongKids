package com.mongkids.domain.review.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.review.entity.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {

	// 공개 목록은 숨김(FR-021)·삭제한 후기를 뺀다
	@EntityGraph(attributePaths = "member")
	Page<Review> findByDeletedAtIsNullAndHiddenAtIsNull(Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Optional<Review> findByIdAndDeletedAtIsNull(Long id);

	// 관리자 목록 (FR-021)은 숨긴 후기도 포함한다
	@EntityGraph(attributePaths = "member")
	@Query("""
		select r from Review r
		where r.deletedAt is null
		  and (:hiddenOnly = false or r.hiddenAt is not null)
		""")
	Page<Review> searchForAdmin(@Param("hiddenOnly") boolean hiddenOnly, Pageable pageable);

	// 관리자 대시보드 후기 수 (EMP-FR-030). 숨긴 후기는 세고 지운 후기는 뺀다
	long countByDeletedAtIsNull();

	// 관리자 대시보드 이번 주 현황 (EMP-FR-030): 기간 안에 생긴 후기의 생성 시각
	@Query("select r.createdAt from Review r where r.deletedAt is null and r.createdAt >= :from and r.createdAt < :to")
	List<LocalDateTime> findCreatedAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
