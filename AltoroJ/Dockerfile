# Build the war first: ./mvnw clean verify
# The code uses javax.servlet, so it needs Tomcat 9 or older.
FROM tomcat:9-jre17-temurin

# The app is insecure on purpose, so it does not run as root.
RUN useradd --create-home altoro \
 && mkdir /home/altoro/altoro \
 && chown -R altoro /home/altoro/altoro conf logs temp webapps work
USER altoro

COPY target/altoromutual.war webapps/
