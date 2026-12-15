package cn.lwccxy.campusloop.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.context.SaHolder;
import cn.lwccxy.campusloop.common.security.ApiRateLimitInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 公开接口显式放行，其余业务接口默认要求登录，后台接口再校验角色。 */
@Configuration
public class SaTokenWebMvcConfiguration implements WebMvcConfigurer {
    private final ApiRateLimitInterceptor rateLimitInterceptor;

    public SaTokenWebMvcConfiguration(ApiRateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }
    /** 校验请求并创建对应业务数据。 */

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/api/**")
                .excludePathPatterns("/api/alipay/payNotify").order(1);
        registry.addInterceptor(new SaInterceptor(handle -> {
            SaRouter.match("/api/**")
                    .notMatch("/api/business/auth/register")
                    .notMatch("/api/business/auth/login")
                    .notMatch("/api/business/auth/phone-code")
                    .notMatch("/api/alipay/payNotify")
                    .notMatch("/api/business/items", "/api/business/items/**")
                    .notMatch("/api/business/categories", "/api/business/categories/**")
                    .check(r -> StpUtil.checkLogin());

            SaRouter.match("/api/business/items", "/api/business/items/**")
                    .check(r -> {
                        if (!"GET".equalsIgnoreCase(SaHolder.getRequest().getMethod())) {
                            StpUtil.checkLogin();
                        }
                    });

            SaRouter.match("/api/admin/**")
                    .check(r -> StpUtil.checkRoleOr("ADMIN", "SUPER_ADMIN"));
        })).addPathPatterns("/**");
    }
}
