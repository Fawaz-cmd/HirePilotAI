# HirePilot AI backend

## Local database configuration

The backend connects to the existing MySQL database at
`jdbc:mysql://localhost:3306/hirepilot`. Set `DB_USERNAME` and `DB_PASSWORD`
in the environment used to launch the backend. Spring Boot does not load `.env`
files automatically; the repository-level `.env.example` contains placeholders
for reference.

In PowerShell, set the values in the current terminal session and start Spring
Boot from that same terminal:

```powershell
$env:DB_USERNAME = "your_local_mysql_username"
$env:DB_PASSWORD = "your_local_mysql_password"
.\mvnw.cmd spring-boot:run
```

Replace the placeholders locally and never commit the real values. The schema
continues to use `spring.jpa.hibernate.ddl-auto=validate`.
