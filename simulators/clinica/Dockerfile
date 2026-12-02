FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY target/*.jar app.jar
COPY pki/medico_cmp_67890.key.pem /opt/pki/medico.key.pem
COPY pki/medico_cmp_67890.cert.pem /opt/pki/medico.cert.pem
ENV FIRMA_MEDICO_KEY=/opt/pki/medico.key.pem
ENV FIRMA_MEDICO_CERT=/opt/pki/medico.cert.pem
EXPOSE 8092
ENTRYPOINT ["java", "-jar", "app.jar"]
