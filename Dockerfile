# jar는 CI에서 빌드해요. RUN이 없어서 x86과 ARM 이미지를 에뮬레이션 없이 만들어요.
# 이미지 하나에 API(app.jar)와 배치(batch.jar)를 함께 담고, docker-compose가 어느 jar를 띄울지 정해요.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY javadda-api/build/libs/javadda-server.jar app.jar
COPY javadda-batch/build/libs/javadda-batch.jar batch.jar
USER 65534:65534
EXPOSE 8080
# 컨테이너의 메모리 한도(docker-compose의 mem_limit) 안에서 힙을 정해요.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar"]
CMD ["app.jar"]
