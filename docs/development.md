# Desarrollo y validación

Esta guía documenta cómo validar los módulos y qué tener en cuenta al trabajar con inicialización de datos, pruebas y cambios de esquema. Los comandos se ejecutan desde la raíz del repositorio.

## Inicialización de datos

Los datos de ejemplo se encuentran en recursos de aplicación:

| Servicio | Script | Configuración actual |
|---|---|---|
| Hotels Service | `hotels-service/src/main/resources/data.sql` | Está en recursos; la configuración principal no activa SQL init. El perfil de pruebas establece `spring.sql.init.mode=always`. |
| Booking Service | `booking-service/src/main/resources/data.sql` | Datos de disponibilidad de ejemplo; los perfiles de prueba activan SQL init. |

Los archivos `application-test.properties` de Hotels, Booking y Auth configuran una base de datos H2 en memoria y establecen `spring.sql.init.mode=always`. Algunos tests activan explícitamente el perfil `test`; cuando cargan esos ajustes, Spring puede ejecutar los scripts SQL disponibles en `src/main/resources`, lo que puede interferir con pruebas que esperan una base vacía. Notifications configura H2 en `src/test/resources/application.properties`, con `ddl-auto=create-drop` y Flyway desactivado, y desactiva el inicio automático del listener RabbitMQ. Sus pruebas unitarias no necesitan servicios externos; la prueba de integración de configuración inicia RabbitMQ con Testcontainers cuando Docker está disponible y se omite si no lo está.

Reviews usa MongoDB, no H2 ni inicialización SQL. El test de carga del contexto configura una URI válida y desactiva la creación automática de índices, por lo que comprueba el cableado de Spring sin necesitar un MongoDB real. Los tests del repositorio sí arrancan MongoDB 7.0 con Testcontainers y configuran dinámicamente la URI del contenedor.

Como excepción deliberada, `HotelRepositoryTest` desactiva la inicialización SQL con `@DataJpaTest(properties = "spring.sql.init.mode=never")`.

### Criterios recomendados

- Usar `spring.sql.init.mode=never` como valor por defecto en los perfiles de prueba.
- Mantener fixtures específicos de pruebas en `src/test/resources` y cargarlos explícitamente con `@Sql` cuando corresponda.
- Si un servicio necesita datos de demostración al iniciarse localmente, habilitar esa carga en una configuración o perfil de desarrollo explícito, en lugar de depender de ella en todos los entornos.
- Al investigar errores de unicidad o resultados inesperados, comprobar qué perfil está activo y si se ejecutan scripts de inicialización antes de cada prueba.

Hotels, Booking, Auth y Notifications configuran H2 para sus pruebas. H2 facilita pruebas rápidas, pero no reproduce necesariamente todas las diferencias de PostgreSQL. El test del repositorio de Reviews usa MongoDB con Testcontainers y se omite si Docker no está disponible; el test de contexto no necesita una base MongoDB en ejecución. Notifications también tiene una prueba de integración de RabbitMQ con Testcontainers; requiere Docker y se omite si Docker no está disponible.

## Manejo de errores HTTP

Hotels, Booking, Reviews y Auth tienen su propio `GlobalExceptionHandler`. Los manejadores son locales a cada servicio y devuelven respuestas basadas en `ProblemDetail`, pero los errores concretos y sus códigos HTTP dependen de las excepciones que maneja cada uno.

Hotels incluye un caso explícito para `MethodArgumentTypeMismatchException`: cuando un parámetro de ruta tipado recibe un valor que no se puede convertir, responde con HTTP 400 y un `ProblemDetail`. No se debe asumir que los demás servicios tienen el mismo tratamiento para ese error; al incorporar un caso equivalente, añádase al manejador del servicio correspondiente y cúbrase con una prueba.

Al ampliar el manejo de errores:

