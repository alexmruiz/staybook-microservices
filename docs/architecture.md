# Arquitectura de StayBook

## Visión general

StayBook es una aplicación de reservas de hoteles formada por servicios independientes de catálogo, reservas, reseñas, autenticación y notificaciones. Los servicios síncronos se comunican mediante HTTP y exponen sus API públicas a través de un API Gateway. Auth y Booking publican eventos en RabbitMQ; Notifications consume los eventos de verificación y de reservas para enviar correos. El proyecto también incluye un servidor de configuración.

```text
                         ┌────────────────────┐
Cliente ── HTTP ───────► │ Gateway (8090)     │
                         └─────────┬──────────┘
                                   │ enruta las solicitudes
              ┌────────────────────┼─────────────────────┐
              ▼                    ▼                     ▼
       Hotels Service        Booking Service       Reviews Service
          (8080)                 (8082)                 (8081)
              ▲                    │  ╲                  ▲
              └────────────────────┘   └──────────────────┘
                    HTTP a hoteles       HTTP a reviews
              Hotels Service ─────── HTTP ───────► Reviews Service

                         Auth Service (8083)

                 Auth ── auth.verify ──► RabbitMQ
                 Booking ── eventos ──►    │
                                           ▼
                                  Notifications Service
                                   │       │
                              HTTP/Feign  correo
                                   ▼       ▼
                              Auth Service Mailpit
                                  │
                               auth_db
```

El gateway enruta las rutas de hoteles, reservas, valoraciones y autenticación al servicio correspondiente. Los servicios también pueden comunicarse directamente entre sí; por ejemplo, Booking consulta Hotels y Reviews, y Hotels consulta Reviews para obtener resúmenes de valoraciones.

Notifications no tiene una API pública ni una ruta en el Gateway. Booking publica eventos de confirmación y cancelación en RabbitMQ; Notifications consume las claves `booking.confirmed` y `booking.cancelled` desde la cola durable `notifications.booking.events`. Auth publica el evento `auth.verify` después de confirmar el registro, y Notifications lo consume desde `notifications.auth.events` para enviar el correo de verificación. En ambos flujos registra los identificadores procesados en su propia base de datos. Para los avisos de reservas, además obtiene de Auth el correo y el nombre del usuario antes de preparar el correo.

La integración HTTP con Auth tiene actualmente una limitación de seguridad: Notifications envía `X-Internal-Api-Key`, pero Auth protege `/internal/users/{userId}` con JWT y no valida esa cabecera. Por tanto, la consulta interna no queda autorizada con la configuración actual y la integración no funciona de extremo a extremo hasta resolver el mecanismo de autenticación entre servicios. La infraestructura local se define en [compose.yaml](../compose.yaml).

## Servicios y responsabilidades

| Componente | Responsabilidad |
|---|---|
| **Hotels Service** | Gestiona el catálogo de hoteles, ciudades y servicios disponibles. |
| **Booking Service** | Gestiona las reservas y la disponibilidad de habitaciones; consulta Hotels y Reviews cuando necesita sus datos. |
| **Reviews Service** | Gestiona las valoraciones de los hoteles. |
| **Auth Service** | Gestiona el registro, la verificación del correo, el inicio de sesión y los perfiles de usuario; solo permite autenticar cuentas verificadas y emite JWT. |
| **Notifications Service** | Consume eventos de verificación de cuenta y de reserva confirmada o cancelada, registra eventos ya procesados y envía correos SMTP. Mantiene su propia base de datos. |
| **Gateway Service** | Enruta las solicitudes HTTP entrantes hacia las API de los servicios. |
| **Config Server** | Ofrece configuración externa basada en los archivos de `config-repo`. Auth, Hotels, Booking, Reviews y Gateway lo necesitan al iniciar; Notifications no lo utiliza. |

