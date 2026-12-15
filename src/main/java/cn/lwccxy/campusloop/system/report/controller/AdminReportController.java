package cn.lwccxy.campusloop.system.report.controller;

import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.system.report.domain.dto.*;
import cn.lwccxy.campusloop.system.report.domain.vo.ReportVO;
import cn.lwccxy.campusloop.system.report.service.ReportService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reports")
public class AdminReportController {
    private final ReportService service;

    @GetMapping
    public PageResponse<ReportVO> page(@ModelAttribute ReportQuery query) {
        return service.page(query, false);
    }

    @GetMapping("/{id}")
    public Response<ReportVO> detail(@PathVariable long id) {
        return Response.success(service.detail(id, false));
    }

    @PostMapping("/{id}/handle")
    public Response<ReportVO> handle(
            @PathVariable long id, @Valid @RequestBody ReportHandleRequest request) {
        return Response.success(service.handle(id, request));
    }
}
