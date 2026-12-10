package com.mongkids.domain.post.dto;

import com.mongkids.domain.post.entity.Article;

/**
 * 상세 화면 이전·다음 버튼이 가리키는 같은 분류의 이웃 글 (SCR-006, SCR-024, FR-008).
 *
 * @param loginRequired 비로그인이 볼 수 있는 최신 4개(FR-012) 밖의 글이라 로그인 안내가 필요한지. 연구소 글은 항상 false
 */
public record ArticleNeighborResponse(
	Long id,
	String title,
	boolean loginRequired
) {

	public static ArticleNeighborResponse of(Article article, boolean loginRequired) {
		return article == null ? null : new ArticleNeighborResponse(article.getId(), article.getTitle(), loginRequired);
	}
}
