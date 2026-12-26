package tn.pfa.smart_reclamation.ai;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties("app.ai")
public record AiConfig(@DefaultValue("false") boolean enabled, @DefaultValue("OLLAMA") Provider provider,
        @DefaultValue("http://127.0.0.1:11434") URI url, @DefaultValue("qwen2.5:1.5b") String model,
        @DefaultValue("2s") Duration connectTimeout, @DefaultValue("60s") Duration responseTimeout,
        @DefaultValue("true") boolean fallback) {
    public enum Provider { OLLAMA, RULE_BASED }
    public AiConfig {
        if (!"http".equals(url.getScheme()) || !java.util.Set.of("127.0.0.1","localhost","[::1]").contains(url.getHost())
                || url.getUserInfo() != null || url.getQuery() != null || url.getFragment() != null
                || !(url.getPath().isEmpty() || url.getPath().equals("/"))
                || !model.matches("[A-Za-z0-9_.:-]{1,100}") || model.toLowerCase(java.util.Locale.ROOT).contains("cloud")
                || connectTimeout.isNegative() || connectTimeout.isZero() || responseTimeout.isNegative()
                || responseTimeout.isZero() || responseTimeout.compareTo(Duration.ofMinutes(2)) > 0
                || connectTimeout.compareTo(Duration.ofSeconds(30)) > 0)
            throw new IllegalArgumentException("Configuration IA locale invalide.");
    }
    public boolean available() { return enabled || fallback; }
}

@Configuration
@EnableConfigurationProperties(AiConfig.class)
class AiConfiguration {}
