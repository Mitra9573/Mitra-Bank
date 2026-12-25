# ==========================================
# STAGE 1: BUILD APPLICATION
# ==========================================

FROM maven:3.10.2-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml ./

COPY src ./src

RUN mvn -B clean package -DskipTests

# ==========================================
# STAGE 2: RUNTIME
# ==========================================

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 10000

ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]