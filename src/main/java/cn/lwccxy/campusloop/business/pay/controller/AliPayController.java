package cn.lwccxy.campusloop.business.pay.controller;

import cn.lwccxy.campusloop.business.pay.domain.dto.AlipayPayRequest;
import cn.lwccxy.campusloop.business.pay.domain.vo.AlipayPageVO;
import cn.lwccxy.campusloop.business.pay.service.AlipayGateway;
import cn.lwccxy.campusloop.business.trade.domain.vo.OrderVO;
import cn.lwccxy.campusloop.business.trade.service.TradeOrderService;
import cn.lwccxy.campusloop.common.response.Response;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/alipay")
@Slf4j
public class AliPayController {
    private final TradeOrderService orders;
    private final AlipayGateway alipay;
    public AliPayController(TradeOrderService orders, AlipayGateway alipay) {
        this.orders = orders; this.alipay = alipay;
    }

    @PostMapping("/pay")
    public Response<AlipayPageVO> pay(@Valid @RequestBody AlipayPayRequest request) {
        var order = orders.requirePayable(request.getOrderId());
        return Response.success(new AlipayPageVO(order.getId(), order.getOrderNo(), alipay.pagePay(order)));
    }

    /** 支付页面跳转或轮询时主动查询；也用于确认PROCESSING退款的结果。 */
    @GetMapping("/orders/{id}/status")
    public Response<OrderVO> status(@PathVariable long id) { return Response.success(orders.refresh(id)); }

    /** 支付宝要求纯文本success/failure，不能返回统一JSON包装。 */
    @PostMapping(value = "/payNotify", produces = MediaType.TEXT_PLAIN_VALUE)
    public String payNotify(HttpServletRequest request) {
        Map<String, String> parameters = new HashMap<>();
        for (var entry : request.getParameterMap().entrySet()) {
            if (entry.getValue().length != 1) return "failure";
            parameters.put(entry.getKey(), entry.getValue()[0]);
        }
        if (!alipay.verifyNotification(parameters)) return "failure";
        try { orders.handlePaymentNotification(parameters); return "success"; }
        catch (RuntimeException ex) {
            log.warn("支付宝通知处理未提交，orderNo={}", parameters.get("out_trade_no"));
            return "failure";
        }
    }
}
