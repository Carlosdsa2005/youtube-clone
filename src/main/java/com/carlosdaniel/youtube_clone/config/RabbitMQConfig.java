package com.carlosdaniel.youtube_clone.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // O nome da fila onde deixaremos os "avisos" de novos vídeos
    public static final String FILA_VIDEOS = "video.upload.queue";

    @Bean
    public Queue queue() {

        // O parâmetro 'true' indica que a fila é durável (sobrevive a reinicializações do RabbitMQ)
        return new Queue(FILA_VIDEOS, true);
    }
}
