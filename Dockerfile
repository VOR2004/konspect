FROM gradle:9.0.0-jdk21 AS build

WORKDIR /home/gradle/project
COPY --chown=gradle:gradle build.gradle.kts settings.gradle.kts ./
COPY --chown=gradle:gradle src/main ./src/main
RUN --mount=type=cache,id=konspect-gradle,target=/home/gradle/.gradle,uid=1000,gid=1000,sharing=locked \
    gradle --gradle-user-home /home/gradle/.gradle \
    --no-daemon --console=plain installDist

FROM eclipse-temurin:21-jre-jammy

RUN apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg fonts-dejavu-core ca-certificates \
    && apt-get clean \
    && groupadd --gid 10001 konspect \
    && useradd --uid 10001 --gid konspect --no-create-home --home-dir /opt/konspect konspect

COPY --from=build --chown=konspect:konspect /home/gradle/project/build/install/konspect /opt/konspect
WORKDIR /opt/konspect
USER konspect

ENV PORT=8080 \
    APP_MODE=web \
    YDB_AUTH_MODE=metadata \
    APP_TIMEZONE=Europe/Moscow

EXPOSE 8080
ENTRYPOINT ["/opt/konspect/bin/konspect"]
