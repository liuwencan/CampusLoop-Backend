package cn.lwccxy.campusloop.business.pay.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "alipay")
public class AlipayProperties {
    private String gateway = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
    private String appId;
    private String privateKey;
    private String publicKey;
    private String sellerId;
    private String notifyUrl;
    private String returnUrl;
}