- Mantener la lógica dentro del servicio dueño del endpoint, evitando acoplar microservicios independientes.
- Preservar los códigos HTTP adecuados para el dominio y una estructura de respuesta coherente.
- Añadir pruebas para el estado HTTP y el cuerpo devuelto, tanto en casos esperados como en errores de validación.

## Ejecutar las pruebas

Las pruebas que cargan el contexto de Auth, Hotels, Booking, Reviews, Gateway o Notifications requieren Config Server disponible en `http://localhost:8888`, igual que la ejecución normal de esos servicios. Inícialo con `mvn -pl configserver-service spring-boot:run` antes de ejecutar los comandos siguientes.

Desde la raíz, se puede validar cada módulo por separado:

```bash
mvn -pl hotels-service test
mvn -pl booking-service test
mvn -pl reviews-service test
mvn -pl auth-service test
mvn -pl gateway-service test
mvn -pl configserver-service test
mvn -pl notifications-service test
```

Para ejecutar las pruebas de todo el reactor Maven:

```bash
mvn test
```

Si un módulo requiere compilar módulos del mismo reactor de los que depende, añadir `-am` al comando selectivo, por ejemplo:

```bash
mvn -pl booking-service -am test
```

Ante una violación de unicidad o una prueba que encuentra datos inesperados, comprobar primero la configuración del perfil y, cuando corresponda, la ejecución de `data.sql`. Para evitar dependencia entre pruebas, cada una debería crear los datos que necesita y no depender del orden de ejecución.

## Desarrollo local

Para desarrollar un servicio, ejecuta el código Java con Maven y deja en Docker las dependencias externas. No es necesario construir una imagen Docker después de cada cambio:

```bash
# Dependencias de Auth; adapta la lista al servicio que estés desarrollando
docker compose up -d auth-db rabbitmq redis

# Terminal independiente
mvn -pl configserver-service spring-boot:run

# Terminal independiente
mvn -pl auth-service test
mvn -pl auth-service spring-boot:run
```

Si el servicio modificado realiza llamadas HTTP o publica eventos, inicia también las bases de datos y servicios que necesite. Para los procesos Java ejecutados en el host, usa `localhost` y los puertos publicados por [compose.yaml](../compose.yaml): `54322` a `54326` para PostgreSQL, `6380` para Redis y `5672` para RabbitMQ. El `.env` de Compose no se carga automáticamente en una ejecución local de Maven o VS Code: configura también allí las variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. Dentro de Compose se usan los nombres de servicio y los puertos internos, por lo que no se deben copiar esas URLs entre ambos modos de ejecución.

Si ejecutas Reviews con Maven en el host, configura `SPRING_DATA_MONGODB_URI` para MongoDB en `localhost:27017`. Dentro de Compose, Reviews usa el host `reviews-db`; el URI debe empezar por `mongodb://` o `mongodb+srv://`.

El archivo `.env` utilizado por Compose es local y no debe contenerse en Git. Configura los usuarios, contraseñas, nombres de base de datos y `JWT_SECRET` mediante variables de entorno. Auth, Hotels, Booking y Gateway deben compartir el mismo `JWT_SECRET`.

Como alternativa, se puede ejecutar todo en contenedores:

```bash
mvn -B package -DskipTests
docker compose build
docker compose up -d
```

Los Dockerfiles actuales copian JARs de `target/`, por lo que hay que repetir `mvn package` después de cada cambio antes de reconstruir la imagen. Este modo es útil para validar el empaquetado y la topología completa, pero no es el flujo más rápido para editar código.

## Publicar imágenes Docker

El workflow [publish-images.yml](../.github/workflows/publish-images.yml) publica en GitHub Container Registry (GHCR) una imagen por cada servicio: `auth-service`, `booking-service`, `configserver-service`, `gateway-service`, `hotels-service`, `notifications-service` y `reviews-service`.

### Cuándo publica

