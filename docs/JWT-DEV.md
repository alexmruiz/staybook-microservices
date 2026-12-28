JWT secret (local development)

This service requires a `JWT_SECRET` environment variable to sign JWTs. Do NOT commit real secrets into `application.properties`.

For local development you can set it before running the app:

```bash
export JWT_SECRET="dev-only-secret-CHANGE-ME-not-for-real-use-32chars"
mvn -pl auth-service spring-boot:run
```

Or provide it when running the JAR:

```bash
JWT_SECRET="dev-only-secret-CHANGE-ME-not-for-real-use-32chars" java -jar auth-service/target/auth-service.jar
```

When deploying to any non-local environment, set `JWT_SECRET` from your secrets manager or environment configuration and rotate it if it may have been exposed.

## Auth endpoint used by Notifications

Auth exposes `GET /internal/users/{userId}` for service-to-service user lookups. This route uses the `X-Internal-Api-Key` header rather than a user Bearer JWT. Notifications sends the header through its OpenFeign interceptor, and Auth validates it with `InternalApiKeyFilter`. The same `INTERNAL_API_KEY` value must be configured in both services; a missing or invalid key returns HTTP 401.