Las llamadas de Booking a Hotels y Reviews usan clientes HTTP basados en `RestClient`. Hotels consulta Reviews mediante OpenFeign. Notifications consulta el resumen del usuario en Auth mediante OpenFeign; RabbitMQ se usa para los eventos asíncronos de reservas y no sustituye las consultas HTTP que necesitan una respuesta inmediata.

## Persistencia

Cada microservicio de dominio mantiene su propia base de datos. Reviews usa MongoDB; los demás servicios de dominio usan PostgreSQL:

| Servicio | Base de datos |
|---|---|
| Hotels Service | `hotels_db` |
| Booking Service | `booking_db` |
| Reviews Service | MongoDB `reviews_db` |
| Auth Service | `auth_db` |
| Notifications Service | `notifications_db` |

Las entidades de persistencia pertenecen a su servicio y no se comparten entre microservicios. Notifications no accede a las bases de datos de Booking o Auth. El Gateway y el Config Server no tienen una base de datos de dominio configurada.

Hotels, Booking, Auth y Notifications gestionan su esquema PostgreSQL con migraciones Flyway propias, almacenadas en `src/main/resources/db/migration`; cada servicio modifica exclusivamente su propia base. Hibernate usa `ddl-auto=validate` para comprobar el esquema. Las bases vacías ejecutan su migración inicial `V1`; las bases existentes requieren verificar el esquema antes de registrar un baseline, porque baselinar en versión 1 marca V1 como aplicada sin ejecutar su SQL. Reviews usa MongoDB, por lo que no utiliza Flyway.

En desarrollo local, las bases de datos pueden ejecutarse mediante [compose.yaml](../compose.yaml). PostgreSQL se publica en `localhost:54322` (Hotels), `localhost:54324` (Booking), `localhost:54325` (Auth) y `localhost:54326` (Notifications); MongoDB Reviews se publica en `localhost:27017`. También es posible usar la base de datos correspondiente instalada en el host, siempre que se ajusten las variables de conexión del servicio.

## Puertos locales

| Componente | Puerto |
|---|---:|
| Hotels Service | 8080 |
| Reviews Service | 8081 |
| Booking Service | 8082 |
| Auth Service | 8083 |
| Gateway Service | 8090 |
| Config Server | 8888 |
| Notifications Service | 8084 (sin API pública) |

## Infraestructura de mensajería y correo

El Compose de [compose.yaml](../compose.yaml) define:

| Componente | Puerto | Propósito |
|---|---:|---|
| RabbitMQ | 5672 | Broker AMQP para eventos de Auth y Booking |
| RabbitMQ Management | 15672 | Panel web |
| PostgreSQL Hotels | 54322 | Persistencia de Hotels |
| MongoDB Reviews | 27017 | Persistencia de Reviews |
| PostgreSQL Booking | 54324 | Persistencia de Booking |
| PostgreSQL Auth | 54325 | Persistencia de Auth |
| PostgreSQL Notifications | 54326 | Persistencia de Notifications |
| Mailpit SMTP | 1025 | Servidor SMTP local |
| Mailpit Web | 8025 | Visualización de correos |

El remitente se configura con `notifications.mail.from`; el host y puerto SMTP se pueden ajustar mediante `MAIL_HOST` y `MAIL_PORT`. Para construir el enlace enviado al verificar una cuenta, Notifications usa `NOTIFICATIONS_VERIFICATION_URL` (por defecto, `http://localhost:3000/verify-email`) y agrega el token como parámetro `token`. En desarrollo local, Mailpit captura el correo y permite verlo en `http://localhost:8025`. No se necesita una ruta del Gateway para que Notifications consuma los mensajes.

Para iniciar esta infraestructura:

```bash
docker compose up -d rabbitmq notifications-db mailpit
```

Los volúmenes `rabbitmq-data` y `notifications-postgres-data` mantienen los datos aunque se eliminen los contenedores con `docker compose ... down`. `down -v` elimina también esos volúmenes.
