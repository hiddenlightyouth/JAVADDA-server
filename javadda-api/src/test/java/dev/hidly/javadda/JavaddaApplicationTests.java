package dev.hidly.javadda;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// 띄울 때 모으기가 돌면 실제 사이트와 AI를 부르니 시험에서는 꺼요.
@SpringBootTest(properties = { "crawl.enabled=false", "crawl.on-startup=false" })
class JavaddaApplicationTests {

    @Test
    void contextLoads() {
    }

}
