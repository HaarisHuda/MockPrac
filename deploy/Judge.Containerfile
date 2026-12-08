FROM docker.io/library/eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY src/ .
RUN javac -encoding UTF-8 -d /classes *.java

FROM docker.io/library/eclipse-temurin:17-jdk
WORKDIR /lab
COPY --from=build /classes classes/
COPY lib/ lib/
COPY --chown=65532:65532 problems/ problems/
RUN mkdir /lab/tmp
USER 65532:65532
ENTRYPOINT ["java","-Xmx48m","-cp","classes:lib/*","HostedJudge"]
