package cn.lwccxy.campusloop.business.pay.service.impl;

import cn.lwccxy.campusloop.business.pay.config.AlipayProperties;
import cn.lwccxy.campusloop.business.pay.service.AlipayGateway;
import cn.lwccxy.campusloop.business.trade.domain.entity.TradeOrder;
import cn.lwccxy.campusloop.common.exception.BizException;
import com.alipay.api.*;
import com.alipay.api.domain.*;
import com.alipay.api.request.*;
import com.alipay.api.internal.util.AlipaySignature;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Slf4j
public class AlipaySandboxGateway implements AlipayGateway {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final AlipayProperties properties;
    public AlipaySandboxGateway(AlipayProperties properties) { this.properties = properties; }

    private AlipayClient client() {
        if (!StringUtils.hasText(properties.getAppId()) || !StringUtils.hasText(properties.getPrivateKey())
                || !StringUtils.hasText(properties.getPublicKey())) {
            throw new BizException("ALIPAY_NOT_CONFIGURED", "请配置支付宝沙箱应用和密钥");
        }
        if (!"https://openapi-sandbox.dl.alipaydev.com/gateway.do".equals(properties.getGateway())) {
            throw new BizException("ALIPAY_NOT_CONFIGURED", "当前支付仅支持支付宝沙箱网关");
        }
        AlipayConfig config = new AlipayConfig();
        config.setServerUrl(properties.getGateway());
        config.setAppId(properties.getAppId());
        config.setPrivateKey(properties.getPrivateKey());
        config.setAlipayPublicKey(properties.getPublicKey());
        config.setCharset("UTF-8"); config.setFormat("json"); config.setSignType("RSA2");
        config.setConnectTimeout(5000); config.setReadTimeout(10000);
        try { return new DefaultAlipayClient(config); }
        catch (AlipayApiException ex) { throw new BizException("ALIPAY_NOT_CONFIGURED", "支付宝配置无效"); }
    }

