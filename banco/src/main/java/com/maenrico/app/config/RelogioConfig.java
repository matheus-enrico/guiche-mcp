package com.maenrico.app.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RelogioConfig {

    /** O dia de hoje sai sempre daqui, no fuso configurado, e nunca do fuso da máquina. */
    @Bean
    Clock relogio(BancoProperties banco) {
        return Clock.system(banco.fuso());
    }
}
