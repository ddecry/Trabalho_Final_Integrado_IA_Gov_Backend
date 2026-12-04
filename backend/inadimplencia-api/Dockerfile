# Build em duas etapas: compila com Maven e roda só com o JRE (imagem menor).
# O contexto do build é a RAIZ do repositório, porque o pom.xml copia as
# regras de qualidade de ml/inadimplencia-model/regras para dentro do jar.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app/backend/inadimplencia-api
COPY backend/inadimplencia-api/.mvn .mvn
COPY backend/inadimplencia-api/mvnw backend/inadimplencia-api/pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY ml/inadimplencia-model/regras /app/ml/inadimplencia-model/regras
COPY backend/inadimplencia-api/src src
RUN ./mvnw -q package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/backend/inadimplencia-api/target/*.jar app.jar
# Limita a memória porque o plano gratuito do Render tem 512 MB
ENV JAVA_OPTS="-Xmx350m"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