- En pull requests hacia `main`, ejecuta `mvn -B verify`; no inicia sesión en GHCR ni publica imágenes.
- En pushes a `main` y en tags cuyo nombre empieza por `v`, primero verifica el reactor Maven y, solo si pasa, publica las imágenes.
- Antes de las pruebas, el workflow inicia Config Server en el runner; varios servicios requieren esa configuración al cargar sus contextos de Spring.
- Cada imagen recibe la etiqueta de rama o tag y una etiqueta `sha-<commit>`; los pushes a la rama por defecto también actualizan `latest`. `latest` y la etiqueta de rama son referencias móviles: para despliegues repetibles, fija la versión o, mejor aún, el digest de la imagen.
- El workflow adjunta metadatos de procedencia y SBOM (inventario de componentes) a las imágenes. La matriz construye las siete imágenes en paralelo reutilizando la caché de Buildx.

### Configuración y acceso

No hace falta crear un token de Docker Hub ni guardar credenciales del registro. GitHub Actions inicia sesión en `ghcr.io` con `GITHUB_TOKEN`; únicamente el job de publicación recibe `packages: write`, mientras que el resto del workflow conserva permisos de solo lectura. Comprueba en la configuración del repositorio que **Settings → Actions → General → Workflow permissions** permite los permisos definidos por el workflow.

La primera publicación puede dejar cada paquete privado. Para descargarlo desde una máquina o un entorno externo, inicia sesión con una identidad autorizada y un token con permiso de lectura de paquetes, y revisa la visibilidad en **GitHub → Packages → paquete → Package settings**. No incluyas tokens ni contraseñas en el repositorio, argumentos guardados o logs.

Por ejemplo, tras un push a `main`:

```bash
docker pull ghcr.io/alexmruiz/staybook-hotels-service:main
docker pull ghcr.io/alexmruiz/staybook-hotels-service:sha-<commit>
```

La segunda etiqueta es específica del commit y es preferible a `latest` para identificar exactamente qué código se desplegó. Para un release, crea y publica un tag versionado después de integrar el cambio, por ejemplo `v1.2.0`; revisa las imágenes y sus pruebas antes de promoverlas a un entorno persistente.

### Consideraciones para despliegue

- Las imágenes de aplicación no incluyen bases de datos, Redis, RabbitMQ ni Mailpit. Configura esos servicios por separado; no pongas credenciales, `JWT_SECRET` ni datos persistentes dentro de la imagen.
- Los Dockerfiles actuales copian JARs generados por Maven y crean un usuario no privilegiado. El workflow ejecuta las pruebas antes de construir las imágenes a partir de esos mismos artefactos.

El Dockerfile de Reviews crea `/app/logs` y permite que `appuser` escriba allí: Logback guarda `reviews.log` en esa carpeta. Si cambias el Dockerfile o la configuración de logs, reconstruye y recrea ese contenedor con `docker compose up -d --build --force-recreate reviews-service`. Comprueba su estado con `docker compose ps reviews-service` y sus mensajes de arranque con `docker compose logs --tail=50 reviews-service`.
- La ejecución de CI construye imágenes Linux `amd64`. Si el destino requiere otra arquitectura, configura y valida explícitamente una matriz multi-arquitectura antes de publicar etiquetas compartidas.
- Las acciones de GitHub Actions están referenciadas por versión mayor para seguir el patrón actual del repositorio. Para entornos con requisitos de cadena de suministro más estrictos, fija cada acción a un SHA completo y automatiza sus actualizaciones.
- GHCR y GitHub pueden necesitar que el paquete esté vinculado al repositorio para heredar permisos. Revisa permisos y visibilidad del paquete en una primera publicación; no lo hagas público salvo que esa sea la intención.

## Esquema de base de datos y entornos

La configuración actual no es una configuración de producción:

| Servicio | `spring.jpa.hibernate.ddl-auto` |
|---|---|
| Hotels Service | `validate` |
| Booking Service | `validate` |
| Auth Service | `validate` |
| Notifications Service | `validate` |

