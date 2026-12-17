package com.mongkids.domain.dashboard.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mongkids.domain.dashboard.dto.DashboardStatsResponse;
import com.mongkids.domain.dashboard.dto.DashboardTodoResponse;
import com.mongkids.domain.dashboard.service.DashboardService;
import com.mongkids.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

// 관리자 대시보드 (EMP-SCR-011): 할 일 목록 EMP-FR-029, 이번 주 현황 EMP-FR-030
@RestController
@RequestMapping("/api/v1/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

	private final DashboardService dashboardService;

	@GetMapping("/todos")
	public ApiResponse<DashboardTodoResponse> getTodos(@AuthenticationPrincipal Long memberId) {
		return ApiResponse.success(dashboardService.getTodos(memberId));
	}

	@GetMapping("/stats")
	public ApiResponse<DashboardStatsResponse> getStats(@AuthenticationPrincipal Long memberId) {
		return ApiResponse.success(dashboardService.getStats(memberId));
	}
}
