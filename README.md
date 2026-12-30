# StayBook

**Plataforma backend de reservas hoteleras construida con Java y Spring Boot.**

StayBook modela un flujo de reservas mediante microservicios independientes: catálogo de hoteles, disponibilidad y reservas, valoraciones, gestión de usuarios y notificaciones asíncronas por correo. El proyecto pone el foco en límites de servicio claros, comunicación HTTP y mensajería, seguridad basada en JWT y contratos REST documentados con OpenAPI.

> Proyecto de portfolio en evolución. Esta documentación distingue las capacidades implementadas de los aspectos que aún requieren trabajo antes de un despliegue productivo.

## Demo

![Demo de registro](docs/media/register.gif)

## Funcionalidades

| Servicio | Responsabilidad |
|---|---|
| **Hotels Service** | Gestiona hoteles, ciudades y servicios; permite buscar hoteles combinando filtros por estrellas, ciudad, comodidades, nombre y disponibilidad de suites. Al seleccionar varias comodidades, exige que el hotel tenga todas; también consulta reseñas para ofrecer detalles y valoraciones agregadas. |
| **Booking Service** | Consulta disponibilidad y gestiona la creación, consulta, confirmación y cancelación de reservas; usa el JWT para asignar el usuario y filtrar las consultas. |
| **Reviews Service** | Gestiona reseñas, proporciona consultas por hotel y resúmenes de valoraciones, y permite listar reseñas con paginación. Crear una reseña requiere JWT y su autor se obtiene del claim `userId`; cada usuario puede crear una reseña por hotel. Leer, actualizar y eliminar una reseña por ID y listar todas requiere JWT; actualizar y eliminar requiere además `ROLE_ADMIN`. Las consultas por hotel y sus resúmenes son públicas. |
| **Auth Service** | Registra usuarios, requiere verificar el correo antes de permitir el inicio de sesión, emite JWT y permite consultar o actualizar el perfil propio. Incluye una consulta interna de resumen de usuario para Notifications, protegida mediante `X-Internal-Api-Key`. |
| **Notifications Service** | Consume eventos de verificación de cuenta y de reserva confirmada o cancelada, registra los eventos procesados y envía correos mediante SMTP. |
| **Gateway Service** | Enruta las solicitudes a los servicios y comprueba los JWT de las rutas protegidas. |
| **Config Server** | Proporciona configuración externa a los servicios que usan Spring Cloud Config. |

## Arquitectura

```mermaid
flowchart LR
    Client[Cliente REST] -->|HTTP; JWT salvo registro, login y verificación| Gateway[Gateway :8090]
    Gateway --> Auth[Auth :8083]
    Gateway --> Hotels[Hotels :8080]
    Gateway --> Booking[Booking :8082]
    Gateway --> Reviews[Reviews :8081]

    Booking -->|HTTP / RestClient| Hotels
    Booking -->|HTTP / RestClient| Reviews
    Hotels -->|HTTP / OpenFeign| Reviews
    Auth -->|evento auth.verify| Rabbit
    Booking -->|eventos confirmados y cancelados| Rabbit[RabbitMQ]
    Rabbit -->|eventos de Auth y Booking| Notifications[Notifications :8084]
    Notifications -->|HTTP / OpenFeign + X-Internal-Api-Key: datos del usuario| Auth
    Notifications --> NotificationsDB[(notifications_db)]
    Notifications -. correo local .-> Mailpit[Mailpit :8025]
    Auth -. caché de perfiles .-> Redis[(Redis :6379)]
    Hotels -. caché de ciudades .-> Redis

    Auth --> AuthDB[(auth_db)]
    Hotels --> HotelsDB[(hotels_db)]
    Booking --> BookingDB[(booking_db)]
    Reviews --> ReviewsDB[(MongoDB reviews_db)]

    Config[Config Server :8888] -. configuración .-> Auth
    Config -. configuración .-> Hotels
    Config -. configuración .-> Booking
    Config -. configuración .-> Reviews
    Config -. configuración .-> Gateway
    Config -. configuración .-> Notifications
```

