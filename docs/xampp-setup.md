# Run AIKademya with XAMPP MariaDB

The optional `xampp` Spring profile connects the backend to a local XAMPP
MariaDB instance. The default Spring profile still uses H2. Each teammate can
use their own database and port.

1. Start MySQL in the XAMPP Control Panel. Start Apache if you want to use
   [phpMyAdmin](http://localhost/phpmyadmin/).
2. In phpMyAdmin, create a database for AIKademya:

   ```sql
   CREATE DATABASE IF NOT EXISTS aikademya
       CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

3. In Git Bash, from `backend/`, run:

   ```bash
   ./mvnw spring-boot:run "-Dspring-boot.run.profiles=xampp"
   ```

   The profile defaults to `127.0.0.1:3307/aikademya`. If XAMPP uses port
   3306, set the URL before starting the backend:

   ```bash
   export DB_URL=jdbc:mariadb://127.0.0.1:3306/aikademya
   ./mvnw spring-boot:run "-Dspring-boot.run.profiles=xampp"
   ```

   In Windows Command Prompt, use `mvnw.cmd` and
   `set "DB_URL=jdbc:mariadb://127.0.0.1:3306/aikademya"`. Set
   `DB_USERNAME` and `DB_PASSWORD` if your database uses different
   credentials. Keep local credentials out of Git.

4. In a separate terminal, run `npm run dev` from `frontend/`. The API
   base URL is `http://localhost:8080`. Use the `aikademya` database in
   phpMyAdmin to inspect rows written by the app.

Hibernate creates or updates tables when the backend starts. Lesson content
uses a `TEXT` column to fit MariaDB's row-size limits with `utf8mb4`. The
application initializes the Teacher role, so you can register through the app
after startup. Use a fresh schema for a clean setup.

Switching profiles selects a different database. Existing H2 records remain in
H2 and require a separate export and import if needed. Automatic transfer and
versioned production migrations are outside this local setup.
