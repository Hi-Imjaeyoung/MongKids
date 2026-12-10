package com.mongkids.domain.post;

import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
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
import com.mongkids.global.storage.PresignedUpload;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LabPostIntegrationTest {

	private static final String LAB_POST_BODY = """
		{"category": "GROWTH", "title": "균형 감각 기르기",
		 "content": "<p>한 발 서기 <em>놀이</em></p><figure class=\\"post-photos\\"><img data-image-key=\\"lab/a.jpg\\"></figure>"}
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
	@DisplayName("로그인하지 않으면 연구소 글을 작성할 수 없다")
	void createLabPost_withoutToken_unauthorized() throws Exception {
		mockMvc.perform(post("/api/v1/lab-posts").contentType(MediaType.APPLICATION_JSON).content(LAB_POST_BODY))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("A001"));
	}

	@Test
	@DisplayName("직원 권한이 없는 회원은 연구소 글을 작성할 수 없다")
	void createLabPost_notStaff_forbidden() throws Exception {
		mockMvc.perform(post("/api/v1/lab-posts").cookie(tokenCookie(registerMember("1")))
				.contentType(MediaType.APPLICATION_JSON).content(LAB_POST_BODY))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("A002"));
	}

	@Test
	@DisplayName("수업 현장 분류로는 연구소 글을 작성할 수 없다")
	void createLabPost_postCategory_badRequest() throws Exception {
		mockMvc.perform(post("/api/v1/lab-posts").cookie(tokenCookie(registerStaff("1")))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "NEWS", "title": "제목", "content": "<p>본문</p>"}
					"""))
			.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("작성한 연구소 글은 연구소 목록·상세에만 나오고, 삭제하면 P005로 조회되지 않는다")
	void createReadDelete() throws Exception {
		// given
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		given(fileStorage.getUrl(anyString())).willAnswer(invocation -> "https://cdn.test/" + invocation.getArgument(0));
		Cookie writer = tokenCookie(registerStaff("1"));

		// when
		String body = mockMvc.perform(post("/api/v1/lab-posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON).content(LAB_POST_BODY))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		long labPostId = objectMapper.readTree(body).path("data").path("id").asLong();

		// then
		mockMvc.perform(get("/api/v1/lab-posts").param("category", "GROWTH"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].id").value(labPostId))
			.andExpect(jsonPath("$.data.content[0].category").value("GROWTH"))
			.andExpect(jsonPath("$.data.content[0].thumbnailUrl").value("https://cdn.test/lab/a.jpg"))
			.andExpect(jsonPath("$.data.content[0].likeCount").value(0))
			.andExpect(jsonPath("$.data.content[0].commentCount").doesNotExist())
			.andExpect(jsonPath("$.data.totalElements").value(1));

		mockMvc.perform(get("/api/v1/lab-posts").param("category", "PARENT_QA"))
			.andExpect(jsonPath("$.data.totalElements").value(0));

		mockMvc.perform(get("/api/v1/lab-posts").param("keyword", " 균형 "))
			.andExpect(jsonPath("$.data.totalElements").value(1));

		mockMvc.perform(get("/api/v1/lab-posts").param("keyword", "한 발"))
			.andExpect(jsonPath("$.data.totalElements").value(0));

		mockMvc.perform(get("/api/v1/posts"))
			.andExpect(jsonPath("$.data.totalElements").value(0));

		mockMvc.perform(get("/api/v1/lab-posts/{labPostId}", labPostId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("균형 감각 기르기"))
			.andExpect(jsonPath("$.data.content").value(
				"<p>한 발 서기 <em>놀이</em></p><figure class=\"post-photos\">"
					+ "<img data-image-key=\"lab/a.jpg\" src=\"https://cdn.test/lab/a.jpg\" alt=\"\"></figure>"));

		// 다른 직원은 삭제할 수 없다
		mockMvc.perform(delete("/api/v1/lab-posts/{labPostId}", labPostId).cookie(tokenCookie(registerStaff("2"))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("A002"));

		mockMvc.perform(delete("/api/v1/lab-posts/{labPostId}", labPostId).cookie(writer))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/lab-posts/{labPostId}", labPostId))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("P005"));
	}

	@Test
	@DisplayName("연구소 상세는 같은 분류의 더 최신·더 오래된 글을 5개까지 주고, 비로그인도 로그인 필요로 표시하지 않는다")
	void getLabPost_neighbors() throws Exception {
		// given: 움직임과 성장 글 8개와 다른 분류 1개
		Cookie writer = tokenCookie(registerStaff("1"));
		long[] ids = new long[8];
		for (int i = 0; i < 8; i++) {
			ids[i] = createLabPost(writer, "GROWTH", "글 " + (i + 1));
		}
		createLabPost(writer, "PARENT_QA", "다른 분류");

		// when & then: 가장 오래된 글 바로 위 글. 더 최신 글 6개 중 가까운 5개까지만
		mockMvc.perform(get("/api/v1/lab-posts/{labPostId}", ids[1]))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.newer.length()").value(5))
			.andExpect(jsonPath("$.data.newer[0].id").value(ids[2]))
			.andExpect(jsonPath("$.data.newer[1].id").value(ids[3]))
			.andExpect(jsonPath("$.data.newer[4].id").value(ids[6]))
			.andExpect(jsonPath("$.data.older.length()").value(1))
			.andExpect(jsonPath("$.data.older[0].id").value(ids[0]))
			.andExpect(jsonPath("$.data.older[0].title").value("글 1"))
			.andExpect(jsonPath("$.data.older[0].loginRequired").value(false));

		mockMvc.perform(get("/api/v1/lab-posts/{labPostId}", ids[7]))
			.andExpect(jsonPath("$.data.newer").isEmpty());
	}

	private long createLabPost(Cookie writer, String category, String title) throws Exception {
		String body = mockMvc.perform(post("/api/v1/lab-posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "%s", "title": "%s", "content": "<p>본문</p>"}
					""".formatted(category, title)))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(body).path("data").path("id").asLong();
	}

	@Test
	@DisplayName("작성자가 연구소 글을 수정하면 분류와 제목이 바뀐다")
	void updateLabPost() throws Exception {
		// given
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		Cookie writer = tokenCookie(registerStaff("1"));
		String body = mockMvc.perform(post("/api/v1/lab-posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON).content(LAB_POST_BODY))
			.andReturn().getResponse().getContentAsString();
		long labPostId = objectMapper.readTree(body).path("data").path("id").asLong();

		// when
		mockMvc.perform(put("/api/v1/lab-posts/{labPostId}", labPostId).cookie(writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"category": "EQUIPMENT", "title": "밸런스 보드 이야기", "content": "<p>수정한 본문</p>"}
					"""))
			.andExpect(status().isOk());

		// then
		mockMvc.perform(get("/api/v1/lab-posts/{labPostId}", labPostId))
			.andExpect(jsonPath("$.data.category").value("EQUIPMENT"))
			.andExpect(jsonPath("$.data.title").value("밸런스 보드 이야기"))
			.andExpect(jsonPath("$.data.content").value("<p>수정한 본문</p>"));
	}

	@Test
	@DisplayName("연구소 사진 업로드 URL은 lab/ 키로 발급하고, 수업 현장 경로(posts/) 사진으로는 글을 쓸 수 없다")
	void labImages_useLabPrefix() throws Exception {
		// given
		given(fileStorage.createUploadUrl(anyString(), anyString(), anyLong()))
			.willReturn(new PresignedUpload("https://s3.test/upload", Instant.now()));
		given(fileStorage.findSize(anyString())).willReturn(Optional.of(1024L));
		Cookie writer = tokenCookie(registerStaff("1"));

		// when & then
		mockMvc.perform(post("/api/v1/lab-posts/image-upload-urls").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"files": [{"contentType": "image/png", "size": 1024}]}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].imageKey").value(org.hamcrest.Matchers.startsWith("lab/")));

		mockMvc.perform(post("/api/v1/lab-posts").cookie(writer)
				.contentType(MediaType.APPLICATION_JSON).content(LAB_POST_BODY.replace("lab/a.jpg", "posts/a.jpg")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("P003"));
	}

	private Cookie tokenCookie(LoginMemberResponse member) {
		return new Cookie(TokenCookieManager.COOKIE_NAME, jwtProvider.createToken(member.id(), member.role().name()));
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
