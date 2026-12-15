# Imagen de lookIAte (API) para Render.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# lookIAte usa el cliente y los DTO de lookIAte-IA. Render compila cada repo por separado,
# así que esa biblioteca viaja en libs/ (se actualiza con scripts/actualizar-ia.ps1).
COPY libs libs
RUN mvn -q -B install:install-file -Dfile=libs/lookIAte-IA.jar -DpomFile=libs/lookIAte-IA.pom
COPY pom.xml .
COPY src src
# Los tests se corren antes de subir los cambios; acá solo se compila.
RUN mvn -q -B -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
RUN useradd --system app
USER app
WORKDIR /app
COPY --from=build /src/target/lookIAte-0.0.1-SNAPSHOT.jar app.jar
# Ajustes para 512 MB de memoria y poca CPU.
ENV JAVA_TOOL_OPTIONS="-Xmx256m -Xss512k -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
ENV BACKUP_DIR=/tmp/backups
CMD ["java", "-jar", "app.jar"]