Cada servicio mantiene su propia base de datos: Reviews usa MongoDB y los demás servicios de dominio usan PostgreSQL. Las entidades JPA pertenecen a sus servicios; la comunicación entre ellos se realiza mediante HTTP o mensajería, no mediante acceso compartido a sus bases de datos. Hotels, Booking, Auth y Notifications gestionan sus esquemas PostgreSQL con migraciones Flyway independientes en `src/main/resources/db/migration`; Hibernate usa `ddl-auto=validate` para comprobarlos. En una base vacía se aplica la migración `V1` del servicio. Para una base existente, hay que comprobar que el esquema coincide antes de registrarlo con un baseline, ya que el baseline de versión 1 marca V1 como aplicada sin ejecutar su SQL. Reviews usa MongoDB y no Flyway. Al registrar una cuenta, Auth la deja sin verificar y publica el evento `auth.verify` después de confirmar la transacción. Notifications consume el evento y envía al usuario un enlace de verificación; el inicio de sesión solo funciona tras completar la verificación. Booking también publica eventos de confirmación y cancelación en RabbitMQ, que Notifications procesa para enviar avisos. Booking obtiene del JWT el usuario asociado a las reservas y usa esa identidad para filtrar las consultas.

El Gateway es el punto de entrada previsto para las API en local. El registro, el inicio de sesión y la verificación de correo están exentos de JWT en el filtro del Gateway; las demás rutas requieren un token Bearer válido. El endpoint de importación de ciudades requiere además el rol `ROLE_ADMIN`. Reviews también aplica autorización cuando se accede directamente al servicio: las consultas por hotel son públicas, la creación requiere JWT y la actualización y eliminación requieren `ROLE_ADMIN`.

## Tecnologías

- **Java 21**, **Spring Boot 3.5.5** y **Spring Cloud 2025.0.0**
- **Maven** como herramienta de compilación y gestión del reactor multimódulo
- **Spring Web**, **Spring Data JPA**, **Spring Data MongoDB**, **Bean Validation**, **PostgreSQL** y **MongoDB**
- **Flyway** para versionar los esquemas PostgreSQL de cada servicio
- **Spring Security** y **JWT** para autenticación y autorización
- **Spring Cloud Gateway** para el enrutamiento de API
- **Spring Cloud OpenFeign** y **Spring `RestClient`** para comunicación HTTP entre servicios
- **RabbitMQ** para publicar y consumir eventos de reserva confirmada o cancelada
- **Redis** para cachear ciudades en Hotels y perfiles de usuario en Auth
- **Mailpit** para capturar correos durante el desarrollo local
- **Resilience4j** para tolerancia a fallos en llamadas remotas
- **Springdoc OpenAPI** para documentar los contratos REST
- **JUnit, Spring Boot Test y H2** para pruebas
- **GitHub Actions y SonarCloud** para análisis automatizado del proyecto

## Servicios y puertos locales

| Componente | Puerto | Base de datos |
|---|---:|---|
| Gateway Service | `8090` | — |
| Auth Service | `8083` | `auth_db` |
| Hotels Service | `8080` | `hotels_db` |
| Reviews Service | `8081` | MongoDB `reviews_db` |
| Booking Service | `8082` | `booking_db` |
| Notifications Service | `8084` (sin API pública) | `notifications_db` |
| Config Server | `8888` | — |

### Actuator

Los servicios publican por HTTP los endpoints `health`, `info` y `metrics` en `/actuator`. Por ejemplo, Hotels ofrece `http://localhost:8080/actuator/health`; los demás puertos son Booking `8082`, Reviews `8081`, Auth `8083`, Notifications `8084`, Gateway `8090` y Config Server `8888`. Gateway expone únicamente `health`; Booking conserva además sus endpoints de circuit breaker (`circuitbreakers` y `circuitbreakerevents`).

`health` no muestra detalles internos. En Auth, Hotels, Booking y Reviews, `info` y `metrics` requieren un JWT válido; `health` se mantiene público para las comprobaciones de disponibilidad. Accede directamente a cada servicio: el Gateway no enruta los endpoints Actuator de los otros servicios. Config Server y Notifications no aplican autenticación JWT a Actuator, así que deben permanecer en redes confiables y no exponerse públicamente.

El detalle de rutas, métodos, autenticación y parámetros está en la [referencia de la API](./docs/api-end-point.md). La arquitectura y las responsabilidades de cada componente se describen en [docs/architecture.md](./docs/architecture.md).

## Compilar y ejecutar pruebas

### Requisitos

- JDK 21
- Maven 3.9 o posterior
- PostgreSQL y MongoDB para ejecutar localmente los servicios de dominio
- Docker Engine o Docker Desktop para ejecutar la infraestructura local y, opcionalmente, todo el entorno con Compose

Desde la raíz del repositorio, Maven puede compilar y probar todos los módulos:

```bash
mvn -B clean verify
```

