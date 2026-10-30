package dev.hidly.javadda.common.async;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** 리포트 생성처럼 요청을 먼저 돌려주고 뒤에서 끝내는 일을 켜요. */
@Configuration
@EnableAsync
public class AsyncConfiguration {
}
