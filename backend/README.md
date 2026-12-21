# Online Bookstore - Backend

## Prerequisites

- Java 17 or later (JDK)
- Internet access for the initial Maven dependency download

The included Maven wrapper downloads Maven automatically. The embedded H2 database requires no separate installation or configuration.

## Start the backend

Open a terminal in this `backend/` directory.

Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
sh mvnw spring-boot:run
```

If Maven is already installed, `mvn spring-boot:run` also works.

The backend is available at http://localhost:8080. Verify startup by opening http://localhost:8080/api/books.

Eight books are loaded automatically at startup. The in-memory H2 database resets when the backend restarts.

## Run tests

Windows (PowerShell):

```powershell
.\mvnw.cmd clean test
```

macOS/Linux:

```bash
sh mvnw clean test
```

Tests use a separate in-memory H2 database.