    @Override
    public String pagePay(TradeOrder order) {
        if (!StringUtils.hasText(properties.getNotifyUrl())) {
            throw new BizException("ALIPAY_NOT_CONFIGURED", "请配置支付宝异步通知地址");
        }
        var request = new AlipayTradePagePayRequest();
        var model = new AlipayTradePagePayModel();
        model.setOutTradeNo(order.getOrderNo());
        model.setTotalAmount(order.getOrderAmount().toPlainString());
        model.setSubject(order.getItemTitle());
        model.setProductCode("FAST_INSTANT_TRADE_PAY"); model.setQrPayMode("2");
        model.setTimeExpire(order.getPaymentDeadlineAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        request.setBizModel(model); request.setNotifyUrl(properties.getNotifyUrl());
        if (StringUtils.hasText(properties.getReturnUrl())) request.setReturnUrl(properties.getReturnUrl());
        try {
            var response = client().pageExecute(request, "POST");
            if (!response.isSuccess() || !StringUtils.hasText(response.getBody())) {
                throw new BizException("ALIPAY_PAGE_FAILED", "生成支付宝支付页面失败");
            }
            return response.getBody();
        } catch (AlipayApiException ex) {
            throw new BizException("ALIPAY_PAGE_FAILED", "生成支付宝支付页面失败，请重试");
        }
    }

    @Override
    public PaymentResult query(String orderNo) {
        var request = new AlipayTradeQueryRequest();
        var model = new AlipayTradeQueryModel(); model.setOutTradeNo(orderNo); request.setBizModel(model);
        try {
            var response = client().execute(request);
            if (!response.isSuccess()) {
                return new PaymentResult("ACQ.TRADE_NOT_EXIST".equals(response.getSubCode())
                        ? PaymentState.NOT_FOUND : PaymentState.UNKNOWN, orderNo, null, null, null);
            }
            PaymentState state = switch (Objects.toString(response.getTradeStatus(), "")) {
                case "TRADE_SUCCESS", "TRADE_FINISHED" -> PaymentState.PAID;
                case "WAIT_BUYER_PAY" -> PaymentState.WAITING;
                case "TRADE_CLOSED" -> PaymentState.CLOSED;
                default -> PaymentState.UNKNOWN;
            };
            return new PaymentResult(state, response.getOutTradeNo(), response.getTradeNo(),
                    decimal(response.getTotalAmount()), date(response.getSendPayDate()));
        } catch (AlipayApiException ex) {
            log.warn("支付宝查单结果未确认，orderNo={}", orderNo);
            return new PaymentResult(PaymentState.UNKNOWN, orderNo, null, null, null);
        }
    }

    @Override
    public boolean close(String orderNo) {
        var request = new AlipayTradeCloseRequest();
        var model = new AlipayTradeCloseModel(); model.setOutTradeNo(orderNo); request.setBizModel(model);
        try { return client().execute(request).isSuccess(); }
        catch (AlipayApiException ex) { return false; }
    }

    @Override
    public RefundResult refund(TradeOrder order) {
        var request = new AlipayTradeRefundRequest();
        var model = new AlipayTradeRefundModel();
        model.setOutTradeNo(order.getOrderNo()); model.setOutRequestNo(order.getRefundNo());
        model.setRefundAmount(order.getOrderAmount().toPlainString()); model.setRefundReason(order.getRefundReason());
        request.setBizModel(model);
        try {
            var response = client().execute(request);
            if (response.isSuccess() && order.getOrderNo().equals(response.getOutTradeNo())
                    && order.getAlipayTradeNo().equals(response.getTradeNo())
                    && matches(order.getOrderAmount(), response.getRefundFee())) {
                // 幂等重放可能fund_change=N；用固定请求号查证，避免误判失败。
                if ("Y".equals(response.getFundChange())) {
                    return new RefundResult(RefundState.SUCCESS, date(response.getGmtRefundPay()));
                }
                return queryRefund(order);
            }
            log.warn("支付宝退款未成功，orderNo={}, code={}, subCode={}",
                    order.getOrderNo(), response.getCode(), response.getSubCode());
            // 明确参数/余额类业务拒绝才标记FAILED，其他异常保留待确认。
            return new RefundResult(confirmedRefundFailure(response.getSubCode()) ? RefundState.FAILED : RefundState.UNKNOWN, null);
        } catch (AlipayApiException ex) {
            return new RefundResult(RefundState.UNKNOWN, null);
        }
    }

    @Override
    public RefundResult queryRefund(TradeOrder order) {
        var request = new AlipayTradeFastpayRefundQueryRequest();
        var model = new AlipayTradeFastpayRefundQueryModel();
        model.setOutTradeNo(order.getOrderNo()); model.setOutRequestNo(order.getRefundNo()); request.setBizModel(model);
        try {
            var response = client().execute(request);
            if (response.isSuccess() && order.getOrderNo().equals(response.getOutTradeNo())
                    && order.getRefundNo().equals(response.getOutRequestNo())
                    && order.getAlipayTradeNo().equals(response.getTradeNo())
                    && matches(order.getOrderAmount(), response.getRefundAmount())
                    && "REFUND_SUCCESS".equals(response.getRefundStatus())) {
                return new RefundResult(RefundState.SUCCESS, date(response.getGmtRefundPay()));
            }
            if ("ACQ.REFUND_NOT_EXIST".equals(response.getSubCode())) return new RefundResult(RefundState.NOT_FOUND, null);
            return new RefundResult(RefundState.UNKNOWN, null);
        } catch (AlipayApiException ex) { return new RefundResult(RefundState.UNKNOWN, null); }
    }

    @Override
    public boolean verifyNotification(Map<String, String> parameters) {
        if (!StringUtils.hasText(properties.getPublicKey()) || !StringUtils.hasText(properties.getAppId())
                || !properties.getAppId().equals(parameters.get("app_id"))
                || !StringUtils.hasText(parameters.get("seller_id"))
                || (StringUtils.hasText(properties.getSellerId()) && !properties.getSellerId().equals(parameters.get("seller_id")))) return false;
        try { return AlipaySignature.rsaCheckV1(parameters, properties.getPublicKey(), "UTF-8", "RSA2"); }
        catch (AlipayApiException | RuntimeException ex) { return false; }
    }

    private boolean confirmedRefundFailure(String code) {
        return Set.of("ACQ.SELLER_BALANCE_NOT_ENOUGH", "ACQ.REFUND_AMT_NOT_EQUAL_TOTAL", "ACQ.REFUND_AMT_NOT_EQUAL_TOTAL_AMOUNT",
                "ACQ.REFUND_AMT_NOT_VALID", "ACQ.TRADE_HAS_FINISHED", "ACQ.REFUND_DATE_ERROR").contains(Objects.toString(code, ""));
    }
    private BigDecimal decimal(String value) {
        try { return value == null ? null : new BigDecimal(value); }
        catch (NumberFormatException ex) { return null; }
    }
    private boolean matches(BigDecimal expected, String value) {
        BigDecimal actual = decimal(value); return actual != null && expected.compareTo(actual) == 0;
    }
    private LocalDateTime date(Date value) {
        return value == null ? null : value.toInstant().atZone(ZONE).toLocalDateTime();
    }
}
