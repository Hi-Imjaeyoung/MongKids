package com.mongkids.domain.post.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.post.entity.PostLike;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

	boolean existsByPostIdAndMemberId(Long postId, Long memberId);

	long deleteByPostIdAndMemberId(Long postId, Long memberId);

	// 관리자 대시보드 공감 수 (EMP-FR-030). 지운 글의 공감은 뺀다
	@Query("select count(l) from PostLike l where l.post.deletedAt is null")
	long countActive();

	// 관리자 대시보드 이번 주 현황 (EMP-FR-030): 기간 안에 생긴 공감의 생성 시각
	@Query("select l.createdAt from PostLike l where l.post.deletedAt is null and l.createdAt >= :from and l.createdAt < :to")
	List<LocalDateTime> findCreatedAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
