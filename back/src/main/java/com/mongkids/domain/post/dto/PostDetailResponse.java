package com.mongkids.domain.post.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.mongkids.domain.member.entity.Member;
import com.mongkids.domain.post.entity.Article;
import com.mongkids.domain.post.entity.Post;
import com.mongkids.domain.post.entity.PostCategory;

public record PostDetailResponse(
	Long id,
	PostCategory category,
	String title,
	String content,
	Long authorId,
	String authorName,
	int likeCount,
	int commentCount,
	LocalDateTime createdAt,
	LocalDateTime updatedAt,
	List<ArticleNeighborResponse> newer,
	List<ArticleNeighborResponse> older
) {

	private static final String WITHDRAWN_AUTHOR_NAME = "탈퇴 회원";

	/**
	 * @param content 응답용으로 바꾼 본문 HTML (사진 src 채움)
	 * @param newer 같은 분류에서 더 최신 글(이전 글) 최대 5개, 가까운 글부터
	 * @param older 같은 분류에서 더 오래된 글(다음 글) 최대 5개, 가까운 글부터
	 */
	public static PostDetailResponse of(Post post, String content,
		List<ArticleNeighborResponse> newer, List<ArticleNeighborResponse> older) {
		return new PostDetailResponse(
			post.getId(),
			post.getCategory(),
			post.getTitle(),
			content,
			post.getMember().getId(),
			authorName(post),
			post.getLikeCount(),
			post.getCommentCount(),
			post.getCreatedAt(),
			post.getUpdatedAt(),
			newer,
			older
		);
	}

	static String authorName(Article article) {
		return authorName(article.getMember());
	}

	static String authorName(Member member) {
		return member.isWithdrawn() ? WITHDRAWN_AUTHOR_NAME : member.getName();
	}
}