Como Auth, Hotels, Booking, Reviews, Gateway y Notifications requieren Config Server al arrancar, mantenlo disponible en `http://localhost:8888` antes de ejecutar pruebas que carguen sus contextos de Spring.

Las pruebas de Reviews generan un informe JaCoCo en `reviews-service/target/site/jacoco/`.

Para trabajar en un módulo concreto:

```bash
mvn -pl booking-service test
```

Añade `-am` si también necesitas que Maven compile los módulos del reactor requeridos por el módulo seleccionado:

```bash
mvn -pl booking-service -am test
```

## Ejecución local para desarrollo

La forma recomendada para desarrollar un microservicio es ejecutar el código Java directamente con Maven y usar Docker Compose para las dependencias externas. Así no es necesario construir una imagen ni se puede ejecutar accidentalmente un JAR antiguo:

1. Crea un `.env` local a partir de las variables necesarias por [compose.yaml](./compose.yaml). No guardes contraseñas ni secretos reales en el repositorio.
2. Inicia las dependencias que necesites. Por ejemplo, para Auth:

   ```bash
   docker compose up -d auth-db rabbitmq redis
   ```

   Para Booking, añade `booking-db` y, si la funcionalidad llama a otros servicios, inicia también `hotels-db` y `reviews-db`. Las bases de datos publican sus puertos locales en `54322` (PostgreSQL Hotels), `27017` (MongoDB Reviews), `54324` (PostgreSQL Booking), `54325` (PostgreSQL Auth) y `54326` (PostgreSQL Notifications). Redis publica `6380` y RabbitMQ `5672`.

3. Inicia Config Server desde la raíz:

   ```bash
   mvn -pl configserver-service spring-boot:run
   ```

4. En otra terminal, inicia el microservicio que estés modificando:

   ```bash
   mvn -pl auth-service spring-boot:run
   ```

Auth, Hotels, Booking, Reviews, Gateway y Notifications importan la configuración del Config Server de forma obligatoria: inicia Config Server antes que esos servicios y configura `CONFIG_SERVER_URL` si no está en `http://localhost:8888`. La configuración de dominio está en `configserver-service/src/main/resources/config-repo/`. Cuando un servicio se ejecuta con Maven en el host, `SPRING_DATASOURCE_URL` debe apuntar a `localhost` y al puerto publicado por Compose; el Compose usa nombres de servicio y puertos internos únicamente para los contenedores. Auth, Hotels, Booking, Reviews y Gateway deben utilizar el mismo `JWT_SECRET` para emitir y validar tokens; Reviews valida la firma HS256 y lee del JWT los claims `userId` y `role`. Consulta la [guía de configuración JWT](./docs/JWT-DEV.md).

Notifications consulta directamente a Auth mediante OpenFeign para obtener los datos del usuario al procesar confirmaciones y cancelaciones de reservas. Envía la cabecera `X-Internal-Api-Key`, y Auth la valida antes de permitir `/internal/users/{userId}`. Configura la misma variable `INTERNAL_API_KEY` en ambos servicios; una clave ausente o incorrecta produce HTTP 401 y el evento de RabbitMQ puede agotar sus reintentos.

Reviews obtiene su URI de MongoDB mediante `SPRING_DATA_MONGODB_URI`. Si ejecutas Reviews con Maven en el host, la URI debe apuntar a `localhost:27017`; dentro de Compose, el host de MongoDB es `reviews-db`. En ambos casos debe ser una URI válida que empiece por `mongodb://` o `mongodb+srv://`.

Auth y Hotels se conectan al Redis local mediante `REDIS_HOST` (por defecto, `localhost`) y `REDIS_PORT` (`6380` cuando Redis se ejecuta con el Compose actual). RabbitMQ usa `localhost:5672` desde los servicios ejecutados con Maven. No expongas estos servicios públicamente ni guardes sus credenciales en el repositorio.

Para ejecutar todo el entorno en contenedores, primero genera los JAR porque los Dockerfiles copian los artefactos desde `target/`:

```bash
mvn -B package -DskipTests
docker compose build
docker compose up -d
```

Después de modificar código, repite el `package` antes de reconstruir la imagen correspondiente. El Dockerfile de Reviews prepara `/app/logs` con permisos para `appuser`, que necesita escribir el archivo configurado por Logback. Para el desarrollo diario es preferible el flujo híbrido anterior.

### Caché Redis

Redis se utiliza como caché, no como fuente principal de datos. PostgreSQL continúa siendo la fuente de verdad y las entradas de caché tienen expiración:

