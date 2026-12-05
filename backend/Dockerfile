# Build
FROM maven:3.9-eclipse-temurin-26 AS build
WORKDIR /src
COPY .mvn ./.mvn
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests -Djacoco.skip=true

# Runtime
FROM eclipse-temurin:25-jre
# Tesseract with the Portuguese model reads the text of prints (RF05), offline
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates tesseract-ocr tesseract-ocr-por \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --uid 10001 app \
    && mkdir -p /data && chown app:app /data
USER app
# Claude Code CLI for the AI (docs/02-design.md §9), signed in by CLAUDE_CODE_OAUTH_TOKEN or ANTHROPIC_API_KEY;
# without either, the app works without AI
RUN curl -fsSL https://claude.ai/install.sh | bash -s stable
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
ENV TZ=America/Sao_Paulo \
    FILES_DIR=/data \
    PATH="/home/app/.local/bin:${PATH}" \
    DISABLE_AUTOUPDATER=1 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -Duser.timezone=America/Sao_Paulo"
EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8081/api/actuator/health/readiness | grep -q UP || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
