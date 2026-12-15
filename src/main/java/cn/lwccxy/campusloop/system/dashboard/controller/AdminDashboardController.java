package cn.lwccxy.campusloop.system.dashboard.controller;

import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.system.dashboard.domain.vo.AdminDashboardVO;
import cn.lwccxy.campusloop.system.dashboard.domain.vo.TradeStatisticsVO;
import cn.lwccxy.campusloop.system.dashboard.service.AdminDashboardService;

import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {
    private final AdminDashboardService service;

    @GetMapping
    public Response<AdminDashboardVO> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate endDate) {
        return Response.success(service.overview(startDate, endDate));
    }

    @GetMapping("/trade-statistics")
    public Response<TradeStatisticsVO> statistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate endDate) {
        return Response.success(service.statistics(startDate, endDate));
    }
}
