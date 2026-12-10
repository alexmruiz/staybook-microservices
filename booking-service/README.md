# Booking Service

Microservicio de StayBook responsable de las reservas y la disponibilidad de habitaciones. Mantiene sus datos en PostgreSQL y consulta Hotels y Reviews mediante HTTP (`RestClient`). También publica eventos de reserva confirmada y cancelada para que Notifications los procese.

## Desarrollo

Ejecuta estos comandos desde la raíz del repositorio:

```bash
mvn -pl booking-service -am test
```

Para iniciar el servicio localmente, primero arranca Config Server en una terminal:

```bash
mvn -pl configserver-service spring-boot:run
```

Con Config Server disponible y las dependencias externas configuradas, arranca Booking en otra terminal:

```bash
mvn -pl booking-service spring-boot:run
```

Consulta la [guía de desarrollo](../docs/development.md) para configurar dependencias y variables de entorno. Las rutas, autenticación y parámetros de la API están en la [referencia de endpoints](../docs/api-end-point.md); la arquitectura y comunicación entre servicios se describen en [docs/architecture.md](../docs/architecture.md).

