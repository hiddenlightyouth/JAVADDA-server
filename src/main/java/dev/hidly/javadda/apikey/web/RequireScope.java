package dev.hidly.javadda.apikey.web;

import dev.hidly.javadda.apikey.data.enums.ApiScope;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 공개 API 메서드에 붙여요. 이 권한을 받은 승인된 API 키로만 부를 수 있어요. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireScope {
    ApiScope value();
}
