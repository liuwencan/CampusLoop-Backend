package cn.lwccxy.campusloop.system.order.controller;

import cn.lwccxy.campusloop.business.trade.domain.vo.OrderVO;
import cn.lwccxy.campusloop.common.response.*;
import cn.lwccxy.campusloop.system.order.domain.dto.AdminOrderQuery;
import cn.lwccxy.campusloop.system.order.domain.vo.AdminOrderDetailVO;
import cn.lwccxy.campusloop.system.order.service.AdminOrderService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/orders")
public class AdminOrderController {
    private final AdminOrderService service;

    @GetMapping
    public PageResponse<OrderVO> page(@ModelAttribute AdminOrderQuery query) {
        return service.page(query);
    }

    @GetMapping("/{id}")
    public Response<AdminOrderDetailVO> detail(@PathVariable long id) {
        return Response.success(service.detail(id));
    }
}
