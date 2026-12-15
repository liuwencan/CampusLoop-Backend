package cn.lwccxy.campusloop.business.trade.controller;

import cn.lwccxy.campusloop.business.trade.domain.dto.*;
import cn.lwccxy.campusloop.business.trade.domain.vo.OrderVO;
import cn.lwccxy.campusloop.business.trade.service.TradeOrderService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/business")
public class TradeOrderController {
    private final TradeOrderService orders;
    public TradeOrderController(TradeOrderService orders) { this.orders = orders; }

    @PostMapping("/items/{itemId}/orders")
    public Response<OrderVO> create(@PathVariable long itemId, @Valid @RequestBody OrderCreateRequest request) {
        return Response.success(orders.create(itemId, request));
    }
    @GetMapping("/orders")
    public Response<List<OrderVO>> list() { return Response.success(orders.currentOrders()); }
    @GetMapping("/orders/{id}")
    public Response<OrderVO> detail(@PathVariable long id) { return Response.success(orders.detail(id)); }
    @PostMapping("/orders/{id}/complete")
    public Response<OrderVO> complete(@PathVariable long id) { return Response.success(orders.complete(id)); }
    /** 未付款关闭，已付款则直接全额退款，无卖家审核。 */
    @PostMapping("/orders/{id}/cancel")
    public Response<OrderVO> cancel(@PathVariable long id) { return Response.success(orders.cancel(id)); }
    @PostMapping("/orders/{id}/refund")
    public Response<OrderVO> refund(@PathVariable long id, @Valid @RequestBody RefundCreateRequest request) {
        return Response.success(orders.refund(id, request));
    }
}