| Servicio | Cachés | TTL | Invalidación |
|---|---|---:|---|
| Hotels | `cities` por ID y `citiesByName` por nombre normalizado | 30 minutos | Actualizar o eliminar una ciudad |
| Auth | `users` por email normalizado y `usersbooking` por ID | 5 minutos | Actualizar el perfil; se elimina el email anterior cuando cambia |

Hotels normaliza los nombres de ciudad eliminando espacios y sin distinguir mayúsculas y minúsculas. Auth guarda únicamente DTOs de respuesta, sin contraseñas. Las operaciones de actualización y eliminación invalidan las entradas afectadas para evitar devolver datos obsoletos.

## Documentación interactiva

Con cada servicio iniciado, Swagger UI está disponible en:

| Servicio | URL local |
|---|---|
| Hotels | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| Booking | [http://localhost:8082/swagger-ui](http://localhost:8082/swagger-ui) |
| Reviews | [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html) |
| Auth | [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html) |

Los contratos OpenAPI fuente están organizados dentro de `src/main/resources/api/` en cada servicio.

## Infraestructura local

El archivo [compose.yaml](./compose.yaml) define la infraestructura y, opcionalmente, los siete servicios de StayBook:

| Componente | Puerto local | Uso |
|---|---:|---|
| RabbitMQ | `5672` | Conexión AMQP de los servicios |
| RabbitMQ Management | `15672` | Panel de administración |
| PostgreSQL Hotels | `54322` | Base `hotels_db` |
| MongoDB Reviews | `27017` | Base `reviews_db` |
| PostgreSQL Booking | `54324` | Base `booking_db` |
| PostgreSQL Auth | `54325` | Base `auth_db` |
| PostgreSQL Notifications | `54326` | Base `notifications_db` |
| Mailpit SMTP | `1025` | Captura de correo SMTP |
| Mailpit Web | `8025` | Bandeja local de correos |
| Redis | `6380` | Caché de ciudades y perfiles |

Para procesar eventos, inicia Notifications además de esta infraestructura y de Booking. Notifications consume la cola `notifications.booking.events`, enlazada al exchange `booking.events.exchange` para las claves `booking.confirmed` y `booking.cancelled`. No expone rutas REST ni se enruta desde Gateway; consulta la [descripción de arquitectura](./docs/architecture.md) y el [contrato de mensajería](./docs/api-end-point.md). La comunicación HTTP de Notifications con Auth requiere que `INTERNAL_API_KEY` esté configurada con el mismo valor en ambos servicios.

Para detener los contenedores sin borrar sus volúmenes:

```bash
docker compose stop
```

Para eliminarlos conservando los volúmenes:

```bash
docker compose down
```

No uses `down -v` salvo que quieras borrar también los datos persistidos de RabbitMQ y PostgreSQL.

## Automatización y estado del despliegue

El workflow de [SonarCloud](./.github/workflows/sonar.yml) inicia Config Server para las pruebas, ejecuta `mvn verify` y el análisis estático al actualizar `main` o abrir/actualizar un pull request. Para que el análisis remoto funcione, el repositorio debe tener configurado `SONAR_TOKEN` como secreto de GitHub Actions.

El workflow de [publicación de imágenes](./.github/workflows/publish-images.yml) verifica el reactor Maven y publica en GitHub Container Registry (GHCR) una imagen por servicio cuando hay un push a `main` o se crea un tag `v*`. Los pull requests ejecutan la verificación, pero no publican imágenes. GHCR no requiere un secreto adicional: el workflow usa `GITHUB_TOKEN` con permiso de escritura limitado al job de publicación. La guía de [desarrollo y validación](./docs/development.md#publicar-imágenes-docker) explica las etiquetas, cómo descargar una imagen y qué revisar antes de usarla en otro entorno.

Las imágenes publicadas contienen los siete servicios de StayBook; PostgreSQL, Redis, RabbitMQ y Mailpit siguen siendo dependencias externas y no se publican desde este workflow. La visibilidad inicial de los paquetes de GHCR puede ser privada: revisa los ajustes del paquete antes de compartirlo o desplegarlo desde otro entorno.

Ya existen migraciones Flyway iniciales para Hotels, Booking, Auth y Notifications. Antes de un despliegue productivo todavía hay que validar esas migraciones y el procedimiento de baseline para bases existentes, además de definir gestión segura de secretos y una orquestación completa del entorno. Más notas y decisiones están en la carpeta [docs](./docs/).

## Autor

**Alejandro Moya Ruiz**

Desarrollo backend · Java · Spring Boot · Microservicios
