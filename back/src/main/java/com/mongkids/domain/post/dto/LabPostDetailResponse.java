package com.mongkids.domain.post.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.mongkids.domain.post.entity.LabCategory;
import com.mongkids.domain.post.entity.LabPost;

public record LabPostDetailResponse(
	Long id,
	LabCategory category,
	String title,
	String content,
	Long authorId,
	String authorName,
	int likeCount,
	LocalDateTime createdAt,
	LocalDateTime updatedAt,
	List<ArticleNeighborResponse> newer,
	List<ArticleNeighborResponse> older
) {

	/**
	 * @param content 응답용으로 바꾼 본문 HTML (사진 src 채움)
	 * @param newer 같은 분류에서 더 최신 글(이전 글) 최대 2개, 가까운 글부터
	 * @param older 같은 분류에서 더 오래된 글(다음 글) 최대 2개, 가까운 글부터
	 */
	public static LabPostDetailResponse of(LabPost labPost, String content,
		List<ArticleNeighborResponse> newer, List<ArticleNeighborResponse> older) {
		return new LabPostDetailResponse(
			labPost.getId(),
			labPost.getCategory(),
			labPost.getTitle(),
			content,
			labPost.getMember().getId(),
			PostDetailResponse.authorName(labPost),
			labPost.getLikeCount(),
			labPost.getCreatedAt(),
			labPost.getUpdatedAt(),
			newer,
			older
		);
	}
}
