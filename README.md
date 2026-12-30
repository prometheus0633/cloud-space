# cloud-space

A personal cloud storage app built with Java and Spring Boot.

## Run

Needs Java 21 or newer, Maven and PostgreSQL. The tests also need Docker.

    DB_PASSWORD=... mvn spring-boot:run

Settings and their defaults are in `src/main/resources/application.yml`. Set `SIGNUP_OPEN=true` to create your
account, then turn it off again.

## Test and build

    deploy/build.sh

This needs only Docker.

## Deploy

See [deploy/README.md](deploy/README.md) for Oracle Cloud.

## Roadmap

- [x] Upload and download one file
- [x] PostgreSQL, Flyway, file list and delete
- [x] Accounts, login and owner checks
- [x] Size limit and quota
- [x] Web pages
- [x] Test that one user cannot reach another user's file
- [ ] Deploy with HTTPS and test restoring a backup
