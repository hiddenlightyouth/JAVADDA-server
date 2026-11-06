package dev.hidly.javadda.batch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 배치 앱이에요. 웹 서버 없이 떠서 공고, 기술 블로그, 공모전을 모으고 새벽 정리 작업을 해요.
 * 모든 모듈의 패키지가 dev.hidly.javadda 아래라서 그 아래를 모두 찾아요(API 모듈은 이 앱에 들어 있지 않아요).
 */
@SpringBootApplication(scanBasePackages = "dev.hidly.javadda")
@EntityScan("dev.hidly.javadda")
@EnableJpaRepositories("dev.hidly.javadda")
@EnableScheduling
public class JavaddaBatchApplication {
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(JavaddaBatchApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.run(args);
    }
}
