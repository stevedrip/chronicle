FROM openjdk:17-bullseye

ARG TARGET
ARG SCALA_VERSION
ARG VERSION
ENV VERSION=${VERSION}

ADD "https://github.com/com-lihaoyi/Ammonite/releases/download/3.0.0-M0/3.3-3.0.0-M0-49-151446c5" /usr/local/bin/amm
RUN echo "8be10449d8cbd41215631080bf1055c1f071f23e1c7b32c5a9c503a709a8e348  /usr/local/bin/amm" | sha256sum --check --status
RUN chmod 755 /usr/local/bin/amm

RUN apt update && \
  DEBIAN_FRONTEND=noninteractive apt install -y --no-install-recommends \
    postgresql-client

RUN useradd -ms /bin/bash app
USER app
WORKDIR /home/app

COPY script/docker/bashrc ./.bashrc

RUN mkdir .ammonite
COPY script/docker/predef.sc .ammonite/

COPY ./README.md .
COPY ./benchmark/README.md README_BENCHMARK.md
COPY ./core/README.md README_CORE.md
COPY ./reader/README.md README_READER.md
COPY ./writer/README.md README_WRITER.md
COPY ./writer/src/main/scala/chronicle/migrator/migrations/README.md README_MIGRATIONS.md

RUN bash -c "[ -n $VERSION ] && echo $VERSION > REVISION"

COPY ${TARGET}/target/scala-${SCALA_VERSION}/chronicle-${TARGET}.jar app.jar

CMD ["java", "-jar", "app.jar"]
