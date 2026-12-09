# The backend, one image for every store: the store comes from its settings (DEPLOYMENT 5).
# Build from backend/: docker build -t shop-backend .

FROM maven:3.9-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS build
WORKDIR /build
# The libraries first, in their own layer: a code change does not download them again.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Kept in the layer, not in a cache mount, so CI's layer cache keeps them too.
ENV MAVEN_OPTS=-Dmaven.repo.local=/build/.m2
# Maven Central drops a connection now and then: three tries, then fail
RUN for i in 1 2 3; do ./mvnw -B -ntp -q dependency:resolve dependency:resolve-plugins && exit 0; sleep 10; done; exit 1
COPY src/ src/
# Tests run in CI before an image is built; here only the jar.
RUN ./mvnw -B -ntp -q package -DskipTests \
 && java -Djarmode=tools -jar target/store-*.jar extract --layers --launcher --destination extracted  && mkdir native && cd native  && jar xf ../extracted/dependencies/BOOT-INF/lib/webp-imageio-*.jar "native/Linux/$(uname -m)/libwebp-imageio.so"  && mv native/Linux/*/libwebp-imageio.so . && rm -r native

FROM eclipse-temurin:21-jre-noble@sha256:54999a956a8bf8be9af0052790a6a832bf91a62fad3199fd194c3cc28057fc62
# Ubuntu's security fixes that the base image does not have yet (glibc CVE-2026-136270 in December 2026), so the
# image scan finds nothing fixable; the pinned digest still decides the Java version.
RUN apt-get update \
 && apt-get upgrade -y --no-install-recommends \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# From least to most often changed, so a release mostly sends the last layer.
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./
# The WebP library would unpack this to /tmp and load it from there, but /tmp is mounted without exec.
# In the image it is loaded from the library path instead.
COPY --from=build /build/native/libwebp-imageio.so /usr/lib/
USER 10001:10001
# DEPLOYMENT 1; override with JDK_JAVA_OPTIONS in the store's settings.
ENV JDK_JAVA_OPTIONS="-Xmx320m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError" \
    TZ=UTC
# 8080 the API, 8081 health and metrics. Neither is published (DEPLOYMENT 2).
EXPOSE 8080 8081
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
