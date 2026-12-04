package br.edu.unifsa.inadimplencia_api.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TempoConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
