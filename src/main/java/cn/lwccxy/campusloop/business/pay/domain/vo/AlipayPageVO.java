package cn.lwccxy.campusloop.business.pay.domain.vo;

/** formHtml是支付宝SDK生成的自动提交表单，应放在单独支付窗口执行。 */
public record AlipayPageVO(Long orderId, String orderNo, String formHtml) { }
