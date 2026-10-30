package dev.hidly.javadda.common.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * API 응답을 다 만든 뒤에 Content-Length와 ETag를 붙여요.
 * 화면은 Content-Length로 받은 바이트를 세서 불러오는 정도를 퍼센트로 보여줘요. 같은 응답이면 ETag로 304를 돌려줘서 다시 받지 않아요.
 */
@Configuration
public class ContentLengthConfiguration {
    @Bean
    public FilterRegistrationBean<ShallowEtagHeaderFilter> contentLengthFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> registration = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        registration.addUrlPatterns("/api/*");
        registration.setName("contentLengthFilter");
        return registration;
    }
}
