package com.mongkids.domain.post.dto;

import java.time.LocalDateTime;
import java.util.function.UnaryOperator;

import com.mongkids.domain.post.entity.Article;

/**
 * 상세 하단 썸네일에 보여 줄 같은 분류의 앞·뒤 글 (SCR-006, SCR-024, FR-008).
 *
 * @param thumbnailUrl 대표 사진(0번) 주소, 사진이 없으면 null
 * @param loginRequired 비로그인이 볼 수 있는 최신 4개(FR-012) 밖의 글이라 로그인 안내가 필요한지. 연구소 글은 항상 false
 */
public record ArticleNeighborResponse(
	Long id,
	String title,
	String thumbnailUrl,
	LocalDateTime createdAt,
	boolean loginRequired
) {

	public static ArticleNeighborResponse of(Article article, UnaryOperator<String> imageUrlResolver,
		boolean loginRequired) {
		String thumbnailUrl = article.getImages().isEmpty()
			? null
			: imageUrlResolver.apply(article.getImages().get(0).getImageKey());
		return new ArticleNeighborResponse(article.getId(), article.getTitle(), thumbnailUrl, article.getCreatedAt(),
			loginRequired);
	}
}
