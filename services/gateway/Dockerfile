FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY target/*.jar app.jar
COPY pki/ca.cert.pem /opt/pki/ca.cert.pem
ENV FIRMA_CA_PEM=/opt/pki/ca.cert.pem
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
