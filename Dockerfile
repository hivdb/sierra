# Stage 1: Install postalign
# PyPI has prebuilt wheels for amd64 and arm64, so no compiler is needed.
# Keep the Debian release of this image (glibc 2.36) older than the Ubuntu
# release of the runtime image (glibc 2.39), because Python is copied there.
FROM python:3.13-slim-bookworm AS postalign-installer
ARG POSTALIGN_VERSION=0.3.2
RUN pip install --no-cache-dir --only-binary post-align post-align==${POSTALIGN_VERSION}

# Stage 2: Build minimap2 (prebuilt for amd64, source build for arm64)
# Compiling from source under QEMU x86_64 emulation triggers gcc segfaults,
# so we use the upstream prebuilt amd64 binary and compile from source only for arm64.
FROM debian:bookworm-slim AS minimap2-builder
# NOTE: MiniMap2 >= 2.19 needs --no-long-join in the minimap2Opts of
# hivfacts (data/alignment-config_hiv*.yml), otherwise one end of a sequence
# with a long gap may be lost. PostAlignAlignerTest covers this.
ARG MINIMAP2_VERSION=2.30
ARG TARGETARCH
RUN apt-get -q update && apt-get install -qqy --no-install-recommends curl ca-certificates bzip2 && \
    if [ "${TARGETARCH}" = "amd64" ]; then \
        cd /tmp && \
        curl -sSL https://github.com/lh3/minimap2/releases/download/v${MINIMAP2_VERSION}/minimap2-${MINIMAP2_VERSION}_x64-linux.tar.bz2 -o minimap2.tar.bz2 && \
        tar jxf minimap2.tar.bz2 && \
        cp minimap2-${MINIMAP2_VERSION}_x64-linux/minimap2 /usr/local/bin/minimap2; \
    else \
        apt-get install -qqy --no-install-recommends make gcc zlib1g-dev libbz2-dev && \
        cd /tmp && \
        curl -sSL https://github.com/lh3/minimap2/archive/v${MINIMAP2_VERSION}.tar.gz -o minimap2.tar.gz && \
        tar zxf minimap2.tar.gz && \
        cd minimap2-${MINIMAP2_VERSION} && \
        make arm_neon=1 aarch64=1 && \
        cp minimap2 /usr/local/bin/minimap2; \
    fi

# The WAR is architecture-independent, so the Gradle stages run natively on the
# build machine ($BUILDPLATFORM). This keeps multi-platform releases from running
# Gradle under emulation.

# Stage 3: Cache Gradle dependencies
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-noble AS dependencies-installer
COPY gradlew build.gradle settings.gradle /sierra/
COPY gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.properties /sierra/gradle/wrapper/
COPY sierra-core/build.gradle /sierra/sierra-core/build.gradle
COPY sierra-graphql/build.gradle /sierra/sierra-graphql/build.gradle
COPY asi_interpreter/build.gradle /sierra/asi_interpreter/build.gradle
COPY hivfacts/hivfacts-java/build.gradle /sierra/hivfacts/hivfacts-java/build.gradle
WORKDIR /sierra
RUN /sierra/gradlew dependencies

# Stage 4: Build the Sierra WAR
FROM --platform=$BUILDPLATFORM dependencies-installer AS builder
COPY sierra-core /sierra/sierra-core
COPY sierra-graphql /sierra/sierra-graphql
COPY asi_interpreter /sierra/asi_interpreter
COPY hivfacts /sierra/hivfacts
COPY src /sierra/src
RUN /sierra/gradlew assemble
RUN mv build/libs/sierra-*.war build/libs/sierra.war

# Test image, used by `make test` and the GitHub workflow
# (docker build --target ci). It is not part of the runtime image.
FROM dependencies-installer AS ci
RUN apt-get -q update && apt-get install -qqy --no-install-recommends git && rm -rf /var/lib/apt/lists/*
COPY --from=minimap2-builder /usr/local/bin/minimap2 /usr/local/bin/minimap2
COPY --from=postalign-installer /usr/local/bin/python3.13 /usr/local/bin/python3.13
COPY --from=postalign-installer /usr/local/lib/python3.13 /usr/local/lib/python3.13
COPY --from=postalign-installer /usr/local/lib/libpython3.13.so.1.0 /usr/local/lib/
RUN ldconfig
COPY --from=postalign-installer /usr/local/bin/postalign /usr/local/bin/postalign

# Stage 5: Runtime image
FROM eclipse-temurin:25-jre-noble

# Install Tomcat
ARG TOMCAT_VERSION=10.1.63
RUN apt-get -q update && \
    apt-get install -qqy --no-install-recommends curl && \
    cd /tmp && \
    curl -sSL https://archive.apache.org/dist/tomcat/tomcat-10/v${TOMCAT_VERSION}/bin/apache-tomcat-${TOMCAT_VERSION}.tar.gz -o tomcat.tar.gz && \
    tar zxf tomcat.tar.gz && \
    mkdir -p /usr/share/tomcat10 && \
    mv apache-tomcat-${TOMCAT_VERSION} /usr/share/tomcat10/ && \
    ln -s /usr/share/tomcat10/apache-tomcat-${TOMCAT_VERSION} /usr/share/tomcat && \
    rm -rf /usr/share/tomcat/webapps/* && \
    chmod +x /usr/share/tomcat/bin/*.sh && \
    cp /usr/share/tomcat/conf/web.xml /root/web.dev.xml && \
    cp /usr/share/tomcat/conf/web.xml /root/web.prod.xml && \
    sed -i 's/<Context>/<Context privileged="true">/' /usr/share/tomcat/conf/context.xml && \
    rm -rf /tmp/* /var/lib/apt/lists/*

ENV CATALINA_OPTS="-Xms1024M -Xmx3584M -XX:+UseG1GC -XX:MaxHeapFreeRatio=30 -XX:MinHeapFreeRatio=10"
ENV LC_ALL=C.UTF-8
ENV LANG=C.UTF-8

COPY --from=minimap2-builder /usr/local/bin/minimap2 /usr/local/bin/minimap2

# Copy postalign and its Python runtime
COPY --from=postalign-installer /usr/local/bin/python3.13 /usr/local/bin/python3.13
COPY --from=postalign-installer /usr/local/lib/python3.13 /usr/local/lib/python3.13
COPY --from=postalign-installer /usr/local/lib/libpython3.13.so.1.0 /usr/local/lib/
RUN ldconfig
COPY --from=postalign-installer /usr/local/bin/postalign /usr/local/bin/postalign

COPY docker/tomcat-entrypoint.sh /usr/bin/entrypoint
COPY --from=builder /sierra/build/libs/sierra.war /usr/share/tomcat/webapps/

EXPOSE 8080
ENTRYPOINT ["/usr/bin/entrypoint"]