Reviews usa MongoDB y no configura `spring.jpa.hibernate.ddl-auto`. Hotels, Booking, Auth y Notifications usan Flyway y `validate`. Hibernate no garantiza el orden físico de las columnas: aunque un atributo esté declarado primero en una entidad, no se asegura que aparezca primero en la tabla.

El orden de las columnas es principalmente visual y no cambia las claves ni el resultado de las consultas. Si se necesita imponer un orden físico, hay que gestionar el esquema explícitamente mediante SQL o una estrategia de migraciones; no basta con cambiar el orden de los atributos Java. Para que las consultas devuelvan un orden predecible, se deben especificar las columnas en vez de depender de `SELECT *`.

Los servicios PostgreSQL mantienen migraciones independientes en `src/main/resources/db/migration`:

| Servicio | Migración inicial | Esquema creado |
|---|---|---|
| Hotels | `V1__create_hotel_catalog_schema.sql` | Ciudades, direcciones, hoteles, amenities, tipos de habitación y `hotel_services` |
| Booking | `V1__initial_schema.sql` | Reservas y disponibilidad |
| Auth | `V1__initial_schema.sql` | Usuarios y tokens de verificación |
| Notifications | `V1__create_processed_events.sql` | Eventos procesados |

Una base vacía ejecuta la migración `V1`. Si una base ya tiene un esquema creado por Hibernate, primero hay que comprobar que coincide con la migración inicial y registrar el baseline de forma deliberada. El baseline de versión 1 marca V1 como aplicada y no ejecuta su SQL. No habilites `baseline-on-migrate` indiscriminadamente en entornos compartidos o de producción. Hibernate está configurado con `ddl-auto=validate`; no crea tablas ni reemplaza las migraciones.

## Notifications y comunicación con Auth

Notifications usa `AUTH_SERVICE_URL` para localizar Auth (por defecto, `http://localhost:8083`) e `INTERNAL_API_KEY` para enviar `X-Internal-Api-Key`. Auth valida esa cabecera mediante `InternalApiKeyFilter` y crea una autenticación interna para la petición; por tanto, esta llamada no necesita un JWT de usuario. La misma clave debe configurarse como variable de entorno en ambos servicios y no debe guardarse en el repositorio. Si falta o no coincide, Auth responde HTTP 401 y Notifications reintenta el evento RabbitMQ hasta agotar su política de reintentos.

La prueba del cliente Auth utiliza un servidor HTTP local de prueba y no requiere levantar Auth. La prueba de topología RabbitMQ usa Testcontainers y Docker. Para validar el módulo:

```bash
mvn -pl notifications-service test
```

### Verificación de cuentas por correo

Auth crea las cuentas nuevas como no verificadas y, una vez confirmada la transacción de registro, publica en RabbitMQ el evento `auth.verify`. Notifications consume ese evento y envía un correo con el enlace de verificación; el usuario debe verificar la cuenta antes de poder iniciar sesión. Este flujo de correo no usa la consulta interna de perfil de usuario mencionada arriba.

Para probarlo localmente:

1. Inicia RabbitMQ, la base de datos de Notifications y Mailpit con `docker compose up -d rabbitmq notifications-db mailpit`.
2. Inicia Auth con la configuración de RabbitMQ y Notifications con acceso a RabbitMQ, a su base de datos y al SMTP local (`MAIL_HOST=localhost`, `MAIL_PORT=1025`).
3. Registra una cuenta y abre [Mailpit](http://localhost:8025). El correo de confirmación contiene un enlace con el token.
4. Envía el token a `POST /api/auth/verify-email` como `{"token":"..."}`. Después de verificarlo, el inicio de sesión devuelve el JWT habitual.

Notifications usa `NOTIFICATIONS_VERIFICATION_URL` como base del enlace (por defecto, `http://localhost:3000/verify-email`) y agrega el token en el parámetro `token`. Si no existe un cliente en esa dirección, se puede copiar el token del enlace y llamar directamente al endpoint. El token caduca a los 30 minutos y solo puede utilizarse una vez. No hay un endpoint de reenvío implementado actualmente.
