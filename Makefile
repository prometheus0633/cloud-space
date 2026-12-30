# Shortcuts for the scripts in this project. Everything needs only Docker.

.DEFAULT_GOAL := help
.PHONY: help up down restart logs status test clean re

help: ## Show this list
	@awk -F ':.*## ' '/^[a-z]+:.*## /{printf "  make %-9s %s\n", $$1, $$2}' $(MAKEFILE_LIST)

up: ## Start the app, rebuilding it first if the code changed
	@./local.sh

down: ## Stop the app and keep the data
	@./local.sh stop

restart: down up ## Stop the app, then start it

logs: ## Show what the app is doing (Ctrl+C to leave)
	@./local.sh logs

status: ## Show whether the app and database are running
	@docker compose ps

test: ## Run the automatic tests and build the app
	@deploy/build.sh

clean: down ## Stop the app and remove the build, never your data
	rm -rf target

re: clean up ## Rebuild everything and start again
