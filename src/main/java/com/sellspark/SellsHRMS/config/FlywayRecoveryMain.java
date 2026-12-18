package com.sellspark.SellsHRMS.config;

import org.flywaydb.core.Flyway;

/**
 * One-off Flyway recovery command.
 *
 * Runs without starting the Spring application context, so it does not start
 * web security, schedulers, or attendance jobs. It uses the same environment
 * variables as the production app.
 */
public final class FlywayRecoveryMain {

    private FlywayRecoveryMain() {
    }

    public static void main(String[] args) {
        try {
            String url = getUrl();
            String user = firstNonBlank(System.getenv("SPRING_DATASOURCE_USERNAME"), System.getenv("DB_USER"));
            String password = firstNonBlank(System.getenv("SPRING_DATASOURCE_PASSWORD"), System.getenv("DB_PASSWORD"));
            if (user == null || password == null) {
                throw new IllegalStateException(
                        "Set DB_USER and DB_PASSWORD, or SPRING_DATASOURCE_USERNAME and SPRING_DATASOURCE_PASSWORD");
            }

            Flyway flyway = Flyway.configure()
                    .dataSource(url, user, password)
                    .locations("classpath:db/migration")
                    .table("flyway_schema_history")
                    .baselineOnMigrate(true)
                    .baselineVersion("1")
                    .placeholderReplacement(false)
                    .ignoreMigrationPatterns("*:ignored")
                    .load();

            System.out.println("Flyway recovery: repairing schema history...");
            flyway.repair();
            System.out.println("Flyway recovery: applying pending migrations...");
            flyway.migrate();
            System.out.println("Flyway recovery: complete.");
        } catch (Exception e) {
            System.err.println("Flyway recovery failed: " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static String getUrl() {
        String springUrl = System.getenv("SPRING_DATASOURCE_URL");
        if (springUrl != null && !springUrl.isBlank()) {
            return springUrl;
        }
        String host = get("DB_HOST", "localhost");
        String port = get("DB_PORT", "3306");
        String name = get("DB_NAME", "SellsHRMS");
        return "jdbc:mysql://" + host + ":" + port + "/" + name
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }

    private static String get(String name, String defaultValue) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return (second != null && !second.isBlank()) ? second : null;
    }
}
