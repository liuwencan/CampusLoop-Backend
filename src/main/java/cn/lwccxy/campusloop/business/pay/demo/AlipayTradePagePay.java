package cn.lwccxy.campusloop.business.pay.demo;

import java.util.ArrayList;
import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.AlipayConfig;
import com.alipay.api.domain.AlipayTradePagePayModel;
import com.alipay.api.response.AlipayTradePagePayResponse;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.domain.GoodsDetail;

import java.util.List;


/**
 * 支付宝沙箱-PC电脑网站支付Demo
 */
public class AlipayTradePagePay {

    public static void main(String[] args) throws AlipayApiException {
        // 初始化SDK
        AlipayClient alipayClient = new DefaultAlipayClient(getAlipayConfig());

        // 构造请求参数以调用接口
        AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
        AlipayTradePagePayModel model = new AlipayTradePagePayModel();

        // 设置商户订单号
        model.setOutTradeNo("20150320010101013");
        // 设置订单总金额
        model.setTotalAmount("88.88");
        // 设置订单标题
        model.setSubject("Iphone6 16G");
        // 设置产品码
        model.setProductCode("FAST_INSTANT_TRADE_PAY");
        // 设置PC扫码支付的方式
        model.setQrPayMode("2");
        // 设置商户自定义二维码宽度
//        model.setQrcodeWidth(100L);

        // 设置订单包含的商品列表信息
        List<GoodsDetail> goodsDetail = new ArrayList<GoodsDetail>();
        GoodsDetail goodsDetail0 = new GoodsDetail();
        goodsDetail0.setGoodsName("ipad");
//        goodsDetail0.setAlipayGoodsId("20010001");
        goodsDetail0.setQuantity(1L);
        goodsDetail0.setPrice("2000");
//        goodsDetail0.setGoodsId("apple-01");
//        goodsDetail0.setGoodsCategory("34543238");
//        goodsDetail0.setCategoriesTree("124868003|126232002|126252004");
//        goodsDetail0.setShowUrl("http://www.alipay.com/xxx.jpg");
        goodsDetail.add(goodsDetail0);
        model.setGoodsDetail(goodsDetail);

        // 设置订单绝对超时时间
        model.setTimeExpire("2026-12-10 00:05:01");

//        // 设置二级商户信息
//        SubMerchant subMerchant = new SubMerchant();
//        subMerchant.setMerchantId("2088000603999128");
//        subMerchant.setMerchantType("alipay");
//        model.setSubMerchant(subMerchant);
//
//        // 设置业务扩展参数
//        ExtendParams extendParams = new ExtendParams();
//        extendParams.setSysServiceProviderId("2088511833207846");
//        extendParams.setHbFqSellerPercent("100");
//        extendParams.setHbFqNum("3");
//        extendParams.setIndustryRefluxInfo("{\"scene_code\":\"metro_tradeorder\",\"channel\":\"xxxx\",\"scene_data\":{\"asset_name\":\"ALIPAY\"}}");
//        extendParams.setRoyaltyFreeze("true");
//        extendParams.setCardType("S0JP0000");
//        model.setExtendParams(extendParams);
//
//        // 设置商户传入业务信息
//        model.setBusinessParams("{\"mc_create_trade_ip\":\"127.0.0.1\"}");
//
//        // 设置优惠参数
//        model.setPromoParams("{\"storeIdType\":\"1\"}");
//
//        // 设置请求后页面的集成方式
//        model.setIntegrationType("PCWEB");
//
//        // 设置请求来源地址
//        model.setRequestFromUrl("https://");
//
//        // 设置商户门店编号
//        model.setStoreId("NJ_001");
//
//        // 设置商户的原始订单号
//        model.setMerchantOrderNo("20161008001");
//
//        // 设置外部指定买家
//        ExtUserInfo extUserInfo = new ExtUserInfo();
//        extUserInfo.setCertType("IDENTITY_CARD");
//        extUserInfo.setCertNo("362334768769238881");
//        extUserInfo.setMobile("16587658765");
//        extUserInfo.setName("李明");
//        extUserInfo.setMinAge("18");
//        extUserInfo.setNeedCheckInfo("F");
//        extUserInfo.setIdentityHash("27bfcd1dee4f22c8fe8a2374af9b660419d1361b1c207e9b41a754a113f38fcc");
//        model.setExtUserInfo(extUserInfo);
//
//        // 设置开票信息
//        InvoiceInfo invoiceInfo = new InvoiceInfo();
//        InvoiceKeyInfo keyInfo = new InvoiceKeyInfo();
//        keyInfo.setTaxNum("1464888883494");
//        keyInfo.setIsSupportInvoice(true);
//        keyInfo.setInvoiceMerchantName("ABC|003");
//        invoiceInfo.setKeyInfo(keyInfo);
//        invoiceInfo.setDetails("[{\"code\":\"100294400\",\"name\":\"服饰\",\"num\":\"2\",\"sumPrice\":\"200.00\",\"taxRate\":\"6%\"}]");
//        model.setInvoiceInfo(invoiceInfo);

        request.setBizModel(model);
        // 第三方代调用模式下请设置app_auth_token
        // request.putOtherTextParam("app_auth_token", "<-- 请填写应用授权令牌 -->");
        request.setNotifyUrl("http://2cb5e6d8.r42.cpolar.top/api/alipay/payNotify"); // 设置支付成功回调地址
        AlipayTradePagePayResponse response = alipayClient.pageExecute(request, "POST");


        // 如果需要返回GET请求，请使用
        // AlipayTradePagePayResponse response = alipayClient.pageExecute(request, "GET");
        String pageRedirectionData = response.getBody();
        System.out.println(pageRedirectionData);

        if (response.isSuccess()) {
            System.out.println("调用成功");
        } else {
            System.out.println("调用失败");
            // sdk版本是"4.38.0.ALL"及以上,可以参考下面的示例获取诊断链接
            // String diagnosisUrl = DiagnosisUtils.getDiagnosisUrl(response);
            // System.out.println(diagnosisUrl);
        }
    }

