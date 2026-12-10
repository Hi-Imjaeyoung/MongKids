package com.mongkids.domain.post.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mongkids.domain.post.entity.Post;
import com.mongkids.domain.post.entity.PostCategory;

import jakarta.persistence.LockModeType;

public interface PostRepository extends JpaRepository<Post, Long> {

	@EntityGraph(attributePaths = "member")
	Page<Post> findByDeletedAtIsNull(Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Page<Post> findByCategoryAndDeletedAtIsNull(PostCategory category, Pageable pageable);

	@EntityGraph(attributePaths = "member")
	Optional<Post> findByIdAndDeletedAtIsNull(Long id);

	// 상세 하단 앞·뒤 글 (FR-008): 같은 분류에서 목록 최신순(작성 시각, 같으면 id)으로 가까운 글부터. 개수는 limit
	// 기준 글의 작성 시각은 DB 값으로 비교한다 (메모리의 시각은 DB보다 정밀해 자기 자신이 걸릴 수 있음)
	@Query("""
		select p from Post p
		where p.deletedAt is null and p.category = :category
		  and (p.createdAt > (select b.createdAt from Post b where b.id = :id)
		       or (p.createdAt = (select b.createdAt from Post b where b.id = :id) and p.id > :id))
		order by p.createdAt asc, p.id asc
		""")
	List<Post> findNewer(@Param("category") PostCategory category, @Param("id") Long id, Pageable limit);

	@Query("""
		select p from Post p
		where p.deletedAt is null and p.category = :category
		  and (p.createdAt < (select b.createdAt from Post b where b.id = :id)
		       or (p.createdAt = (select b.createdAt from Post b where b.id = :id) and p.id < :id))
		order by p.createdAt desc, p.id desc
		""")
	List<Post> findOlder(@Param("category") PostCategory category, @Param("id") Long id, Pageable limit);

	// 같은 분류에서 이 글보다 최신인 글 수 = 목록에서 이 글 앞에 있는 글 수 (비로그인 4개 제한 FR-012 판단용)
	@Query("""
		select count(p) from Post p
		where p.deletedAt is null and p.category = :category
		  and (p.createdAt > (select b.createdAt from Post b where b.id = :id)
		       or (p.createdAt = (select b.createdAt from Post b where b.id = :id) and p.id > :id))
		""")
	long countNewer(@Param("category") PostCategory category, @Param("id") Long id);

	// 공감·취소 때 같은 글의 공감 처리를 한 번에 하나씩 하려고 행을 잠근다 (FR-011)
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Post p where p.id = :id and p.deletedAt is null")
	Optional<Post> findForLikeById(@Param("id") Long id);

	// 댓글 수는 동시에 달린 댓글이 서로 덮어쓰지 않도록 DB에서 바로 더하고 뺀다 (FR-010)
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Post p set p.commentCount = p.commentCount + 1 where p.id = :postId")
	void increaseCommentCount(@Param("postId") Long postId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Post p set p.commentCount = p.commentCount - 1 where p.id = :postId and p.commentCount > 0")
	void decreaseCommentCount(@Param("postId") Long postId);
}
