package com.mongkids.domain.post;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.member.dto.LoginMemberResponse;
import com.mongkids.domain.member.dto.SocialLoginRequest;
import com.mongkids.domain.member.entity.Provider;
import com.mongkids.domain.member.repository.MemberRepository;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.security.JwtProvider;
import com.mongkids.global.security.TokenCookieManager;
import com.mongkids.global.storage.FileStorage;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PostIntegrationTest {

	private static final String POST_BODY = """
		{"category": "NEWS", "title": "가을 운동회",
		 "content": "<p>즐거운 <strong>하루</strong></p><script>alert(1)</script><figure class=\\"post-photos\\"><img data-image-key=\\"posts/a.jpg\\"><img data-image-key=\\"posts/b.jpg\\"><figcaption>줄다리기</figcaption></figure>"}
		""";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberService memberService;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MemberRepository memberRepository;

	@MockitoBean
	private FileStorage fileStorage;

	@Test
	@DisplayName("로그인하지 않으면 게시물을 작성할 수 없다")
	void createPost_withoutToken_unauthorized() throws Exception {
		mockMvc.perform(post("/api/v1/posts").contentType(MediaType.APPLICATION_JSON).content(POST_BODY))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("A001"));
	}

	@Test
	@DisplayName("필수값이 없으면 400과 fieldErrors를 응답한다")
	void createPost_invalidInput_badRequest() throws Exception {
		mockMvc.perform(post("/api/v1/posts").cookie(tokenCookie(registerStaff("1")))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "NEWS", "title": "", "content": "<p>본문</p>"}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("title"));
	}

	@Test
	@DisplayName("작성한 게시물을 목록·상세로 조회하고, 삭제하면 조회되지 않는다")
	void createReadDelete() throws Exception {
		// given
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		given(fileStorage.getUrl(anyString())).willAnswer(invocation -> "https://cdn.test/" + invocation.getArgument(0));
		Cookie writer = tokenCookie(registerStaff("1"));

		// when
		String body = mockMvc.perform(post("/api/v1/posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON).content(POST_BODY))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		long postId = objectMapper.readTree(body).path("data").path("id").asLong();

		// then
		mockMvc.perform(get("/api/v1/posts").param("category", "NEWS"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].id").value(postId))
			.andExpect(jsonPath("$.data.content[0].thumbnailUrl").value("https://cdn.test/posts/a.jpg"))
			.andExpect(jsonPath("$.data.content[0].authorName").value("몽키"))
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.hasNext").value(false));

		mockMvc.perform(get("/api/v1/posts").param("category", "GENERAL"))
			.andExpect(jsonPath("$.data.totalElements").value(0));

		mockMvc.perform(get("/api/v1/posts/{postId}", postId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("가을 운동회"))
			.andExpect(jsonPath("$.data.content").value(
				"<p>즐거운 <strong>하루</strong></p><figure class=\"post-photos\">"
					+ "<img data-image-key=\"posts/a.jpg\" src=\"https://cdn.test/posts/a.jpg\" alt=\"\">"
					+ "<img data-image-key=\"posts/b.jpg\" src=\"https://cdn.test/posts/b.jpg\" alt=\"\">"
					+ "<figcaption>줄다리기</figcaption></figure>"));

		// 다른 직원은 삭제할 수 없다
		mockMvc.perform(delete("/api/v1/posts/{postId}", postId).cookie(tokenCookie(registerStaff("2"))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("A002"));

		mockMvc.perform(delete("/api/v1/posts/{postId}", postId).cookie(writer))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/posts/{postId}", postId))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("P001"));
	}

	@Test
	@DisplayName("작성자가 게시물을 수정하면 본문과 대표 사진이 바뀐다")
	void updatePost() throws Exception {
		// given
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		given(fileStorage.getUrl(anyString())).willAnswer(invocation -> "https://cdn.test/" + invocation.getArgument(0));
		Cookie writer = tokenCookie(registerStaff("1"));
		String body = mockMvc.perform(post("/api/v1/posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON).content(POST_BODY))
			.andReturn().getResponse().getContentAsString();
		JsonNode created = objectMapper.readTree(body);
		long postId = created.path("data").path("id").asLong();

		// when
		mockMvc.perform(put("/api/v1/posts/{postId}", postId).cookie(writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "GENERAL", "title": "수정한 제목",
					 "content": "<p>수정한 본문</p><figure class=\\"post-photos\\"><img data-image-key=\\"posts/b.jpg\\"></figure>"}
					"""))
			.andExpect(status().isOk());

		// then
		mockMvc.perform(get("/api/v1/posts/{postId}", postId))
			.andExpect(jsonPath("$.data.category").value("GENERAL"))
			.andExpect(jsonPath("$.data.title").value("수정한 제목"))
			.andExpect(jsonPath("$.data.content").value(startsWith("<p>수정한 본문</p>")));

		mockMvc.perform(get("/api/v1/posts").param("category", "GENERAL"))
			.andExpect(jsonPath("$.data.content[0].thumbnailUrl").value("https://cdn.test/posts/b.jpg"));
	}

	@Test
	@DisplayName("상세는 같은 분류의 더 최신·더 오래된 글을 5개까지 주고, 비로그인에게는 최신 4개 밖 글을 로그인 필요로 표시한다")
	void getPost_neighbors() throws Exception {
		// given: 게시글 5개(최신순 5, 4, 3, 2, 1)와 다른 분류 1개
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		given(fileStorage.getUrl(anyString())).willAnswer(invocation -> "https://cdn.test/" + invocation.getArgument(0));
		Cookie writer = tokenCookie(registerStaff("1"));
		long[] ids = new long[5];
		for (int i = 0; i < 5; i++) {
			ids[i] = createPost(writer, "GENERAL", "글 " + (i + 1));
		}
		createPost(writer, "NEWS", "소식");

		// when & then: 최신순 넷째 글(글 2). 앞은 가까운 순 글 3, 4, 5, 뒤는 다섯째(글 1)라 비로그인에게 잠김
		mockMvc.perform(get("/api/v1/posts/{postId}", ids[1]))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.newer.length()").value(3))
			.andExpect(jsonPath("$.data.newer[0].id").value(ids[2]))
			.andExpect(jsonPath("$.data.newer[0].title").value("글 3"))
			.andExpect(jsonPath("$.data.newer[0].thumbnailUrl").value("https://cdn.test/posts/a.jpg"))
			.andExpect(jsonPath("$.data.newer[0].createdAt").exists())
			.andExpect(jsonPath("$.data.newer[0].loginRequired").value(false))
			.andExpect(jsonPath("$.data.newer[1].id").value(ids[3]))
			.andExpect(jsonPath("$.data.newer[1].loginRequired").value(false))
			.andExpect(jsonPath("$.data.newer[2].id").value(ids[4]))
			.andExpect(jsonPath("$.data.older.length()").value(1))
			.andExpect(jsonPath("$.data.older[0].id").value(ids[0]))
			.andExpect(jsonPath("$.data.older[0].loginRequired").value(true));

		mockMvc.perform(get("/api/v1/posts/{postId}", ids[1]).cookie(tokenCookie(registerMember("2"))))
			.andExpect(jsonPath("$.data.older[0].loginRequired").value(false));

		// 가장 최신 글은 앞 글이 없고 뒤 글 4개, 가장 오래된 글은 뒤 글이 없다
		mockMvc.perform(get("/api/v1/posts/{postId}", ids[4]))
			.andExpect(jsonPath("$.data.newer").isEmpty())
			.andExpect(jsonPath("$.data.older[0].id").value(ids[3]))
			.andExpect(jsonPath("$.data.older.length()").value(4))
			.andExpect(jsonPath("$.data.older[1].id").value(ids[2]));
		mockMvc.perform(get("/api/v1/posts/{postId}", ids[0]))
			.andExpect(jsonPath("$.data.older").isEmpty());
	}

	private long createPost(Cookie writer, String category, String title) throws Exception {
		String body = mockMvc.perform(post("/api/v1/posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "%s", "title": "%s",
					 "content": "<p>본문</p><figure class=\\"post-photos\\"><img data-image-key=\\"posts/a.jpg\\"></figure>"}
					""".formatted(category, title)))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(body).path("data").path("id").asLong();
	}

	@Test
	@DisplayName("본문 형식이 올바르지 않으면 P004를 응답한다")
	void createPost_invalidContent_badRequest() throws Exception {
		mockMvc.perform(post("/api/v1/posts").cookie(tokenCookie(registerStaff("1")))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "NEWS", "title": "제목", "content": "<p>글<img data-image-key=\\"posts/a.jpg\\"></p>"}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("P004"));
	}

	@Test
	@DisplayName("삭제한 현장 사진(EVENT) 분류로는 게시물을 저장할 수 없다")
	void createPost_removedEventCategory_badRequest() throws Exception {
		mockMvc.perform(post("/api/v1/posts").cookie(tokenCookie(registerStaff("1")))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "EVENT", "title": "제목", "content": "<p>글</p>"}
					"""))
			.andExpect(status().isBadRequest());
	}

	private Cookie tokenCookie(LoginMemberResponse member) {
		return new Cookie(TokenCookieManager.COOKIE_NAME, jwtProvider.createToken(member.id(), member.role().name()));
	}

	@Test
	@DisplayName("직원 권한이 없는 회원은 사진 업로드 URL을 받거나 게시물을 작성할 수 없다")
	void createPost_notStaff_forbidden() throws Exception {
		Cookie member = tokenCookie(registerMember("1"));

		mockMvc.perform(post("/api/v1/posts/image-upload-urls").cookie(member)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"files": [{"contentType": "image/png", "size": 1024}]}
					"""))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("A002"));

		mockMvc.perform(post("/api/v1/posts").cookie(member).contentType(MediaType.APPLICATION_JSON).content(POST_BODY))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("A002"));
	}

	// 직원 권한 부여(FR-022) API가 없어서 테스트에서는 회원 Entity로 직접 부여한다
	private LoginMemberResponse registerStaff(String providerId) {
		LoginMemberResponse member = registerMember(providerId);
		memberRepository.findById(member.id()).orElseThrow().grantStaff();
		return member;
	}

	private LoginMemberResponse registerMember(String providerId) {
		return memberService.loginOrRegister(new SocialLoginRequest(Provider.KAKAO, providerId, "몽키", null));
	}
}
