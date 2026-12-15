package cn.lwccxy.campusloop.system.report.controller;

import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.system.report.domain.dto.*;
import cn.lwccxy.campusloop.system.report.domain.vo.ReportVO;
import cn.lwccxy.campusloop.system.report.service.ReportService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

/** 举报入口供已登录用户访问，实现在 system/report 内隔离。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/business/reports")
public class ReportSubmissionController {
    private final ReportService service;

    @PostMapping
    public Response<ReportVO> create(@Valid @RequestBody ReportCreateRequest request) {
        return Response.success(service.create(request));
    }

    @GetMapping
    public PageResponse<ReportVO> mine(@ModelAttribute ReportQuery query) {
        return service.page(query, true);
    }

    @GetMapping("/{id}")
    public Response<ReportVO> detail(@PathVariable long id) {
        return Response.success(service.detail(id, true));
    }
}
