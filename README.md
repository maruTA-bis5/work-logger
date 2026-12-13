# work-logger project

This project uses Quarkus, the Supersonic Subatomic Java Framework.

If you want to learn more about Quarkus, please visit its website: https://quarkus.io/ .

## Requirements

- Java 21
- Quarkus 3.40 (LTS)
- PrimeFaces 16.0.x (via [quarkus-primefaces](https://docs.quarkiverse.io/quarkus-primefaces/dev/index.html))
- PostgreSQL (see `docker-compose.yml`)

## Running the application in dev mode

Start the database:
```shell script
docker compose up -d db
```

> **Note (Upgrading from PostgreSQL 12):** `docker-compose.yml` uses PostgreSQL 17. Because PostgreSQL data directories are not compatible across major versions, back up any existing PostgreSQL 12 data before recreating the container:
> 1. While the PostgreSQL 12 container is still running, export a backup: `docker compose exec -T db pg_dump -U work-logger work-logger > backup.sql`
> 2. Stop the old container and remove its incompatible volume only after verifying `backup.sql`: `docker compose down -v`
> 3. Start PostgreSQL 17 (`docker compose up -d db`) and restore: `docker compose exec -T db psql -U work-logger -d work-logger < backup.sql`

You can run your application in dev mode that enables live coding using:
```shell script
./mvnw quarkus:dev
```

## Packaging and running the application

The application can be packaged using:
```shell script
./mvnw package
```
It produces the `quarkus-run.jar` file in the `target/quarkus-app/` directory.
Be aware that it’s not an _über-jar_ as the dependencies are copied into the `target/quarkus-app/lib/` directory.

The application is now runnable using `java -jar target/quarkus-app/quarkus-run.jar`.

If you want to build an _über-jar_, execute the following command:
```shell script
./mvnw package -Dquarkus.package.jar.type=uber-jar
```

The application, packaged as an _über-jar_, is now runnable using `java -jar target/*-runner.jar`.

## Creating a native executable

You can create a native executable using: 
```shell script
./mvnw package -Pnative
```

Or, if you don't have GraalVM installed, you can run the native executable build in a container using: 
```shell script
./mvnw package -Pnative -Dquarkus.native.container-build=true
```

You can then execute your native executable with: `./target/work-logger-1.0.0-SNAPSHOT-runner`

If you want to learn more about building native executables, please consult https://quarkus.io/guides/maven-tooling.
