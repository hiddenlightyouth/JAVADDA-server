# jar는 CI에서 빌드해요. RUN이 없어서 x86과 ARM 이미지를 에뮬레이션 없이 만들어요.
# 멀티 모듈이라 실행 jar는 javadda-api 모듈에서만 나와요.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY javadda-api/build/libs/javadda-server.jar app.jar
USER 65534:65534
EXPOSE 8080
# MariaDB, Redis와 같은 서버에서 돌아서 메모리의 절반만 써요.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]
