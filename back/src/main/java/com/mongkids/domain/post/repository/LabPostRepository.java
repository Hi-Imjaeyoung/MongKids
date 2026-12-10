package com.mongkids.domain.post.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.post.entity.LabCategory;
import com.mongkids.domain.post.entity.LabPost;

import jakarta.persistence.LockModeType;

public interface LabPostRepository extends JpaRepository<LabPost, Long> {

	@EntityGraph(attributePaths = "member")
	Page<LabPost> findByDeletedAtIsNull(Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Page<LabPost> findByCategoryAndDeletedAtIsNull(LabCategory category, Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Page<LabPost> findByTitleContainingAndDeletedAtIsNull(String keyword, Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Page<LabPost> findByCategoryAndTitleContainingAndDeletedAtIsNull(LabCategory category, String keyword,
		Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Optional<LabPost> findByIdAndDeletedAtIsNull(Long id);

	// 상세 하단 앞·뒤 글 (FR-008): 같은 분류에서 목록 최신순(작성 시각, 같으면 id)으로 가까운 글부터. 개수는 limit
	// 기준 글의 작성 시각은 DB 값으로 비교한다 (메모리의 시각은 DB보다 정밀해 자기 자신이 걸릴 수 있음)
	@Query("""
		select p from LabPost p
		where p.deletedAt is null and p.category = :category
		  and (p.createdAt > (select b.createdAt from LabPost b where b.id = :id)
		       or (p.createdAt = (select b.createdAt from LabPost b where b.id = :id) and p.id > :id))
		order by p.createdAt asc, p.id asc
		""")
	List<LabPost> findNewer(@Param("category") LabCategory category, @Param("id") Long id, Pageable limit);

	@Query("""
		select p from LabPost p
		where p.deletedAt is null and p.category = :category
		  and (p.createdAt < (select b.createdAt from LabPost b where b.id = :id)
		       or (p.createdAt = (select b.createdAt from LabPost b where b.id = :id) and p.id < :id))
		order by p.createdAt desc, p.id desc
		""")
	List<LabPost> findOlder(@Param("category") LabCategory category, @Param("id") Long id, Pageable limit);

	// 공감·취소 때 같은 글의 공감 처리를 한 번에 하나씩 하려고 행을 잠근다 (FR-011)
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from LabPost p where p.id = :id and p.deletedAt is null")
	Optional<LabPost> findForLikeById(@Param("id") Long id);
}
