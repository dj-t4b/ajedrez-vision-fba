# Etapa 1: compila el .war
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests \
 && cp "$(find /root/.m2/repository/com/mysql/mysql-connector-j -name 'mysql-connector-j-*.jar' | head -1)" /src/mysql-connector-j.jar

# Etapa 2: WildFly 41 con el .war desplegado.
# La imagen oficial de WildFly usa una base que exige CPUs x86-64-v3 (AVX2); los procesadores
# más antiguos no la arrancan. Por eso se copia la distribución oficial sobre Temurin (Ubuntu).
FROM eclipse-temurin:21-jre
COPY --from=quay.io/wildfly/wildfly:41.0.0.Final-jdk21 /opt/jboss/wildfly /opt/jboss/wildfly

# Datasource JNDI de MySQL administrado por WildFly (la app lo usa con SPRING_DATASOURCE_JNDI_NAME)
COPY --from=build /src/mysql-connector-j.jar /tmp/mysql-connector-j.jar
COPY wildfly/datasource.cli /tmp/datasource.cli
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/datasource.cli \
 && rm -rf /opt/jboss/wildfly/standalone/configuration/standalone_xml_history /tmp/mysql-connector-j.jar

COPY --from=build /src/target/ajedrez.war /opt/jboss/wildfly/standalone/deployments/ajedrez.war
EXPOSE 8080
CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0"]
