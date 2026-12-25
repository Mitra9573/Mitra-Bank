# ==========================================
# MITRA BANK - BUILD STAGE
# ==========================================

# FROM maven:3.10.2-eclipse-temurin-21 AS build
# WORKDIR /app

# Copy Maven wrapper

# COPY .mvn/ .mvn/

# COPY mvnw pom.xml ./

# Set executable permission

# RUN sed -i 's/\r$//' mvnw && chmod +x mvnw


# ==========================================
# STAGE 1: BUILD APPLICATION
# ==========================================

FROM maven:3.10.2-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml ./

COPY src ./src

RUN mvn -B clean package -DskipTests
# Copy Spring Boot source code

COPY src ./src

# Build Spring Boot JAR

RUN ./mvnw -B clean package -DskipTests

# ==========================================
# MITRA BANK - RUNTIME STAGE
# ==========================================

FROM eclipse-temurin:21-jre

WORKDIR /app

# Copy generated JAR file

COPY --from=build /app/target/*.jar app.jar

# Render application port

EXPOSE 10000

# Start Spring Boot

ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]