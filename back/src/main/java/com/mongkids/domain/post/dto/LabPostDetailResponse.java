package com.mongkids.domain.post.dto;

import java.time.LocalDateTime;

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
	ArticleNeighborResponse newer,
	ArticleNeighborResponse older
) {

	/**
	 * @param content 응답용으로 바꾼 본문 HTML (사진 src 채움)
	 * @param newer 같은 분류에서 바로 더 최신 글(이전 글), 없으면 null
	 * @param older 같은 분류에서 바로 더 오래된 글(다음 글), 없으면 null
	 */
	public static LabPostDetailResponse of(LabPost labPost, String content, ArticleNeighborResponse newer,
		ArticleNeighborResponse older) {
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
