package com.mongkids.domain.attendance.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mongkids.domain.attendance.dto.AdminClassSessionResponse;
import com.mongkids.domain.attendance.dto.ClassSeriesResponse;
import com.mongkids.domain.attendance.dto.SeriesEditRequest;
import com.mongkids.domain.attendance.dto.SeriesEditResponse;
import com.mongkids.domain.attendance.dto.SeriesStaffAssignRequest;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse;
import com.mongkids.domain.attendance.dto.UnassignedSeriesResponse;
import com.mongkids.domain.attendance.service.ClassSeriesService;
import com.mongkids.global.common.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// 정기 수업(묶음) 담당 직원 추천·배정 (EMP-FR-022, EMP-SCR-007), 묶음 수정 (EMP-FR-026)
@RestController
@RequestMapping("/api/v1/admin/attendance/series")
@RequiredArgsConstructor
public class AdminClassSeriesController {

	private final ClassSeriesService classSeriesService;

	// 오늘 이후 직원 미정 회차가 남은 정기 수업
	@GetMapping("/unassigned")
	public ApiResponse<List<UnassignedSeriesResponse>> getUnassignedSeries(@AuthenticationPrincipal Long memberId) {
		return ApiResponse.success(classSeriesService.getUnassignedSeries(memberId));
	}

	@GetMapping("/{seriesId}/staff-suggestions")
	public ApiResponse<SeriesStaffSuggestionResponse> getStaffSuggestions(@AuthenticationPrincipal Long memberId,
		@PathVariable Long seriesId) {
		return ApiResponse.success(classSeriesService.getStaffSuggestions(memberId, seriesId));
	}

	// 오늘 이후 미정 회차를 직원 한 명에게 배정
	@PutMapping("/{seriesId}/staff")
	public ApiResponse<List<AdminClassSessionResponse>> assignStaff(
		@AuthenticationPrincipal Long memberId,
		@PathVariable Long seriesId,
		@Valid @RequestBody SeriesStaffAssignRequest request
	) {
		return ApiResponse.success(classSeriesService.assignStaff(memberId, seriesId, request));
	}

	// 묶음 수정 화면 초기값 (EMP-FR-026)
	@GetMapping("/{seriesId}")
	public ApiResponse<ClassSeriesResponse> getSeries(@AuthenticationPrincipal Long memberId,
		@PathVariable Long seriesId) {
		return ApiResponse.success(classSeriesService.getSeriesDetail(memberId, seriesId));
	}

	// 묶음 수정으로 바뀔 회차 수 (확인 창용)
	@GetMapping("/{seriesId}/edit-preview")
	public ApiResponse<SeriesEditResponse> previewEdit(
		@AuthenticationPrincipal Long memberId,
		@PathVariable Long seriesId,
		@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastDate,
		@RequestParam(required = false) Long staffId
	) {
		return ApiResponse.success(classSeriesService.previewEdit(memberId, seriesId,
			new SeriesEditRequest(lastDate, staffId)));
	}

	// 묶음 수정: 종료일 늘리기·줄이기, 담당 직원 변경
	@PutMapping("/{seriesId}")
	public ApiResponse<SeriesEditResponse> edit(
		@AuthenticationPrincipal Long memberId,
		@PathVariable Long seriesId,
		@Valid @RequestBody SeriesEditRequest request
	) {
		return ApiResponse.success(classSeriesService.edit(memberId, seriesId, request));
	}
}
