# HireStack

HireStack is a role-based recruitment workspace for candidates, recruiters, and administrators. It combines job and application management with explainable ATS matching and AI-assisted candidate upskilling guidance.

## Features

- **Candidates:** register with email verification, maintain a professional profile, upload and manage a PDF CV, browse jobs, apply, and review application status and history.
- **Recruiters:** create and manage job postings, review applications and their ATS results, update hiring status, and schedule interviews.
- **Administrators:** manage users, roles and account status; review jobs and applications; clear application cooldowns; and filter or export audit activity.
- **Explainable ATS:** scores applications using required-skill overlap, CV/profile-to-role text similarity, and experience fit. Matched and missing skills are available to support the score. The default screening threshold is 60 and can be configured with `ATS_DEFAULT_THRESHOLD`.
- **AI career guidance:** after an application falls below the screening benchmark, HireStack can generate personalized feedback, an upskilling roadmap, learning resources, and certification suggestions. Set `GEMINI_API_KEY` to enable Gemini generation. A built-in fallback is used when the key is unset or generation is unavailable.
- **Durable CV storage:** uploaded CV bytes, extracted text, and metadata are stored in MySQL. A configured filesystem location remains available for legacy files.

## Technology

- Java 21 and Spring Boot 4.1.1
- Spring Security, Spring Data JPA, and Spring Session JDBC
- MySQL 8.4 and Flyway
- Apache PDFBox 3.0.3
- Bootstrap 5.3.3, Bootstrap Icons, and vanilla JavaScript
- Mailpit for local email testing; SMTP for application email delivery

Authentication currently uses local email and password accounts with email verification. Microsoft Entra, SCIM, and other identity-provider integrations are not implemented.

## Local setup (Windows)

Requirements: Temurin JDK 21, Maven, and Docker Desktop with Docker Compose.

1. Copy `.env.example` to `.env`:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Set the local values below in `.env`. Spring Boot imports this file, and Docker Compose reads it for the MySQL container.

   ```dotenv
   PORT=8080
   DB_URL=jdbc:mysql://localhost:3306/hirestack?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   DB_USERNAME=hirestack
   DB_PASSWORD=choose-a-local-db-password
   DB_ROOT_PASSWORD=choose-a-local-root-password
   HIRESTACK_ADMIN_EMAIL=admin@hirestack.local
   HIRESTACK_ADMIN_PASSWORD=choose-a-local-admin-password
   SESSION_COOKIE_SECURE=false
   CV_STORAGE_DIR=uploads/cvs
   CV_MAX_SIZE_BYTES=5242880
   MAIL_HOST=localhost
   MAIL_PORT=1025
   MAIL_USERNAME=
   MAIL_PASSWORD=
   MAIL_SMTP_AUTH=false
   MAIL_STARTTLS=false
   MAIL_STARTTLS_REQUIRED=false
   MAIL_FROM=no-reply@hirestack.local
   MAIL_FROM_NAME=HireStack Recruitment
   APP_BASE_URL=http://localhost:8080
   GEMINI_API_KEY=
   GEMINI_MODEL=gemini-3.8-flash
   ATS_DEFAULT_THRESHOLD=60
   ```

3. Start MySQL and Mailpit:

   ```powershell
   docker compose up -d
   ```

4. Start HireStack from the project directory:

   ```powershell
   mvn clean spring-boot:run
   ```

5. Open the app at `http://localhost:8080`. Mailpit's inbox is at `http://localhost:8025`.

The first application startup creates the configured administrator account if it does not already exist. Flyway applies migrations `V1` through `V10` to the application schema.

### Spring Session JDBC tables

Sessions are stored in MySQL so they can survive application restarts and work across instances. The idle timeout is 12 hours, and authenticated pages refresh the session while visible. The application sets `spring.session.jdbc.initialize-schema=never`, and the Flyway migrations do not currently create Spring Session's tables. Before the first login, create these tables once in the `hirestack` database (or use the matching schema bundled in Spring Session JDBC):

```sql
CREATE TABLE SPRING_SESSION (
    PRIMARY_ID CHAR(36) NOT NULL,
    SESSION_ID CHAR(36) NOT NULL,
    CREATION_TIME BIGINT NOT NULL,
    LAST_ACCESS_TIME BIGINT NOT NULL,
    MAX_INACTIVE_INTERVAL INT NOT NULL,
    EXPIRY_TIME BIGINT NOT NULL,
    PRINCIPAL_NAME VARCHAR(100),
    CONSTRAINT SPRING_SESSION_PK PRIMARY KEY (PRIMARY_ID)
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC;

CREATE UNIQUE INDEX SPRING_SESSION_IX1 ON SPRING_SESSION (SESSION_ID);
CREATE INDEX SPRING_SESSION_IX2 ON SPRING_SESSION (EXPIRY_TIME);
CREATE INDEX SPRING_SESSION_IX3 ON SPRING_SESSION (PRINCIPAL_NAME);

CREATE TABLE SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36) NOT NULL,
    ATTRIBUTE_NAME VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES BLOB NOT NULL,
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY (SESSION_PRIMARY_ID)
        REFERENCES SPRING_SESSION(PRIMARY_ID) ON DELETE CASCADE
) ENGINE=InnoDB ROW_FORMAT=DYNAMIC;
```

These tables are separate from the HireStack tables created by Flyway.

## Deployment

Build and run the container with the root `Dockerfile`. Provide a reachable MySQL database and SMTP service through environment variables. Configure at least `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `HIRESTACK_ADMIN_EMAIL`, `HIRESTACK_ADMIN_PASSWORD`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, and `APP_BASE_URL`. Set `SESSION_COOKIE_SECURE=true` when serving over HTTPS. Set the `PORT` environment variable if the host requires a non-default port.

For AI-generated upskilling plans, provide `GEMINI_API_KEY`; without it, the application uses its fallback plan generator. Store credentials in the deployment platform's secret configuration and do not commit populated `.env` files or secrets.

## Configuration reference

- **Application**
  - `PORT`: HTTP port. Defaults to `8080`.
- **Database**
  - `DB_URL`: JDBC URL for the application database.
  - `DB_USERNAME` and `DB_PASSWORD`: Application database credentials.
  - `DB_ROOT_PASSWORD`: MySQL root password used by Docker Compose.
- **Administrator account**
  - `HIRESTACK_ADMIN_EMAIL` and `HIRESTACK_ADMIN_PASSWORD`: Credentials for the initial administrator account.
- **Sessions**
  - `SESSION_COOKIE_SECURE`: Set to `true` for HTTPS deployments and `false` for local HTTP.
- **CV storage**
  - `CV_STORAGE_DIR`: Legacy filesystem location. Defaults to `uploads/cvs`.
  - `CV_MAX_SIZE_BYTES`: Maximum CV upload size. Defaults to `5242880` bytes (5 MiB).
- **Email**
  - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, and `MAIL_PASSWORD`: SMTP connection settings.
  - `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, and `MAIL_STARTTLS_REQUIRED`: SMTP authentication and TLS options.
  - `MAIL_FROM` and `MAIL_FROM_NAME`: Sender address and display name.
  - `APP_BASE_URL`: Public app origin used to build links in emails.
- **AI and screening**
  - `GEMINI_API_KEY` and `GEMINI_MODEL`: Optional Gemini upskilling generation settings.
  - `ATS_DEFAULT_THRESHOLD`: ATS screening threshold. Defaults to `60`.

There is no Maven wrapper in this repository; install Maven separately or use a Maven installation available in your IDE.
