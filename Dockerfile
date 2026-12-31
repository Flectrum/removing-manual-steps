
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn package -DskipTests && mvn dependency:copy-dependencies -DoutputDirectory=target/lib


FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/rental-tracker-*.jar app.jar
COPY --from=build /app/target/lib ./lib
COPY app.db /data/app.db

ENV DB_PATH=/data/app.db
ENV LOG_PATH=/data/app.log
VOLUME /data

CMD ["java", "-cp", "app.jar:lib/*", "tech.kood.rentaltracker.Main"]