    private static AlipayConfig getAlipayConfig() {
        String privateKey  = "MIIEvAIBADANBgkqhkiG9w0BAQEFAASCBKYwggSiAgEAAoIBAQCN+WkT/df//AUJnjuQZbNInPw0hmn/Jws5oGcmIMWgPUcbOLUmnMLHinRCJR7yOwP+NO0a+BA4l7qLq1A+fyuYCyNXIMIiGZzNZiRY3gJUsKr+WaTW2+2xO9IQVVG4uxDYIwsZJagrHZn5lKD/tiR7p2fvkoiGpuV0qA3lGJgQvBPHnrqSrHyQCeoeXacwWjvBjHh2vaozFCZ3HQJXS/Xq4K2M2TEecSBtZrD8DEQJ+i250oU0HggnZAK16UKy1QTGBC2tpOtrRNPhLQlRAme2hvUBjCC0gXWfR4UCtU5qVogGAxIwEPUFotpq7JUvdj/8sI4ZKhb47MO+H68qBJPVAgMBAAECggEATPKgwPUT3On60PuxzNFSGkj7aHxxdpjyvIjzXvbkJbUQlPBnPkY4S23/FNqJqz/RKjYFTFimcgXKVWjEVRsXxZBD1zUqAtFe6vQxPvkUylH2W2S6srkAWs7RS4jygezhdEOKAFcojjW8/khP+kf9/gb9jhsdY92Q/2kWHtT1lhuHBiVbzBUL59ify87RSKFvXmQ21NvLREQkKdE1iAhsVk+02u5J6+/FGPfEQtjmJ6mbCO1sYRwKMvBF1rV+2XuRVDGXbhwj9m2A/xwSKWeoKlDLVQjufZIe5HHe8sX0I+IxSoCwfqDTa6QZfTfX3NGeFIGsskNZ2HLa41STVZiYAQKBgQDnpOsTN5P5anDjTLdCiHcJkQAxZnDcw9LMEQGQ5eeY3etUkev1goM3NUolitpRxUDsv/nUsEl9p/D7ZpE4/OTZeSVN57gzoon9o+JebmSRte4Cz932a3JhtGg1b26PYTsb7UKQdc4MTyKdYADnuJN3KHMH2WTNfbAaVUQpjIHyOQKBgQCc5uES70UU7YWZPMmzXMwwzp6TOMG7Nt7QJoedFLF6WY5n5P5+w6Stp0xOIhv4uNkPt9M7P/bSztN79W57/tuQqgY6acMS+uGlBjEsdc2uNE84CHtmqetbBQsbMEzsZh71sRG5i4yUrGoPmVNPN9r61O8Z8Ix28iacy6/E9yO+fQKBgB6OZaf6S925ybxiEUaIg9NSOklJ7xdgCX17vM4lVaCXnYRhX1PabH6q2+YJ4/SnZYIVbNo+iuM1dRdkl0GCMpnxXhdhuq2tAjDgHmtAeqmx6vyZ+PiZgdQbnSd3VIk7VTXA3Wf68jwzcCh8UoI+mc09G7dsWNy2eLVwi/ZDH50ZAoGAEA1q/5XtOmvmnDvk4u3ekivBe4x1/aJqf19BxqdkVQEumaCLDQsVIRMZsnC47eRziLEk8k3kAcNZTbhZemQjsJREmNtTMvDp/wk4JLVUurrtU+1COsmto51Lepehdxonlrlr99C4LEnLfBcSt+seA0WfxMagiFbT7nzEWeFzDb0CgYB4RMJSWbVsjzO8LrUZVPFjEdhQtRIm2oHzl5vPTqA7UN9C17Wzz4fwIm8bF82vH5llqOpoVM/svHZQmFvaLLhmd7CIAEp3XXE15oxh/S2siecadhdl7QJC0rHtMsrReY0OoYSTUrsLXuJx7+7DaNv/B4OgGfugJmZDL9af+DxM9g==";
        String alipayPublicKey = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAj31pSrHUJSE1M4hc1MlaEDFopejCLqjVO1ZewFc84MPGXiOo/aKPSK+zfXt9f+5QfdbW9gexWlI5P4XO7grzDd2KeWuNqRapYtCUJLmk/zZ+kayzrjcxA/mxcptS3V+d0BXufZAySmP0ezQfV/TcdnnlGpyycHkUAgIZaZx57XR5I7yFvcIzz7jo5/zjjtAscPwCZLroMmfSD8AdLiip20JkJ/lO2nnqgqEZi0A1aZ5o5VbwyHB7uhSFvvZRG71PYGUzmlNr0q1Z0lgE8UNi7Hnu7oSsUW2hiZWHDpw7N9ZguNN8bqqxgVx2pS56A2RdZ0/CiNvrdZX0v8qM0rg3DQIDAQAB";
        AlipayConfig alipayConfig = new AlipayConfig();
        alipayConfig.setServerUrl("https://openapi-sandbox.dl.alipaydev.com/gateway.do");
        alipayConfig.setAppId("9021000142607140");
        alipayConfig.setPrivateKey(privateKey);
        alipayConfig.setFormat("json");
        alipayConfig.setAlipayPublicKey(alipayPublicKey);
        alipayConfig.setCharset("UTF-8");
        alipayConfig.setSignType("RSA2");
        return alipayConfig;
    }
}
