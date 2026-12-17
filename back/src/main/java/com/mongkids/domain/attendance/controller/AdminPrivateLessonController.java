package com.mongkids.domain.attendance.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mongkids.domain.attendance.dto.PrivateLessonCountRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonDetailsRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonResponse;
import com.mongkids.domain.attendance.service.PrivateLessonService;
import com.mongkids.global.common.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// 1:1 수업 수업비 관리 (EMP-FR-028, EMP-SCR-010)
@RestController
@RequestMapping("/api/v1/admin/private-lessons")
@RequiredArgsConstructor
public class AdminPrivateLessonController {

	private final PrivateLessonService privateLessonService;

	@GetMapping
	public ApiResponse<List<PrivateLessonResponse>> getLessons(@AuthenticationPrincipal Long memberId) {
		return ApiResponse.success(privateLessonService.getLessons(memberId));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<PrivateLessonResponse> createLesson(@AuthenticationPrincipal Long memberId,
		@Valid @RequestBody PrivateLessonRequest request) {
		return ApiResponse.success(privateLessonService.createLesson(memberId, request));
	}

	@PutMapping("/{lessonId}")
	public ApiResponse<PrivateLessonResponse> updateLesson(@AuthenticationPrincipal Long memberId,
		@PathVariable Long lessonId, @Valid @RequestBody PrivateLessonRequest request) {
		return ApiResponse.success(privateLessonService.updateLesson(memberId, lessonId, request));
	}

	// 정보 창: 보호자 요청 사항·강사 참고 사항, 교구 대여·보강 사용 여부
	@PutMapping("/{lessonId}/details")
	public ApiResponse<PrivateLessonResponse> changeDetails(@AuthenticationPrincipal Long memberId,
		@PathVariable Long lessonId, @Valid @RequestBody PrivateLessonDetailsRequest request) {
		return ApiResponse.success(privateLessonService.changeDetails(memberId, lessonId, request));
	}

	// 체크 칸을 눌러 고친 진행 회차
	@PutMapping("/{lessonId}/lesson-count")
	public ApiResponse<PrivateLessonResponse> correctCount(@AuthenticationPrincipal Long memberId,
		@PathVariable Long lessonId, @Valid @RequestBody PrivateLessonCountRequest request) {
		return ApiResponse.success(privateLessonService.correctCount(memberId, lessonId, request));
	}

	// 입금 문자 완료
	@PostMapping("/{lessonId}/payments")
	public ApiResponse<PrivateLessonResponse> completePayment(@AuthenticationPrincipal Long memberId,
		@PathVariable Long lessonId) {
		return ApiResponse.success(privateLessonService.completePayment(memberId, lessonId));
	}

	// 수업 종료
	@PostMapping("/{lessonId}/end")
	public ApiResponse<Void> endLesson(@AuthenticationPrincipal Long memberId, @PathVariable Long lessonId) {
		privateLessonService.endLesson(memberId, lessonId);
		return ApiResponse.success(null);
	}

	// 삭제 (완전히 지움)
	@DeleteMapping("/{lessonId}")
	public ApiResponse<Void> deleteLesson(@AuthenticationPrincipal Long memberId, @PathVariable Long lessonId) {
		privateLessonService.deleteLesson(memberId, lessonId);
		return ApiResponse.success(null);
	}
}
