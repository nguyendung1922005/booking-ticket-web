# ===== Stage 1: build jar (Maven + JDK 17, khớp java.version trong pom.xml) =====
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder
WORKDIR /app

# Cache dependency trước để build lại nhanh hơn
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B \
    && cp $(ls target/ticket-booking-system-*.jar | grep -v '\.original$' | head -n 1) /app/app.jar

# ===== Stage 2: runtime nhẹ (JRE 17 Alpine) =====
FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache tzdata \
    && addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
COPY --from=builder /app/app.jar /app/app.jar
RUN chown appuser:appgroup /app/app.jar
USER appuser

ENV TZ=Asia/Ho_Chi_Minh
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Duser.timezone=Asia/Ho_Chi_Minh"

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
