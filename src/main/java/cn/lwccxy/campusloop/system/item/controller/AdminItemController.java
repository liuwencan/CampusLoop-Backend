package cn.lwccxy.campusloop.system.item.controller;

import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.system.common.ReasonRequest;
import cn.lwccxy.campusloop.system.item.domain.dto.AdminItemQuery;
import cn.lwccxy.campusloop.system.item.domain.vo.AdminItemVO;
import cn.lwccxy.campusloop.system.item.service.AdminItemService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/items")
public class AdminItemController {
    private final AdminItemService service;

    @GetMapping
    public PageResponse<AdminItemVO> page(@ModelAttribute AdminItemQuery query) {
        return service.page(query);
    }

    @GetMapping("/{id}")
    public Response<AdminItemVO> detail(@PathVariable long id) {
        return Response.success(service.detail(id));
    }

    @PostMapping("/{id}/force-off-shelf")
    public Response<Void> offShelf(
            @PathVariable long id, @Valid @RequestBody ReasonRequest request) {
        service.forceOffShelf(id, request.reason());
        return Response.success();
    }
}
