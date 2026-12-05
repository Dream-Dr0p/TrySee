# 视探后端 · 多阶段构建
# 构建：docker build -t vt-backend ./services/vt-server
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# 先只拷 POM，尽量让依赖层缓存可复用
COPY pom.xml ./
COPY vt-domain/pom.xml vt-domain/pom.xml
COPY vt-application/pom.xml vt-application/pom.xml
COPY vt-infrastructure/pom.xml vt-infrastructure/pom.xml
COPY vt-web/pom.xml vt-web/pom.xml
RUN mvn -B -q -DskipTests dependency:go-offline || true

COPY . .
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S vt && adduser -S vt -G vt
COPY --from=build /build/vt-web/target/vt-web-*.jar /app/app.jar

USER vt
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
