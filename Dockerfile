# ==============================================================================
# Locaflix Production Multi-Stage Container Image
# Stage 1: Build @locaflix/core-sdk + React 19 @locaflix/web static bundle
# Stage 2: Package Java 25 LTS / Spring Boot 4.1.x server with embedded Web UI
# Stage 3: Minimal Eclipse Temurin 25 JRE + FFmpeg/FFprobe runtime (non-root)
# ==============================================================================

FROM node:24-alpine AS web-builder
WORKDIR /workspace

COPY package.json package-lock.json tsconfig.base.json ./
COPY packages/core-sdk/package.json packages/core-sdk/tsconfig.json packages/core-sdk/tsconfig.build.json ./packages/core-sdk/
COPY apps/web/package.json apps/web/tsconfig.json apps/web/vite.config.ts ./apps/web/
COPY apps/mobile/package.json ./apps/mobile/
COPY apps/tv/package.json ./apps/tv/
COPY e2e/package.json ./e2e/

RUN npm ci --ignore-scripts

COPY packages/core-sdk/src ./packages/core-sdk/src
COPY apps/web/index.html apps/web/src ./apps/web/

RUN npm run build:sdk && npm run build:web

# ------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS server-builder
WORKDIR /workspace/server

COPY server/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline

COPY server/src ./src
COPY --from=web-builder /workspace/apps/web/dist ./src/main/resources/static

RUN mvn -B -DskipTests package

# ------------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-noble AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg curl ca-certificates \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system locaflix \
    && useradd --system --gid locaflix --create-home --home-dir /app locaflix

WORKDIR /app
COPY --from=server-builder /workspace/server/target/locaflix-server-*.jar /app/locaflix-server.jar

RUN mkdir -p /data /data/scratch /media/movies /media/series \
    && chown -R locaflix:locaflix /app /data

USER locaflix

ENV LOCAFLIX_PORT=8080 \
    LOCAFLIX_DB_PATH=/data/locaflix.db \
    LOCAFLIX_FFMPEG_BIN=ffmpeg \
    LOCAFLIX_MDNS_ENABLED=false \
    JAVA_OPTS="-XX:+UseZGC -XX:MaxRAMPercentage=75.0"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
    CMD curl -fsS http://127.0.0.1:${LOCAFLIX_PORT}/api/v1/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java --enable-preview --enable-native-access=ALL-UNNAMED $JAVA_OPTS -jar /app/locaflix-server.jar --locaflix.media.library-paths[0]=/media/movies --locaflix.media.library-paths[1]=/media/series --locaflix.media.scratch-dir=/data/scratch"]
