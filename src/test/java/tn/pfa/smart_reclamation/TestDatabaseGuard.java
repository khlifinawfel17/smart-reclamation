package tn.pfa.smart_reclamation;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public class TestDatabaseGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        var env = context.getEnvironment();
        String url = env.getRequiredProperty("spring.datasource.url");
        if (!url.matches("jdbc:mysql://(127\\.0\\.0\\.1|localhost):[0-9]+/reclamation_test")
                || !"validate".equals(env.getProperty("spring.jpa.hibernate.ddl-auto"))) {
            throw new IllegalStateException("Les tests exigent une base locale reclamation_test en mode validate.");
        }
    }
}
