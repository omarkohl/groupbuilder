# Common commands. "make" alone lists them.
.DEFAULT_GOAL := help
.PHONY: help dev dev-keep run build test e2e lint format check setup screenshots docker-up docker-down docker-logs clean

JAR := target/groupselection-0.0.1-SNAPSHOT.jar

help: ## Show this list
	@grep -hE '^[a-z0-9-]+:.*## ' $(MAKEFILE_LIST) | awk -F':.*## ' '{printf "  make %-12s %s\n", $$1, $$2}'

dev: ## Start with new mock data (data/dev.json), password "dev"; page changes show after a reload
	mvn -q test-compile exec:java@dev

dev-keep: ## Like dev, but keep the data of the last run
	mvn -q test-compile exec:java@dev -Dexec.args=--keep

run: build ## Start the jar with data/groupbuilder.json (set ADMIN_PASSWORD)
	java -jar $(JAR)

build: ## Build the jar without tests
	mvn -q -DskipTests package

test: ## Unit tests
	mvn -q test

e2e: e2e/node_modules ## End-to-end tests (Playwright)
	cd e2e && npx playwright test

screenshots: e2e/node_modules ## Make the screenshots in docs/images (needs cwebp)
	cd e2e && npx playwright test -c screenshots.config.ts

lint: node_modules ## ESLint for the pages and e2e tests
	npm run -s lint

format: node_modules ## Format all code (Java, pages, e2e tests)
	mvn -q spotless:apply
	npm run -s format

check: node_modules ## The checks before a commit: unit tests, Java format and warnings, lint, format
	mvn -q verify
	npm run -s lint
	npm run -s format:check

setup: node_modules e2e/node_modules ## Install the Node.js tools and the Playwright browser

node_modules: package.json package-lock.json
	npm install
	@touch $@

e2e/node_modules: e2e/package.json e2e/package-lock.json
	cd e2e && npm install && npx playwright install chromium
	@touch $@

docker-up: ## Build and start the container (needs ADMIN_PASSWORD in .env)
	docker compose up -d --build

docker-down: ## Stop the container (the data stays)
	docker compose down

docker-logs: ## Follow the container log
	docker compose logs -f

clean: ## Delete build output and the dev data
	mvn -q clean
	rm -f data/dev.json
