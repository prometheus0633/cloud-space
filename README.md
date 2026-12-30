# cloud-space

A personal cloud storage app built with Java and Spring Boot.

## Run on your computer

    make up

Then open http://localhost:8080. It needs only Docker. `make down` stops it and keeps the data, and `make` lists
every command.

The first run creates `.env`, which says where the data goes (`CLOUD_DATA`, by default `~/goinfre/cloudsp`) and how much
space a new account gets (`DEFAULT_QUOTA`). Uploads go to `files/` in that folder and PostgreSQL uses `database/`.

All settings and their defaults are in `src/main/resources/application.yml`.

## Test and build

    make test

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
