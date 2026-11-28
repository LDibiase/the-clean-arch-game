# Imagen del backend. El contexto de build es backend/.
#
#   docker build -t clean-arch-game-backend backend/

# --- Build: compila los cuatro módulos y arma el jar ejecutable de bootstrap ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Primero lo que casi no cambia (wrapper y poms), para que las dependencias queden en su propia capa
# y no se bajen de nuevo con cada cambio en el código.
COPY mvnw ./
COPY .mvn .mvn
COPY pom.xml ./
COPY domain/pom.xml domain/
COPY application/pom.xml application/
COPY adapters/pom.xml adapters/
COPY bootstrap/pom.xml bootstrap/
RUN ./mvnw -q -B -pl bootstrap -am dependency:go-offline

COPY domain/src domain/src
COPY application/src application/src
COPY adapters/src adapters/src
COPY bootstrap/src bootstrap/src
RUN ./mvnw -q -B -pl bootstrap -am package -DskipTests

# --- Runtime: solo un JRE y el jar, sin usuario root ---
FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home --shell /usr/sbin/nologin juego
WORKDIR /app
COPY --from=build /build/bootstrap/target/bootstrap-*-SNAPSHOT.jar app.jar
USER juego

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
# La aplicación escucha en $PORT (8080 si no está definido): Railway lo inyecta.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
